package com.haberfinans.core

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Parses RSS 2.0, RSS 1.0 (RDF) and Atom into [FeedItem]s. */
object RssParser {

    fun parse(xml: String, baseUrl: String = ""): List<FeedItem> {
        val doc = Jsoup.parse(xml, baseUrl, Parser.xmlParser())
        val entries = doc.getElementsByTag("entry")
        if (entries.isNotEmpty()) return entries.mapNotNull { atomEntry(it) }
        return doc.getElementsByTag("item").mapNotNull { rssItem(it) }
    }

    private fun Element.child(vararg names: String): Element? {
        for (n in names) {
            val found = children().firstOrNull { it.tagName().equals(n, ignoreCase = true) }
            if (found != null) return found
        }
        return null
    }

    private fun Element.childText(vararg names: String): String? =
        child(*names)?.text()?.trim()?.takeIf { it.isNotEmpty() }

    private fun rssItem(e: Element): FeedItem? {
        val title = TextUtil.collapse(Jsoup.parse(e.childText("title") ?: return null).text())
        val link = e.childText("link") ?: e.child("guid")?.takeIf { it.attr("isPermaLink") != "false" }?.text() ?: ""
        val guid = e.childText("guid") ?: link.ifEmpty { title }
        val content = e.childText("content:encoded")
        val summary = e.childText("description") ?: ""
        return FeedItem(
            title = title,
            link = link.trim(),
            guid = guid,
            summaryHtml = summary,
            contentHtml = content,
            author = e.childText("dc:creator", "author"),
            publishedAt = parseDate(e.childText("pubDate", "dc:date", "published", "updated")),
            imageUrl = imageOf(e, summary + (content ?: "")),
        )
    }

    private fun atomEntry(e: Element): FeedItem? {
        val title = TextUtil.collapse(Jsoup.parse(e.childText("title") ?: return null).text())
        val links = e.children().filter { it.tagName() == "link" }
        val link = (links.firstOrNull { it.attr("rel").ifEmpty { "alternate" } == "alternate" } ?: links.firstOrNull())?.attr("href") ?: ""
        val content = e.childText("content")
        val summary = e.childText("summary") ?: ""
        return FeedItem(
            title = title,
            link = link.trim(),
            guid = e.childText("id") ?: link.ifEmpty { title },
            summaryHtml = summary,
            contentHtml = content,
            author = e.child("author")?.let { a -> a.child("name")?.text() ?: a.text() }?.trim()?.ifEmpty { null },
            publishedAt = parseDate(e.childText("published", "updated")),
            imageUrl = imageOf(e, summary + (content ?: "")),
        )
    }

    private fun imageOf(e: Element, html: String): String? {
        e.children().firstOrNull { it.tagName() == "enclosure" && it.attr("type").startsWith("image") }?.attr("url")?.let { if (it.isNotBlank()) return it }
        e.getElementsByTag("media:thumbnail").firstOrNull()?.attr("url")?.let { if (it.isNotBlank()) return it }
        e.getElementsByTag("media:content").firstOrNull { it.attr("medium") == "image" || it.attr("type").startsWith("image") || it.attr("url").matches(Regex(".*\\.(jpe?g|png|webp)(\\?.*)?$", RegexOption.IGNORE_CASE)) }
            ?.attr("url")?.let { if (it.isNotBlank()) return it }
        if (html.contains("<img")) Jsoup.parse(html).selectFirst("img[src]")?.attr("src")?.let { if (it.startsWith("http")) return it }
        return null
    }

    private val ISTANBUL: ZoneId = ZoneId.of("Europe/Istanbul")
    private val ZONED_PATTERNS = listOf(
        DateTimeFormatter.RFC_1123_DATE_TIME,
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss zzz", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm Z", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", Locale.forLanguageTag("tr")),
    )
    private val LOCAL_PATTERNS = listOf(
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ISO_LOCAL_DATE_TIME,
    )

    fun parseDate(raw: String?): Long? {
        val s = raw?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        if (s.isEmpty()) return null
        runCatching { return OffsetDateTime.parse(s).toInstant().toEpochMilli() }
        runCatching { return ZonedDateTime.parse(s).toInstant().toEpochMilli() }
        for (f in ZONED_PATTERNS) runCatching { return ZonedDateTime.parse(s, f).toInstant().toEpochMilli() }
        for (f in LOCAL_PATTERNS) runCatching { return LocalDateTime.parse(s, f).atZone(ISTANBUL).toInstant().toEpochMilli() }
        return null
    }
}
