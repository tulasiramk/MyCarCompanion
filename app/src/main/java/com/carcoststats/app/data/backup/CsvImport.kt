package com.carcoststats.app.data.backup

import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Pure CSV import logic (no Android classes) for the app's own CSV export and similar spreadsheets.
 *
 * Compared with the first version it: reads quoted fields that contain line breaks, validates dates and numbers
 * instead of silently importing 0, understands decimal commas, ignores export-only rows (SERVICE, DOCUMENT, TRIP),
 * keeps the "full tank" flag when present, and skips entries that already exist (or repeat inside the file).
 */
object CsvImport {

    /** Column names written by the exporter (the first 7 are required, the rest optional). */
    const val EXPORT_HEADER_SUFFIX = "BillId,ChargerType,BatteryStart,BatteryEnd,FullTank,MissedBefore"

    data class Result(
        val fuel: List<FuelLog>,
        val expenses: List<ExpenseLog>,
        /** Rows that were unreadable: bad date, missing/invalid number, too few columns. */
        val skippedInvalid: Int,
        /** Rows that already exist in the app or appear twice in the file. */
        val skippedDuplicates: Int,
        /** Export-only rows (service records, documents, trips) that have no CSV import form. */
        val ignoredRows: Int
    ) {
        val imported: Int get() = fuel.size + expenses.size
    }

