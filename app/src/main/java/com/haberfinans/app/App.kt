package com.haberfinans.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.haberfinans.app.data.SettingsRepository
import okhttp3.OkHttpClient
import com.haberfinans.app.work.Scheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class App : Application(), Configuration.Provider, ImageLoaderFactory {
    @Inject lateinit var okHttp: OkHttpClient
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var settings: SettingsRepository

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        // Re-schedule automatic refresh whenever its settings change.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            settings.settings.map { Triple(it.refreshMinutes, it.refreshOnMobile, it) }
                .distinctUntilChanged { a, b -> a.first == b.first && a.second == b.second }
                .collect { Scheduler.apply(this@App, it.third) }
        }
    }

    /** Small image loader sharing the counted OkHttp client; images only load when the UI asks (Wi-Fi + setting). */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient(okHttp)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.10).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("img")).maxSizeBytes(20L * 1024 * 1024).build() }
        .respectCacheHeaders(false)
        .crossfade(false)
        .build()
}
