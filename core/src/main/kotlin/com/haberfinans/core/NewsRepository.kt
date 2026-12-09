package com.haberfinans.core

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jsoup.Jsoup

sealed interface FetchResult {
    data object NotModified : FetchResult
    data class Ok(val body: String, val etag: String?, val lastModified: String?) : FetchResult
    data class Error(val message: String) : FetchResult
}

interface FeedFetcher {
    /** Conditional GET: send If-None-Match / If-Modified-Since when known. */
    suspend fun fetch(url: String, etag: String?, lastModified: String?): FetchResult
}

interface PageFetcher {
    suspend fun fetchPage(url: String): String
}

interface ArticleStore {
    suspend fun sourceState(url: String): SourceState?
    suspend fun saveSourceState(state: SourceState)
    /** id + title of articles fetched since [since], for de-duplication. */
    suspend fun recentTitles(since: Long): List<Pair<String, String>>
    suspend fun exists(id: String): Boolean
    suspend fun insert(articles: List<Article>)
    suspend fun addCategories(id: String, categories: Set<String>)
    suspend fun get(id: String): Article?
    suspend fun saveFullText(id: String, text: FullText, origin: TextOrigin)
    /** Deletes non-bookmarked articles older than [olderThan] and beyond the newest [keep]. Returns count. */
    suspend fun prune(olderThan: Long, keep: Int): Int
}

data class RefreshResult(
    val newArticles: List<Article>,
    val notModified: Int,
    val failed: List<Pair<FeedSource, String>>,
)

