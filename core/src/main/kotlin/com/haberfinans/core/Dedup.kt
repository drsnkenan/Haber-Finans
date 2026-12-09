package com.haberfinans.core

object Dedup {
    private val STOP = setOf("ve", "ile", "bir", "bu", "da", "de", "icin", "the", "son", "dakika", "haber", "haberi", "video", "foto")

    fun tokens(title: String): Set<String> =
        TextUtil.normalize(title).split(' ').filter { it.length > 2 && it !in STOP }.toSet()

    /** Jaccard similarity of significant title words (0..1). */
    fun similarity(a: String, b: String): Double {
        val ta = tokens(a); val tb = tokens(b)
        if (ta.isEmpty() || tb.isEmpty()) return if (TextUtil.normalize(a) == TextUtil.normalize(b)) 1.0 else 0.0
        val inter = ta.intersect(tb).size.toDouble()
        val union = ta.union(tb).size.toDouble()
        val jaccard = inter / union
        // A short title fully contained in a longer one is the same story.
        val containment = inter / minOf(ta.size, tb.size)
        return if (minOf(ta.size, tb.size) >= 4 && containment >= 0.9) maxOf(jaccard, 0.8) else jaccard
    }

    fun isSameStory(a: String, b: String, threshold: Double = 0.6) = similarity(a, b) >= threshold
}

object KeywordFilter {
    /** Matches whole-word-ish keywords on normalized text (Turkish-insensitive). */
    fun matches(text: String, keywords: List<String>, exclude: List<String> = emptyList()): Boolean {
        if (keywords.isEmpty()) return false
        var hay = " " + TextUtil.normalize(text) + " "
        for (ex in exclude) {
            val e = TextUtil.normalize(ex)
            if (e.isNotEmpty()) hay = hay.replace(Regex("(^|\\s)" + Regex.escape(e) + "\\S*"), " ")
        }
        return keywords.any { kw ->
            val k = TextUtil.normalize(kw)
            k.isNotEmpty() && Regex("(^|\\s)" + Regex.escape(k)).containsMatchIn(hay)
        }
    }
}
