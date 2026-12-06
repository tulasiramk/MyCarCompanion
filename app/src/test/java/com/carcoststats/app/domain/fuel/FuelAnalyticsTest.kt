package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.domain.fuel.computeFuelEconomy
import com.carcoststats.app.domain.fuel.fillsWithoutOdometer
import com.carcoststats.app.domain.fuel.fuelCostPerKm
import com.carcoststats.app.domain.fuel.fuelSpans
import com.carcoststats.app.domain.fuel.monthlyFuelSpend
import com.carcoststats.app.domain.fuel.priceTrend
import com.carcoststats.app.domain.fuel.vehicleFuelSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FuelAnalyticsTest {
    private var nextId = 1L
    private fun f(date: String, odo: Int, liters: Double, cost: Double, full: Boolean = true) =
        FuelLog(id = nextId++, date = date, odometerKm = odo, liters = liters, totalCost = cost, isFullTank = full)

    @Test fun costPerKmOverFullTankSpans() {
        val logs = listOf(f("2026-01-01", 1000, 30.0, 3000.0), f("2026-01-15", 1400, 40.0, 4000.0), f("2026-02-01", 1800, 40.0, 4400.0))
        // 800 km, fuel after first fill = 8400
        assertEquals(10.5, fuelCostPerKm(logs)!!, 0.001)
    }

    @Test fun skippedFillUpsAreNotMeasuredAcrossTheGap() {
        val logs = listOf(
            f("2026-01-01", 1000, 30.0, 3000.0),
            f("2026-01-10", 1400, 40.0, 4000.0),
            f("2026-02-20", 3000, 50.0, 5000.0).copy(missedBefore = true),
            f("2026-03-01", 3500, 50.0, 5000.0)
        )
        // spans: 1000-1400 and 3000-3500 only; the unlogged 1400-3000 stretch is ignored
        assertEquals(listOf(1000 to 1400, 3000 to 3500), fuelSpans(logs).map { it.startOdo to it.endOdo })
        assertEquals(10.0, fuelCostPerKm(logs)!!, 0.001)
        val econ = computeFuelEconomy(logs.sortedByDescending { it.odometerKm })
        assertNull(econ.first { it.log.odometerKm == 1400 }.economyKmPerLiter)
        assertEquals(10.0, econ.first { it.log.odometerKm == 3000 }.economyKmPerLiter!!, 0.001)
    }

    @Test fun partialFillsAreFoldedIntoTheirSpan() {
        val logs = listOf(
            f("2026-01-01", 1000, 30.0, 3000.0),
            f("2026-01-10", 1200, 10.0, 1000.0, full = false),
            f("2026-01-20", 1400, 20.0, 2000.0)
        )
        val spans = fuelSpans(logs)
        assertEquals(1, spans.size)
        assertEquals(30.0, spans[0].liters, 0.001)
        assertEquals(3000.0, spans[0].cost, 0.001)
        assertEquals(2, spans[0].fills)
        assertEquals(400 / 30.0, spans[0].kmPerLiter, 0.001)
    }

    @Test fun spanAgreesWithPerEntryEconomy() {
        val logs = listOf(f("2026-01-01", 1000, 30.0, 3000.0), f("2026-01-15", 1400, 40.0, 4000.0))
        val economy = computeFuelEconomy(logs).last().economyKmPerLiter!!
        assertEquals(economy, fuelSpans(logs)[0].kmPerLiter, 0.0001)
    }

    @Test fun noSpanMeansNoCostPerKm() {
        assertNull(fuelCostPerKm(listOf(f("2026-01-01", 1000, 30.0, 3000.0))))
        assertNull(fuelCostPerKm(emptyList()))
    }

    @Test fun missingOdometerNeverProducesNonsenseMileage() {
        val logs = listOf(f("2026-01-01", 0, 30.0, 3000.0), f("2026-01-15", 1400, 40.0, 4000.0), f("2026-02-01", 1800, 40.0, 4400.0))
        val economy = computeFuelEconomy(logs)
        assertEquals(3, economy.size)                       // still listed
        assertNull(economy.first { it.log.odometerKm == 0 }.economyKmPerLiter)
        // 1400 is the first usable full tank, so 1400 -> 1800 puts 10.0 km/L on 1400; 1800 awaits next full tank
        assertEquals(10.0, economy.first { it.log.odometerKm == 1400 }.economyKmPerLiter!!, 0.001)
        assertNull(economy.first { it.log.odometerKm == 1800 }.economyKmPerLiter)
        assertEquals(1, fillsWithoutOdometer(logs))
    }

    @Test fun nonAdvancingOdometerSpanIsSkipped() {
        val logs = listOf(f("2026-01-01", 1000, 30.0, 3000.0), f("2026-01-10", 1000, 30.0, 3000.0), f("2026-01-20", 1500, 30.0, 3000.0))
        val spans = fuelSpans(logs)
        assertEquals(1, spans.size)
        assertEquals(500, spans[0].distanceKm)
    }

    @Test fun monthlyFuelGroupsAndSortsByMonth() {
        val logs = listOf(f("2026-02-03", 1, 10.0, 1000.0), f("2026-01-05", 1, 20.0, 2000.0), f("2026-01-20", 1, 10.0, 1100.0), f("bad", 1, 1.0, 1.0))
        val months = monthlyFuelSpend(logs)
        assertEquals(listOf("2026-01", "2026-02"), months.map { it.month })
        assertEquals(3100.0, months[0].cost, 0.001)
        assertEquals(2, months[0].fills)
        assertEquals(30.0, months[0].liters, 0.001)
    }

    @Test fun priceTrendSkipsIncompleteEntriesAndSortsByDate() {
        val logs = listOf(f("2026-02-01", 1, 10.0, 1100.0), f("2026-01-01", 1, 10.0, 1000.0), f("2026-01-05", 1, 0.0, 500.0), f("2026-01-06", 1, 10.0, 0.0))
        val points = priceTrend(logs)
        assertEquals(2, points.size)
        assertEquals(100.0, points[0].pricePerLiter, 0.001)
        assertEquals(110.0, points[1].pricePerLiter, 0.001)
    }

    @Test fun vehicleSummaryForComparison() {
        val logs = listOf(f("2026-01-01", 1000, 30.0, 3000.0), f("2026-03-15", 1400, 40.0, 4000.0))
        val s = vehicleFuelSummary(7, "Creta", logs)
        assertEquals(7000.0, s.totalCost, 0.001)
        assertEquals(10.0, s.kmPerLiter!!, 0.001)
        assertEquals(10.0, s.costPerKm!!, 0.001)
        assertEquals(7000.0 / 3, s.avgMonthlySpend, 0.001)   // Jan..Mar = 3 months
        assertNotNull(s.avgPricePerLiter)
    }

    @Test fun emptyVehicleSummaryIsSafe() {
        val s = vehicleFuelSummary(1, "New", emptyList())
        assertEquals(0.0, s.totalCost, 0.0)
        assertNull(s.kmPerLiter)
        assertNull(s.costPerKm)
    }
}
