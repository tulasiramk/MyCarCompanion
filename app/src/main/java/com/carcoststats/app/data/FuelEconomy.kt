package com.carcoststats.app.data

/**
 * Tank-to-tank economy. Input may be in any order; output is newest-first.
 * Partial fills are accumulated until the next full tank, so the figure on a full-tank
 * entry covers every fill since the previous full tank ([FuelLogWithEconomy.fillsInSpan]).
 */
fun computeFuelEconomy(logsDesc: List<FuelLog>): List<FuelLogWithEconomy> {
    if (logsDesc.isEmpty()) return emptyList()
    // A fill-up with no odometer reading (0) cannot be placed on the distance timeline. Treating the
    // 0 as a real reading would produce absurd km/L, so such entries are listed without economy.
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
