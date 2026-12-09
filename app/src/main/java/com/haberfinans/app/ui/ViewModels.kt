package com.haberfinans.app.ui

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haberfinans.app.data.AppSettings
import com.haberfinans.app.data.ArticleRow
import com.haberfinans.app.data.CategoryTab
import com.haberfinans.app.data.DataCounter
import com.haberfinans.app.data.NetworkState
import com.haberfinans.app.data.NewsDatabase
import com.haberfinans.app.data.NewsService
import com.haberfinans.app.data.SettingsRepository
import com.haberfinans.app.data.SourceStateEntity
import com.haberfinans.app.data.SourcesRepository
import com.haberfinans.app.data.parseFullText
import com.haberfinans.core.FullText
import com.haberfinans.core.SourcesConfig
import com.haberfinans.core.TextOrigin
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private fun <T> kotlinx.coroutines.flow.Flow<T>.state(vm: ViewModel, initial: T): StateFlow<T> =
    stateIn(vm.viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

@HiltViewModel
class AppViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val settings = settings.settings.state(this, AppSettings())
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val news: NewsService,
    private val settingsRepo: SettingsRepository,
    sources: SourcesRepository,
    private val network: NetworkState,
) : ViewModel() {
    val settings = settingsRepo.settings.state(this, AppSettings())
    val tabs: StateFlow<List<CategoryTab>> = combine(sources.config, settingsRepo.settings) { c, s -> news.tabs(c, s) }.state(this, emptyList())
    val selected = MutableStateFlow<String?>(null)
    val refreshing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val articles: StateFlow<List<ArticleRow>?> = combine(selected, tabs) { sel, t -> sel?.takeIf { id -> t.any { it.id == id } } ?: t.firstOrNull()?.id }
        .flatMapLatest { id -> if (id == null) emptyFlow() else news.articles.observeCategory(id) }
        .state(this, null)
    val showImages: StateFlow<Boolean> = settingsRepo.settings.map { it.imagesOnWifi && network.isUnmetered }.state(this, false)

    private val prefs = context.getSharedPreferences("home", Context.MODE_PRIVATE)

    init {
        viewModelScope.launch {
            val last = prefs.getLong("last_refresh", 0)
            val empty = news.articles.observeCount().first() == 0
            // First run always loads; otherwise only automatic on unmetered networks.
            if (empty || (network.isUnmetered && !network.dataSaverOn && System.currentTimeMillis() - last > 15 * 60_000)) refresh(auto = true)
        }
    }

    fun select(id: String) { selected.value = id }

    fun refresh(auto: Boolean = false) {
        if (refreshing.value) return
        viewModelScope.launch {
            if (!network.isOnline) { message.value = "Çevrimdışısınız. Kayıtlı haberler gösteriliyor."; return@launch }
            refreshing.value = true
            try {
                val r = news.refresh()
                prefs.edit().putLong("last_refresh", System.currentTimeMillis()).apply()
                message.value = when {
                    r.failed.isNotEmpty() && !auto -> "${r.failed.size} kaynak alınamadı (Ayarlar › Kaynaklar)."
                    r.newArticles.isEmpty() && !auto -> "Yeni haber yok."
                    else -> null
                }
            } catch (e: Exception) {
                message.value = "Yenilenemedi: ${e.message ?: "bağlantı hatası"}"
            } finally {
                refreshing.value = false
            }
            runCatching { news.prefetch() }
        }
    }
}

