package com.haberfinans.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleExtractorTest {
    private val page = TestRes.read("article.html")

    private fun allText(ft: FullText) = buildString {
        append(ft.spot ?: "").append('\n')
        ft.blocks.forEach {
            when (it) {
                is Block.Paragraph -> append(it.text)
                is Block.Heading -> append(it.text)
                is Block.Quote -> append(it.text)
                is Block.ListItem -> append(it.text)
                is Block.Table -> append(it.rows.joinToString("|") { r -> r.joinToString("|") })
            }
            append('\n')
        }
    }

    @Test fun extractsMainTextAndMetadata() {
        val ft = ArticleExtractor.extractPage(page, "https://example.com/ppk")!!
        assertEquals("TCMB politika faizini yüzde 38'de sabit tuttu", ft.title)
        assertEquals("Mehmet Demir", ft.author)
        assertEquals(RssParser.parseDate("2026-11-26T11:05:00Z"), ft.publishedAt)
        assertEquals("Merkez Bankası Para Politikası Kurulu toplantısında politika faizini değiştirmedi.", ft.spot)
        val text = allText(ft)
        assertTrue(text.contains("gecelik borçlanma faizini ise yüzde 36,5"))
        assertTrue(text.contains("Kurulun bir sonraki toplantısı aralık ayında"))
        assertTrue(ft.blocks.any { it is Block.Heading && it.text == "Kurulun değerlendirmesi" })
        assertTrue(ft.blocks.any { it is Block.Quote && it.text.startsWith("Sıkı para politikası") })
    }

    @Test fun keepsTablesWithNumbers() {
        val ft = ArticleExtractor.extractPage(page, "https://example.com/ppk")!!
        val table = ft.blocks.filterIsInstance<Block.Table>().single()
        assertEquals(listOf("Faiz", "Önceki", "Yeni"), table.rows[0])
        assertEquals(listOf("Politika faizi", "%38,00", "%38,00"), table.rows[1])
    }

    @Test fun dropsMenusAdsRelatedCommentsAndScripts() {
        val text = allText(ArticleExtractor.extractPage(page, "https://example.com/ppk")!!)
        listOf("Anasayfa", "REKLAM", "Paylaş", "İlgili Haberler", "Dolar güne", "Harika haber", "Tüm hakları", "tracking", "color:red").forEach {
            assertFalse("should not contain '$it'", text.contains(it))
        }
    }

    @Test fun linksBecomePlainText() {
        val ft = ArticleExtractor.extractPage(page, "https://example.com/ppk")!!
        val p = ft.blocks.filterIsInstance<Block.Paragraph>().first { it.text.contains("enflasyon beklentileri") }
        assertFalse(p.text.contains("http"))
        assertFalse(p.text.contains("<a"))
    }

    @Test fun readingTimeIsAtLeastOneMinute() {
        assertEquals(1, ArticleExtractor.extractPage(page, "https://example.com/ppk")!!.readingMinutes)
    }

    @Test fun shortTeaserIsNotComplete() {
        assertFalse(ArticleExtractor.looksComplete("<p>Kısa bir özet.</p>"))
        assertNull(ArticleExtractor.extractFragment("<p>Kısa bir özet.</p>", "Başlık"))
    }

    @Test fun fallbackKeepsFeedText() {
        val ft = ArticleExtractor.fallback("<p>Kısa bir <a href='x'>özet</a>.</p>", "Başlık", null)
        assertEquals(listOf(Block.Paragraph("Kısa bir özet.")), ft.blocks)
    }

    @Test fun brSplitsParagraphs() {
        val words = (1..80).joinToString(" ") { "kelime$it" }
        val ft = ArticleExtractor.extractFragment("<div>$words<br><br>İkinci paragraf burada.</div>", "Başlık")!!
        assertEquals(2, ft.blocks.size)
    }
}
