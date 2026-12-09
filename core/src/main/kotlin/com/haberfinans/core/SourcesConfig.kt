package com.haberfinans.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class FeedSource(
    val name: String,
    val url: String,
    /** false when the URL failed verification; kept in the file but not fetched. */
    val enabled: Boolean = true,
    val note: String? = null,
)

/**
 * A category is filled from its own feeds and, optionally, by keyword-filtering
 * articles that arrived for other categories ([filterFrom]).
 */
@Serializable
data class CategoryConfig(
    val id: String,
    val name: String,
    val sources: List<FeedSource> = emptyList(),
    val filterFrom: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    /** Phrases ignored before keyword matching (e.g. "Merkez Bankası" for Bankacılık). */
    val excludeKeywords: List<String> = emptyList(),
    /** When true, own-source articles must also match [keywords]. */
    val keywordsApplyToOwnSources: Boolean = false,
    /** Keywords that mark an article as a rate decision (notifications). */
    val alertKeywords: List<String> = emptyList(),
)

@Serializable
data class SourcesConfig(
    val version: Int = 1,
    val categories: List<CategoryConfig>,
) {
    fun category(id: String) = categories.firstOrNull { it.id == id }

    /** Every enabled feed with the categories it feeds directly. */
    fun feeds(selected: Set<String>? = null): Map<FeedSource, Set<String>> {
        val needed = neededCategories(selected)
        val out = LinkedHashMap<String, Pair<FeedSource, MutableSet<String>>>()
        for (c in categories) {
            if (c.id !in needed) continue
            for (s in c.sources) {
                if (!s.enabled) continue
                out.getOrPut(s.url) { s to mutableSetOf() }.second += c.id
            }
        }
        return out.values.associate { it.first to it.second.toSet() }
    }

    /** Selected categories plus the categories their keyword filters read from. */
    fun neededCategories(selected: Set<String>?): Set<String> {
        val base = selected ?: categories.map { it.id }.toSet()
        val result = base.toMutableSet()
        for (id in base) category(id)?.filterFrom?.let { result += it }
        return result
    }

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = false }
        fun parse(text: String): SourcesConfig = json.decodeFromString(serializer(), text)
    }
}
