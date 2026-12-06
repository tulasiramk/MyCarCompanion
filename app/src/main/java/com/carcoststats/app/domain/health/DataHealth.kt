package com.carcoststats.app.domain.health

import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToLong

/** The kinds of data problems the "Data check" card can point out. Wording lives in strings.xml. */
enum class HealthIssueKind {
    BAD_DATE,
    FUTURE_DATE,
    FUEL_NO_ODOMETER,
    ODOMETER_WENT_BACKWARDS,
    ODOMETER_BIG_JUMP,
    FUEL_ZERO_AMOUNT,
    DUPLICATE_FUEL,
    DUPLICATE_EXPENSE
}

data class HealthIssue(
    val kind: HealthIssueKind,
    val count: Int,
    /** A few short examples such as "2026-10-01 \u2022 10450 km" so the person can find the entries. */
    val examples: List<String>
)

private const val BIG_JUMP_KM = 2000
private const val BIG_JUMP_DAYS = 7L
private const val MAX_EXAMPLES = 3

private fun parseDate(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

/**
 * Looks for entries that are probably typing mistakes or double entries. Nothing is changed or deleted;
 * the result only tells the person where to look. Pure function: no Android classes, easy to test.
 */
fun analyzeDataHealth(fuel: List<FuelLog>, expenses: List<ExpenseLog>, today: LocalDate): List<HealthIssue> {
    val out = mutableListOf<HealthIssue>()
    fun add(kind: HealthIssueKind, examples: List<String>) {
        if (examples.isNotEmpty()) out += HealthIssue(kind, examples.size, examples.take(MAX_EXAMPLES))
    }
    fun label(date: String, odo: Int) = if (odo > 0) "$date \u2022 $odo km" else date

    // Dates
    val badDates = fuel.filter { parseDate(it.date) == null }.map { label(it.date.ifBlank { "?" }, it.odometerKm) } +
        expenses.filter { parseDate(it.date) == null }.map { label(it.date.ifBlank { "?" }, it.odometerKm) }
    add(HealthIssueKind.BAD_DATE, badDates)

    val limit = today.plusDays(1)
    val future = fuel.filter { parseDate(it.date)?.isAfter(limit) == true }.map { label(it.date, it.odometerKm) } +
        expenses.filter { parseDate(it.date)?.isAfter(limit) == true }.map { label(it.date, it.odometerKm) }
    add(HealthIssueKind.FUTURE_DATE, future)

    // Fuel entries
    add(HealthIssueKind.FUEL_NO_ODOMETER, fuel.filter { it.odometerKm <= 0 }.map { label(it.date, 0) })
    add(HealthIssueKind.FUEL_ZERO_AMOUNT, fuel.filter { it.liters <= 0.0 || it.totalCost < 0.0 }.map { label(it.date, it.odometerKm) })

    // Odometer sanity, walking the fill-ups in date order
    val dated = fuel.filter { it.odometerKm > 0 }
        .mapNotNull { f -> parseDate(f.date)?.let { it to f } }
        .sortedWith(compareBy({ it.first }, { it.second.odometerKm }, { it.second.id }))
    val backwards = mutableListOf<String>()
    val jumps = mutableListOf<String>()
    for (i in 1 until dated.size) {
        val (prevDate, prev) = dated[i - 1]
        val (date, cur) = dated[i]
        if (cur.odometerKm < prev.odometerKm) {
            backwards += label(cur.date, cur.odometerKm)
        } else if (cur.odometerKm - prev.odometerKm > BIG_JUMP_KM && java.time.temporal.ChronoUnit.DAYS.between(prevDate, date) <= BIG_JUMP_DAYS) {
            jumps += label(cur.date, cur.odometerKm)
        }
    }
    add(HealthIssueKind.ODOMETER_WENT_BACKWARDS, backwards)
    add(HealthIssueKind.ODOMETER_BIG_JUMP, jumps)

    // Duplicates: the same entry saved twice (a double tap, or an import run twice)
    fun dupes(keys: List<Pair<String, String>>): List<String> {
        val seen = HashSet<String>()
        return keys.filter { !seen.add(it.first) }.map { it.second }
    }
    add(
        HealthIssueKind.DUPLICATE_FUEL,
        dupes(fuel.map { "${it.date}|${it.odometerKm}|${"%.2f".format(Locale.ROOT, it.liters)}|${(it.totalCost * 100).roundToLong()}" to label(it.date, it.odometerKm) })
    )
    add(
        HealthIssueKind.DUPLICATE_EXPENSE,
        dupes(expenses.map { "${it.date}|${it.category.name}|${(it.cost * 100).roundToLong()}|${it.title.trim().lowercase(Locale.ROOT)}" to "${it.date} \u2022 ${it.title}" })
    )
    return out
}
