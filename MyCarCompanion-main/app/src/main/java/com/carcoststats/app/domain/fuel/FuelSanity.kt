package com.carcoststats.app.domain.fuel

import java.time.LocalDate
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.model.formatEconomy

fun isValidIsoDate(text: String): Boolean =
    text.length == 10 && runCatching { LocalDate.parse(text) }.isSuccess

/**
 * Soft warnings for a fuel or charging entry that is probably a typo. The caller lets the user save anyway.
 * [others] are all other logs of the vehicle (the entry being edited excluded).
 */
fun fuelEntryWarnings(
    others: List<FuelLog>,
    date: String,
    odometerKm: Int,
    liters: Double,
    totalCost: Double,
    isFullTank: Boolean,
    avgPricePerLiter: Double,
    today: LocalDate = LocalDate.now(),
    fuelType: FuelType = DisplayUnits.fuelType,
    batteryStartPercent: Int? = null,
    batteryEndPercent: Int? = null
): List<String> {
    val out = mutableListOf<String>()
    val byOrder = compareBy<FuelLog>({ it.date }, { it.odometerKm })
    val isEv = fuelType.isElectric

    if (isValidIsoDate(date) && LocalDate.parse(date).isAfter(today)) {
        out.add("This date is in the future.")
    }

    val prev = others.filter { it.date <= date }.maxWithOrNull(byOrder)
    val next = others.filter { it.date > date }.minWithOrNull(byOrder)
    if (prev != null && odometerKm < prev.odometerKm) {
        out.add("Odometer ($odometerKm km) is lower than your previous entry (${prev.odometerKm} km).")
    }
    if (next != null && odometerKm > next.odometerKm) {
        out.add("Odometer ($odometerKm km) is higher than a later entry (${next.odometerKm} km).")
    }

    if (isEv) {
        if (liters > 200.0) {
            out.add("${"%.1f".format(liters)} kWh is an unusually large charge.")
        }
    } else {
        if (liters > 150.0) {
            out.add("${"%.1f".format(liters)} L is an unusually large fill.")
        }
    }

    if (liters > 0.0 && avgPricePerLiter > 0.0) {
        val ppl = totalCost / liters
        if (ppl < avgPricePerLiter * 0.5 || ppl > avgPricePerLiter * 2.0) {
            out.add("Price/${fuelType.quantityUnit} ${"%.2f".format(ppl)} is far from your average ${"%.2f".format(avgPricePerLiter)}.")
        }
    }

    if (batteryStartPercent != null && batteryStartPercent !in 0..100) {
        out.add("Battery start % should be between 0 and 100.")
    }
    if (batteryEndPercent != null && batteryEndPercent !in 0..100) {
        out.add("Battery end % should be between 0 and 100.")
    }
    if (batteryStartPercent != null && batteryEndPercent != null && batteryEndPercent < batteryStartPercent) {
        out.add("Battery end % ($batteryEndPercent%) is lower than start % ($batteryStartPercent%).")
    }

    val fullNow = isFullTank || batteryEndPercent == 100
    if (fullNow && prev != null && isFullCharge(prev) && odometerKm > prev.odometerKm && liters > 0.0) {
        val e = (odometerKm - prev.odometerKm) / liters
        val bad = if (isEv) (e < 1.5 || e > 15.0) else (e < 3.0 || e > 40.0)
        if (bad) {
            out.add("That works out to ${formatEconomy(e, fuelType = fuelType)}, which looks like a typo.")
        }
    }
    return out
}
