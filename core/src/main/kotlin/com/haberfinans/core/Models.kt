package com.haberfinans.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One item parsed from an RSS/Atom feed. */
data class FeedItem(
    val title: String,
    val link: String,
    val guid: String,
    val summaryHtml: String,
    val contentHtml: String?,
    val author: String?,
    val publishedAt: Long?,
    val imageUrl: String?,
)

/** A block of article body text. Links are always flattened to plain text. */
@Serializable
sealed interface Block {
    @Serializable @SerialName("p") data class Paragraph(val text: String) : Block
    @Serializable @SerialName("h") data class Heading(val text: String) : Block
    @Serializable @SerialName("q") data class Quote(val text: String) : Block
    @Serializable @SerialName("li") data class ListItem(val text: String, val ordered: Boolean = false, val index: Int = 0) : Block
    @Serializable @SerialName("t") data class Table(val rows: List<List<String>>) : Block
}

/** Clean full text of one article. */
@Serializable
data class FullText(
    val title: String,
    val spot: String? = null,
    val author: String? = null,
    val publishedAt: Long? = null,
    val blocks: List<Block>,
) {
    val wordCount: Int get() = blocks.sumOf { b ->
        when (b) {
            is Block.Paragraph -> words(b.text)
            is Block.Heading -> words(b.text)
            is Block.Quote -> words(b.text)
            is Block.ListItem -> words(b.text)
            is Block.Table -> b.rows.sumOf { r -> r.sumOf { words(it) } }
        }
    } + words(spot ?: "")

    /** Reading time in minutes at ~200 words per minute (min 1). */
    val readingMinutes: Int get() = maxOf(1, (wordCount + 199) / 200)

    companion object {
        private fun words(s: String) = s.split(Regex("\\s+")).count { it.isNotBlank() }
    }
}

enum class TextOrigin { FEED, PAGE, FALLBACK }

/** Stored article as the app sees it. */
data class Article(
    val id: String,
    val sourceName: String,
    val title: String,
    val intro: String,
    val link: String,
    val publishedAt: Long,
    val fetchedAt: Long,
    val categories: Set<String>,
    val imageUrl: String? = null,
    val fullText: FullText? = null,
    val textOrigin: TextOrigin? = null,
    val bookmarked: Boolean = false,
    val read: Boolean = false,
    val feedContentHtml: String? = null,
)

enum class SourceStatus { UNKNOWN, OK, FAILED }

data class SourceState(
    val url: String,
    val etag: String? = null,
    val lastModified: String? = null,
    val status: SourceStatus = SourceStatus.UNKNOWN,
    val lastError: String? = null,
    val lastCheckedAt: Long = 0,
    val lastItemCount: Int = 0,
)
