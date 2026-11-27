package com.carcoststats.app.ui.screens

import com.carcoststats.app.data.DateFormatOption
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatCurrency(amount: Double, symbol: String = "₹"): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    return "$symbol${nf.format(amount)}"
}

fun formatCurrencyDecimal(amount: Double, symbol: String = "₹"): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 2
    }
    return "$symbol${nf.format(amount)}"
}

fun formatKm(km: Int): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
    return "${nf.format(km)} km"
}

fun formatDate(isoDate: String, option: DateFormatOption): String {
    if (isoDate.isBlank()) return "--"
    return runCatching {
        val d = LocalDate.parse(isoDate)
        d.format(DateTimeFormatter.ofPattern(option.pattern))
    }.getOrDefault(isoDate)
}