    /** Splits CSV text into records, keeping line breaks that sit inside double quotes. */
    fun splitRecords(text: String): List<String> {
        val records = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in text.removePrefix("\uFEFF")) {
            when {
                ch == '"' -> { inQuotes = !inQuotes; cur.append(ch) }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (cur.isNotBlank()) records += cur.toString()
                    cur.clear()
                }
                // A line break inside a quoted field becomes a space so each record stays on one logical row.
                (ch == '\n' || ch == '\r') -> cur.append(' ')
                else -> cur.append(ch)
            }
        }
        if (cur.isNotBlank()) records += cur.toString()
        return records
    }

    /**
     * Parses an amount typed in any common style: "1234.5", "1,234.50", "1.234,50", "45,50", "₹ 1,200", "12 L".
     * Returns null when there is no number at all.
     */
    fun parseAmount(raw: String): Double? {
        var s = raw.trim()
            .replace(Regex("[\\p{Sc}\\s]"), "")
            .replace(Regex("[a-zA-Z]+$"), "")
        if (s.isEmpty()) return null
        val negative = s.startsWith("-")
        s = s.removePrefix("-").removePrefix("+")
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        s = when {
            lastDot >= 0 && lastComma >= 0 ->
                // Both present: whichever comes last is the decimal mark.
                if (lastComma > lastDot) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            lastComma >= 0 ->
                // "1,234" / "12,345,678" are thousands groups; anything else ("45,50", "0,5") is a decimal comma.
                if (Regex("^\\d{1,3}(,\\d{3})+$").matches(s)) s.replace(",", "") else s.replace(',', '.')
            else -> s
        }
        val value = s.toDoubleOrNull() ?: return null
        return if (negative) -value else value
    }

    private fun money(v: Double) = (v * 100).roundToLong()

    fun fuelKey(date: String, odometerKm: Int, quantity: Double) =
        "$date|$odometerKm|${"%.2f".format(Locale.ROOT, quantity)}"

    fun expenseKey(date: String, category: ExpenseCategory, cost: Double, title: String) =
        "$date|${category.name}|${money(cost)}|${title.trim().lowercase(Locale.ROOT)}"

    private fun parseBool(raw: String?): Boolean? = when (raw?.trim()?.lowercase(Locale.ROOT)) {
        "1", "true", "yes", "y" -> true
        "0", "false", "no", "n" -> false
        else -> null
    }

    fun parse(
        csvText: String,
        vehicleId: Long,
        isElectricDefault: Boolean,
        existingFuel: List<FuelLog> = emptyList(),
        existingExpenses: List<ExpenseLog> = emptyList()
    ): Result {
        val records = splitRecords(csvText)
        val rows = records.map { SpreadsheetPasteParser.splitDelimitedLine(it, ',') }
        val firstIsHeader = rows.firstOrNull()?.firstOrNull()?.equals("Type", ignoreCase = true) == true
        val data = if (firstIsHeader) rows.drop(1) else rows

        val monthFirst = SpreadsheetPasteParser.detectMonthFirst(data.mapNotNull { it.getOrNull(1) })

        val seenFuel = existingFuel.map { fuelKey(it.date, it.odometerKm, it.liters) }.toMutableSet()
        val seenExpense = existingExpenses.map { expenseKey(it.date, it.category, it.cost, it.title) }.toMutableSet()
        val fuel = mutableListOf<FuelLog>()
        val expenses = mutableListOf<ExpenseLog>()
        var invalid = 0
        var duplicates = 0
        var ignored = 0

        for (cols in data) {
            if (cols.size < 7) { invalid++; continue }
            val type = cols[0].trim().uppercase(Locale.ROOT)
            if (type in EXPORT_ONLY_TYPES) { ignored++; continue }

            val date = SpreadsheetPasteParser.parseDate(cols[1], monthFirst).first
            if (date == null) { invalid++; continue }
            val odo = (parseAmount(cols[2]) ?: 0.0).toInt().coerceAtLeast(0)
            val vendorOrStation = cols[3]
            val titleOrNotes = cols[4]

            if (type == "FUEL" || type == "CHARGE") {
                val qty = parseAmount(cols[5])
                val cost = parseAmount(cols[6])
                if (qty == null || cost == null || qty <= 0.0 || cost < 0.0) { invalid++; continue }
                if (!seenFuel.add(fuelKey(date, odo, qty))) { duplicates++; continue }
                fuel += FuelLog(
                    vehicleId = vehicleId,
                    date = date,
                    odometerKm = odo,
                    liters = qty,
                    totalCost = cost,
                    isFullTank = parseBool(cols.getOrNull(11)) ?: true,
                    missedBefore = parseBool(cols.getOrNull(12)) ?: false,
                    station = vendorOrStation,
                    notes = titleOrNotes,
                    isKwh = type == "CHARGE" || isElectricDefault,
                    chargerType = cols.getOrNull(8)?.trim().orEmpty(),
                    batteryStartPercent = cols.getOrNull(9)?.trim()?.toIntOrNull()?.takeIf { it in 0..100 },
                    batteryEndPercent = cols.getOrNull(10)?.trim()?.toIntOrNull()?.takeIf { it in 0..100 }
                )
            } else {
                val cost = parseAmount(cols[6])
                if (cost == null || cost < 0.0) { invalid++; continue }
                val cat = runCatching { ExpenseCategory.valueOf(type) }.getOrDefault(ExpenseCategory.OTHER)
                val title = titleOrNotes.ifBlank { cat.label }
                if (!seenExpense.add(expenseKey(date, cat, cost, title))) { duplicates++; continue }
                expenses += ExpenseMigration.migrateLog(
                    ExpenseLog(
                        vehicleId = vehicleId,
                        date = date,
                        odometerKm = odo,
                        category = cat,
                        title = title,
                        cost = cost,
                        vendor = vendorOrStation,
                        billId = cols.getOrNull(7)?.trim().orEmpty()
                    )
                )
            }
        }
        return Result(fuel, expenses, invalid, duplicates, ignored)
    }

    private val EXPORT_ONLY_TYPES = setOf("SERVICE", "DOCUMENT", "TRIP")

    /** CSV-safe text: doubles quotes, flattens line breaks and defuses spreadsheet formulas (=, +, -, @). */
    fun csvField(value: String): String {
        var v = value.replace("\r", " ").replace("\n", " ")
        if (v.isNotEmpty() && v[0] in "=+-@\t") v = "'$v"
        return "\"" + v.replace("\"", "\"\"") + "\""
    }

    /** Plain decimal text (never scientific notation, no float noise like 45.599999999999994). */
    fun number(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "0"
        val s = java.math.BigDecimal(v).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        return if (s.scale() < 0) s.setScale(0).toPlainString() else s.toPlainString()
    }
}
