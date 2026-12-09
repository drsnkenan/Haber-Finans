package com.haberfinans.core

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsRepositoryTest {
    private val now = RssParser.parseDate("2026-11-27T09:00:00Z")!!

    private val config = SourcesConfig(
        categories = listOf(
            CategoryConfig("ekonomi", "Ekonomi", sources = listOf(FeedSource("A Ajans", "https://a/ekonomi"), FeedSource("B Haber", "https://b/ekonomi"))),
            CategoryConfig("spor", "Spor", sources = listOf(FeedSource("A Ajans", "https://a/spor"))),
            CategoryConfig("merkez", "Merkez Bankası Kararları", sources = listOf(FeedSource("TCMB", "https://tcmb/rss", enabled = false)),
                filterFrom = listOf("ekonomi"), keywords = listOf("faiz kararı", "PPK", "TCMB", "politika faizi"), alertKeywords = listOf("faiz kararı", "PPK", "politika faizi")),
            CategoryConfig("banka", "Bankacılık", filterFrom = listOf("ekonomi"), keywords = listOf("banka", "BDDK", "kredi", "mevduat"), excludeKeywords = listOf("Merkez Bankası", "Avrupa Merkez Bankası", "Merkez Bankaları")),
        )
    )

    private fun rss(vararg items: Triple<String, String, String>) = buildString {
        append("<rss><channel>")
        items.forEach { (title, link, desc) -> append("<item><title>$title</title><link>$link</link><description>$desc</description><pubDate>Fri, 27 Nov 2026 08:00:00 GMT</pubDate></item>") }
        append("</channel></rss>")
    }

    private class FakeFeeds(val bodies: MutableMap<String, String>) : FeedFetcher {
        val calls = mutableListOf<Triple<String, String?, String?>>()
        override suspend fun fetch(url: String, etag: String?, lastModified: String?): FetchResult {
            calls += Triple(url, etag, lastModified)
            if (etag == "v1") return FetchResult.NotModified
            val body = bodies[url] ?: return FetchResult.Error("HTTP 404")
            return FetchResult.Ok(body, "v1", null)
        }
    }

    private class FakePages(val html: Map<String, String>) : PageFetcher {
        var calls = 0
        override suspend fun fetchPage(url: String): String { calls++; return html[url] ?: throw java.io.IOException("offline") }
    }

    class MemStore : ArticleStore {
        val states = mutableMapOf<String, SourceState>()
        val articles = linkedMapOf<String, Article>()
        override suspend fun sourceState(url: String) = states[url]
        override suspend fun saveSourceState(state: SourceState) { states[state.url] = state }
        override suspend fun recentTitles(since: Long) = articles.values.filter { it.fetchedAt >= since }.map { it.id to it.title }
        override suspend fun exists(id: String) = id in articles
        override suspend fun insert(articles: List<Article>) { articles.forEach { this.articles[it.id] = it } }
        override suspend fun addCategories(id: String, categories: Set<String>) { articles[id]?.let { articles[id] = it.copy(categories = it.categories + categories) } }
        override suspend fun get(id: String) = articles[id]
        override suspend fun saveFullText(id: String, text: FullText, origin: TextOrigin) { articles[id]?.let { articles[id] = it.copy(fullText = text, textOrigin = origin) } }
        override suspend fun prune(olderThan: Long, keep: Int): Int {
            val drop = articles.values.filter { !it.bookmarked && it.publishedAt < olderThan }.map { it.id } +
                articles.values.filter { !it.bookmarked }.sortedByDescending { it.publishedAt }.drop(keep).map { it.id }
            drop.toSet().forEach { articles.remove(it) }
            return drop.toSet().size
        }
    }

    private fun repo(feeds: FakeFeeds, pages: FakePages = FakePages(emptyMap()), store: MemStore = MemStore()) =
        NewsRepository({ config }, feeds, pages, store, clock = { now })

    @Test fun keywordCategoriesAndDedup() = runTest {
        val feeds = FakeFeeds(mutableMapOf(
            "https://a/ekonomi" to rss(
                Triple("Merkez Bankası politika faizini yüzde 38'de sabit tuttu", "https://a/1", "PPK kararı açıklandı."),
                Triple("BDDK'dan kredi kartı düzenlemesi", "https://a/2", "Bankalar için yeni kural."),
            ),
            "https://b/ekonomi" to rss(Triple("Merkez Bankası faizi yüzde 38'de sabit tuttu", "https://b/9", "TCMB kararını verdi.")),
            "https://a/spor" to rss(Triple("Galatasaray deplasmanda kazandı", "https://a/3", "Üç puan geldi.")),
        ))
        val store = MemStore()
        val r = repo(feeds, store = store).refresh()
        assertEquals(3, r.newArticles.size)
        val ppk = store.articles.values.first { it.title.startsWith("Merkez Bankası politika") }
        assertEquals(setOf("ekonomi", "merkez"), ppk.categories)
        val bddk = store.articles.values.first { it.title.startsWith("BDDK") }
        assertEquals(setOf("ekonomi", "banka"), bddk.categories)
        assertEquals(setOf("spor"), store.articles.values.first { it.title.startsWith("Galatasaray") }.categories)
        assertTrue(repo(feeds, store = store).isRateDecision(ppk))
        assertFalse(repo(feeds, store = store).isRateDecision(bddk))
        assertFalse("disabled source is never fetched", feeds.calls.any { it.first == "https://tcmb/rss" })
    }

    @Test fun conditionalRequestsSkipUnchangedFeeds() = runTest {
        val feeds = FakeFeeds(mutableMapOf("https://a/spor" to rss(Triple("Maç sonucu", "https://a/3", "Skor."))))
        val store = MemStore()
        val repo = repo(feeds, store = store)
        repo.refresh(setOf("spor"))
        val second = repo.refresh(setOf("spor"))
        assertEquals(1, second.notModified)
        assertEquals("v1", feeds.calls.last().second)
        assertTrue(second.newArticles.isEmpty())
    }

    @Test fun onlySelectedCategoriesAreDownloaded() = runTest {
        val feeds = FakeFeeds(mutableMapOf())
        repo(feeds).refresh(setOf("spor"))
        assertEquals(listOf("https://a/spor"), feeds.calls.map { it.first })
        feeds.calls.clear()
        repo(feeds).refresh(setOf("banka"))
        assertEquals(setOf("https://a/ekonomi", "https://b/ekonomi"), feeds.calls.map { it.first }.toSet())
    }

    @Test fun failedSourcesAreMarked() = runTest {
        val store = MemStore()
        val r = repo(FakeFeeds(mutableMapOf()), store = store).refresh(setOf("spor"))
        assertEquals(1, r.failed.size)
        assertEquals(SourceStatus.FAILED, store.states["https://a/spor"]!!.status)
    }

    @Test fun fullTextDownloadedOnceAndCached() = runTest {
        val feeds = FakeFeeds(mutableMapOf("https://a/ekonomi" to rss(Triple("TCMB faiz kararı", "https://a/ppk", "Kısa özet."))))
        val pages = FakePages(mapOf("https://a/ppk" to TestRes.read("article.html")))
        val store = MemStore()
        val repo = repo(feeds, pages, store)
        repo.refresh(setOf("ekonomi"))
        val id = store.articles.keys.single()
        val (ft, origin) = repo.fullText(id)!!
        assertEquals(TextOrigin.PAGE, origin)
        assertTrue(ft.blocks.size > 4)
        repo.fullText(id)
        assertEquals(1, pages.calls)
    }

    @Test fun completeFeedContentNeedsNoPageRequest() = runTest {
        val body = (1..200).joinToString(" ") { "kelime$it" }
        val xml = "<rss xmlns:content=\"http://purl.org/rss/1.0/modules/content/\"><channel><item><title>Uzun haber</title><link>https://a/long</link><description>Özet</description><content:encoded><![CDATA[<p>$body</p>]]></content:encoded></item></channel></rss>"
        val pages = FakePages(emptyMap())
        val store = MemStore()
        val repo = repo(FakeFeeds(mutableMapOf("https://a/spor" to xml)), pages, store)
        repo.refresh(setOf("spor"))
        val (_, origin) = repo.fullText(store.articles.keys.single())!!
        assertEquals(TextOrigin.FEED, origin)
        assertEquals(0, pages.calls)
    }

    @Test fun fallbackWhenPageCannotBeExtracted() = runTest {
        val store = MemStore()
        val repo = repo(FakeFeeds(mutableMapOf("https://a/spor" to rss(Triple("Maç", "https://a/x", "Kısa açıklama metni.")))), FakePages(emptyMap()), store)
        repo.refresh(setOf("spor"))
        val (ft, origin) = repo.fullText(store.articles.keys.single())!!
        assertEquals(TextOrigin.FALLBACK, origin)
        assertEquals(listOf(Block.Paragraph("Kısa açıklama metni.")), ft.blocks)
    }

    @Test fun pruneKeepsBookmarks() = runTest {
        val store = MemStore()
        val old = now - 4 * 24 * 3600 * 1000L
        store.insert(listOf(
            Article("1", "A", "Eski", "", "", old, old, setOf("spor"), bookmarked = true),
            Article("2", "A", "Eski 2", "", "", old, old, setOf("spor")),
        ))
        repo(FakeFeeds(mutableMapOf()), store = store).refresh(setOf("spor"))
        assertTrue("1" in store.articles)
        assertNull(store.articles["2"])
    }
}
