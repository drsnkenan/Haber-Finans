package com.haberfinans.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RssParserTest {
    @Test fun parsesRss2WithContentEncoded() {
        val items = RssParser.parse(TestRes.read("rss2.xml"))
        assertEquals(2, items.size)
        val a = items[0]
        assertEquals("Merkez Bankası politika faizini yüzde 38'de sabit tuttu", a.title)
        assertEquals("https://example.com/ekonomi/ppk-karari-123", a.link)
        assertEquals("ppk-123", a.guid)
        assertTrue(a.contentHtml!!.contains("yüzde 38"))
        assertEquals("Ekonomi Servisi", a.author)
        assertEquals("https://example.com/img/ppk.jpg", a.imageUrl)
        assertEquals(RssParser.parseDate("2026-11-26T11:00:00Z"), a.publishedAt)
        assertEquals("https://example.com/img/gs.webp", items[1].imageUrl)
        assertNull(items[1].contentHtml)
    }

    @Test fun parsesAtom() {
        val items = RssParser.parse(TestRes.read("atom.xml"))
        assertEquals(1, items.size)
        assertEquals("https://example.org/tech/ai-1", items[0].link)
        assertEquals("Ayşe Yılmaz", items[0].author)
        assertNotNull(items[0].publishedAt)
    }

    @Test fun parsesRdf() {
        val items = RssParser.parse(TestRes.read("rdf.xml"))
        assertEquals(1, items.size)
        assertEquals("Almanya'da seçim sonuçları açıklandı", items[0].title)
        assertEquals(RssParser.parseDate("2026-11-26T07:00:00Z"), items[0].publishedAt)
    }

    @Test fun parsesCommonDateFormats() {
        val expected = RssParser.parseDate("2026-11-26T11:00:00Z")
        assertEquals(expected, RssParser.parseDate("Thu, 26 Nov 2026 14:00:00 +0300"))
        assertEquals(expected, RssParser.parseDate("Thu, 26 Nov 2026 11:00:00 GMT"))
        assertEquals(expected, RssParser.parseDate("26.11.2026 14:00:00"))
        assertNull(RssParser.parseDate("not a date"))
    }

    @Test fun invalidXmlGivesNoItems() {
        assertTrue(RssParser.parse("<html><body>Hata</body></html>").isEmpty())
    }
}
