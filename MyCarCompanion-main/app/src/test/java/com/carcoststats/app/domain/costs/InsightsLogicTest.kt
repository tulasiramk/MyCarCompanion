package com.carcoststats.app.domain.costs

import com.carcoststats.app.domain.costs.BudgetLevel
import com.carcoststats.app.domain.costs.BudgetStatus
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.domain.costs.FuelTrendKind
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.domain.costs.SetupStep
import com.carcoststats.app.domain.costs.fuelTrendInsights
import com.carcoststats.app.domain.costs.inPreviousPeriod
import com.carcoststats.app.domain.costs.percentChange
import com.carcoststats.app.domain.costs.projectMonthSpend
import com.carcoststats.app.domain.costs.setupChecklist
import com.carcoststats.app.domain.costs.spentThisMonth
import com.carcoststats.app.domain.costs.typicalMonthlySpend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InsightsLogicTest {
    private val today = LocalDate.parse("2026-12-01")

    @Test fun previousPeriodMatchesEachRangeAndNeverOverlapsTheCurrentOne() {
        assertTrue(inPreviousPeriod("2026-10-20", DateRange.DAYS_30, today))     // 42 days ago
        assertFalse(inPreviousPeriod("2026-11-15", DateRange.DAYS_30, today))    // inside the current 30 days
        assertFalse(inPreviousPeriod("2026-09-20", DateRange.DAYS_30, today))    // older than the previous 30 days
        assertTrue(inPreviousPeriod("2026-07-15", DateRange.MONTHS_3, today))
        assertFalse(inPreviousPeriod("2026-05-15", DateRange.MONTHS_3, today))
        assertFalse(inPreviousPeriod("2026-09-15", DateRange.MONTHS_3, today))
        assertTrue(inPreviousPeriod("2025-03-10", DateRange.THIS_YEAR, today))
        assertFalse(inPreviousPeriod("2025-12-20", DateRange.THIS_YEAR, today))  // later than the same day last year
        assertTrue(inPreviousPeriod("2024-06-01", DateRange.LAST_YEAR, today))
        assertFalse(inPreviousPeriod("2025-06-01", DateRange.LAST_YEAR, today))
        assertFalse(inPreviousPeriod("2025-06-01", DateRange.ALL, today))
        assertFalse(inPreviousPeriod("not a date", DateRange.DAYS_30, today))
    }

    @Test fun percentChangeNeedsSomethingToCompareWith() {
        assertEquals(25.0, percentChange(125.0, 100.0)!!, 0.0001)
        assertEquals(-50.0, percentChange(50.0, 100.0)!!, 0.0001)
        assertNull(percentChange(50.0, 0.0))
    }

    @Test fun typicalMonthIgnoresTheCurrentMonthAndNeedsThreeMonths() {
        fun m(k: String, v: Double) = MonthlyCostSummary(k, v, 0.0, v)
        assertNull(typicalMonthlySpend(listOf(m("2026-12", 9999.0), m("2026-11", 100.0), m("2026-10", 200.0)), today))
        val avg = typicalMonthlySpend(listOf(m("2026-12", 9999.0), m("2026-11", 100.0), m("2026-10", 200.0), m("2026-09", 300.0)), today)!!
        assertEquals(200.0, avg, 0.0001)
        // only the last 6 completed months count
        val many = (1..10).map { m("2026-%02d".format(it), if (it <= 4) 1000.0 else 100.0) }
        assertEquals(100.0, typicalMonthlySpend(many, today)!!, 0.0001)
    }

    @Test fun monthProjectionWaitsForEnoughDays() {
        assertNull(projectMonthSpend(500.0, LocalDate.parse("2026-12-05")))
        assertNull(projectMonthSpend(0.0, LocalDate.parse("2026-12-20")))
        assertEquals(3100.0, projectMonthSpend(1000.0, LocalDate.parse("2026-12-10"))!!, 0.0001)   // 1000/10 * 31
    }

    @Test fun budgetLevelsAndThisMonthSpend() {
        assertEquals(BudgetLevel.OK, BudgetStatus(1000.0, 500.0).level)
        assertEquals(BudgetLevel.NEAR, BudgetStatus(1000.0, 800.0).level)
        assertEquals(BudgetLevel.OVER, BudgetStatus(1000.0, 1000.0).level)
        assertEquals(200.0, BudgetStatus(1000.0, 800.0).remaining, 0.0001)
        val spent = spentThisMonth(listOf("2026-12-01" to 100.0, "2026-12-15" to 50.0, "2026-11-30" to 999.0, "bad" to 5.0), today)
        assertEquals(150.0, spent, 0.0001)
    }

    @Test fun mileageDropIsFlaggedOnlyWhenItIsBigAndWellSupported() {
        val drop = fuelTrendInsights(listOf(12.0, 15.0, 15.2, 14.8, 15.0), emptyList()).single()
        assertEquals(FuelTrendKind.MILEAGE_DOWN, drop.kind)
        assertEquals(20.0, drop.percent, 1.0)
        assertTrue(fuelTrendInsights(listOf(14.5, 15.0, 15.2, 14.8), emptyList()).isEmpty())     // small wobble
        assertTrue(fuelTrendInsights(listOf(8.0, 15.0, 15.0), emptyList()).isEmpty())            // too little history
        assertEquals(FuelTrendKind.MILEAGE_UP, fuelTrendInsights(listOf(18.0, 15.0, 15.0, 15.0), emptyList()).single().kind)
    }

    @Test fun priceChangeIsFlaggedBothWays() {
        val up = fuelTrendInsights(emptyList(), listOf(110.0, 100.0, 100.0, 100.0)).single()
        assertEquals(FuelTrendKind.PRICE_UP, up.kind)
        assertEquals(10.0, up.percent, 0.01)
        assertEquals(FuelTrendKind.PRICE_DOWN, fuelTrendInsights(emptyList(), listOf(90.0, 100.0, 100.0, 100.0)).single().kind)
        assertTrue(fuelTrendInsights(emptyList(), listOf(103.0, 100.0, 100.0, 100.0)).isEmpty())
    }

    @Test fun setupChecklistTracksWhatIsFilledIn() {
        val empty = setupChecklist(CarProfile(), 0, 0, 0, 0, false)
        assertEquals(SetupStep.entries.size, empty.size)
        assertTrue(empty.none { it.done })
        val done = setupChecklist(
            CarProfile(exShowroomPrice = 900000.0, insuranceNextDueDate = "2027-01-01"),
            fuelCount = 2, documentCount = 1, reminderCount = 0, maintenanceCount = 1, backupOn = true
        )
        assertTrue(done.all { it.done })
        val partial = setupChecklist(CarProfile(exShowroomPrice = 1.0), 0, 0, 1, 0, false)
        assertEquals(setOf(SetupStep.PURCHASE, SetupStep.REMINDERS), partial.filter { it.done }.map { it.step }.toSet())
    }
}
