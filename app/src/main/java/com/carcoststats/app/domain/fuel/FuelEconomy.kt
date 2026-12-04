package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelLogWithEconomy

/**
 * Tank-to-tank economy. Input may be in any order; output is newest-first.
 *
 * When a closing full tank is logged, the span's average economy (distance / accumulated litres
 * since the previous full tank) is assigned to the starting full tank and every partial fill
 * in that span. The newest full tank awaits the next full tank before showing mileage.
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
        val startIdx = lastFullTankIdx
        if (startIdx == null) {
            if (current.isFullTank) {
                lastFullTankIdx = i
                accumulatedLiters = 0.0
                fillsSinceFull = 0
            }
        } else {
            accumulatedLiters += current.liters
            fillsSinceFull += 1
            if (current.isFullTank) {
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
