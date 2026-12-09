package com.haberfinans.core

import net.dankito.readability4j.extended.Readability4JExtended
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Turns a news page (or feed HTML) into clean [FullText]:
 * title, spot, author, date and body blocks. Menus, ads, related news, comments,
 * scripts and styles are dropped; links become plain text; tables are kept.
 */
object ArticleExtractor {

    private const val MIN_WORDS = 60

    private val JUNK_ATTR = Regex(
        "(related|ilgili|benzer|comment|yorum|share|paylas|social|sosyal|advert|reklam|\\bads?\\b|ad-|banner|newsletter|bulten|breadcrumb|\\btags?\\b|etiket|cookie|popup|modal|sidebar|subscribe|abone|most-?read|cok-?okunan|populer|recommend|oneri|outbrain|taboola|gallery|galeri|video-?player|author-?box|next-?news|sonraki-?haber|widget|footer|header|menu|navbar|promo|sponsor)",
        RegexOption.IGNORE_CASE,
    )

    private val JUNK_TEXT = listOf(
        Regex("^(ilgili haberler|ilgili haber|benzer haberler|diğer haberler|öne çıkanlar|çok okunanlar|son dakika haberleri)$", RegexOption.IGNORE_CASE),
        Regex("^(haberin devamı|devamı için tıklayın|devamını oku|tıklayınız|abone ol|bizi takip edin|paylaş|yorum yap|yorumlar)\\b.*", RegexOption.IGNORE_CASE),
        Regex("tüm hakları saklıdır", RegexOption.IGNORE_CASE),
        Regex("abonelik sözleşmesi", RegexOption.IGNORE_CASE),
        Regex("^(google news|google haberler).{0,80}(takip|abone)", RegexOption.IGNORE_CASE),
        Regex("^(fotoğraf|foto|video|kaynak görsel)\\s*:", RegexOption.IGNORE_CASE),
    )

    /** Extract from a full HTML page. Returns null when no meaningful body was found. */
    fun extractPage(html: String, url: String, fallbackTitle: String = ""): FullText? {
        val meta = Jsoup.parse(html, url)
        val title = meta.metaContent("og:title") ?: meta.title().ifBlank { fallbackTitle }
        val description = meta.metaContent("og:description") ?: meta.metaContent("description")
        val published = RssParser.parseDate(
            meta.metaContent("article:published_time")
                ?: meta.selectFirst("[itemprop=datePublished]")?.let { it.attr("content").ifBlank { it.attr("datetime") } }
                ?: meta.selectFirst("time[datetime]")?.attr("datetime")
        )
        val metaAuthor = meta.metaContent("author") ?: meta.metaContent("article:author")?.takeIf { !it.startsWith("http") }

        val cleaned = preClean(meta.clone())
        val article = runCatching { Readability4JExtended(url, cleaned.outerHtml()).parse() }.getOrNull()
        val content: Element = article?.articleContent ?: return null
        val blocks = toBlocks(content, title)
        return finish(
            title = TextUtil.collapse(title.ifBlank { article.title ?: fallbackTitle }),
            spotCandidate = description,
            author = metaAuthor ?: article.byline?.takeIf { it.length < 80 },
            publishedAt = published,
            blocks = blocks,
        )
    }

    /** Extract from HTML that already is the article body (e.g. RSS content:encoded). */
    fun extractFragment(html: String, title: String, spotCandidate: String? = null, author: String? = null, publishedAt: Long? = null): FullText? {
        val body = Jsoup.parseBodyFragment(html).body()
        preClean(body)
        return finish(title, spotCandidate, author, publishedAt, toBlocks(body, title))
    }

    /** Body text from feed HTML even when short (used as fallback). */
    fun fallback(html: String, title: String, publishedAt: Long?): FullText {
        val body = Jsoup.parseBodyFragment(html).body()
        preClean(body)
        val blocks = dedupe(toBlocks(body, title))
        val text = TextUtil.collapse(body.text())
        return FullText(title = title, publishedAt = publishedAt, blocks = blocks.ifEmpty { if (text.isBlank()) emptyList() else listOf(Block.Paragraph(text)) })
    }

    private fun Document.metaContent(name: String): String? =
        (selectFirst("meta[property=$name]") ?: selectFirst("meta[name=$name]"))?.attr("content")?.trim()?.takeIf { it.isNotEmpty() }

    private fun <T : Element> preClean(root: T): T {
        root.select("script, style, noscript, iframe, form, button, input, select, svg, canvas, video, audio, picture, img, figure, nav, aside, footer, link, meta, object, embed").remove()
        // Remove junk containers (but never the element that holds most paragraphs).
        val totalP = root.select("p").size.coerceAtLeast(1)
        for (el in root.select("[class], [id]").toList()) {
            if (el.parent() == null || el === root || el.tagName() in setOf("html", "body", "article", "main")) continue
            val attrs = el.className() + " " + el.id()
            if (!JUNK_ATTR.containsMatchIn(attrs)) continue
            val pCount = el.select("p").size
            if (pCount * 2 >= totalP && pCount >= 3) continue
            el.remove()
        }
        return root
    }

