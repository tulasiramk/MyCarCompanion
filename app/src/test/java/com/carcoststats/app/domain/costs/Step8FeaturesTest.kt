package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.platform.work.ReminderNotifier
import com.carcoststats.app.ui.common.maskAmount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Step8FeaturesTest {

    @Test
    fun computeCategoryBudgetsFiltersMonthAndDetectsOverBudget() {
        val expenses = listOf(
            ExpenseLog(id = 1, date = "2026-10-05", odometerKm = 100, category = ExpenseCategory.SERVICE, title = "Oil", cost = 3500.0),
            ExpenseLog(id = 2, date = "2026-10-12", odometerKm = 200, category = ExpenseCategory.TOLL, title = "Highway", cost = 400.0),
            ExpenseLog(id = 3, date = "2026-09-25", odometerKm = 50, category = ExpenseCategory.SERVICE, title = "Old", cost = 2000.0)
        )
        val budgets = mapOf(
            ExpenseCategory.SERVICE to 3000.0,
            ExpenseCategory.TOLL to 1000.0,
            ExpenseCategory.PARKING to 0.0
        )

        val statuses = computeCategoryBudgets(expenses, budgets, "2026-10")
        assertEquals(2, statuses.size)
        assertEquals(ExpenseCategory.SERVICE, statuses[0].category)
        assertEquals(3500.0, statuses[0].spent, 0.001)
        assertTrue(statuses[0].overBudget)
        assertEquals(ExpenseCategory.TOLL, statuses[1].category)
        assertEquals(0.4f, statuses[1].fraction, 0.001f)
        assertFalse(statuses[1].overBudget)
    }

    @Test
    fun computeAllVehiclesTotalsSumsAcrossVehicles() {
        val totals = computeAllVehiclesTotals(
            vehicleCount = 2,
            fuelCosts = listOf(5000.0, 3200.0),
            expenseCosts = listOf(1500.0, 800.0),
            distancesKm = listOf(1200, 900)
        )
        assertEquals(2, totals.vehicleCount)
        assertEquals(8200.0, totals.totalFuelCost, 0.001)
        assertEquals(2300.0, totals.totalExpenseCost, 0.001)
        assertEquals(10500.0, totals.totalSpend, 0.001)
        assertEquals(2100, totals.totalDistanceKm)
    }

    @Test
    fun maskAmountHidesOnlyWhenEnabled() {
        assertEquals("₹12,345", maskAmount("₹12,345", hidden = false))
        assertEquals("••••", maskAmount("₹12,345", hidden = true))
    }

    @Test
    fun reminderNotificationChannelsSeparateUrgentFromRoutine() {
        assertEquals(ReminderNotifier.CHANNEL_URGENT_ID, ReminderNotifier.channelIdForStage(ReminderStage.OVERDUE))
        assertEquals(ReminderNotifier.CHANNEL_URGENT_ID, ReminderNotifier.channelIdForStage(ReminderStage.TODAY))
        assertEquals(ReminderNotifier.CHANNEL_ID, ReminderNotifier.channelIdForStage(ReminderStage.TOMORROW))
        assertEquals(ReminderNotifier.CHANNEL_ID, ReminderNotifier.channelIdForStage(ReminderStage.WEEK))
        assertEquals(ReminderNotifier.CHANNEL_ID, ReminderNotifier.channelIdForStage(ReminderStage.ODO_SOON))
    }
}
