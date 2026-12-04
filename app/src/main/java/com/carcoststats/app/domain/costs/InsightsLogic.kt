package com.carcoststats.app.domain.costs

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.MonthlyCostSummary

/** True when [isoDate] falls in the period just before [range] (same length), for "vs previous" comparisons. */
fun inPreviousPeriod(isoDate: String, range: DateRange, today: LocalDate = LocalDate.now()): Boolean {
    if (range == DateRange.ALL) return false
    val d = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return false
    return when (range) {
        DateRange.ALL -> false
        DateRange.DAYS_30 -> !d.isBefore(today.minusDays(60)) && d.isBefore(today.minusDays(30))
        DateRange.MONTHS_3 -> !d.isBefore(today.minusMonths(6)) && d.isBefore(today.minusMonths(3))
        DateRange.THIS_YEAR -> !d.isBefore(LocalDate.of(today.year - 1, 1, 1)) && !d.isAfter(today.minusYears(1))
        DateRange.LAST_YEAR -> d.year == today.year - 2
    }
}

/** Percentage change from [previous] to [current]; null when there is nothing to compare with. */
fun percentChange(current: Double, previous: Double): Double? =
    if (previous <= 0.0) null else (current - previous) / previous * 100.0

/** Average spend of the last few completed months (needs at least 3), or null on thin data. */
fun typicalMonthlySpend(months: List<MonthlyCostSummary>, today: LocalDate = LocalDate.now(), maxMonths: Int = 6): Double? {
    val thisMonth = YearMonth.from(today).toString()
    val done = months.filter { it.monthKey < thisMonth }.sortedByDescending { it.monthKey }.take(maxMonths)
    if (done.size < 3) return null
    return done.sumOf { it.totalCost } / done.size
}

/** Spend so far this month stretched to the whole month; null in the first days (too noisy). */
fun projectMonthSpend(spentSoFar: Double, today: LocalDate = LocalDate.now()): Double? =
    if (spentSoFar <= 0.0 || today.dayOfMonth < 10) null
    else spentSoFar / today.dayOfMonth * today.lengthOfMonth()

enum class BudgetLevel { OK, NEAR, OVER }

/** A monthly budget against what has been spent this month. */
data class BudgetStatus(val budget: Double, val spent: Double) {
    val fraction: Double get() = if (budget > 0) spent / budget else 0.0
    val remaining: Double get() = budget - spent
    val level: BudgetLevel
        get() = when {
            fraction >= 1.0 -> BudgetLevel.OVER
            fraction >= 0.8 -> BudgetLevel.NEAR
            else -> BudgetLevel.OK
        }
}

/** Spend in the calendar month of [today] from entry dates and amounts. */
fun spentThisMonth(entries: List<Pair<String, Double>>, today: LocalDate = LocalDate.now()): Double {
    val ym = YearMonth.from(today)
    return entries.sumOf { (date, amount) ->
        val d = runCatching { LocalDate.parse(date) }.getOrNull()
        if (d != null && YearMonth.from(d) == ym) amount else 0.0
    }
}

enum class FuelTrendKind { MILEAGE_DOWN, MILEAGE_UP, PRICE_UP, PRICE_DOWN }

data class FuelTrendInsight(val kind: FuelTrendKind, val percent: Double, val latest: Double, val baseline: Double)

/**
 * Compares the newest value with the average of the ones before it ([newestFirst]). Needs the
 * newest plus at least [minBaseline] earlier values; changes smaller than [thresholdPercent] are ignored.
 */
private fun trend(newestFirst: List<Double>, baselineSize: Int, minBaseline: Int, thresholdPercent: Double): Triple<Double, Double, Double>? {
    val clean = newestFirst.filter { it > 0 }
    if (clean.size < minBaseline + 1) return null
    val latest = clean.first()
    val baseline = clean.drop(1).take(baselineSize).average()
    val change = (latest - baseline) / baseline * 100.0
    return if (abs(change) >= thresholdPercent) Triple(latest, baseline, change) else null
}

/** Notable change in mileage (km/L) and fuel price, newest value first in both lists. */
fun fuelTrendInsights(economyNewestFirst: List<Double>, priceNewestFirst: List<Double>): List<FuelTrendInsight> {
    val out = mutableListOf<FuelTrendInsight>()
    trend(economyNewestFirst, baselineSize = 8, minBaseline = 3, thresholdPercent = 12.0)?.let { (latest, base, change) ->
        out += FuelTrendInsight(if (change < 0) FuelTrendKind.MILEAGE_DOWN else FuelTrendKind.MILEAGE_UP, abs(change), latest, base)
    }
    trend(priceNewestFirst, baselineSize = 5, minBaseline = 3, thresholdPercent = 8.0)?.let { (latest, base, change) ->
        out += FuelTrendInsight(if (change > 0) FuelTrendKind.PRICE_UP else FuelTrendKind.PRICE_DOWN, abs(change), latest, base)
    }
    return out
}

enum class SetupStep(val label: String) {
    PURCHASE("Add purchase cost"),
    INSURANCE("Add insurance renewal date"),
    FIRST_FUEL("Log a fuel fill-up"),
    DOCUMENTS("Add a document (RC, insurance...)"),
    REMINDERS("Add a reminder or service record"),
    BACKUP("Turn on auto-backup")
}

data class SetupItem(val step: SetupStep, val done: Boolean)

/** What the owner has filled in so far; drives the "Complete your garage" card. */
fun setupChecklist(
    profile: CarProfile,
    fuelCount: Int,
    documentCount: Int,
    reminderCount: Int,
    maintenanceCount: Int,
    backupOn: Boolean
): List<SetupItem> = listOf(
    SetupItem(SetupStep.PURCHASE, profile.exShowroomPrice > 0.0),
    SetupItem(SetupStep.INSURANCE, profile.insuranceNextDueDate.isNotBlank()),
    SetupItem(SetupStep.FIRST_FUEL, fuelCount > 0),
    SetupItem(SetupStep.DOCUMENTS, documentCount > 0),
    SetupItem(SetupStep.REMINDERS, reminderCount > 0 || maintenanceCount > 0),
    SetupItem(SetupStep.BACKUP, backupOn)
)
