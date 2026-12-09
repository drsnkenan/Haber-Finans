package com.haberfinans.app.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TR = Locale.forLanguageTag("tr")

fun relativeTime(ts: Long, now: Long = System.currentTimeMillis()): String {
    val m = (now - ts) / 60000
    return when {
        m < 1 -> "şimdi"
        m < 60 -> "$m dk önce"
        m < 24 * 60 -> "${m / 60} sa önce"
        else -> SimpleDateFormat("d MMM HH:mm", TR).format(Date(ts))
    }
}

fun fullDate(ts: Long): String = SimpleDateFormat("d MMMM yyyy, HH:mm", TR).format(Date(ts))

fun mb(bytes: Long): String = String.format(TR, "%.1f MB", bytes / 1_000_000.0)
