package com.haberfinans.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Minutes; 0 = manual only. */
val REFRESH_OPTIONS = listOf(15, 30, 60, 0)

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Images only on Wi-Fi and only when this is on. Default: text mode (off). */
    val imagesOnWifi: Boolean = false,
    val refreshMinutes: Int = 30,
    val refreshOnMobile: Boolean = false,
    val prefetchOnWifi: Boolean = true,
    val rateNotifications: Boolean = false,
    val fontSize: Float = 18f,
    val lineSpacing: Float = 1.6f,
    /** Ordered category ids; categories not listed are appended in config order. */
    val categoryOrder: List<String> = emptyList(),
    val hiddenCategories: Set<String> = emptySet(),
)

private val Context.store by preferencesDataStore("settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val images = booleanPreferencesKey("images_wifi")
        val refresh = intPreferencesKey("refresh_min")
        val mobile = booleanPreferencesKey("refresh_mobile")
        val prefetch = booleanPreferencesKey("prefetch_wifi")
        val notify = booleanPreferencesKey("notify_rate")
        val font = floatPreferencesKey("font")
        val line = floatPreferencesKey("line")
        val order = stringPreferencesKey("cat_order")
        val hidden = stringPreferencesKey("cat_hidden")
    }

    val settings: Flow<AppSettings> = context.store.data.map { p -> p.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    private fun Preferences.toSettings() = AppSettings(
        theme = this[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        imagesOnWifi = this[K.images] ?: false,
        refreshMinutes = this[K.refresh] ?: 30,
        refreshOnMobile = this[K.mobile] ?: false,
        prefetchOnWifi = this[K.prefetch] ?: true,
        rateNotifications = this[K.notify] ?: false,
        fontSize = this[K.font] ?: 18f,
        lineSpacing = this[K.line] ?: 1.6f,
        categoryOrder = this[K.order]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
        hiddenCategories = this[K.hidden]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
    )

    suspend fun update(block: (AppSettings) -> AppSettings) {
        context.store.edit { p ->
            val n = block(p.toSettings())
            p[K.theme] = n.theme.name
            p[K.images] = n.imagesOnWifi
            p[K.refresh] = n.refreshMinutes
            p[K.mobile] = n.refreshOnMobile
            p[K.prefetch] = n.prefetchOnWifi
            p[K.notify] = n.rateNotifications
            p[K.font] = n.fontSize
            p[K.line] = n.lineSpacing
            p[K.order] = n.categoryOrder.joinToString(",")
            p[K.hidden] = n.hiddenCategories.joinToString(",")
        }
    }
}
