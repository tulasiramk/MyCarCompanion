package com.carcoststats.app.domain.costs

import com.carcoststats.app.data.model.DashboardStats
import com.carcoststats.app.data.model.DateFormatOption
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog

class OwnershipAndDateTest {
    @Test
    fun interestIsInOwnershipButNotRunningCost() {
        val s = DashboardStats(totalPurchaseCost = 1_000_000.0, totalFuelCost = 50_000.0, totalServiceCost = 10_000.0, totalEmiInterestCost = 80_000.0)
        assertEquals(60_000.0, s.totalRunningCost, 0.001)
        assertEquals(1_140_000.0, s.totalOwnershipCost, 0.001)
    }

    @Test
    fun runningCostExcludesInsuranceTaxAccessoriesWhileTcoIncludesThem() {
        val s = DashboardStats(
            totalDistanceKm = 10_000,
            totalPurchaseCost = 1_000_000.0,
            totalFuelCost = 40_000.0,
            totalInsuranceCost = 15_000.0,
            totalFinesCost = 2_000.0,
            totalOtherCost = 3_000.0,
            totalAccessoriesCost = 25_000.0,
            totalEmiInterestCost = 50_000.0,
            estimatedDepreciation = 100_000.0
        )
        assertEquals(40_000.0, s.totalRunningCost, 0.001)
        assertEquals(1_135_000.0, s.totalOwnershipCost, 0.001)
        assertEquals(235_000.0, s.tco, 0.001)
        assertEquals(23.5, s.tcoPerKm!!, 0.001)
    }

    @Test
    fun dateFormatFollowsRegion() {
        assertEquals("dd/MM/yyyy", DateFormatOption.deviceDefault(Locale("en", "IN")).pattern)
        assertEquals("MM/dd/yyyy", DateFormatOption.deviceDefault(Locale("en", "US")).pattern)
        assertEquals("dd.MM.yyyy", DateFormatOption.deviceDefault(Locale("de", "DE")).pattern)
    }
}

class InsuranceClaimTest {
    @Test
    fun costIsWhatOwnerPaidAndBillAddsTheClaim() {
        val e = com.carcoststats.app.data.model.ExpenseLog(
            date = "2026-01-01", odometerKm = 1000, category = com.carcoststats.app.data.model.ExpenseCategory.REPAIR,
            title = "Bumper", cost = 4_000.0, insuranceClaim = 16_000.0
        )
        assertEquals(20_000.0, e.billAmount, 0.001)
        assertEquals(true, e.category.claimable)
        assertEquals(false, com.carcoststats.app.data.model.ExpenseCategory.TOLL.claimable)
    }
}
