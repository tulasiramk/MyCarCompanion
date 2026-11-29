package com.carcoststats.app.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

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
        if (startOdo == null) {
            if (log.isFullTank) { startOdo = log.odometerKm; liters = 0.0; cost = 0.0; fills = 0 }
            continue
        }
        liters += log.liters
        cost += log.totalCost
        fills += 1
        if (log.isFullTank && liters > 0.0 && log.odometerKm > startOdo) {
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
    val avgMonthlySpend: Double
)

fun vehicleFuelSummary(vehicleId: Long, name: String, logs: List<FuelLog>): VehicleFuelSummary {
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
        avgMonthlySpend = totalCost / months
    )
}

/** Fill-ups that cannot be used for mileage because they have no odometer reading. */
fun fillsWithoutOdometer(logs: List<FuelLog>): Int = logs.count { it.odometerKm <= 0 }