data class ReaderState(
    val loading: Boolean = true,
    val title: String = "",
    val source: String = "",
    val publishedAt: Long = 0,
    val text: FullText? = null,
    val origin: TextOrigin? = null,
    val bookmarked: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ArticleViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val news: NewsService,
    private val db: NewsDatabase,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    val id: String = checkNotNull(handle["id"])
    val state = MutableStateFlow(ReaderState())
    val settings = settingsRepo.settings.state(this, AppSettings())

    init {
        viewModelScope.launch {
            val a = db.articles().get(id)
            if (a == null) { state.value = ReaderState(loading = false, error = "Haber artık kayıtlı değil."); return@launch }
            state.value = ReaderState(loading = true, title = a.title, source = a.sourceName, publishedAt = a.publishedAt, bookmarked = a.bookmarked,
                text = parseFullText(a.fullTextJson), origin = a.textOrigin?.let { runCatching { TextOrigin.valueOf(it) }.getOrNull() })
            db.articles().markRead(id)
            val r = runCatching { news.fullText(id) }.getOrNull()
            state.value = state.value.copy(loading = false, text = r?.first ?: state.value.text, origin = r?.second ?: state.value.origin,
                error = if (r == null && state.value.text == null) "Metin yüklenemedi." else null)
        }
    }

    fun toggleBookmark() = viewModelScope.launch {
        val v = !state.value.bookmarked
        db.articles().setBookmarked(id, v)
        state.value = state.value.copy(bookmarked = v)
    }

    fun fontSize(delta: Float) = viewModelScope.launch { settingsRepo.update { it.copy(fontSize = (it.fontSize + delta).coerceIn(14f, 30f)) } }
    fun lineSpacing(v: Float) = viewModelScope.launch { settingsRepo.update { it.copy(lineSpacing = v) } }
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(db: NewsDatabase) : ViewModel() {
    val query = MutableStateFlow("")
    val results: StateFlow<List<ArticleRow>> = query.debounce(250).mapLatest { q ->
        if (q.trim().length < 2) emptyList() else db.articles().search(q.trim())
    }.state(this, emptyList())
}

@HiltViewModel
class BookmarksViewModel @Inject constructor(db: NewsDatabase) : ViewModel() {
    val items = db.articles().observeBookmarks().state(this, emptyList())
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val sourcesRepo: SourcesRepository,
    private val counter: DataCounter,
    private val db: NewsDatabase,
    private val news: NewsService,
) : ViewModel() {
    val settings = settingsRepo.settings.state(this, AppSettings())
    val usage = counter.usage
    val config: StateFlow<SourcesConfig> = sourcesRepo.config
    val sourceStates: StateFlow<List<SourceStateEntity>> = db.sources().observeAll().state(this, emptyList())
    val articleCount = db.articles().observeCount().state(this, 0)

    fun update(f: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepo.update(f) }
    fun resetUsage() = counter.reset()
    fun clearCache() = viewModelScope.launch { db.articles().clearNonBookmarked() }

    fun allCategories(): List<CategoryTab> {
        val s = settings.value
        val all = config.value.categories.map { CategoryTab(it.id, it.name) }
        return s.categoryOrder.mapNotNull { id -> all.firstOrNull { it.id == id } } + all.filter { it.id !in s.categoryOrder }
    }

    fun move(id: String, delta: Int) = update { s ->
        val order = allCategories().map { it.id }.toMutableList()
        val i = order.indexOf(id); val j = i + delta
        if (i < 0 || j !in order.indices) s else { order.add(j, order.removeAt(i)); s.copy(categoryOrder = order) }
    }

    fun toggleVisible(id: String) = update { s ->
        val hidden = if (id in s.hiddenCategories) s.hiddenCategories - id else s.hiddenCategories + id
        // Keep at least one category visible.
        if (hidden.size >= config.value.categories.size) s else s.copy(hiddenCategories = hidden)
    }

    fun addSource(cat: String, name: String, url: String) = sourcesRepo.addSource(cat, name, url)
    fun removeSource(cat: String, url: String) = sourcesRepo.removeSource(cat, url)
    fun setSourceEnabled(cat: String, url: String, on: Boolean) = sourcesRepo.setEnabled(cat, url, on)
    fun resetSources() = sourcesRepo.resetToDefault()
    fun checkSources() = viewModelScope.launch { runCatching { news.refresh() } }
}
