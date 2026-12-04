package com.cicloruta.app.util

import java.util.Locale

object Format {
    fun time(millis: Long): String {
        val total = (millis / 1000L).coerceAtLeast(0L)
        val h = total / 3600L
        val m = (total % 3600L) / 60L
        val s = total % 60L
        return String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    }

    fun km(meters: Double): String =
        String.format(Locale.US, "%.2f", meters / 1000.0)

    fun kmOneDecimal(meters: Double): String =
        String.format(Locale.US, "%.1f", meters / 1000.0)

    fun speed(kmh: Double): String = String.format(Locale.US, "%.1f", kmh)

    fun kcal(value: Double): String = String.format(Locale.US, "%.0f", value)
}
