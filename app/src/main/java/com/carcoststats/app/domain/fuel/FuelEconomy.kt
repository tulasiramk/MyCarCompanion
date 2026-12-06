package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelLogWithEconomy

/** Whether a log marks a full tank or a full (100%) battery charge. */
fun isFullCharge(log: FuelLog): Boolean = log.isFullTank || log.batteryEndPercent == 100

/** Converts km/kWh efficiency into kWh per 100 km (returns 0.0 when non-positive). */
fun kwhPer100Km(kmPerKwh: Double): Double = if (kmPerKwh > 0.0) 100.0 / kmPerKwh else 0.0

/**
 * Tank-to-tank (or full-charge-to-full-charge) economy. Input may be in any order; output is newest-first.
 *
 * When a closing full tank/charge is logged, the span's average economy (distance / accumulated quantity
 * since the previous full tank/charge) is assigned to the starting entry and every partial entry
 * in that span. The newest full entry awaits the next full entry before showing economy.
 */
fun computeFuelEconomy(logsDesc: List<FuelLog>): List<FuelLogWithEconomy> {
    if (logsDesc.isEmpty()) return emptyList()
    // A fill-up with no odometer reading (0) cannot be placed on the distance timeline.
    val noOdometer = logsDesc.filter { it.odometerKm <= 0 }
    if (noOdometer.isNotEmpty()) {
        val rest = computeFuelEconomy(logsDesc.filter { it.odometerKm > 0 }).toMutableList()
        noOdometer.sortedByDescending { it.date }.forEach { log ->
            val entry = FuelLogWithEconomy(log = log, distanceSincePreviousKm = null, economyKmPerLiter = null)
            val at = rest.indexOfFirst { it.log.date <= log.date }
            if (at < 0) rest.add(entry) else rest.add(at, entry)
        }
        return rest
    }

    val asc = logsDesc.sortedWith(compareBy<FuelLog> { it.odometerKm }.thenBy { it.date }.thenBy { it.id })
    val economies = arrayOfNulls<Double>(asc.size)
    val spans = IntArray(asc.size) { 1 }

    var lastFullTankIdx: Int? = null
    var accumulatedLiters = 0.0
    var fillsSinceFull = 0

    for (i in asc.indices) {
        val current = asc[i]
        val full = isFullCharge(current)
        if (current.missedBefore) {
            // Earlier fill-ups were not logged, so nothing can be measured back from here; start fresh.
            lastFullTankIdx = if (full) i else null
            accumulatedLiters = 0.0
            fillsSinceFull = 0
            continue
        }
        val startIdx = lastFullTankIdx
        if (startIdx == null) {
            if (full) {
                lastFullTankIdx = i
                accumulatedLiters = 0.0
                fillsSinceFull = 0
            }
        } else {
            accumulatedLiters += current.liters
            fillsSinceFull += 1
            if (full) {
                if (accumulatedLiters > 0.0 && current.odometerKm > asc[startIdx].odometerKm) {
                    val dist = current.odometerKm - asc[startIdx].odometerKm
                    val economy = dist / accumulatedLiters
                    for (j in startIdx until i) {
                        economies[j] = economy
                        spans[j] = fillsSinceFull
                    }
                }
                lastFullTankIdx = i
                accumulatedLiters = 0.0
                fillsSinceFull = 0
            }
        }
    }

    val resultAsc = asc.mapIndexed { i, current ->
        val prevOdo = if (i > 0) asc[i - 1].odometerKm else null
        val deltaSincePrev = prevOdo?.let { (current.odometerKm - it).coerceAtLeast(0) }
        FuelLogWithEconomy(
            log = current,
            distanceSincePreviousKm = deltaSincePrev,
            economyKmPerLiter = economies[i],
            fillsInSpan = spans[i]
        )
    }
    return resultAsc.reversed()
}

/** Per-charge EV efficiency metrics (newest-first). */
data class EvChargeEfficiency(
    val log: FuelLog,
    val distanceKm: Int?,
    val kmPerKwh: Double?,
    val kwhPer100Km: Double?,
    val costPerKm: Double?,
    val chargesInSpan: Int = 1
)

