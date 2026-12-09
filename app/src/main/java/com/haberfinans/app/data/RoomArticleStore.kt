package com.haberfinans.app.data

import com.haberfinans.core.Article
import com.haberfinans.core.ArticleStore
import com.haberfinans.core.Block
import com.haberfinans.core.FullText
import com.haberfinans.core.SourceState
import com.haberfinans.core.SourceStatus
import com.haberfinans.core.TextOrigin
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

val ArticleJson = Json { ignoreUnknownKeys = true; classDiscriminator = "k" }

fun FullText.toJson(): String = ArticleJson.encodeToString(FullText.serializer(), this)
fun parseFullText(json: String?): FullText? = json?.let { runCatching { ArticleJson.decodeFromString(FullText.serializer(), it) }.getOrNull() }

fun FullText.plainText(): String = buildString {
    spot?.let { append(it).append('\n') }
    blocks.forEach { b ->
        when (b) {
            is Block.Paragraph -> append(b.text)
            is Block.Heading -> append(b.text)
            is Block.Quote -> append(b.text)
            is Block.ListItem -> append(b.text)
            is Block.Table -> append(b.rows.joinToString("\n") { it.joinToString(" | ") })
        }
        append('\n')
    }
}

fun cats(set: Set<String>) = set.joinToString(",", prefix = ",", postfix = ",")
fun parseCats(s: String) = s.split(',').filter { it.isNotBlank() }.toSet()

fun ArticleEntity.toArticle() = Article(
    id = id, sourceName = sourceName, title = title, intro = intro, link = link, publishedAt = publishedAt, fetchedAt = fetchedAt,
    categories = parseCats(categories), imageUrl = imageUrl, fullText = parseFullText(fullTextJson),
    textOrigin = textOrigin?.let { runCatching { TextOrigin.valueOf(it) }.getOrNull() }, bookmarked = bookmarked, read = read,
    feedContentHtml = feedContentHtml,
)

@Singleton
class RoomArticleStore @Inject constructor(private val db: NewsDatabase) : ArticleStore {
    private val dao get() = db.articles()

    override suspend fun sourceState(url: String) = db.sources().get(url)?.let {
        SourceState(it.url, it.etag, it.lastModified, runCatching { SourceStatus.valueOf(it.status) }.getOrDefault(SourceStatus.UNKNOWN), it.lastError, it.lastCheckedAt, it.lastItemCount)
    }

    override suspend fun saveSourceState(state: SourceState) = db.sources().upsert(
        SourceStateEntity(state.url, state.etag, state.lastModified, state.status.name, state.lastError, state.lastCheckedAt, state.lastItemCount)
    )

    override suspend fun recentTitles(since: Long) = dao.recentTitles(since).map { it.id to it.title }
    override suspend fun exists(id: String) = dao.exists(id)

    override suspend fun insert(articles: List<Article>) = dao.insertAll(articles.map { a ->
        ArticleEntity(
            id = a.id, sourceName = a.sourceName, title = a.title, intro = a.intro, link = a.link, publishedAt = a.publishedAt,
            fetchedAt = a.fetchedAt, categories = cats(a.categories), imageUrl = a.imageUrl, fullTextJson = a.fullText?.toJson(),
            textOrigin = a.textOrigin?.name, bookmarked = a.bookmarked, read = a.read,
            // Keep feed HTML only while no full text exists (saves space).
            feedContentHtml = if (a.fullText == null) a.feedContentHtml else null,
            searchText = a.fullText?.plainText().orEmpty(),
        )
    })

    override suspend fun addCategories(id: String, categories: Set<String>) {
        val cur = dao.categoriesOf(id) ?: return
        val merged = parseCats(cur) + categories
        if (merged.size != parseCats(cur).size) dao.setCategories(id, cats(merged))
    }

    override suspend fun get(id: String) = dao.get(id)?.toArticle()

    override suspend fun saveFullText(id: String, text: FullText, origin: TextOrigin) =
        dao.setFullText(id, text.toJson(), origin.name, text.plainText())

    override suspend fun prune(olderThan: Long, keep: Int) = dao.deleteOlderThan(olderThan) + dao.deleteBeyond(keep)
}
