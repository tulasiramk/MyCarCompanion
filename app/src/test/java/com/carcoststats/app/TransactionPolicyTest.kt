package com.carcoststats.app

import com.carcoststats.app.data.AccountingClassification
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.DepreciationAssumptions
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.FuelLog
import com.carcoststats.app.data.Trip
import com.carcoststats.app.data.VehicleCostCalculator
import com.carcoststats.app.data.VehicleCostOptions
import com.carcoststats.app.data.isExcludedNonVehicle
import com.carcoststats.app.data.isIncomeOrRecovery
import com.carcoststats.app.data.isWalletTransfer
import com.carcoststats.app.data.reportableExpenses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TransactionPolicyTest {
    @Test
    fun fastagWalletTopUpIsNotIncludedInExpenseTotalsButTollIs() {
        val topUp = ExpenseLog(
            date = "2026-12-01", odometerKm = 12000, category = ExpenseCategory.OTHER,
            title = "FASTag wallet top-up", cost = 2000.0, catalogueItemId = "fastag_recharge"
        )
        val toll = ExpenseLog(
            date = "2026-12-01", odometerKm = 12000, category = ExpenseCategory.TOLL,
            title = "Highway toll", cost = 450.0, catalogueItemId = "highway_toll"
        )

        assertTrue(topUp.isWalletTransfer())
        assertFalse(toll.isWalletTransfer())
        assertEquals(listOf(toll), listOf(topUp, toll).reportableExpenses())
        assertEquals(450.0, listOf(topUp, toll).reportableExpenses().sumOf { it.cost }, 0.001)
    }

    @Test
    fun legacyExpenseWithoutCatalogueIdRemainsReportable() {
        val legacy = ExpenseLog(
            date = "2026-12-01", odometerKm = 12000, category = ExpenseCategory.OTHER,
            title = "Miscellaneous vehicle expense", cost = 500.0
        )
        assertFalse(legacy.isWalletTransfer())
        assertEquals(500.0, listOf(legacy).reportableExpenses().sumOf { it.cost }, 0.001)
    }

    @Test
    fun fastagIssuanceFeeIsActualExpenseNotWalletTransfer() {
        val issuance = ExpenseLog(
            date = "2026-12-01", odometerKm = 12000, category = ExpenseCategory.OTHER,
            title = "FASTag issuance fee", cost = 100.0, catalogueItemId = "fastag_issuance_fee",
            accountingClass = AccountingClassification.RUNNING_COST.name
        )
        assertFalse(issuance.isWalletTransfer())
        assertFalse(issuance.isIncomeOrRecovery())
        assertEquals(listOf(issuance), listOf(issuance).reportableExpenses())
    }

    @Test
    fun incomeAndExcludedClassificationHelpersMatchCalculator() {
        val refund = ExpenseLog(
            date = "2026-12-01", odometerKm = 12000, category = ExpenseCategory.OTHER,
            title = "Insurance refund", cost = 1500.0,
            accountingClass = AccountingClassification.INCOME_RECOVERY.name
        )
        val food = ExpenseLog(
            date = "2026-12-01", odometerKm = 12000, category = ExpenseCategory.FOOD,
            title = "Highway lunch", cost = 400.0,
            accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name
        )
        assertTrue(refund.isIncomeOrRecovery())
        assertTrue(food.isExcludedNonVehicle())

        val profile = CarProfile(
            purchaseDate = "2025-12-01",
            exShowroomPrice = 800_000.0,
            estimatedResaleValue = 700_000.0
        )
        val fuels = listOf(FuelLog(date = "2026-06-01", odometerKm = 5_000, liters = 100.0, totalCost = 10_000.0))
        val trips = listOf(Trip(id = 1L, name = "Office", startDate = "2026-06-10", carpoolIncome = 500.0, carpoolRiders = 2))
        val summary = VehicleCostCalculator.calculate(
            profile = profile,
            fuelLogs = fuels,
            expenseLogs = listOf(refund, food),
            assumptions = DepreciationAssumptions(),
            options = VehicleCostOptions(),
            range = DateRange.ALL,
            today = LocalDate.parse("2026-12-01"),
            trips = trips
        )
        assertEquals(10_000.0, summary.runningCost, 0.01)
        assertEquals(2_000.0, summary.recoveryIncome, 0.01)
        assertEquals(400.0, summary.excludedCost, 0.01)
    }
}