/**
 * Charge-to-charge EV efficiency in chronological order (sorted by date, then id; returned newest-first).
 *
 * A span closes when:
 * - both start and end entries are full charges (`isFullTank` or `batteryEndPercent == 100`), OR
 * - both start and end entries record the exact same ending `batteryEndPercent` (e.g. 80% -> 80%).
 *
 * Edge cases:
 * - First entry or entries without a closing span have null efficiency.
 * - Entries with odometer <= 0 are kept in the output with null distance/efficiency.
 * - If odometer goes backwards relative to the span start (`current.odometerKm <= start.odometerKm`),
 *   no efficiency is computed for that span and the span resets if `current` is a valid anchor.
 * - Zero or negative kWh (`accumulatedKwh <= 0.0`) produces null efficiency (never divides by zero).
 */
fun computeChargeEfficiency(logs: List<FuelLog>): List<EvChargeEfficiency> {
    if (logs.isEmpty()) return emptyList()
    val noOdometer = logs.filter { it.odometerKm <= 0 }
    val withOdometer = logs.filter { it.odometerKm > 0 }
        .sortedWith(compareBy<FuelLog> { it.date }.thenBy { it.id })

    val kmPerKwhArr = arrayOfNulls<Double>(withOdometer.size)
    val kwhPer100Arr = arrayOfNulls<Double>(withOdometer.size)
    val costPerKmArr = arrayOfNulls<Double>(withOdometer.size)
    val spanCounts = IntArray(withOdometer.size) { 1 }
    val distances = arrayOfNulls<Int>(withOdometer.size)

    var anchorIdx: Int? = null
    var accumulatedKwh = 0.0
    var accumulatedCost = 0.0
    var chargesInSpan = 0

    for (i in withOdometer.indices) {
        val current = withOdometer[i]
        if (i > 0) {
            val diff = current.odometerKm - withOdometer[i - 1].odometerKm
            distances[i] = if (diff > 0) diff else null
        }

        val startIdx = anchorIdx
        val currentFull = isFullCharge(current)
        val currentEndPct = current.batteryEndPercent
        if (current.missedBefore) {
            anchorIdx = if (currentFull || currentEndPct != null) i else null
            accumulatedKwh = 0.0
            accumulatedCost = 0.0
            chargesInSpan = 0
            continue
        }

        if (startIdx == null) {
            if (currentFull || currentEndPct != null) {
                anchorIdx = i
                accumulatedKwh = 0.0
                accumulatedCost = 0.0
                chargesInSpan = 0
            }
            continue
        }

        val anchor = withOdometer[startIdx]
        val anchorFull = isFullCharge(anchor)
        val anchorEndPct = anchor.batteryEndPercent

        // Odometer went backwards relative to anchor: reset anchor, do not compute nonsense
        if (current.odometerKm <= anchor.odometerKm) {
            anchorIdx = if (currentFull || currentEndPct != null) i else null
            accumulatedKwh = 0.0
            accumulatedCost = 0.0
            chargesInSpan = 0
            continue
        }

        accumulatedKwh += current.liters.coerceAtLeast(0.0)
        accumulatedCost += current.totalCost.coerceAtLeast(0.0)
        chargesInSpan += 1

        val closesByFull = anchorFull && currentFull
        val closesByMatchingPct = !anchorFull && !currentFull &&
            anchorEndPct != null && currentEndPct != null && anchorEndPct == currentEndPct

        if (closesByFull || closesByMatchingPct) {
            val dist = current.odometerKm - anchor.odometerKm
            if (dist > 0 && accumulatedKwh > 0.0) {
                val eff = dist / accumulatedKwh
                val cons = kwhPer100Km(eff)
                val cpk = accumulatedCost / dist
                for (j in startIdx until i) {
                    kmPerKwhArr[j] = eff
                    kwhPer100Arr[j] = cons
                    costPerKmArr[j] = cpk
                    spanCounts[j] = chargesInSpan
                }
            }
            anchorIdx = i
            accumulatedKwh = 0.0
            accumulatedCost = 0.0
            chargesInSpan = 0
        }
    }

    val resultAsc = withOdometer.mapIndexed { i, current ->
        EvChargeEfficiency(
            log = current,
            distanceKm = distances[i],
            kmPerKwh = kmPerKwhArr[i],
            kwhPer100Km = kwhPer100Arr[i],
            costPerKm = costPerKmArr[i],
            chargesInSpan = spanCounts[i]
        )
    }.reversed().toMutableList()

    noOdometer.sortedByDescending { it.date }.forEach { log ->
        val entry = EvChargeEfficiency(log = log, distanceKm = null, kmPerKwh = null, kwhPer100Km = null, costPerKm = null)
        val at = resultAsc.indexOfFirst { it.log.date <= log.date }
        if (at < 0) resultAsc.add(entry) else resultAsc.add(at, entry)
    }

    return resultAsc
}
