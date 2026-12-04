package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.domain.fuel.MonthlyFuel
import com.carcoststats.app.domain.fuel.PricePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChartPrepTest {

    @Test
    fun indexMappingClampsSafelyAcrossEdgeCases() {
        assertEquals(0, chartIndexForX(-10f, 100f, 5))
        assertEquals(2, chartIndexForX(50f, 100f, 5))
        assertEquals(4, chartIndexForX(150f, 100f, 5))
        assertEquals(0, chartIndexForX(50f, 100f, 1))
        assertEquals(0, chartIndexForX(50f, 0f, 5))

        assertEquals(0, barIndexForX(5f, 100f, 4))
        assertEquals(2, barIndexForX(60f, 100f, 4))
        assertEquals(3, barIndexForX(100f, 100f, 4))
        assertEquals(0, barIndexForX(10f, 100f, 1))
    }

    @Test
    fun normalizedYFractionHandlesFlatAndRange() {
        assertEquals(0.5f, normalizedYFraction(10.0, 10.0, 10.0), 0.001f)
        assertEquals(0.9f, normalizedYFraction(10.0, 10.0, 20.0), 0.001f)
        assertEquals(0.1f, normalizedYFraction(20.0, 10.0, 20.0), 0.001f)
        assertEquals(0.5f, normalizedYFraction(15.0, 10.0, 20.0), 0.001f)
    }

    @Test
    fun donutArcsAndHitTestResolveSlices() {
        val arcs = buildDonutArcs(listOf("Fuel" to 300.0, "Service" to 100.0))
        assertEquals(2, arcs.size)
        assertEquals(75, arcs[0].percent)
        assertEquals(270f, arcs[0].sweepAngle, 0.01f)
        assertEquals(25, arcs[1].percent)
        assertEquals(90f, arcs[1].sweepAngle, 0.01f)

        // Top-right quadrant (deg ~ 45) -> Fuel; top-left quadrant (deg ~ 315) -> Service
        assertEquals("Fuel", hitTestDonutArc(10f, -10f, arcs))
        assertEquals("Service", hitTestDonutArc(-10f, -10f, arcs))
        assertTrue(buildDonutArcs(emptyList()).isEmpty())
    }

    @Test
    fun yearOverYearComparisonMatchesSamePeriodLastYear() {
        val today = LocalDate.parse("2026-03-15")
        val fuels = listOf(
            FuelLog(date = "2025-01-10", odometerKm = 1000, liters = 20.0, totalCost = 2000.0),
            FuelLog(date = "2025-05-10", odometerKm = 2000, liters = 20.0, totalCost = 9000.0), // outside Jan..Mar 15 2025
            FuelLog(date = "2026-02-10", odometerKm = 3000, liters = 30.0, totalCost = 3000.0)
        )
        val expenses = listOf(
            ExpenseLog(date = "2025-02-01", odometerKm = 1100, category = ExpenseCategory.TOLL, title = "Toll", cost = 500.0),
            ExpenseLog(date = "2026-03-01", odometerKm = 3100, category = ExpenseCategory.SERVICE, title = "Service", cost = 750.0)
        )
        val yoy = prepareYearOverYearComparison(fuels, expenses, DateRange.THIS_YEAR, today)
        assertEquals(3750.0, yoy.currentTotal, 0.01)
        assertEquals(2500.0, yoy.previousTotal, 0.01)
        assertEquals(50.0, yoy.deltaPercent!!, 0.01)
        assertEquals(3, yoy.buckets.size) // Jan, Feb, Mar
    }

    @Test
    fun monthlyFuelYoYPairsMatchingPriorYearMonth() {
        val logs = listOf(
            FuelLog(date = "2025-02-10", odometerKm = 1000, liters = 20.0, totalCost = 1800.0),
            FuelLog(date = "2026-02-12", odometerKm = 2000, liters = 25.0, totalCost = 2500.0)
        )
        val visible = listOf(MonthlyFuel("2026-02", 2500.0, 25.0, 1))
        val buckets = prepareMonthlyFuelYoY(logs, visible)
        assertEquals(1, buckets.size)
        assertEquals(2500.0, buckets[0].currentAmount, 0.01)
        assertEquals(1800.0, buckets[0].previousAmount, 0.01)
    }

    @Test
    fun talkBackDescriptionsSummarizeCharts() {
        val mDesc = describeMonthlySpendChart(listOf(MonthlyCostSummary("2026-02", 2000.0, 500.0, 2500.0)), "₹2,500", "₹2,500")
        assertTrue(mDesc.contains("1 months") && mDesc.contains("₹2,500"))

        val fDesc = describeMonthlyFuelChart(listOf(MonthlyFuel("2026-02", 1000.0, 50.0, 2)), isElectric = true, "₹1,000")
        assertTrue(fDesc.contains("charging"))

        val pDesc = describePriceChart(listOf(PricePoint("2026-02-01", 10.0)), isElectric = true, "₹10.00", "₹10.00", "₹10.00")
        assertTrue(pDesc.contains("charging rate"))

        val eDesc = describeEconomyChart(3, isElectric = true, "5.5 km/kWh", "6.5 km/kWh", "6.0 km/kWh")
        assertTrue(eDesc.contains("Efficiency"))

        val dDesc = describeCategoryDonut("This Year", buildDonutArcs(listOf("Fuel" to 60.0, "Service" to 40.0)), "₹100")
        assertTrue(dDesc.contains("Fuel 60%"))
        assertNull(hitTestDonutArc(0f, 0f, emptyList()))
    }
}
