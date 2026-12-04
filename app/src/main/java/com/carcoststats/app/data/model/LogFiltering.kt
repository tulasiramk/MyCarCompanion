package com.carcoststats.app.data.model

import java.time.LocalDate

enum class DateRange(val label: String) {
    ALL("All time"),
    DAYS_30("30 days"),
    MONTHS_3("3 months"),
    THIS_YEAR("This year"),
    LAST_YEAR("Last year")
}

fun inDateRange(isoDate: String, range: DateRange, today: LocalDate = LocalDate.now()): Boolean {
    if (range == DateRange.ALL) return true
    val d = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return false
    return when (range) {
        DateRange.ALL -> true
        DateRange.DAYS_30 -> !d.isBefore(today.minusDays(30)) && !d.isAfter(today)
        DateRange.MONTHS_3 -> !d.isBefore(today.minusMonths(3)) && !d.isAfter(today)
        DateRange.THIS_YEAR -> d.year == today.year
        DateRange.LAST_YEAR -> d.year == today.year - 1
    }
}

fun matchesQuery(query: String, vararg fields: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return fields.any { it.contains(q, ignoreCase = true) }
}
