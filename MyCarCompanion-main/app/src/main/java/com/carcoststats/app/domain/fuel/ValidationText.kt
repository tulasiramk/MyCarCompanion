package com.carcoststats.app.domain.fuel

import com.carcoststats.app.data.model.FuelType

/**
 * The wording of the inline entry warnings. The domain functions build the messages through this so the
 * checks stay free of Android; the UI passes a resource-backed version, tests and other callers get English.
 */
interface ValidationText {
    fun futureDate(): String
    fun odometerLower(odometerKm: Int, previousKm: Int): String
    fun odometerJump(deltaKm: Int, days: Long, dailyKm: Int): String
    fun odometerHigherThanLater(odometerKm: Int, nextKm: Int): String
    fun priceFarFromAverage(unit: String, price: String, average: String): String
    fun duplicateFuel(fuelType: FuelType): String
    fun duplicateExpense(): String
}

object EnglishValidationText : ValidationText {
    override fun futureDate() = "This date is in the future."
    override fun odometerLower(odometerKm: Int, previousKm: Int) =
        "Odometer ($odometerKm km) is lower than previous entry ($previousKm km)."
    override fun odometerJump(deltaKm: Int, days: Long, dailyKm: Int) =
        "Odometer jump (+$deltaKm km in $days day(s)) is much higher than your ~$dailyKm km/day average."
    override fun odometerHigherThanLater(odometerKm: Int, nextKm: Int) =
        "Odometer ($odometerKm km) is higher than a later entry ($nextKm km)."
    override fun priceFarFromAverage(unit: String, price: String, average: String) =
        "Price/$unit ($price) is far from your average ($average)."
    override fun duplicateFuel(fuelType: FuelType) =
        "A ${fuelType.fillName.lowercase()} with the same date, odometer, and amount already exists."
    override fun duplicateExpense() = "An expense with the same date, odometer, and amount already exists."
}
