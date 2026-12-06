package com.carcoststats.app.domain.health

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataHealthTest {
    private val today = LocalDate.of(2026, 12, 6)
    private fun f(id: Long, date: String, odo: Int, l: Double = 30.0, c: Double = 3000.0) =
        FuelLog(id = id, date = date, odometerKm = odo, liters = l, totalCost = c)

    private fun kinds(fuel: List<FuelLog>, exp: List<ExpenseLog> = emptyList()) =
        analyzeDataHealth(fuel, exp, today).associateBy { it.kind }

    @Test
    fun cleanDataHasNoIssues() {
        val r = analyzeDataHealth(listOf(f(1, "2026-10-01", 1000), f(2, "2026-10-15", 1500)), emptyList(), today)
        assertTrue(r.isEmpty())
    }

    @Test
    fun findsBadAndFutureDates() {
        val r = kinds(listOf(f(1, "01/10/2026", 1000), f(2, "2027-05-01", 1200)))
        assertEquals(1, r[HealthIssueKind.BAD_DATE]!!.count)
        assertEquals(1, r[HealthIssueKind.FUTURE_DATE]!!.count)
    }

    @Test
    fun findsOdometerGoingBackwardsAndBigJumps() {
        val r = kinds(listOf(f(1, "2026-10-01", 5000), f(2, "2026-10-10", 4800), f(3, "2026-10-12", 9000)))
        assertEquals(1, r[HealthIssueKind.ODOMETER_WENT_BACKWARDS]!!.count)
        assertEquals(1, r[HealthIssueKind.ODOMETER_BIG_JUMP]!!.count)
    }

    @Test
    fun aLongTripBetweenFillUpsOverManyWeeksIsNotAJump() {
        val r = kinds(listOf(f(1, "2026-08-01", 5000), f(2, "2026-10-12", 9000)))
        assertNull(r[HealthIssueKind.ODOMETER_BIG_JUMP])
    }

    @Test
    fun findsMissingOdometerAndZeroAmounts() {
        val r = kinds(listOf(f(1, "2026-10-01", 0), f(2, "2026-10-05", 1000, l = 0.0)))
        assertEquals(1, r[HealthIssueKind.FUEL_NO_ODOMETER]!!.count)
        assertEquals(1, r[HealthIssueKind.FUEL_ZERO_AMOUNT]!!.count)
    }

    @Test
    fun findsDuplicates() {
        val e = ExpenseLog(date = "2026-10-02", odometerKm = 0, category = ExpenseCategory.TOLL, title = "Toll", cost = 120.0)
        val r = kinds(
            listOf(f(1, "2026-10-01", 1000), f(2, "2026-10-01", 1000)),
            listOf(e, e.copy(id = 2, title = "toll "))
        )
        assertEquals(1, r[HealthIssueKind.DUPLICATE_FUEL]!!.count)
        assertNotNull(r[HealthIssueKind.DUPLICATE_EXPENSE])
    }
}
