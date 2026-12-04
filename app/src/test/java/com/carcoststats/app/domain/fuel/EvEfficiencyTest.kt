package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.ChargerType
import com.carcoststats.app.data.model.EconomyUnit
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.model.formatEconomy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EvEfficiencyTest {
    private var nextId = 1L
    private fun charge(
        date: String,
        odo: Int,
        kwh: Double,
        cost: Double,
        full: Boolean = true,
        battStart: Int? = null,
        battEnd: Int? = null
    ) = FuelLog(
        id = nextId++,
        date = date,
        odometerKm = odo,
        liters = kwh,
        totalCost = cost,
        isFullTank = full,
        isKwh = true,
        chargerType = ChargerType.HOME_AC.name,
        batteryStartPercent = battStart,
        batteryEndPercent = battEnd
    )

    @Test
    fun fiveChargesProduceExpectedKmPerKwhKwhPer100KmAndCostPerKm() {
        val logs = listOf(
            charge("2026-01-01", 1000, 30.0, 300.0),
            charge("2026-01-08", 1300, 50.0, 500.0), // 300 km / 50 kWh = 6.0 km/kWh, 16.67 kWh/100km, 1.67/km
            charge("2026-01-15", 1600, 50.0, 500.0),
            charge("2026-01-22", 1900, 50.0, 500.0),
            charge("2026-01-29", 2200, 50.0, 500.0)
        )
        val effs = computeChargeEfficiency(logs)
        assertEquals(5, effs.size)
        // Newest entry (2026-01-29) awaits next charge
        assertNull(effs.first().kmPerKwh)
        // Earlier 4 entries each close a 300 km / 50 kWh span
        val completed = effs.drop(1)
        completed.forEach { e ->
            assertEquals(6.0, e.kmPerKwh!!, 0.001)
            assertEquals(100.0 / 6.0, e.kwhPer100Km!!, 0.01)
            assertEquals(500.0 / 300.0, e.costPerKm!!, 0.001)
        }
        assertEquals(500.0 / 300.0, fuelCostPerKm(logs)!!, 0.001)
    }

    @Test
    fun matchingBatteryEndPercentClosesSpanWithoutFullFlag() {
        val logs = listOf(
            charge("2026-02-01", 2000, 20.0, 200.0, full = false, battStart = 40, battEnd = 80),
            charge("2026-02-10", 2240, 40.0, 400.0, full = false, battStart = 20, battEnd = 80)
        )
        val effs = computeChargeEfficiency(logs)
        assertEquals(2, effs.size)
        assertNull(effs[0].kmPerKwh)
        assertEquals(6.0, effs[1].kmPerKwh!!, 0.001)
        assertEquals(16.666, effs[1].kwhPer100Km!!, 0.01)
        assertEquals(400.0 / 240.0, effs[1].costPerKm!!, 0.001)
    }

    @Test
    fun batteryEnd100PercentCountsAsFullCharge() {
        val logs = listOf(
            charge("2026-03-01", 1000, 20.0, 200.0, full = false, battEnd = 100),
            charge("2026-03-05", 1300, 50.0, 500.0, full = false, battEnd = 100)
        )
        val effs = computeChargeEfficiency(logs)
        assertEquals(6.0, effs[1].kmPerKwh!!, 0.001)
        assertEquals(6.0, computeFuelEconomy(logs).last().economyKmPerLiter!!, 0.001)
    }

    @Test
    fun edgeCasesFirstEntryBackwardsOdometerAndZeroKwh() {
        // First entry alone -> null efficiency
        val single = computeChargeEfficiency(listOf(charge("2026-01-01", 1000, 30.0, 300.0)))
        assertEquals(1, single.size)
        assertNull(single[0].kmPerKwh)

        // Odometer going backwards -> no nonsense negative efficiency
        val backwards = listOf(
            charge("2026-01-01", 2000, 30.0, 300.0),
            charge("2026-01-05", 1500, 30.0, 300.0)
        )
        val backEffs = computeChargeEfficiency(backwards)
        assertTrue(backEffs.all { it.kmPerKwh == null && it.kwhPer100Km == null })

        // Zero kWh -> null efficiency, no division by zero
        val zeroKwh = listOf(
            charge("2026-01-01", 1000, 30.0, 300.0),
            charge("2026-01-05", 1300, 0.0, 0.0)
        )
        val zeroEffs = computeChargeEfficiency(zeroKwh)
        assertTrue(zeroEffs.all { it.kmPerKwh == null && it.kwhPer100Km == null })
    }

    @Test
    fun fuelSanityUsesEvKwhThresholdsAndBatteryBounds() {
        val prev = charge("2026-04-01", 1000, 40.0, 400.0, full = true)
        val today = LocalDate.parse("2026-04-10")

        // Normal 60 kWh, 6 km/kWh -> no warnings
        val ok = fuelEntryWarnings(
            others = listOf(prev),
            date = "2026-04-05",
            odometerKm = 1360,
            liters = 60.0,
            totalCost = 600.0,
            isFullTank = true,
            avgPricePerLiter = 10.0,
            today = today,
            fuelType = FuelType.EV,
            batteryStartPercent = 20,
            batteryEndPercent = 90
        )
        assertTrue(ok.isEmpty())

        // > 200 kWh and > 15 km/kWh and batteryEnd < batteryStart -> flagged
        val bad = fuelEntryWarnings(
            others = listOf(prev),
            date = "2026-04-05",
            odometerKm = 5000,
            liters = 220.0,
            totalCost = 2200.0,
            isFullTank = true,
            avgPricePerLiter = 10.0,
            today = today,
            fuelType = FuelType.EV,
            batteryStartPercent = 80,
            batteryEndPercent = 40
        )
        assertTrue(bad.any { it.contains("kWh") })
        assertTrue(bad.any { it.contains("Battery end %") })
        assertTrue(bad.any { it.contains("km/kWh") })
    }

    @Test
    fun phevAndElectricAliasResolveCleanly() {
        assertEquals(FuelType.EV, FuelType.fromName("ELECTRIC"))
        assertEquals(FuelType.PHEV, FuelType.fromName("PLUG_IN_HYBRID"))
        assertTrue(FuelType.PHEV.isElectric)
        assertEquals("Charge", FuelType.PHEV.fillName)
        assertEquals("6.5 km/kWh", formatEconomy(6.5, 1, EconomyUnit.L_PER_100KM, FuelType.PHEV))
    }
}
