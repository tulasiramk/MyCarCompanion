package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.VehicleCostStandard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.ui.common.formatPerKm

class VehicleCostCalculatorTest {

    private val today = LocalDate.parse("2026-12-01")

    @Test
    fun cashPurchaseAllFourMetricsAndPerKm() {
        val profile = CarProfile(
            id = 1L,
            purchaseDate = "2024-12-01",
            exShowroomPrice = 900_000.0,
            registrationAndTax = 100_000.0,
            initialInsurance = 30_000.0,
            accessoriesCost = 20_000.0,
            initialOdometerKm = 1_000,
            estimatedResaleValue = 750_000.0
        )
        val fuels = listOf(
            FuelLog(date = "2025-06-01", odometerKm = 6_000, liters = 300.0, totalCost = 30_000.0),
            FuelLog(date = "2026-06-01", odometerKm = 11_000, liters = 300.0, totalCost = 30_000.0)
        )
        val expenses = listOf(
            ExpenseLog(date = "2025-07-01", odometerKm = 6_500, category = ExpenseCategory.SERVICE, title = "Service", cost = 10_000.0),
            ExpenseLog(date = "2025-08-01", odometerKm = 7_000, category = ExpenseCategory.MAINTENANCE, title = "Alignment", cost = 2_000.0),
            ExpenseLog(date = "2025-09-01", odometerKm = 7_500, category = ExpenseCategory.REPAIR, title = "Brake pad", cost = 3_000.0),
            ExpenseLog(date = "2025-10-01", odometerKm = 8_000, category = ExpenseCategory.SPARES, title = "Wipers", cost = 1_000.0),
            ExpenseLog(date = "2025-11-01", odometerKm = 8_500, category = ExpenseCategory.PARKING, title = "Parking", cost = 2_000.0),
            ExpenseLog(date = "2025-12-01", odometerKm = 9_000, category = ExpenseCategory.TOLL, title = "FASTag", cost = 2_000.0),
            ExpenseLog(date = "2026-01-01", odometerKm = 9_500, category = ExpenseCategory.INSURANCE, title = "Renewal", cost = 20_000.0),
            ExpenseLog(date = "2026-02-01", odometerKm = 10_000, category = ExpenseCategory.OTHER, title = "Road tax", cost = 5_000.0),
            ExpenseLog(date = "2026-03-01", odometerKm = 10_500, category = ExpenseCategory.ACCESSORIES, title = "Mats", cost = 5_000.0)
        )

        val s = VehicleCostCalculator.calculate(profile, fuels, expenses, DepreciationAssumptions(), VehicleCostOptions(), DateRange.ALL, today)

        assertEquals(10_000, s.distanceKm)
        // Running = 60k fuel + 10k service + 2k maint + 3k repair + 1k spares + 2k parking + 2k toll = 80k
        assertEquals(80_000.0, s.runningCost, 0.01)
        // Purchase = 1,050,000; Depreciation = 1,050,000 - 750,000 = 300,000
        assertEquals(1_050_000.0, s.purchaseCost, 0.01)
        assertEquals(300_000.0, s.depreciation, 0.01)
        // Net Ownership = 1,050,000 + 80,000 + 20,000 ins + 5,000 tax + 5,000 acc - 750,000 = 410,000
        assertEquals(410_000.0, s.netOwnershipCost, 0.01)
        // TCO = 300,000 dep + 80,000 running + 20,000 ins + 5,000 tax + 5,000 acc = 410,000
        assertEquals(410_000.0, s.tco, 0.01)
        assertEquals(8.0, s.runningCostPerKm!!, 0.001)
        assertEquals(41.0, s.netOwnershipCostPerKm!!, 0.001)
        assertEquals(41.0, s.tcoPerKm!!, 0.001)
    }

    @Test
    fun financedPurchaseCountsInterestNotPrincipal() {
        val profile = CarProfile(
            purchaseDate = "2024-12-01",
            exShowroomPrice = 1_000_000.0,
            downPayment = 200_000.0,
            loanPrincipal = 800_000.0,
            annualInterestRate = 10.0,
            emiMonthsTotal = 60,
            emiMonthsPaid = 12,
            estimatedResaleValue = 850_000.0
        )
        val fuels = listOf(FuelLog(date = "2025-06-01", odometerKm = 5_000, liters = 300.0, totalCost = 30_000.0))
        val s = VehicleCostCalculator.calculate(profile, fuels, emptyList(), today = today)

        val expectedInterest = profile.calculateEmiInterestPaid()
        assertEquals(expectedInterest, s.loanInterest, 0.01)
        // Principal is NOT added to purchaseCost (1,000,000) or TCO
        assertEquals(1_000_000.0, s.purchaseCost, 0.01)
        assertEquals(150_000.0 + expectedInterest + 30_000.0, s.tco, 0.01)
        assertEquals(s.tco, s.netOwnershipCost, 0.01)
    }

