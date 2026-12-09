package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.domain.fuel.computeFuelEconomy
import com.carcoststats.app.domain.fuel.fuelEntryWarnings
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.data.model.matchesQuery
import com.carcoststats.app.data.reminders.nextDueAfterDone
import com.carcoststats.app.data.reminders.reminderStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoreCalculationsTest {

    private val today = LocalDate.parse("2026-11-28")

    private fun fuel(id: Long, date: String, odo: Int, liters: Double, cost: Double, full: Boolean = true) =
        FuelLog(id = id, date = date, odometerKm = odo, liters = liters, totalCost = cost, isFullTank = full)

    // ---- EMI / loan maths ----

    @Test
    fun emiMatchesStandardFormula() {
        val p = CarProfile(loanPrincipal = 1_000_000.0, annualInterestRate = 9.0, emiMonthsTotal = 60)
        assertEquals(20758.0, p.effectiveMonthlyEmi, 1.0)
    }

    @Test
    fun loanIsFullyRepaidAfterLastEmi() {
        val p = CarProfile(loanPrincipal = 1_000_000.0, annualInterestRate = 9.0, emiMonthsTotal = 60, emiMonthsPaid = 60)
        assertEquals(0.0, p.calculateRemainingLoanBalance(), 5.0)
        assertEquals(245_500.0, p.calculateEmiInterestPaid(), 50.0)
    }

    @Test
    fun zeroInterestLoanSplitsEvenly() {
        val p = CarProfile(loanPrincipal = 120_000.0, annualInterestRate = 0.0, emiMonthsTotal = 12, emiMonthsPaid = 3)
        assertEquals(10_000.0, p.effectiveMonthlyEmi, 0.001)
        assertEquals(90_000.0, p.calculateRemainingLoanBalance(), 0.001)
        assertEquals(0.0, p.calculateEmiInterestPaid(), 0.001)
    }

    @Test
    fun explicitEmiOverridesComputed() {
        val p = CarProfile(loanPrincipal = 500_000.0, annualInterestRate = 8.0, emiMonthsTotal = 36, monthlyEmi = 17_000.0)
        assertEquals(17_000.0, p.effectiveMonthlyEmi, 0.001)
    }

    // ---- Fuel economy ----

    @Test
    fun tankToTankEconomy() {
        val logs = listOf(
            fuel(1, "2026-01-01", 1000, 40.0, 4000.0),
            fuel(2, "2026-01-10", 1400, 40.0, 4000.0)
        )
        val result = computeFuelEconomy(logs)
        // Newest full tank awaits the next full tank; the starting full tank shows the span's mileage.
        assertNull(result.first().economyKmPerLiter)
        assertEquals(10.0, result.last().economyKmPerLiter!!, 0.001)
    }

    @Test
    fun partialFillsAreCombinedUntilNextFullTank() {
        val logs = listOf(
            fuel(1, "2026-01-01", 1000, 40.0, 4000.0),
            fuel(2, "2026-01-10", 1400, 40.0, 4000.0),
            fuel(3, "2026-01-15", 1500, 20.0, 2000.0, full = false),
            fuel(4, "2026-01-20", 1800, 30.0, 3000.0)
        )
        val result = computeFuelEconomy(logs)
        val fill4 = result.first { it.log.id == 4L }
        val fill3 = result.first { it.log.id == 3L }
        val fill2 = result.first { it.log.id == 2L }
        assertNull(fill4.economyKmPerLiter)
        assertEquals(8.0, fill3.economyKmPerLiter!!, 0.001)
        assertEquals(2, fill3.fillsInSpan)
        assertEquals(8.0, fill2.economyKmPerLiter!!, 0.001)
        assertEquals(2, fill2.fillsInSpan)
    }

    // ---- Fuel sanity checks ----

    @Test
    fun cleanEntryHasNoWarnings() {
        val others = listOf(fuel(1, "2026-01-01", 1000, 40.0, 4000.0))
        val w = fuelEntryWarnings(others, "2026-02-01", 1400, 40.0, 4000.0, true, 100.0, today)
        assertTrue(w.toString(), w.isEmpty())
    }

    @Test
    fun lowerOdometerIsFlagged() {
        val others = listOf(fuel(1, "2026-01-01", 1000, 40.0, 4000.0))
        val w = fuelEntryWarnings(others, "2026-02-01", 900, 40.0, 4000.0, true, 100.0, today)
        assertTrue(w.any { it.contains("lower") })
    }

    @Test
    fun futureDateAndImplausibleEconomyAreFlagged() {
        val others = listOf(fuel(1, "2026-01-01", 1000, 40.0, 4000.0))
        val w = fuelEntryWarnings(others, "2027-01-01", 6000, 40.0, 4000.0, true, 100.0, today)
        assertTrue(w.any { it.contains("future") })
        assertTrue(w.any { it.contains("km/L") })
    }

    @Test
    fun oddPricePerLiterIsFlagged() {
        val w = fuelEntryWarnings(emptyList(), "2026-02-01", 1400, 40.0, 40000.0, true, 100.0, today)
        assertTrue(w.any { it.contains("Price/L") })
    }

    // ---- Reminders ----

    @Test
    fun reminderStagesByDate() {
        assertEquals(ReminderStage.WEEK, reminderStage("2026-12-03", 0, 0, today))
        assertEquals(ReminderStage.TOMORROW, reminderStage("2026-11-29", 0, 0, today))
        assertEquals(ReminderStage.TODAY, reminderStage("2026-11-28", 0, 0, today))
        assertEquals(ReminderStage.OVERDUE, reminderStage("2026-11-27", 0, 0, today))
        assertEquals(ReminderStage.NONE, reminderStage("2027-03-01", 0, 0, today))
    }

    @Test
    fun reminderStageUsesMostUrgentTarget() {
        assertEquals(ReminderStage.ODO_SOON, reminderStage("2027-06-01", 10_000, 9_600, today))
        assertEquals(ReminderStage.OVERDUE, reminderStage("2027-06-01", 10_000, 10_050, today))
        assertEquals(ReminderStage.NONE, reminderStage("", 0, 5_000, today))
    }

    @Test
    fun repeatingReminderIsRescheduledFromDoneDate() {
        val item = ReminderItem(title = "Service", repeatEveryMonths = 6, repeatEveryKm = 10_000)
        val next = nextDueAfterDone(item, "2026-11-28", 20_000)
        assertNotNull(next)
        assertEquals("2027-05-28", next!!.first)
        assertEquals(30_000, next.second)
        assertNull(nextDueAfterDone(ReminderItem(title = "PUC"), "2026-11-28", 20_000))
    }

    @Test
    fun kmOnlyRepeatingReminderKeepsATargetWhenOdometerIsUnknown() {
        val item = ReminderItem(title = "Oil", dueOdometerKm = 20_000, repeatEveryKm = 10_000)
        val next = nextDueAfterDone(item, "2026-11-28", 0)
        assertNotNull(next)
        assertEquals(30_000, next!!.second)
    }

    // ---- Filters ----

    @Test
    fun dateRangeFilters() {
        assertTrue(inDateRange("2026-11-01", DateRange.DAYS_30, today))
        assertFalse(inDateRange("2026-09-01", DateRange.DAYS_30, today))
        assertTrue(inDateRange("2026-03-01", DateRange.THIS_YEAR, today))
        assertTrue(inDateRange("2025-12-31", DateRange.LAST_YEAR, today))
        assertTrue(inDateRange("not a date", DateRange.ALL, today))
        assertFalse(inDateRange("not a date", DateRange.THIS_YEAR, today))
    }

    @Test
    fun queryMatchesAnyFieldIgnoringCase() {
        assertTrue(matchesQuery("shell", "HP Pump", "Shell Station"))
        assertFalse(matchesQuery("bp", "HP Pump", "Shell Station"))
        assertTrue(matchesQuery("  ", "anything"))
    }
}
