package com.haberfinans.app.data

import android.content.Context
import com.haberfinans.core.FeedFetcher
import com.haberfinans.core.FetchResult
import com.haberfinans.core.PageFetcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.Streaming
import retrofit2.http.Url
import android.util.Log
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.charset.Charset
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

interface HttpApi {
    @Streaming
    @GET
    suspend fun get(@Url url: String, @HeaderMap headers: Map<String, String> = emptyMap()): retrofit2.Response<ResponseBody>
}

data class DataUsage(val todayBytes: Long, val monthBytes: Long)

/** Counts bytes that actually cross the network (compressed size), per day and month. */
@Singleton
class DataCounter @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("data_usage", Context.MODE_PRIVATE)
    private val _usage = MutableStateFlow(read())
    val usage: StateFlow<DataUsage> = _usage

    private fun dayKey() = "d_" + LocalDate.now().toString()
    private fun monthKey() = "m_" + LocalDate.now().toString().substring(0, 7)
    private fun read() = DataUsage(prefs.getLong(dayKey(), 0), prefs.getLong(monthKey(), 0))

    private var pending = 0L

    @Synchronized
    fun add(bytes: Long) {
        if (bytes <= 0) return
        pending += bytes
        if (pending >= 32 * 1024) flush()
    }

    /** Writes buffered byte counts to disk and updates the visible usage. */
    @Synchronized
    fun flush() {
        if (pending == 0L) return
        val d = dayKey(); val m = monthKey()
        val edit = prefs.edit().putLong(d, prefs.getLong(d, 0) + pending).putLong(m, prefs.getLong(m, 0) + pending)
        // Drop old day/month keys to keep the file tiny.
        prefs.all.keys.filter { (it.startsWith("d_") && it != d) || (it.startsWith("m_") && it != m) }.forEach { edit.remove(it) }
        edit.apply()
        pending = 0
        _usage.value = read()
    }

    @Synchronized
    fun reset() { pending = 0; prefs.edit().clear().apply(); _usage.value = read() }

    /** Network interceptor: request headers + compressed response bytes as read. */
    val interceptor = Interceptor { chain ->
        val request = chain.request()
        add(request.headers.byteCount() + 64)
        val response = chain.proceed(request)
        add(response.headers.byteCount() + 32)
        val body = response.body ?: return@Interceptor response
        val counting = object : ForwardingSource(body.source()) {
            override fun read(sink: Buffer, byteCount: Long): Long {
                val n = super.read(sink, byteCount)
                if (n > 0) add(n)
                return n
            }
        }.buffer()
        response.newBuilder().body(counting.asResponseBody(body.contentType(), body.contentLength())).build()
    }

    private fun okio.BufferedSource.asResponseBody(type: MediaType?, length: Long): ResponseBody = object : ResponseBody() {
        override fun contentType() = type
        override fun contentLength() = length
        override fun source() = this@asResponseBody
    }
}

private const val MAX_BYTES = 3L * 1024 * 1024

private fun decode(bytes: ByteArray, headerCharset: Charset?, isXml: Boolean): String {
    headerCharset?.let { return String(bytes, it) }
    val head = String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1)
    val declared = if (isXml) Regex("encoding=[\"']([\\w-]+)[\"']").find(head)?.groupValues?.get(1)
    else Regex("charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE).find(head)?.groupValues?.get(1)
    val cs = declared?.let { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8
    return String(bytes, cs)
}

private suspend fun ResponseBody.readLimited(): ByteArray = withContext(Dispatchers.IO) {
    use { b ->
        val src = b.source()
        val buf = Buffer()
        while (buf.size < MAX_BYTES && src.read(buf, 64 * 1024) != -1L) Unit
        buf.readByteArray()
    }
}

@Singleton
class HttpFeedFetcher @Inject constructor(private val api: HttpApi) : FeedFetcher {
    override suspend fun fetch(url: String, etag: String?, lastModified: String?): FetchResult {
        val headers = buildMap {
            put("Accept", "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8")
            etag?.let { put("If-None-Match", it) }
            lastModified?.let { put("If-Modified-Since", it) }
        }
        val t0 = System.currentTimeMillis()
        return try {
            // DNS lookups ignore OkHttp's call timeout; a coroutine timeout cancels the call promptly.
            val r = withTimeoutOrNull(TIMEOUT_MS) { api.get(url, headers) } ?: return FetchResult.Error("Zaman aşımı").also { log(url, it, t0) }
            when {
                r.code() == 304 -> { r.body()?.close(); FetchResult.NotModified }
                !r.isSuccessful -> { r.errorBody()?.close(); FetchResult.Error("HTTP ${r.code()}") }
                else -> {
                    val body = r.body() ?: return FetchResult.Error("Boş yanıt")
                    val cs = body.contentType()?.charset()
                    val text = decode(body.readLimited(), cs, true)
                    FetchResult.Ok(text, r.headers()["ETag"], r.headers()["Last-Modified"])
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FetchResult.Error(e.message ?: e.javaClass.simpleName)
        }.also { log(url, it, t0) }
    }

    private fun log(url: String, r: FetchResult, t0: Long) =
        Log.i("HaberNews", "feed ${r.javaClass.simpleName} ${(r as? FetchResult.Error)?.message ?: ""} ${System.currentTimeMillis() - t0}ms $url")
}

private const val TIMEOUT_MS = 25_000L

@Singleton
class HttpPageFetcher @Inject constructor(private val api: HttpApi) : PageFetcher {
    override suspend fun fetchPage(url: String): String {
        val r = withTimeoutOrNull(TIMEOUT_MS) { api.get(url, mapOf("Accept" to "text/html,application/xhtml+xml")) } ?: throw IOException("Zaman aşımı")
        if (!r.isSuccessful) { r.errorBody()?.close(); throw IOException("HTTP ${r.code()}") }
        val body = r.body() ?: throw IOException("Boş yanıt")
        return decode(body.readLimited(), body.contentType()?.charset(), false)
    }
}

fun buildRetrofit(client: OkHttpClient): HttpApi =
    Retrofit.Builder().baseUrl("https://localhost/").client(client).build().create(HttpApi::class.java)
