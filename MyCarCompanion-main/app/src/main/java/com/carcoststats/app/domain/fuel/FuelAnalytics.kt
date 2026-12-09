package com.carcoststats.app.domain.fuel

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType

/** A stretch between two full tanks: the fuel put in after the first one, and the distance covered. */
data class FuelSpan(
    val startOdo: Int,
    val endOdo: Int,
    val liters: Double,
    val cost: Double,
    val fills: Int,
    val endDate: String
) {
    val distanceKm: Int get() = endOdo - startOdo
    val kmPerLiter: Double get() = if (liters > 0) distanceKm / liters else 0.0
}

/**
 * Full-tank to full-tank spans (partial fills are folded into the span they belong to), using the same
 * rules as [computeFuelEconomy]. Fill-ups without an odometer reading, and spans whose odometer does not
 * advance, are skipped instead of producing nonsense.
 */
fun fuelSpans(logs: List<FuelLog>): List<FuelSpan> {
    val asc = logs.filter { it.odometerKm > 0 }
        .sortedWith(compareBy<FuelLog> { it.odometerKm }.thenBy { it.date }.thenBy { it.id })
    val spans = mutableListOf<FuelSpan>()
    var startOdo: Int? = null
    var liters = 0.0
    var cost = 0.0
    var fills = 0
    for (log in asc) {
        if (log.missedBefore) {
            startOdo = if (isFullCharge(log)) log.odometerKm else null
            liters = 0.0; cost = 0.0; fills = 0
            continue
        }
        if (startOdo == null) {
            if (isFullCharge(log)) { startOdo = log.odometerKm; liters = 0.0; cost = 0.0; fills = 0 }
            continue
        }
        liters += log.liters
        cost += log.totalCost
        fills += 1
        if (isFullCharge(log) && liters > 0.0 && log.odometerKm > startOdo) {
            spans += FuelSpan(startOdo, log.odometerKm, liters, cost, fills, log.date)
            startOdo = log.odometerKm
            liters = 0.0; cost = 0.0; fills = 0
        }
    }
    return spans
}

/** Fuel cost per km over all complete spans, or null when no span exists yet. */
fun fuelCostPerKm(logs: List<FuelLog>): Double? {
    val spans = fuelSpans(logs)
    val km = spans.sumOf { it.distanceKm }
    return if (km > 0) spans.sumOf { it.cost } / km else null
}

data class MonthlyFuel(val month: String, val cost: Double, val liters: Double, val fills: Int) {
    val avgPricePerLiter: Double get() = if (liters > 0) cost / liters else 0.0
}

/** Fuel spend per calendar month (oldest first). Entries with an unreadable date are skipped. */
fun monthlyFuelSpend(logs: List<FuelLog>): List<MonthlyFuel> =
    logs.mapNotNull { l -> runCatching { YearMonth.from(LocalDate.parse(l.date)) }.getOrNull()?.let { it to l } }
        .groupBy({ it.first }, { it.second })
        .toSortedMap()
        .map { (ym, ls) -> MonthlyFuel(ym.toString(), ls.sumOf { it.totalCost }, ls.sumOf { it.liters }, ls.size) }

data class PricePoint(val date: String, val pricePerLiter: Double)

/** Price per litre over time (oldest first). Entries missing litres, cost or a valid date are skipped. */
fun priceTrend(logs: List<FuelLog>): List<PricePoint> =
    logs.filter { it.liters > 0 && it.totalCost > 0 && isValidIsoDate(it.date) }
        .sortedWith(compareBy<FuelLog> { it.date }.thenBy { it.id })
        .map { PricePoint(it.date, it.totalCost / it.liters) }

data class VehicleFuelSummary(
    val vehicleId: Long,
    val name: String,
    val fills: Int,
    val totalCost: Double,
    val totalLiters: Double,
    val avgPricePerLiter: Double,
    /** Distance-weighted km/L over complete spans; null until a span exists. */
    val kmPerLiter: Double?,
    val costPerKm: Double?,
    val avgMonthlySpend: Double,
    val fuelType: FuelType = FuelType.PETROL
)

