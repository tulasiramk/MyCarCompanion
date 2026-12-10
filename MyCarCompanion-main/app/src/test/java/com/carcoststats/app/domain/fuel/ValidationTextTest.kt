package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ValidationTextTest {
    private val today = LocalDate.parse("2026-05-15")

    /** Tags every message so the tests can see which one was asked for, and with which numbers. */
    private object Tagged : ValidationText {
        override fun futureDate() = "future"
        override fun odometerLower(odometerKm: Int, previousKm: Int) = "lower:$odometerKm:$previousKm"
        override fun odometerJump(deltaKm: Int, days: Long, dailyKm: Int) = "jump:$deltaKm:$days:$dailyKm"
        override fun odometerHigherThanLater(odometerKm: Int, nextKm: Int) = "later:$odometerKm:$nextKm"
        override fun priceFarFromAverage(unit: String, price: String, average: String) = "price:$unit:$price:$average"
        override fun duplicateFuel(fuelType: FuelType) = "dupfuel:${fuelType.name}"
        override fun duplicateExpense() = "dupexp"
    }

    private val others = listOf(FuelLog(id = 1, date = "2026-05-01", odometerKm = 10000, liters = 30.0, totalCost = 3000.0))

    private fun fuel(odo: Int, date: String = "2026-05-10", cost: Double = 3000.0, qty: Double = 30.0, avg: Double = 100.0, type: FuelType = FuelType.PETROL) =
        validateFuelEntryInline(others, date, odo, qty, cost, avg, avgKmPerDay = 40.0, fuelType = type, today = today, text = Tagged)

    @Test
    fun messagesComeFromTheSuppliedText() {
        assertEquals("lower:9800:10000", fuel(9800).odometerWarning)
        assertEquals("future", fuel(10100, date = "2026-06-01").dateWarning)
        assertEquals("price:L:20.00:100.00", fuel(10100, cost = 600.0).priceWarning)
    }

    @Test
    fun jumpAndLaterEntryUseTheirOwnMessages() {
        val jump = fuel(20000).odometerWarning!!
        assertEquals(true, jump.startsWith("jump:10000:9:"))
        val withLater = listOf(
            FuelLog(id = 1, date = "2026-05-01", odometerKm = 10000, liters = 30.0, totalCost = 3000.0),
            FuelLog(id = 2, date = "2026-05-12", odometerKm = 10500, liters = 30.0, totalCost = 3000.0)
        )
        val w = validateFuelEntryInline(withLater, "2026-05-08", 10700, 30.0, 3000.0, 100.0, 40.0, FuelType.PETROL, today, Tagged)
        assertEquals("later:10700:10500", w.odometerWarning)
    }

    @Test
    fun duplicateMessagesPassTheFuelTypeAndTheExpenseVariant() {
        val dupFuel = validateFuelEntryInline(
            others, "2026-05-01", 10000, 30.0, 3000.0, 100.0, fuelType = FuelType.EV, today = today, text = Tagged
        )
        assertEquals("dupfuel:EV", dupFuel.duplicateWarning)

        val expenses = listOf(ExpenseLog(id = 1, date = "2026-05-01", odometerKm = 5000, category = ExpenseCategory.OTHER, title = "Misc", cost = 500.0))
        val dupExp = validateExpenseEntryInline(expenses, "2026-05-01", 5000, 500.0, today = today, text = Tagged)
        assertEquals("dupexp", dupExp.duplicateWarning)
    }

    @Test
    fun omittingTheTextKeepsTheEnglishWording() {
        val w = validateFuelEntryInline(others, "2026-05-10", 9800, 30.0, 3000.0, 100.0, 40.0, FuelType.PETROL, today)
        assertEquals(EnglishValidationText.odometerLower(9800, 10000), w.odometerWarning)
        assertNull(validateFuelEntryInline(others, "2026-05-10", 10100, 30.0, 3000.0, 100.0, 40.0, FuelType.PETROL, today).dateWarning)
    }
}
