package com.haberfinans.core.tools

import com.haberfinans.core.ArticleExtractor
import com.haberfinans.core.Block
import com.haberfinans.core.RssParser
import com.haberfinans.core.SourcesConfig
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** CI tool: fetches every feed in sources.json and reports whether it parses. */
fun main(args: Array<String>) {
    val file = File(args.firstOrNull() ?: "app/src/main/assets/sources.json")
    val cfg = SourcesConfig.parse(file.readText())
    val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build()
    var failures = 0
    for (c in cfg.categories) for (s in c.sources) {
        val result = runCatching {
            val req = HttpRequest.newBuilder(URI(s.url)).timeout(Duration.ofSeconds(20))
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) HaberFinans/2.0").header("Accept", "application/rss+xml, application/xml, text/xml, */*").build()
            val resp = client.send(req, HttpResponse.BodyHandlers.ofString())
            val items = if (resp.statusCode() == 200) RssParser.parse(resp.body(), s.url) else emptyList()
            val withContent = items.count { (it.contentHtml?.length ?: 0) > 1500 }
            val first = items.firstOrNull()
            val extract = if (first != null && first.link.startsWith("http") && !ArticleExtractor.looksComplete(first.contentHtml)) runCatching {
                val page = client.send(HttpRequest.newBuilder(URI(first.link)).timeout(Duration.ofSeconds(20)).header("User-Agent", "Mozilla/5.0 (Linux; Android 14) HaberFinans/2.0").build(), HttpResponse.BodyHandlers.ofString())
                val ft = ArticleExtractor.extractPage(page.body(), first.link, first.title)
                if (ft == null) "extract=NONE(http ${page.statusCode()})" else "extract=${ft.wordCount}w blocks=${ft.blocks.size} tables=${ft.blocks.count { it is Block.Table }} spot='${ft.spot?.take(50) ?: ""}' p1='${(ft.blocks.firstOrNull { it is Block.Paragraph } as? Block.Paragraph)?.text?.take(90) ?: ""}' last='${(ft.blocks.lastOrNull { it is Block.Paragraph } as? Block.Paragraph)?.text?.take(90) ?: ""}'"
            }.getOrElse { "extract=ERROR ${it.message}" } else "extract=feed"
            "HTTP ${resp.statusCode()} $extract items=${items.size} fullContent=$withContent bytes=${resp.body().length} first='${items.firstOrNull()?.title?.take(60) ?: ""}' link='${items.firstOrNull()?.link ?: ""}'" to (items.isNotEmpty())
        }.getOrElse { "ERROR ${it.javaClass.simpleName}: ${it.message}" to false }
        if (!result.second) failures++
        println("VERIFY ${if (result.second) "OK  " else "FAIL"} [${c.id}] ${s.name} ${s.url} :: ${result.first}")
    }
    println("VERIFY SUMMARY failures=$failures")
}
