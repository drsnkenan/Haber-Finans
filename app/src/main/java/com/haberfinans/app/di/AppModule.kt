package com.haberfinans.app.di

import android.content.Context
import androidx.room.Room
import com.haberfinans.app.data.DataCounter
import com.haberfinans.app.data.HttpApi
import com.haberfinans.app.data.HttpFeedFetcher
import com.haberfinans.app.data.HttpPageFetcher
import com.haberfinans.app.data.NewsDatabase
import com.haberfinans.app.data.RoomArticleStore
import com.haberfinans.app.data.SourcesRepository
import com.haberfinans.app.data.buildRetrofit
import com.haberfinans.core.NewsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.brotli.BrotliInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun okHttp(counter: DataCounter): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", "Mozilla/5.0 (Linux; Android 14) HaberFinans/2.0").build())
        }
        // Asks for brotli/gzip and decompresses transparently.
        .addInterceptor(BrotliInterceptor)
        // Sees compressed bytes: counts real network usage.
        .addNetworkInterceptor(counter.interceptor)
        .build()

    @Provides @Singleton
    fun api(client: OkHttpClient): HttpApi = buildRetrofit(client)

    @Provides @Singleton
    fun db(@ApplicationContext context: Context): NewsDatabase =
        Room.databaseBuilder(context, NewsDatabase::class.java, "news.db").fallbackToDestructiveMigration(true).build()

    @Provides @Singleton
    fun repository(sources: SourcesRepository, feeds: HttpFeedFetcher, pages: HttpPageFetcher, store: RoomArticleStore): NewsRepository =
        NewsRepository({ sources.current() }, feeds, pages, store)
}
