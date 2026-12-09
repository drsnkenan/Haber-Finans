package com.haberfinans.app.data

import com.haberfinans.core.Article
import com.haberfinans.core.FullText
import com.haberfinans.core.NewsRepository
import com.haberfinans.core.RefreshResult
import com.haberfinans.core.SourcesConfig
import com.haberfinans.core.TextOrigin
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class CategoryTab(val id: String, val name: String)

/** App-level entry point used by ViewModels and workers. */
@Singleton
class NewsService @Inject constructor(
    private val repo: NewsRepository,
    private val db: NewsDatabase,
    private val sources: SourcesRepository,
    private val settings: SettingsRepository,
    private val network: NetworkState,
    private val counter: DataCounter,
) {
    private val refreshLock = Mutex()
    val articles get() = db.articles()

    fun tabs(cfg: SourcesConfig, s: AppSettings): List<CategoryTab> {
        val all = cfg.categories.map { CategoryTab(it.id, it.name) }
        val ordered = s.categoryOrder.mapNotNull { id -> all.firstOrNull { it.id == id } } + all.filter { it.id !in s.categoryOrder }
        return ordered.filter { it.id !in s.hiddenCategories }
    }

    /** Downloads only the feeds needed for the visible categories. */
    suspend fun refresh(): RefreshResult = withContext(Dispatchers.IO) {
        refreshLock.withLock {
            val s = settings.current()
            val visible = tabs(sources.current(), s).map { it.id }.toSet()
            try {
                val t0 = System.currentTimeMillis()
                val r = repo.refresh(visible)
                Log.i(TAG, "refresh cats=$visible new=${r.newArticles.size} notModified=${r.notModified} failed=${r.failed.map { it.first.name + " " + it.first.url + ": " + it.second }} ms=${System.currentTimeMillis() - t0}")
                r
            } catch (e: Exception) {
                Log.w(TAG, "refresh failed", e); throw e
            } finally { counter.flush() }
        }
    }

    suspend fun fullText(id: String): Pair<FullText, TextOrigin>? = withContext(Dispatchers.IO) {
        try { repo.fullText(id) } finally { counter.flush() }
    }

    /** Wi-Fi pre-load of full text for the newest unread articles of visible categories. */
    suspend fun prefetch(perCategory: Int = 8) = withContext(Dispatchers.IO) {
        if (!network.isUnmetered || network.dataSaverOn) return@withContext
        val s = settings.current()
        if (!s.prefetchOnWifi) return@withContext
        val ids = tabs(sources.current(), s).flatMap { db.articles().withoutFullText(it.id, perCategory) }.distinct()
        for (id in ids) {
            if (!network.isUnmetered) break
            runCatching { repo.fullText(id) }
        }
        counter.flush()
    }

    companion object { const val TAG = "HaberNews" }

    fun isRateDecision(a: Article) = repo.isRateDecision(a)
}
