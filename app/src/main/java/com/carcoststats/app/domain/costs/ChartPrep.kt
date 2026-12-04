package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.domain.fuel.MonthlyFuel
import com.carcoststats.app.domain.fuel.PricePoint
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Maps a horizontal pointer coordinate [x] on a canvas of [width] to a clamped item index in [0, count - 1]. */
fun chartIndexForX(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    val clamped = x.coerceIn(0f, width)
    val step = width / (count - 1).toFloat()
    return (clamped / step).roundToInt().coerceIn(0, count - 1)
}

/** Maps a horizontal pointer coordinate [x] on a bar chart of [count] equal-width columns to a bar index. */
fun barIndexForX(x: Float, width: Float, count: Int): Int {
    if (count <= 1 || width <= 0f) return 0
    val clamped = x.coerceIn(0f, width - 0.001f)
    return ((clamped / width) * count).toInt().coerceIn(0, count - 1)
}

/** Normalized Y fraction in [0.1, 0.9] (top-down canvas coordinates) for a value in [minVal, maxVal]. */
fun normalizedYFraction(value: Double, minVal: Double, maxVal: Double): Float {
    val span = maxVal - minVal
    if (span < 0.0001) return 0.5f
    val ratio = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
    return 0.9f - 0.8f * ratio
}

data class DonutArc(
    val label: String,
    val amount: Double,
    val percent: Int,
    val startAngle: Float,
    val sweepAngle: Float
)

/** Computes start/sweep angles (starting at -90 deg top) for a list of (label, amount) slices. */
fun buildDonutArcs(items: List<Pair<String, Double>>): List<DonutArc> {
    val total = items.sumOf { it.second }
    if (total <= 0.0) return emptyList()
    var start = -90f
    return items.map { (label, amount) ->
        val frac = (amount / total).coerceAtLeast(0.0)
        val sweep = (frac * 360.0).toFloat()
        val arc = DonutArc(
            label = label,
            amount = amount,
            percent = (frac * 100.0).roundToInt(),
            startAngle = start,
            sweepAngle = sweep
        )
        start += sweep
        arc
    }
}

/** Returns the label of the donut slice at offset ([dx], [dy]) from the center, or null if none. */
fun hitTestDonutArc(dx: Float, dy: Float, arcs: List<DonutArc>): String? {
    if (arcs.isEmpty()) return null
    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
    if (deg < 0.0) deg += 360.0
    var acc = 0.0
    for (arc in arcs) {
        acc += arc.sweepAngle
        if (deg <= acc) return arc.label
    }
    return arcs.lastOrNull()?.label
}

data class YearOverYearBucket(
    val label: String,
    val currentAmount: Double,
    val previousAmount: Double
)

data class YearOverYearComparison(
    val currentLabel: String,
    val previousLabel: String,
    val currentTotal: Double,
    val previousTotal: Double,
    val deltaPercent: Double?,
    val buckets: List<YearOverYearBucket>
)

/**
 * Compares the selected [range] against the exact same period 1 year earlier.
 * For [DateRange.ALL], compares the current calendar year against the previous calendar year.
 */