fun vehicleFuelSummary(vehicleId: Long, name: String, logs: List<FuelLog>, fuelType: FuelType = FuelType.PETROL): VehicleFuelSummary {
    val totalCost = logs.sumOf { it.totalCost }
    val totalLiters = logs.sumOf { it.liters }
    val spans = fuelSpans(logs)
    val spanKm = spans.sumOf { it.distanceKm }
    val spanLiters = spans.sumOf { it.liters }
    val dates = logs.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
    val months = if (dates.isEmpty()) 1L
    else (ChronoUnit.MONTHS.between(
        YearMonth.from(dates.min()).atDay(1), YearMonth.from(dates.max()).atDay(1)
    ) + 1).coerceAtLeast(1L)
    return VehicleFuelSummary(
        vehicleId = vehicleId,
        name = name,
        fills = logs.size,
        totalCost = totalCost,
        totalLiters = totalLiters,
        avgPricePerLiter = if (totalLiters > 0) totalCost / totalLiters else 0.0,
        kmPerLiter = if (spanKm > 0 && spanLiters > 0) spanKm / spanLiters else null,
        costPerKm = if (spanKm > 0) spans.sumOf { it.cost } / spanKm else null,
        avgMonthlySpend = totalCost / months,
        fuelType = fuelType
    )
}

/** Fill-ups that cannot be used for mileage because they have no odometer reading. */
fun fillsWithoutOdometer(logs: List<FuelLog>): Int = logs.count { it.odometerKm <= 0 }

/** A rough guess at the next fill-up, from how often and how much the person has recently filled. */
data class FuelForecast(
    val nextDate: LocalDate,
    val daysLeft: Int,
    val avgIntervalDays: Double,
    val estimatedCost: Double
)

/**
 * Looks at the most recent fill-ups (up to [window]) and projects the next one: the average gap in
 * days between them and the average amount paid. Needs at least 3 dated fill-ups; null otherwise.
 * [daysLeft] is negative when the guess is already in the past (a fill-up is overdue).
 */
fun fuelForecast(logs: List<FuelLog>, today: LocalDate = LocalDate.now(), window: Int = 6): FuelForecast? {
    val recent = logs.mapNotNull { l -> runCatching { LocalDate.parse(l.date) }.getOrNull()?.let { it to l } }
        .sortedBy { it.first }
        .takeLast(window)
    if (recent.size < 3) return null
    val gaps = recent.zipWithNext { a, b -> ChronoUnit.DAYS.between(a.first, b.first) }.filter { it > 0 }
    if (gaps.isEmpty()) return null
    val avgGap = gaps.average()
    val next = recent.last().first.plusDays(avgGap.toLong().coerceAtLeast(1L))
    val cost = recent.map { it.second.totalCost }.filter { it > 0 }.let { if (it.isEmpty()) 0.0 else it.average() }
    return FuelForecast(
        nextDate = next,
        daysLeft = ChronoUnit.DAYS.between(today, next).toInt(),
        avgIntervalDays = avgGap,
        estimatedCost = cost
    )
}

/** Best, worst and average mileage across complete tank spans (km/L); null until one exists. */
data class MileageRange(val best: Double, val worst: Double, val average: Double)

fun mileageRange(logs: List<FuelLog>): MileageRange? {
    val spans = fuelSpans(logs).filter { it.kmPerLiter > 0 }
    if (spans.isEmpty()) return null
    val km = spans.sumOf { it.distanceKm }.toDouble()
    val liters = spans.sumOf { it.liters }
    return MileageRange(
        best = spans.maxOf { it.kmPerLiter },
        worst = spans.minOf { it.kmPerLiter },
        average = if (liters > 0) km / liters else 0.0
    )
}

/** Most recently used distinct stations (case-insensitive), newest first, for one-tap re-use. */
fun recentStations(logs: List<FuelLog>, limit: Int = 4): List<String> =
    logs.sortedWith(compareByDescending<FuelLog> { it.date }.thenByDescending { it.id })
        .map { it.station.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(limit)

/** Price per litre paid at a station the last time, or null if never used or no usable fill-up. */
fun lastPriceAtStation(logs: List<FuelLog>, station: String): Double? =
    logs.filter { it.station.trim().equals(station.trim(), ignoreCase = true) && it.liters > 0 && it.totalCost > 0 }
        .maxWithOrNull(compareBy<FuelLog> { it.date }.thenBy { it.id })
        ?.let { it.totalCost / it.liters }