    private val BLOCK_TAGS = setOf("p", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "ul", "ol", "table", "div", "section", "article", "main", "header", "pre", "dl")

    private fun toBlocks(root: Element, title: String): List<Block> {
        val out = mutableListOf<Block>()
        walk(root, out)
        val normTitle = TextUtil.normalize(title)
        return out.filterNot { it is Block.Heading && TextUtil.normalize(it.text) == normTitle }
    }

    private fun walk(el: Element, out: MutableList<Block>) {
        when (el.tagName()) {
            "p", "pre" -> textWithBreaks(el).forEach { out += Block.Paragraph(it) }
            "h1", "h2", "h3", "h4", "h5", "h6" -> plain(el).takeIf { it.isNotEmpty() }?.let { out += Block.Heading(it) }
            "blockquote" -> {
                val t = el.select("p").takeIf { it.isNotEmpty() }?.joinToString("\n") { plain(it) } ?: plain(el)
                if (t.isNotBlank()) out += Block.Quote(t.trim())
            }
            "ul", "ol" -> {
                val ordered = el.tagName() == "ol"
                el.children().filter { it.tagName() == "li" }.forEachIndexed { i, li ->
                    val t = plain(li)
                    if (t.isNotEmpty()) out += Block.ListItem(t, ordered, i + 1)
                }
            }
            "table" -> {
                val rows = el.select("tr").map { tr -> tr.children().filter { it.tagName() == "td" || it.tagName() == "th" }.map { plain(it) } }
                    .filter { r -> r.any { it.isNotBlank() } }
                if (rows.isNotEmpty()) out += Block.Table(rows)
            }
            else -> {
                val hasBlockChild = el.children().any { it.tagName() in BLOCK_TAGS || it.tagName() == "li" }
                if (!hasBlockChild) {
                    textWithBreaks(el).forEach { out += Block.Paragraph(it) }
                } else {
                    // Mixed content: loose text between block children becomes paragraphs.
                    val buffer = StringBuilder()
                    fun flush() {
                        TextUtil.collapse(buffer.toString()).split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { out += Block.Paragraph(it) }
                        buffer.clear()
                    }
                    for (n: Node in el.childNodes()) {
                        when {
                            n is TextNode -> buffer.append(n.text())
                            n is Element && n.tagName() == "br" -> buffer.append('\n')
                            n is Element && (n.tagName() in BLOCK_TAGS || n.tagName() == "li") -> { flush(); walk(n, out) }
                            n is Element -> buffer.append(plain(n)).append(' ')
                        }
                    }
                    flush()
                }
            }
        }
    }

    /** Element text with links flattened; <br> splits paragraphs. */
    private fun textWithBreaks(el: Element): List<String> {
        val copy = el.clone()
        copy.select("br").forEach { it.after(TextNode("\n")); it.remove() }
        return TextUtil.collapse(copy.wholeText()).split(Regex("\\n{1,}")).map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun plain(el: Element) = TextUtil.collapse(el.text())

    private fun isJunk(text: String) = JUNK_TEXT.any { it.containsMatchIn(text.trim()) }

    private fun dedupe(blocks: List<Block>): List<Block> {
        val seen = HashSet<String>()
        return blocks.filter { b ->
            val key = when (b) {
                is Block.Paragraph -> b.text
                is Block.Heading -> b.text
                is Block.Quote -> b.text
                is Block.ListItem -> b.text
                is Block.Table -> b.rows.toString()
            }
            val text = if (b is Block.Table) "" else key
            if (text.isNotEmpty() && isJunk(text)) return@filter false
            seen.add(TextUtil.normalize(key))
        }
    }

    private fun finish(title: String, spotCandidate: String?, author: String?, publishedAt: Long?, blocks: List<Block>): FullText? {
        var body = dedupe(blocks)
        // Trailing headings without content are leftovers of removed sections.
        while (body.lastOrNull() is Block.Heading) body = body.dropLast(1)
        var spot = spotCandidate?.let { TextUtil.collapse(Jsoup.parse(it).text()) }?.takeIf { it.length > 20 }
        if (spot != null) {
            val ns = TextUtil.normalize(spot)
            val first = body.firstOrNull()
            if (first is Block.Paragraph && (TextUtil.normalize(first.text) == ns || TextUtil.normalize(first.text).startsWith(ns.take(60)))) {
                spot = first.text
                body = body.drop(1)
            } else if (body.any { it is Block.Paragraph && TextUtil.normalize(it.text).contains(ns.take(80)) }) {
                spot = null
            }
        }
        val ft = FullText(title = title, spot = spot, author = author?.let { TextUtil.collapse(it) }?.ifEmpty { null }, publishedAt = publishedAt, blocks = body)
        val bodyWords = ft.wordCount - (spot?.split(Regex("\\s+"))?.size ?: 0)
        return if (bodyWords < MIN_WORDS) null else ft
    }

    /** True when feed HTML looks like the whole article rather than a teaser. */
    fun looksComplete(contentHtml: String?): Boolean {
        if (contentHtml.isNullOrBlank()) return false
        val text = Jsoup.parse(contentHtml).text()
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        return words >= 150
    }
}