fun prepareYearOverYearComparison(
    fuelLogs: List<FuelLog>,
    expenses: List<ExpenseLog>,
    range: DateRange,
    today: LocalDate = LocalDate.now()
): YearOverYearComparison {
    val (curStart, curEnd, curLbl, prevLbl) = when (range) {
        DateRange.THIS_MONTH -> {
            val s = today.withDayOfMonth(1)
            Quad(s, today, "This month", "Same month last year")
        }
        DateRange.LAST_30_DAYS -> {
            val s = today.minusDays(29)
            Quad(s, today, "Last 30 days", "Same 30 days last year")
        }
        DateRange.THIS_QUARTER -> {
            val qStartMonth = ((today.monthValue - 1) / 3) * 3 + 1
            val s = LocalDate.of(today.year, qStartMonth, 1)
            Quad(s, today, "This quarter", "Same quarter last year")
        }
        DateRange.THIS_YEAR -> {
            val s = LocalDate.of(today.year, 1, 1)
            Quad(s, today, "${today.year}", "${today.year - 1}")
        }
        DateRange.ALL -> {
            val s = LocalDate.of(today.year, 1, 1)
            Quad(s, today, "${today.year}", "${today.year - 1}")
        }
    }
    val prevStart = curStart.minusYears(1)
    val prevEnd = curEnd.minusYears(1)

    val events = buildList {
        fuelLogs.forEach { f ->
            runCatching { LocalDate.parse(f.date) }.getOrNull()?.let { d -> add(d to f.totalCost) }
        }
        expenses.forEach { e ->
            runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { d -> add(d to e.cost) }
        }
    }

    val curEvents = events.filter { (d, _) -> !d.isBefore(curStart) && !d.isAfter(curEnd) }
    val prevEvents = events.filter { (d, _) -> !d.isBefore(prevStart) && !d.isAfter(prevEnd) }

    val buckets: List<YearOverYearBucket> = if (range == DateRange.THIS_MONTH || range == DateRange.LAST_30_DAYS) {
        // 4 week-like buckets (Days 1-7, 8-14, 15-21, 22+)
        val curByW = DoubleArray(4)
        val prevByW = DoubleArray(4)
        curEvents.forEach { (d, amt) ->
            val idx = ((java.time.temporal.ChronoUnit.DAYS.between(curStart, d).toInt()) / 7).coerceIn(0, 3)
            curByW[idx] += amt
        }
        prevEvents.forEach { (d, amt) ->
            val idx = ((java.time.temporal.ChronoUnit.DAYS.between(prevStart, d).toInt()) / 7).coerceIn(0, 3)
            prevByW[idx] += amt
        }
        (0..3).map { w -> YearOverYearBucket("W${w + 1}", curByW[w], prevByW[w]) }
    } else {
        // Month buckets spanning curStart..curEnd
        val startYm = YearMonth.from(curStart)
        val endYm = YearMonth.from(curEnd)
        val months = mutableListOf<YearMonth>()
        var ym = startYm
        while (!ym.isAfter(endYm)) {
            months += ym
            ym = ym.plusMonths(1)
        }
        months.map { m ->
            val prevM = m.minusYears(1)
            val curAmt = curEvents.filter { (d, _) -> YearMonth.from(d) == m }.sumOf { it.second }
            val prevAmt = prevEvents.filter { (d, _) -> YearMonth.from(d) == prevM }.sumOf { it.second }
            val lbl = m.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            YearOverYearBucket(lbl, curAmt, prevAmt)
        }
    }

    val curTotal = curEvents.sumOf { it.second }
    val prevTotal = prevEvents.sumOf { it.second }
    val deltaPct = if (prevTotal > 0.0) ((curTotal - prevTotal) / prevTotal) * 100.0 else null

    return YearOverYearComparison(
        currentLabel = curLbl,
        previousLabel = prevLbl,
        currentTotal = curTotal,
        previousTotal = prevTotal,
        deltaPercent = deltaPct,
        buckets = buckets
    )
}

private data class Quad(val start: LocalDate, val end: LocalDate, val curLabel: String, val prevLabel: String)

/** Prepares month-by-month fuel spend with the same month 1 year prior for YoY toggle. */
fun prepareMonthlyFuelYoY(
    allFuelLogs: List<FuelLog>,
    visibleMonths: List<MonthlyFuel>
): List<YearOverYearBucket> {
    val byYm = mutableMapOf<String, Double>()
    allFuelLogs.forEach { f ->
        val ym = f.date.take(7)
        if (ym.length == 7) byYm[ym] = (byYm[ym] ?: 0.0) + f.totalCost
    }
    return visibleMonths.map { m ->
        val prevYm = runCatching { YearMonth.parse(m.month).minusYears(1).toString() }.getOrDefault("")
        val lbl = runCatching {
            YearMonth.parse(m.month).month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        }.getOrDefault(m.month.takeLast(2))
        YearOverYearBucket(
            label = lbl,
            currentAmount = m.cost,
            previousAmount = byYm[prevYm] ?: 0.0
        )
    }
}

// ---- TalkBack Accessibility Summaries ----

fun describeMonthlySpendChart(months: List<MonthlyCostSummary>, formattedMax: String, formattedLatest: String): String {
    if (months.isEmpty()) return "Monthly spend chart with no data."
    return "Monthly spend bar chart over ${months.size} months. Peak month $formattedMax, latest month $formattedLatest."
}

fun describeMonthlyFuelChart(months: List<MonthlyFuel>, isElectric: Boolean, formattedMax: String): String {
    if (months.isEmpty()) return "Monthly ${if (isElectric) "charging" else "fuel"} spend chart with no data."
    val kind = if (isElectric) "charging" else "fuel"
    return "Monthly $kind spend chart over ${months.size} months. Peak month $formattedMax."
}

fun describePriceChart(points: List<PricePoint>, isElectric: Boolean, formattedMin: String, formattedMax: String, formattedLatest: String): String {
    if (points.isEmpty()) return "Price trend chart with no data."
    val kind = if (isElectric) "charging rate" else "fuel price"
    return "$kind trend chart with ${points.size} entries, ranging from $formattedMin to $formattedMax, latest $formattedLatest."
}

fun describeEconomyChart(count: Int, isElectric: Boolean, formattedMin: String, formattedMax: String, formattedLatest: String): String {
    if (count == 0) return "Efficiency trend chart with no data."
    val kind = if (isElectric) "Efficiency" else "Mileage"
    return "$kind trend chart with $count points, ranging from $formattedMin to $formattedMax, latest $formattedLatest."
}

fun describeCategoryDonut(rangeLabel: String, arcs: List<DonutArc>, formattedTotal: String): String {
    if (arcs.isEmpty()) return "Spending by category for $rangeLabel: no spending logged."
    val top = arcs.take(3).joinToString(", ") { "${it.label} ${it.percent}%" }
    return "Spending by category for $rangeLabel, total $formattedTotal: $top."
}
