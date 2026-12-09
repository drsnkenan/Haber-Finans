package com.haberfinans.core

import java.text.Normalizer
import java.util.Locale

object TextUtil {
    private val TR = Locale.forLanguageTag("tr")

    fun collapse(s: String): String = s.replace(' ', ' ').replace(Regex("[ \\t\\x0B\\f\\r]+"), " ").replace(Regex(" *\\n *"), "\n").trim()

    /** Lowercase (Turkish rules), strip accents/punctuation, collapse spaces. */
    fun normalize(s: String): String {
        val lower = s.lowercase(TR)
            .replace('ı', 'i').replace('ğ', 'g').replace('ü', 'u').replace('ş', 's').replace('ö', 'o').replace('ç', 'c')
        val noAccents = Normalizer.normalize(lower, Normalizer.Form.NFD).replace(MARKS, "")
        return noAccents.replace(NON_WORD, " ").trim().replace(SPACES, " ")
    }
    private val MARKS = Regex("\\p{M}+")
    private val NON_WORD = Regex("[^a-z0-9%.,]+")
    private val SPACES = Regex("\\s+")

    fun firstSentences(text: String, maxChars: Int = 220): String {
        val t = collapse(text).replace('\n', ' ')
        if (t.length <= maxChars) return t
        val cut = t.substring(0, maxChars)
        val dot = cut.lastIndexOf(". ")
        return if (dot > maxChars / 2) cut.substring(0, dot + 1) else cut.replace(Regex("\\s+\\S*$"), "") + "…"
    }
}
