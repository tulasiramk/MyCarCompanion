package com.carcoststats.app.domain.trips

import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.domain.trips.summarizeTrip
import com.carcoststats.app.domain.trips.tripOverview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarpoolTripTest {
    private fun fuel(cost: Double) = FuelLog(id = 1, date = "2026-10-01", odometerKm = 10000, liters = 10.0, totalCost = cost)
    private fun trip(income: Double, riders: Int = 0) = Trip(
        id = 1, name = "Office run", startDate = "2026-10-01", endDate = "2026-10-01",
        startOdometerKm = 10000, endOdometerKm = 10100, carpoolIncome = income, carpoolRiders = riders
    )

    @Test fun noCarpoolLeavesCostsUntouched() {
        val s = summarizeTrip(trip(0.0), listOf(fuel(1000.0)), emptyList())
        assertFalse(s.hasCarpool)
        assertEquals(1000.0, s.netCost, 0.001)
        assertNull(s.carpoolRecoveredPercent)
        assertEquals(s.costPerKm!!, s.netCostPerKm!!, 0.0001)
    }

    @Test fun incomeReducesNetCost() {
        val s = summarizeTrip(trip(400.0, riders = 2), listOf(fuel(1000.0)), emptyList())
        assertTrue(s.hasCarpool)
        assertEquals(2, s.carpoolRiders)
        assertEquals(1000.0, s.totalCost, 0.001)
        assertEquals(600.0, s.netCost, 0.001)
        assertEquals(6.0, s.netCostPerKm!!, 0.001)
        assertEquals(40.0, s.carpoolRecoveredPercent!!, 0.001)
    }

    @Test fun netCostNeverGoesNegative() {
        val s = summarizeTrip(trip(1500.0), listOf(fuel(1000.0)), emptyList())
        assertEquals(0.0, s.netCost, 0.001)
        assertEquals(100.0, s.carpoolRecoveredPercent!!, 0.001)
    }

    @Test fun overviewSumsCarpoolIncome() {
        val a = summarizeTrip(trip(300.0), listOf(fuel(1000.0)), emptyList())
        val b = summarizeTrip(trip(0.0), listOf(fuel(500.0)), emptyList())
        assertEquals(300.0, tripOverview(listOf(a, b)).totalCarpoolIncome, 0.001)
    }
}
