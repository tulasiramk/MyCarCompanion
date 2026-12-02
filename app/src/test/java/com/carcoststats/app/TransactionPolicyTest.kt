package com.carcoststats.app

import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.isWalletTransfer
import com.carcoststats.app.data.reportableExpenses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
