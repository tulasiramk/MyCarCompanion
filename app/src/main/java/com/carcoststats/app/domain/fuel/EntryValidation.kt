package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

data class EntryInlineWarnings(
    val odometerWarning: String? = null,
    val dateWarning: String? = null,
    val priceWarning: String? = null,
    val duplicateWarning: String? = null
) {
    val hasWarnings: Boolean
        get() = odometerWarning != null || dateWarning != null || priceWarning != null || duplicateWarning != null

    fun all(): List<String> = listOfNotNull(odometerWarning, dateWarning, priceWarning, duplicateWarning)
}

private fun checkOdometerJump(
    odometerKm: Int,
    entryDate: String,
    prevOdometerKm: Int?,
    prevDateStr: String?,
    avgKmPerDay: Double?
): String? {
    if (odometerKm <= 0 || prevOdometerKm == null) return null
    if (odometerKm < prevOdometerKm) {
        return "Odometer ($odometerKm km) is lower than previous entry ($prevOdometerKm km)."
    }
    val deltaKm = odometerKm - prevOdometerKm
    val days = if (prevDateStr != null && isValidIsoDate(entryDate) && isValidIsoDate(prevDateStr)) {
        ChronoUnit.DAYS.between(LocalDate.parse(prevDateStr), LocalDate.parse(entryDate)).coerceAtLeast(1L)
    } else {
        1L
    }
    val dailyRate = (avgKmPerDay ?: 80.0).coerceAtLeast(10.0)
    val maxExpected = maxOf(dailyRate * days * 3.0, 1500.0)
    if (deltaKm > maxExpected) {
        return "Odometer jump (+$deltaKm km in $days day(s)) is much higher than your ~${dailyRate.toInt()} km/day average."
    }
    return null
}

/**
 * Live non-blocking inline warnings for fuel/charge add & edit forms.
 */
fun validateFuelEntryInline(
    others: List<FuelLog>,
    date: String,
    odometerKm: Int?,
    quantity: Double?,
    totalCost: Double?,
    avgPricePerUnit: Double,
    avgKmPerDay: Double? = null,
    fuelType: FuelType = DisplayUnits.fuelType,
    today: LocalDate = LocalDate.now()
): EntryInlineWarnings {
    val cleanDate = date.trim()
    val dateWarning = if (isValidIsoDate(cleanDate) && LocalDate.parse(cleanDate).isAfter(today)) {
        "This date is in the future."
    } else null

    val byOrder = compareBy<FuelLog>({ it.date }, { it.odometerKm })
    val prev = if (isValidIsoDate(cleanDate)) {
        others.filter { it.odometerKm > 0 && it.date <= cleanDate }.maxWithOrNull(byOrder)
    } else {
        others.filter { it.odometerKm > 0 }.maxWithOrNull(byOrder)
    }

    val odoWarning = if (odometerKm != null && odometerKm > 0) {
        val next = if (isValidIsoDate(cleanDate)) {
            others.filter { it.odometerKm > 0 && it.date > cleanDate }.minWithOrNull(byOrder)
        } else null
        checkOdometerJump(odometerKm, cleanDate, prev?.odometerKm, prev?.date, avgKmPerDay)
            ?: if (next != null && odometerKm > next.odometerKm) {
                "Odometer ($odometerKm km) is higher than a later entry (${next.odometerKm} km)."
            } else null
    } else null

    val priceWarning = if (quantity != null && quantity > 0.0 && totalCost != null && totalCost > 0.0 && avgPricePerUnit > 0.0) {
        val unitPrice = totalCost / quantity
        if (unitPrice < avgPricePerUnit * 0.6 || unitPrice > avgPricePerUnit * 1.6) {
            "Price/${fuelType.quantityUnit} (${String.format(Locale.US, "%.2f", unitPrice)}) is far from your average (${String.format(Locale.US, "%.2f", avgPricePerUnit)})."
        } else null
    } else null

    val duplicateWarning = if (isValidIsoDate(cleanDate) && odometerKm != null && odometerKm > 0 && totalCost != null && totalCost > 0.0) {
        val isDup = others.any {
            it.date == cleanDate && it.odometerKm == odometerKm && abs(it.totalCost - totalCost) < 0.01
        }
        if (isDup) "A ${fuelType.fillName.lowercase()} with the same date, odometer, and amount already exists." else null
    } else null

    return EntryInlineWarnings(
        odometerWarning = odoWarning,
        dateWarning = dateWarning,
        priceWarning = priceWarning,
        duplicateWarning = duplicateWarning
    )
}

/**
 * Live non-blocking inline warnings for expense add & edit forms.
 */
fun validateExpenseEntryInline(
    others: List<ExpenseLog>,
    date: String,
    odometerKm: Int?,
    totalBillAmount: Double?,
    avgKmPerDay: Double? = null,
    today: LocalDate = LocalDate.now()
): EntryInlineWarnings {
    val cleanDate = date.trim()
    val dateWarning = if (isValidIsoDate(cleanDate) && LocalDate.parse(cleanDate).isAfter(today)) {
        "This date is in the future."
    } else null

    val byOrder = compareBy<ExpenseLog>({ it.date }, { it.odometerKm })
    val prev = if (isValidIsoDate(cleanDate)) {
        others.filter { it.odometerKm > 0 && it.date <= cleanDate }.maxWithOrNull(byOrder)
    } else {
        others.filter { it.odometerKm > 0 }.maxWithOrNull(byOrder)
    }

    val odoWarning = if (odometerKm != null && odometerKm > 0) {
        checkOdometerJump(odometerKm, cleanDate, prev?.odometerKm, prev?.date, avgKmPerDay)
    } else null

    val duplicateWarning = if (isValidIsoDate(cleanDate) && odometerKm != null && odometerKm > 0 && totalBillAmount != null && totalBillAmount > 0.0) {
        val isDup = others.any {
            it.date == cleanDate && it.odometerKm == odometerKm && abs(it.billAmount - totalBillAmount) < 0.01
        }
        if (isDup) "An expense with the same date, odometer, and amount already exists." else null
    } else null

    return EntryInlineWarnings(
        odometerWarning = odoWarning,
        dateWarning = dateWarning,
        duplicateWarning = duplicateWarning
    )
}
