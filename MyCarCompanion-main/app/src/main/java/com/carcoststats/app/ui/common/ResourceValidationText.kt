package com.carcoststats.app.ui.common

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.carcoststats.app.R
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.domain.fuel.ValidationText

/** Inline entry warnings in the app language. */
class ResourceValidationText(private val context: Context) : ValidationText {
    override fun futureDate() = context.getString(R.string.val_future_date)
    override fun odometerLower(odometerKm: Int, previousKm: Int) =
        context.getString(R.string.val_odo_lower, odometerKm, previousKm)
    override fun odometerJump(deltaKm: Int, days: Long, dailyKm: Int) =
        context.getString(R.string.val_odo_jump, deltaKm, days, dailyKm)
    override fun odometerHigherThanLater(odometerKm: Int, nextKm: Int) =
        context.getString(R.string.val_odo_higher_later, odometerKm, nextKm)
    override fun priceFarFromAverage(unit: String, price: String, average: String) =
        context.getString(R.string.val_price_far, unit, price, average)
    override fun duplicateFuel(fuelType: FuelType) = context.getString(
        R.string.val_dup_fuel,
        FuelWords.of(fuelType) { context.getString(it) }.fillName.lowercase()
    )
    override fun duplicateExpense() = context.getString(R.string.val_dup_expense)
}

@Composable
fun rememberValidationText(): ValidationText {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { ResourceValidationText(context) }
}
