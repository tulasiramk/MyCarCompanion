package com.carcoststats.app.data.catalogue

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.catalogue.costBenchmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CostBenchmarkTest {
    private fun e(id: Long, t: String, c: Double) =
        ExpenseLog(id = id, date = "2026-01-01", odometerKm = 1000, category = ExpenseCategory.SERVICE, title = t, cost = c)

    private val all = listOf(e(1, "Oil change", 2000.0), e(2, "Oil change", 2100.0), e(3, "Oil change", 1900.0), e(4, "Oil change", 2600.0), e(5, "Wash", 300.0))

    @Test fun flagsAnUnusuallyHighBill() {
        val b = costBenchmark(all[3], all)!!
        assertEquals(2000.0, b.typical, 0.001)
        assertEquals(30.0, b.percentDiff, 0.001)
    }

    @Test fun staysQuietWhenCloseToUsual() {
        assertNull(costBenchmark(all[0], all))
    }

    @Test fun staysQuietWithTooLittleHistory() {
        assertNull(costBenchmark(all[4], all.take(2)))
    }
}