class NewsRepository(
    private val config: () -> SourcesConfig,
    private val feeds: FeedFetcher,
    private val pages: PageFetcher,
    private val store: ArticleStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    companion object {
        const val KEEP_DAYS = 3
        const val KEEP_MAX = 500
        private const val DAY = 24 * 60 * 60 * 1000L

        fun idFor(link: String, guid: String, title: String): String {
            val key = link.ifBlank { guid }.ifBlank { title }.trim().lowercase()
            var h = 1125899906842597L
            for (c in key) h = 31 * h + c.code
            return java.lang.Long.toHexString(h)
        }
    }

    suspend fun refresh(selected: Set<String>? = null): RefreshResult = coroutineScope {
        val cfg = config()
        val feedMap = cfg.feeds(selected)
        val gate = Semaphore(6)
        var notModified = 0
        val failed = mutableListOf<Pair<FeedSource, String>>()
        val fetched = feedMap.map { (src, cats) ->
            async {
                gate.withPermit {
                    val state = store.sourceState(src.url) ?: SourceState(src.url)
                    when (val r = runCatching { feeds.fetch(src.url, state.etag, state.lastModified) }.getOrElse { FetchResult.Error(it.message ?: it.javaClass.simpleName) }) {
                        is FetchResult.NotModified -> {
                            store.saveSourceState(state.copy(status = SourceStatus.OK, lastError = null, lastCheckedAt = clock()))
                            Triple(src, cats, null as List<FeedItem>?).also { synchronized(this@NewsRepository) { notModified++ } }
                        }
                        is FetchResult.Ok -> {
                            val items = runCatching { RssParser.parse(r.body, src.url) }.getOrElse { emptyList() }
                            val ok = items.isNotEmpty()
                            store.saveSourceState(
                                state.copy(
                                    etag = if (ok) r.etag else null, lastModified = if (ok) r.lastModified else null,
                                    status = if (ok) SourceStatus.OK else SourceStatus.FAILED,
                                    lastError = if (ok) null else "Akış okunamadı (RSS/Atom değil)",
                                    lastCheckedAt = clock(), lastItemCount = items.size,
                                )
                            )
                            if (!ok) synchronized(failed) { failed += src to "Akış okunamadı" }
                            Triple(src, cats, items)
                        }
                        is FetchResult.Error -> {
                            store.saveSourceState(state.copy(status = SourceStatus.FAILED, lastError = r.message, lastCheckedAt = clock()))
                            synchronized(failed) { failed += src to r.message }
                            Triple(src, cats, null)
                        }
                    }
                }
            }
        }.map { it.await() }

        val now = clock()
        // Titles already stored and in this batch, tokenized once (hundreds of items per refresh).
        val stories = Dedup.Index().apply { store.recentTitles(now - KEEP_DAYS * DAY).forEach { (id, t) -> add(id, t) } }
        val batch = LinkedHashMap<String, Article>()
        val all = mutableListOf<Article>()

        for ((src, cats, items) in fetched) {
            for (item in items ?: continue) {
                if (item.title.isBlank()) continue
                val id = idFor(item.link, item.guid, item.title)
                val introText = TextUtil.collapse(Jsoup.parse(item.summaryHtml.ifBlank { item.contentHtml ?: "" }).text())
                val categories = categorize(cfg, cats, item.title + " " + introText)
                if (categories.isEmpty()) continue

                // Same article id already stored or in this feed's batch: only merge categories.
                batch[id]?.let { batch[id] = it.copy(categories = it.categories + categories); continue }
                if (store.exists(id)) { store.addCategories(id, categories); continue }

                val published = item.publishedAt?.coerceAtMost(now) ?: now
                if (published < now - KEEP_DAYS * DAY) continue

                // Same story from another source: merge into the first one.
                val dup = stories.find(item.title)
                if (dup != null) {
                    val inBatch = batch[dup]
                    if (inBatch != null) batch[dup] = inBatch.copy(categories = inBatch.categories + categories)
                    else store.addCategories(dup, categories)
                    continue
                }

                // Full text is extracted from content:encoded lazily on first open / Wi-Fi prefetch (see fullText()).
                batch[id] = Article(
                    id = id, sourceName = src.name, title = item.title,
                    intro = TextUtil.firstSentences(introText),
                    link = item.link, publishedAt = published, fetchedAt = now, categories = categories,
                    imageUrl = item.imageUrl, fullText = null, textOrigin = null,
                    feedContentHtml = item.contentHtml ?: item.summaryHtml,
                )
                stories.add(id, item.title)
            }
            // Store feed by feed so the list fills up while the rest is processed.
            if (batch.isNotEmpty()) { store.insert(batch.values.toList()); all += batch.values; batch.clear() }
        }
        store.prune(now - KEEP_DAYS * DAY, KEEP_MAX)
        RefreshResult(all, notModified, failed)
    }

    /** Direct categories plus keyword-derived ones (e.g. Merkez Bankası, Bankacılık). */
    fun categorize(cfg: SourcesConfig, direct: Set<String>, text: String): Set<String> {
        val result = mutableSetOf<String>()
        for (id in direct) {
            val c = cfg.category(id)
            if (c != null && c.keywordsApplyToOwnSources && !KeywordFilter.matches(text, c.keywords, c.excludeKeywords)) continue
            result += id
        }
        for (c in cfg.categories) {
            if (c.keywords.isEmpty() || c.filterFrom.isEmpty()) continue
            if (direct.any { it in c.filterFrom } && KeywordFilter.matches(text, c.keywords, c.excludeKeywords)) result += c.id
        }
        return result
    }

    fun isRateDecision(a: Article): Boolean {
        val cfg = config()
        return cfg.categories.any { c -> c.alertKeywords.isNotEmpty() && c.id in a.categories && KeywordFilter.matches(a.title + " " + a.intro, c.alertKeywords) }
    }

    /**
     * Full text for an article. Uses feed content when complete, otherwise downloads the page once.
     * The result is stored, so the same article is never downloaded twice.
     */
    suspend fun fullText(id: String): Pair<FullText, TextOrigin>? {
        val a = store.get(id) ?: return null
        if (a.fullText != null && a.textOrigin != null && a.textOrigin != TextOrigin.FALLBACK) return a.fullText to a.textOrigin
        val feedHtml = a.feedContentHtml.orEmpty()
        if (ArticleExtractor.looksComplete(feedHtml)) {
            ArticleExtractor.extractFragment(feedHtml, a.title, null, null, a.publishedAt)?.let {
                store.saveFullText(id, it, TextOrigin.FEED); return it to TextOrigin.FEED
            }
        }
        val fromPage = if (a.link.startsWith("http")) runCatching { ArticleExtractor.extractPage(pages.fetchPage(a.link), a.link, a.title) }.getOrNull() else null
        if (fromPage != null) {
            val withDate = if (fromPage.publishedAt == null) fromPage.copy(publishedAt = a.publishedAt) else fromPage
            store.saveFullText(id, withDate, TextOrigin.PAGE)
            return withDate to TextOrigin.PAGE
        }
        if (a.fullText != null && a.textOrigin == TextOrigin.FALLBACK) return a.fullText to TextOrigin.FALLBACK
        val fb = ArticleExtractor.fallback(feedHtml.ifBlank { a.intro }, a.title, a.publishedAt)
        store.saveFullText(id, fb, TextOrigin.FALLBACK)
        return fb to TextOrigin.FALLBACK
    }
}
