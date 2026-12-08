package com.carcoststats.app.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * "Hide amounts" switch for the Home screens. It is Compose state, so every Text that was built from
 * a masked formatter recomposes when it flips. Exports, PDFs, notifications and the widget keep
 * using the plain formatters and are never masked.
 */
object AmountPrivacy {
    var hidden by mutableStateOf(false)
}

private const val MASK = "\u2022\u2022\u2022\u2022"

/** Same signature as [formatCurrency]; returns dots while amounts are hidden. */
fun formatCurrencyMasked(amount: Double, symbol: String = "₹"): String =
    if (AmountPrivacy.hidden) MASK else formatCurrency(amount, symbol)

fun formatCurrencyDecimalMasked(amount: Double, symbol: String = "₹"): String =
    if (AmountPrivacy.hidden) MASK else formatCurrencyDecimal(amount, symbol)

fun formatPerKmMasked(value: Double?, symbol: String = "₹"): String =
    if (AmountPrivacy.hidden) MASK else formatPerKm(value, symbol)
