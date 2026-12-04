package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EntryValidationTest {
    private val today = LocalDate.parse("2026-05-15")

    @Test
    fun warnsWhenOdometerIsLowerOrAbsurdlyHigherThanPrevious() {
        val others = listOf(FuelLog(id = 1, date = "2026-05-01", odometerKm = 10000, liters = 30.0, totalCost = 3000.0))

        // Lower odometer
        val lower = validateFuelEntryInline(
            others = others,
            date = "2026-05-10",
            odometerKm = 9800,
            quantity = 30.0,
            totalCost = 3000.0,
            avgPricePerUnit = 100.0,
            avgKmPerDay = 40.0,
            today = today
        )
        assertNotNull(lower.odometerWarning)
        assertTrue(lower.odometerWarning!!.contains("lower"))

        // Absurdly higher: 9 days * 40 km/day * 3 = 1080 km (max threshold 1500 km), +6000 km triggers warning
        val absurd = validateFuelEntryInline(
            others = others,
            date = "2026-05-10",
            odometerKm = 16000,
            quantity = 30.0,
            totalCost = 3000.0,
            avgPricePerUnit = 100.0,
            avgKmPerDay = 40.0,
            today = today
        )
        assertNotNull(absurd.odometerWarning)
        assertTrue(absurd.odometerWarning!!.contains("higher"))

        // Normal jump: +350 km in 9 days -> no warning
        val normal = validateFuelEntryInline(
            others = others,
            date = "2026-05-10",
            odometerKm = 10350,
            quantity = 30.0,
            totalCost = 3000.0,
            avgPricePerUnit = 100.0,
            avgKmPerDay = 40.0,
            today = today
        )
        assertNull(normal.odometerWarning)
    }

    @Test
    fun warnsOnFutureDateExtremeUnitPriceAndDuplicateFuelEntry() {
        val others = listOf(FuelLog(id = 1, date = "2026-05-10", odometerKm = 12000, liters = 40.0, totalCost = 400.0, isKwh = true))

        val future = validateFuelEntryInline(
            others = others,
            date = "2026-05-20",
            odometerKm = 12300,
            quantity = 40.0,
            totalCost = 400.0,
            avgPricePerUnit = 10.0,
            fuelType = FuelType.EV,
            today = today
        )
        assertNotNull(future.dateWarning)

        val badPrice = validateFuelEntryInline(
            others = others,
            date = "2026-05-12",
            odometerKm = 12300,
            quantity = 40.0,
            totalCost = 1000.0, // 25/kWh vs avg 10/kWh
            avgPricePerUnit = 10.0,
            fuelType = FuelType.EV,
            today = today
        )
        assertNotNull(badPrice.priceWarning)
        assertTrue(badPrice.priceWarning!!.contains("Price/kWh"))

        val dup = validateFuelEntryInline(
            others = others,
            date = "2026-05-10",
            odometerKm = 12000,
            quantity = 40.0,
            totalCost = 400.0,
            avgPricePerUnit = 10.0,
            fuelType = FuelType.EV,
            today = today
        )
        assertNotNull(dup.duplicateWarning)
        assertFalse(dup.all().isEmpty())
    }

    @Test
    fun expenseInlineValidationDetectsDuplicateFutureDateAndOdometerAnomaly() {
        val others = listOf(
            ExpenseLog(id = 1, date = "2026-05-05", odometerKm = 12000, category = ExpenseCategory.SERVICE, title = "Service", cost = 4500.0)
        )
        val dup = validateExpenseEntryInline(
            others = others,
            date = "2026-05-05",
            odometerKm = 12000,
            totalBillAmount = 4500.0,
            avgKmPerDay = 30.0,
            today = today
        )
        assertNotNull(dup.duplicateWarning)
        assertNull(dup.dateWarning)
        assertNull(dup.odometerWarning)

        val bad = validateExpenseEntryInline(
            others = others,
            date = "2026-05-25",
            odometerKm = 11500,
            totalBillAmount = 1200.0,
            avgKmPerDay = 30.0,
            today = today
        )
        assertNotNull(bad.dateWarning)
        assertNotNull(bad.odometerWarning)
    }
}
