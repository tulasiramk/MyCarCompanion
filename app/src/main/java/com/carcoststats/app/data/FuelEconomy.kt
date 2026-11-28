package com.carcoststats.app.data

/**
 * Tank-to-tank economy. Input may be in any order; output is newest-first.
 * Partial fills are accumulated until the next full tank, so the figure on a full-tank
 * entry covers every fill since the previous full tank ([FuelLogWithEconomy.fillsInSpan]).
 */
fun computeFuelEconomy(logsDesc: List<FuelLog>): List<FuelLogWithEconomy> {
    if (logsDesc.isEmpty()) return emptyList()
    val asc = logsDesc.sortedWith(compareBy<FuelLog> { it.odometerKm }.thenBy { it.date }.thenBy { it.id })
    val resultAsc = mutableListOf<FuelLogWithEconomy>()

    var lastFullTankOdo: Int? = null
    var accumulatedLiters = 0.0
    var fillsSinceFull = 0

    for (i in asc.indices) {
        val current = asc[i]
        val prevOdo = if (i > 0) asc[i - 1].odometerKm else null
        val deltaSincePrev = prevOdo?.let { (current.odometerKm - it).coerceAtLeast(0) }

        var economy: Double? = null
        var span = 1
        if (lastFullTankOdo == null) {
            if (current.isFullTank) {
                lastFullTankOdo = current.odometerKm
                accumulatedLiters = 0.0
                fillsSinceFull = 0
            }
        } else {
            accumulatedLiters += current.liters
            fillsSinceFull += 1
            if (current.isFullTank && accumulatedLiters > 0.0 && current.odometerKm > lastFullTankOdo) {
                val dist = current.odometerKm - lastFullTankOdo
                economy = dist / accumulatedLiters
                span = fillsSinceFull
                lastFullTankOdo = current.odometerKm
                accumulatedLiters = 0.0
                fillsSinceFull = 0
            }
        }

        resultAsc.add(
            FuelLogWithEconomy(
                log = current,
                distanceSincePreviousKm = deltaSincePrev,
                economyKmPerLiter = economy,
                fillsInSpan = span
            )
        )
    }
    return resultAsc.reversed()
}
