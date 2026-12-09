package com.haberfinans.app.data

import android.content.Context
import com.haberfinans.core.CategoryConfig
import com.haberfinans.core.FeedSource
import com.haberfinans.core.SourcesConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** sources.json: bundled default in assets, user edits saved to app storage. */
@Singleton
class SourcesRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val userFile = File(context.filesDir, "sources.json")
    private val _config = MutableStateFlow(load())
    val config: StateFlow<SourcesConfig> = _config

    private fun default(): SourcesConfig = SourcesConfig.parse(context.assets.open("sources.json").bufferedReader().use { it.readText() })

    private fun load(): SourcesConfig {
        val def = default()
        if (!userFile.exists()) return def
        val user = runCatching { SourcesConfig.parse(userFile.readText()) }.getOrNull() ?: return def
        // Categories added in a newer app version appear even when the user edited sources.
        val missing = def.categories.filter { d -> user.categories.none { it.id == d.id } }
        return user.copy(categories = user.categories + missing)
    }

    fun current(): SourcesConfig = _config.value

    private fun save(cfg: SourcesConfig) {
        userFile.writeText(cfg.toJson())
        _config.value = cfg
    }

    private fun edit(categoryId: String, f: (CategoryConfig) -> CategoryConfig) =
        save(current().copy(categories = current().categories.map { if (it.id == categoryId) f(it) else it }))

    fun addSource(categoryId: String, name: String, url: String) = edit(categoryId) { c ->
        if (c.sources.any { it.url == url }) c else c.copy(sources = c.sources + FeedSource(name.trim(), url.trim()))
    }

    fun removeSource(categoryId: String, url: String) = edit(categoryId) { c -> c.copy(sources = c.sources.filterNot { it.url == url }) }

    fun setEnabled(categoryId: String, url: String, enabled: Boolean) = edit(categoryId) { c ->
        c.copy(sources = c.sources.map { if (it.url == url) it.copy(enabled = enabled) else it })
    }

    fun resetToDefault() { userFile.delete(); _config.value = default() }
}
