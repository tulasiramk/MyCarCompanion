package com.carcoststats.app

import com.carcoststats.app.data.DashboardStats
import com.carcoststats.app.data.DateFormatOption
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class OwnershipAndDateTest {
    @Test
    fun interestIsInOwnershipButNotRunningCost() {
        val s = DashboardStats(totalPurchaseCost = 1_000_000.0, totalFuelCost = 50_000.0, totalServiceCost = 10_000.0, totalEmiInterestCost = 80_000.0)
        assertEquals(60_000.0, s.totalRunningCost, 0.001)
        assertEquals(1_140_000.0, s.totalOwnershipCost, 0.001)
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
        val e = com.carcoststats.app.data.ExpenseLog(
            date = "2026-01-01", odometerKm = 1000, category = com.carcoststats.app.data.ExpenseCategory.REPAIR,
            title = "Bumper", cost = 4_000.0, insuranceClaim = 16_000.0
        )
        assertEquals(20_000.0, e.billAmount, 0.001)
        assertEquals(true, e.category.claimable)
        assertEquals(false, com.carcoststats.app.data.ExpenseCategory.TOLL.claimable)
    }
}
