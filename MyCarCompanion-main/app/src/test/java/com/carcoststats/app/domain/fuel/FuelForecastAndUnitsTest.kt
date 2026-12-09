package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.EconomyUnit
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.convertEconomy
import com.carcoststats.app.data.model.formatEconomy
import com.carcoststats.app.domain.fuel.fuelForecast
import com.carcoststats.app.domain.fuel.lastPriceAtStation
import com.carcoststats.app.domain.fuel.mileageRange
import com.carcoststats.app.domain.fuel.recentStations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import com.carcoststats.app.data.model.FuelType

class FuelForecastAndUnitsTest {
    private fun f(id: Long, d: String, odo: Int, l: Double, c: Double, st: String = "") =
        FuelLog(id = id, date = d, odometerKm = odo, liters = l, totalCost = c, station = st)

    private val logs = listOf(
        f(1, "2026-10-01", 1000, 30.0, 3000.0, "Shell"),
        f(2, "2026-10-11", 1400, 25.0, 2500.0, "HP"),
        f(3, "2026-10-21", 1800, 20.0, 2200.0, "shell"),
        f(4, "2026-11-01", 2300, 40.0, 4300.0)
    )

    @Test fun forecastNeedsThreeFills() {
        assertNull(fuelForecast(logs.take(2)))
    }

    @Test fun forecastUsesAverageGap() {
        val fc = fuelForecast(logs, LocalDate.parse("2026-11-05"))!!
        assertEquals(LocalDate.parse("2026-11-11"), fc.nextDate)
        assertEquals(6, fc.daysLeft)
        assertTrue(fc.estimatedCost > 0)
    }

    @Test fun overdueForecastIsNegative() {
        val fc = fuelForecast(logs, LocalDate.parse("2026-11-20"))!!
        assertTrue(fc.daysLeft < 0)
    }

    @Test fun mileageRangeOrdersBestAndWorst() {
        val r = mileageRange(logs)!!
        assertTrue(r.best >= r.average && r.average >= r.worst)
    }

    @Test fun recentStationsAreDistinctAndNewestFirst() {
        assertEquals(listOf("shell", "HP"), recentStations(logs))
    }

    @Test fun lastStationPriceIsFromLatestVisit() {
        assertEquals(110.0, lastPriceAtStation(logs, "SHELL")!!, 0.001)
        assertNull(lastPriceAtStation(logs, "Unknown"))
    }

    @Test fun economyConversions() {
        assertEquals(5.0, convertEconomy(20.0, EconomyUnit.L_PER_100KM), 0.001)
        assertEquals(23.52, convertEconomy(10.0, EconomyUnit.MPG_US), 0.01)
        assertEquals("20.0 km/L", formatEconomy(20.0, 1, EconomyUnit.KM_PER_L))
        assertEquals("5.0 L/100 km", formatEconomy(20.0, 1, EconomyUnit.L_PER_100KM))
    }
}

class FuelTypeTest {
    @org.junit.Test fun electricUsesKwhAndNoConversion() {
        assertEquals("6.1 km/kWh", formatEconomy(6.1, 1, EconomyUnit.L_PER_100KM, com.carcoststats.app.data.model.FuelType.EV))
        assertEquals("kWh", com.carcoststats.app.data.model.FuelType.EV.quantityUnit)
        assertEquals("Charge", com.carcoststats.app.data.model.FuelType.EV.fillName)
    }
    @org.junit.Test fun petrolStillConverts() {
        assertEquals("5.0 L/100 km", formatEconomy(20.0, 1, EconomyUnit.L_PER_100KM, com.carcoststats.app.data.model.FuelType.PETROL))
    }
}
