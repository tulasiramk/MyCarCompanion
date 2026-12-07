package com.carcoststats.app.data.backup

import com.carcoststats.app.data.catalogue.expenseGroupLabel
import com.carcoststats.app.data.model.CostSortOrder
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelLogWithEconomy
import com.carcoststats.app.data.model.FuelSortOrder
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.data.model.matchesQuery
import com.carcoststats.app.data.model.sortExpenses
import com.carcoststats.app.data.model.sortFuelLogs
import java.time.LocalDate

object FilteredCsvExport {

    fun exportExpenses(expenses: List<ExpenseLog>, currencySymbol: String): String {
        val sb = StringBuilder()
        sb.appendLine("Type,Date,OdometerKm,CategoryOrStation,TitleOrNotes,Liters,Cost($currencySymbol),${CsvImport.EXPORT_HEADER_SUFFIX}")
        expenses.forEach { e ->
            val detail = listOf(e.catalogueMainCategory.ifBlank { e.category.label }, e.vendor.trim())
                .filter { it.isNotBlank() }
                .joinToString(" \u2022 ")
            val title = e.title.ifBlank { e.category.label }
            sb.appendLine(
                listOf(
                    e.category.name,
                    e.date,
                    e.odometerKm.toString(),
                    CsvImport.csvField(detail),
                    CsvImport.csvField(title),
                    "0",
                    CsvImport.number(e.cost),
                    CsvImport.csvField(e.billId),
                    "",
                    "",
                    "",
                    "",
                    ""
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun exportFuel(
        fuelLogs: List<FuelLog>,
        currencySymbol: String,
        isElectric: Boolean = fuelLogs.any { it.isKwh }
    ): String {
        val sb = StringBuilder()
        val qtyHeader = if (isElectric) "kWh" else "Liters"
        sb.appendLine("Type,Date,OdometerKm,CategoryOrStation,TitleOrNotes,$qtyHeader,Cost($currencySymbol),${CsvImport.EXPORT_HEADER_SUFFIX}")
        fuelLogs.forEach { f ->
            val typeCol = if (isElectric || f.isKwh) "CHARGE" else "FUEL"
            val title = if (f.notes.isNotBlank()) f.notes.trim() else if (f.isKwh) "Charge" else "Fuel"
            sb.appendLine(
                listOf(
                    typeCol,
                    f.date,
                    f.odometerKm.toString(),
                    CsvImport.csvField(f.station.trim()),
                    CsvImport.csvField(title),
                    CsvImport.number(f.liters),
                    CsvImport.number(f.totalCost),
                    "",
                    CsvImport.csvField(f.chargerType),
                    f.batteryStartPercent?.toString().orEmpty(),
                    f.batteryEndPercent?.toString().orEmpty(),
                    if (f.isFullTank) "1" else "0",
                    if (f.missedBefore) "1" else "0"
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun filterAndExportExpenses(
        logs: List<ExpenseLog>,
        query: String,
        range: DateRange,
        selectedCategory: String?,
        sortOrder: CostSortOrder,
        currencySymbol: String,
        today: LocalDate = LocalDate.now()
    ): String {
        val matching = logs.filter { log ->
            val matchesCat = selectedCategory == null || expenseGroupLabel(log) == selectedCategory
            matchesCat &&
                matchesQuery(query, log.title, log.vendor, log.notes, log.date, log.catalogueMainCategory, log.catalogueSubcategory) &&
                inDateRange(log.date, range, today)
        }
        return exportExpenses(sortExpenses(matching, sortOrder), currencySymbol)
    }

    fun filterAndExportFuel(
        logs: List<FuelLogWithEconomy>,
        query: String,
        range: DateRange,
        sortOrder: FuelSortOrder,
        currencySymbol: String,
        isElectric: Boolean,
        today: LocalDate = LocalDate.now()
    ): String {
        val matching = logs.filter {
            matchesQuery(query, it.log.station, it.log.notes, it.log.date) &&
                inDateRange(it.log.date, range, today)
        }
        return exportFuel(sortFuelLogs(matching, sortOrder).map { it.log }, currencySymbol, isElectric)
    }
}