    @Test
    fun parkingAndTollsNeverDoubleCountedWhenToggled() {
        val profile = CarProfile(purchaseDate = "2025-12-01", exShowroomPrice = 500_000.0, estimatedResaleValue = 400_000.0)
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 5_000, liters = 100.0, totalCost = 10_000.0))
        val expenses = listOf(
            ExpenseLog(date = "2026-06-10", odometerKm = 5_000, category = ExpenseCategory.PARKING, title = "Mall", cost = 1_000.0),
            ExpenseLog(date = "2026-06-11", odometerKm = 5_000, category = ExpenseCategory.TOLL, title = "Highway", cost = 2_000.0)
        )

        val included = VehicleCostCalculator.calculate(
            profile, fuels, expenses,
            options = VehicleCostOptions(includeParkingInRunning = true, includeTollsInRunning = true),
            today = today
        )
        val excluded = VehicleCostCalculator.calculate(
            profile, fuels, expenses,
            options = VehicleCostOptions(includeParkingInRunning = false, includeTollsInRunning = false),
            today = today
        )

        assertEquals(13_000.0, included.runningCost, 0.01)
        assertEquals(10_000.0, excluded.runningCost, 0.01)
        // TCO and Net Ownership Cost stay identical—no double-counting or loss
        assertEquals(included.tco, excluded.tco, 0.01)
        assertEquals(included.netOwnershipCost, excluded.netOwnershipCost, 0.01)
    }

    @Test
    fun dateRangeFilteringAndZeroKmSafeHandling() {
        val profile = CarProfile(purchaseDate = "2024-12-01", exShowroomPrice = 800_000.0)
        val fuels = listOf(
            FuelLog(date = "2025-05-01", odometerKm = 5_000, liters = 100.0, totalCost = 10_000.0),
            FuelLog(date = "2026-11-15", odometerKm = 6_000, liters = 50.0, totalCost = 5_000.0)
        )

        val recent = VehicleCostCalculator.calculate(profile, fuels, emptyList(), range = DateRange.DAYS_30, today = today)
        assertEquals(5_000.0, recent.runningCost, 0.01)
        assertEquals(1_000, recent.distanceKm)
        assertEquals(5.0, recent.runningCostPerKm!!, 0.01)

        // Zero distance returns null per-KM and formats as "N/A"
        val zeroDist = VehicleCostCalculator.calculate(profile, emptyList(), emptyList(), range = DateRange.DAYS_30, today = today)
        assertEquals(0, zeroDist.distanceKm)
        assertNull(zeroDist.runningCostPerKm)
        assertNull(zeroDist.netOwnershipCostPerKm)
        assertNull(zeroDist.tcoPerKm)
        assertEquals("N/A", VehicleCostStandard.formatPerKm(zeroDist.tcoPerKm))
    }

    @Test
    fun multipleVehiclesStayIsolated() {
        val carA = CarProfile(id = 1L, name = "Car A", purchaseDate = "2025-12-01", exShowroomPrice = 600_000.0, estimatedResaleValue = 500_000.0)
        val carB = CarProfile(id = 2L, name = "Car B", purchaseDate = "2025-12-01", exShowroomPrice = 1_200_000.0, estimatedResaleValue = 1_000_000.0)
        val resA = VehicleCostCalculator.calculate(carA, listOf(FuelLog(date = "2026-06-01", odometerKm = 2_000, liters = 100.0, totalCost = 10_000.0)), emptyList(), today = today)
        val resB = VehicleCostCalculator.calculate(carB, listOf(FuelLog(date = "2026-06-01", odometerKm = 4_000, liters = 200.0, totalCost = 20_000.0)), emptyList(), today = today)

        assertEquals(110_000.0, resA.tco, 0.01)
        assertEquals(220_000.0, resB.tco, 0.01)
        assertEquals(5.0, resA.runningCostPerKm!!, 0.01)
        assertEquals(5.0, resB.runningCostPerKm!!, 0.01)
    }

    @Test
    fun customTodayDateRangeUsesPriorOdometerAndIncludesMaintenanceRecords() {
        val refToday = LocalDate.parse("2026-06-15")
        val profile = CarProfile(purchaseDate = "2025-01-01", exShowroomPrice = 800_000.0, initialOdometerKm = 100)
        val fuels = listOf(
            FuelLog(date = "2026-04-01", odometerKm = 4_000, liters = 40.0, totalCost = 4_000.0),
            FuelLog(date = "2026-06-01", odometerKm = 5_200, liters = 45.0, totalCost = 4_500.0)
        )
        val maint = listOf(
            com.carcoststats.app.data.maintenance.MaintenanceRecord(vehicleId = 1L, categoryId = 1L, date = "2026-06-10", odometerKm = 5_500)
        )

        val recent = VehicleCostCalculator.calculate(
            profile = profile,
            fuelLogs = fuels,
            expenseLogs = emptyList(),
            range = DateRange.DAYS_30,
            today = refToday,
            maintenanceRecords = maint
        )
        // Prior odo before 2026-05-16 is 4,000 km; max in period is 5,500 km -> 1,500 km
        assertEquals(1_500, recent.distanceKm)
        assertEquals(3.0, recent.runningCostPerKm!!, 0.01)
    }

    @Test
    fun carpoolIncomeOffsetsNetOwnershipCostButNotRunningOrTco() {
        val profile = CarProfile(
            purchaseDate = "2025-01-01",
            exShowroomPrice = 800_000.0,
            estimatedResaleValue = 700_000.0,
            initialOdometerKm = 0
        )
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 10_000, liters = 200.0, totalCost = 20_000.0))
        val trips = listOf(
            com.carcoststats.app.data.trips.Trip(id = 1L, name = "Highway", startDate = "2026-06-01", carpoolIncome = 5_000.0),
            com.carcoststats.app.data.trips.Trip(id = 2L, name = "Old", startDate = "2025-03-01", carpoolIncome = 3_000.0)
        )

        val all = VehicleCostCalculator.calculate(profile, fuels, emptyList(), today = today, trips = trips)
        assertEquals(8_000.0, all.carpoolIncome, 0.01)
        assertEquals(20_000.0, all.runningCost, 0.01)
        assertEquals(120_000.0, all.tco, 0.01)
        assertEquals(112_000.0, all.netOwnershipCost, 0.01)
        assertEquals(11.2, all.netOwnershipCostPerKm!!, 0.001)

        val thisYear = VehicleCostCalculator.calculate(
            profile, fuels, emptyList(), range = DateRange.THIS_YEAR, today = today, trips = trips
        )
        assertEquals(5_000.0, thisYear.carpoolIncome, 0.01)
    }
}
