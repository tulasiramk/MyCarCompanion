package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DashboardStats
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelLogWithEconomy
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.model.ReminderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WidgetSummaryTest {

    private fun sampleState(fuelType: FuelType = FuelType.PETROL): CarCostDataState {
        val cat = MaintenanceCategory(id = 1, key = "GENERAL_SERVICE", name = "Periodic service", defaultIntervalKm = 10000, defaultIntervalMonths = 12)
        return CarCostDataState(
            hasVehicles = true,
            carProfile = CarProfile(id = 1, name = "Creta", make = "Hyundai", fuelType = fuelType, currencySymbol = "₹"),
            stats = DashboardStats(currentOdometerKm = 15200),
            fuelLogs = listOf(
                FuelLogWithEconomy(
                    log = FuelLog(id = 1, date = "2026-05-05", odometerKm = 15200, liters = 30.0, totalCost = 3000.0),
                    distanceSincePreviousKm = 400,
                    economyKmPerLiter = 13.3
                ),
                FuelLogWithEconomy(
                    log = FuelLog(id = 2, date = "2026-04-05", odometerKm = 14800, liters = 30.0, totalCost = 3000.0),
                    distanceSincePreviousKm = null,
                    economyKmPerLiter = null
                )
            ),
            expenseLogs = listOf(
                ExpenseLog(id = 1, date = "2026-05-10", odometerKm = 15200, category = ExpenseCategory.TOLL, title = "Toll", cost = 500.0)
            ),
            maintenanceCategories = listOf(cat),
            maintenanceRecords = listOf(MaintenanceRecord(id = 1, vehicleId = 1, categoryId = 1, date = "2026-01-01", odometerKm = 10000)),
            reminders = listOf(ReminderItem(id = 1, title = "Insurance", dueDate = "2026-08-01"))
        )
    }

    @Test
    fun unlockedWidgetShowsSpendBudgetProgressAndNextService() {
        val data = WidgetSummaryBuilder.build(
            state = sampleState(),
            monthlyBudget = 7000.0,
            locked = false,
            today = LocalDate.parse("2026-05-15")
        )
        assertFalse(data.locked)
        assertEquals("Creta", data.carName)
        assertEquals("Hyundai", data.make)
        assertTrue(data.odometerText.contains("15"))
        assertTrue(data.monthSpendText.contains("3,500"))
        assertTrue(data.monthSpendText.contains("7,000"))
        assertEquals(50, data.budgetProgressPercent)
        assertTrue(data.nextDueText.contains("Periodic service"))
    }

    @Test
    fun lockedWidgetHidesAllAmountsOdometerAndReminders() {
        val data = WidgetSummaryBuilder.build(
            state = sampleState(),
            monthlyBudget = 7000.0,
            locked = true,
            today = LocalDate.parse("2026-05-15")
        )
        assertTrue(data.locked)
        assertEquals("Creta", data.carName)
        assertEquals("", data.odometerText)
        assertEquals("", data.monthSpendText)
        assertNull(data.budgetProgressPercent)
        assertEquals("", data.nextDueText)
        assertEquals("Creta", data.compactSummary)
    }

    @Test
    fun evFlagIsExposedAndNoBudgetOmitsProgressBar() {
        val data = WidgetSummaryBuilder.build(
            state = sampleState(FuelType.EV),
            monthlyBudget = 0.0,
            locked = false,
            today = LocalDate.parse("2026-05-15")
        )
        assertTrue(data.isElectric)
        assertNull(data.budgetProgressPercent)
        assertTrue(data.monthSpendText.startsWith("This month:"))
    }
}
