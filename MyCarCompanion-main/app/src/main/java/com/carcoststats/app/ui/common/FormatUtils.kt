package com.carcoststats.app.ui.common

import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.domain.costs.VehicleCostStandard
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatCurrency(amount: Double, symbol: String = "₹"): String =
    VehicleCostStandard.formatInr(amount, symbol)

fun formatCurrencyDecimal(amount: Double, symbol: String = "₹"): String =
    VehicleCostStandard.formatInrDecimal(amount, symbol)

fun formatPerKm(value: Double?, symbol: String = "₹"): String =
    VehicleCostStandard.formatPerKm(value, symbol)

fun formatKm(km: Int): String {
    val nf = NumberFormat.getNumberInstance(DisplayUnits.numberLocale())
    return "${nf.format(km)} km"
}

fun formatDate(isoDate: String, option: DateFormatOption): String {
    if (isoDate.isBlank()) return "--"
    return runCatching {
        val d = LocalDate.parse(isoDate)
        d.format(DateTimeFormatter.ofPattern(option.pattern))
    }.getOrDefault(isoDate)
}

fun maskAmount(formatted: String, hidden: Boolean): String = if (hidden) "\u2022\u2022\u2022\u2022" else formatted
