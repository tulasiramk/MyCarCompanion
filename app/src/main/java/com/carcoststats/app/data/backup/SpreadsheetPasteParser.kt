package com.carcoststats.app.data.backup

import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.domain.fuel.fuelEntryWarnings
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

data class ParsedPasteRow(
    val rowNumber: Int,
    val rawLine: String,
    val date: String,
    val odometerKm: Int?,
    val quantity: Double?,
    val totalCost: Double?,
    val station: String,
    val log: FuelLog?,
    val error: String?,
    val warnings: List<String> = emptyList()
)

data class ParsedPasteResult(
    val delimiter: Char,
    val detectedDatePattern: String,
    val rows: List<ParsedPasteRow>,
    val skippedHeader: Boolean
) {
    val validLogs: List<FuelLog> get() = rows.mapNotNull { it.log }
    val validCount: Int get() = validLogs.size
    val errorCount: Int get() = rows.count { it.error != null }
    val warningCount: Int get() = rows.count { it.log != null && it.warnings.isNotEmpty() }
}

object SpreadsheetPasteParser {

    private val CANDIDATE_DELIMITERS = listOf('	', ';', ',')

    private val UNAMB_FORMATS = listOf(
        "yyyy-MM-dd",
        "yyyy/MM/dd",
        "dd.MM.yyyy",
        "d.M.yyyy",
        "dd MMM yyyy",
        "d MMM yyyy",
        "dd-MMM-yyyy",
        "d-MMM-yyyy"
    )

    private val DAY_FIRST_SLASH = listOf("dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "d-M-yyyy")
    private val MONTH_FIRST_SLASH = listOf("MM/dd/yyyy", "M/d/yyyy", "MM-dd-yyyy", "M-d-yyyy")

    /** Splits a single delimited line respecting double-quoted fields. */
    fun splitDelimitedLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }

    /** Auto-detects tab, semicolon, or comma delimiter from the pasted lines. */
    fun detectDelimiter(lines: List<String>): Char {
        val sample = lines.take(10)
        if (sample.isEmpty()) return ','
        var best = '	'
        var bestScore = -1
        for (delim in CANDIDATE_DELIMITERS) {
            val counts = sample.map { splitDelimitedLine(it, delim).size }
            val usable = counts.count { it >= 4 }
            val consistent = if (counts.distinct().size == 1 && counts.first() >= 4) 5 else 0
            val score = usable * 10 + consistent
            if (score > bestScore) {
                bestScore = score
                best = delim
            }
        }
        return if (bestScore > 0) best else ','
    }

    fun delimiterLabel(delimiter: Char): String = when (delimiter) {
        '	' -> "Tab"
        ';' -> "Semicolon"
        ',' -> "Comma"
        else -> delimiter.toString()
    }

    private fun looksLikeHeader(cols: List<String>): Boolean {
        val joined = cols.joinToString(" ").lowercase(Locale.US)
        val hasKeywords = listOf("date", "odo", "odometer", "km", "litre", "liter", "kwh", "cost", "amount", "total", "station")
            .count { it in joined } >= 2
        val firstIsDate = parseDate(cols.firstOrNull().orEmpty(), preferMonthFirst = false).first != null
        return hasKeywords && !firstIsDate
    }

    /**
     * Scans all date tokens to decide whether ambiguous `xx/yy/yyyy` dates are `MM/dd/yyyy` or `dd/MM/yyyy`.
     * Returns true if any token has second component > 12 (forcing month-first).
     */
    fun detectMonthFirst(dateTokens: List<String>, defaultLocale: Locale = Locale.getDefault()): Boolean {
        val slashOrDash = Regex("""^(\d{1,2})[/-](\d{1,2})[/-](\d{4})$""")
        var sawFirstGt12 = false
        var sawSecondGt12 = false
        for (token in dateTokens) {
            val m = slashOrDash.matchEntire(token.trim()) ?: continue
            val a = m.groupValues[1].toIntOrNull() ?: continue
            val b = m.groupValues[2].toIntOrNull() ?: continue
            if (a > 12) sawFirstGt12 = true
            if (b > 12) sawSecondGt12 = true
        }
        return when {
            sawFirstGt12 && !sawSecondGt12 -> false
            sawSecondGt12 && !sawFirstGt12 -> true
            else -> defaultLocale.country.equals("US", ignoreCase = true)
        }
    }

    /** Parses a date string into (ISO yyyy-MM-dd, matchedPattern), or (null, "") if invalid. */
    fun parseDate(raw: String, preferMonthFirst: Boolean = false): Pair<String?, String> {
        val clean = raw.trim()
        if (clean.isEmpty()) return null to ""
        val ordered = UNAMB_FORMATS + if (preferMonthFirst) {
            MONTH_FIRST_SLASH + DAY_FIRST_SLASH
        } else {
            DAY_FIRST_SLASH + MONTH_FIRST_SLASH
        }
        for (pattern in ordered) {
            val strictPattern = pattern.replace("yyyy", "uuuu")
            val fmt = DateTimeFormatter.ofPattern(strictPattern, Locale.ENGLISH)
                .withResolverStyle(ResolverStyle.STRICT)
            val parsed = runCatching { LocalDate.parse(clean, fmt) }.getOrNull()
            if (parsed != null) return parsed.toString() to pattern
        }
        return null to ""
    }

    private fun parseNumber(raw: String): Double? {
        val cleaned = raw.trim()
            .replace(Regex("""[₹$€£¥,\s]"""), "")
            .replace(Regex("""[a-zA-Z]+$"""), "")
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }

    fun parse(
        rawText: String,
        fuelType: FuelType = FuelType.PETROL,
        existingLogs: List<FuelLog> = emptyList(),
        avgPrice: Double = 0.0,
        today: LocalDate = LocalDate.now(),
        defaultLocale: Locale = Locale.getDefault()
    ): ParsedPasteResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return ParsedPasteResult(',', "yyyy-MM-dd", emptyList(), skippedHeader = false)
        }

        val delimiter = detectDelimiter(lines)
        val splitLines = lines.map { it to splitDelimitedLine(it, delimiter) }
        val skipHeader = looksLikeHeader(splitLines.first().second)
        val dataLines = if (skipHeader) splitLines.drop(1) else splitLines

        val dateTokens = dataLines.mapNotNull { (_, cols) -> cols.firstOrNull() }
        val monthFirst = detectMonthFirst(dateTokens, defaultLocale)
        var detectedPattern = "yyyy-MM-dd"

        val parsedRows = mutableListOf<ParsedPasteRow>()
        val runningLogs = existingLogs.toMutableList()
        val runningAvgPrice = if (avgPrice > 0.0) {
            avgPrice
        } else {
            val totalQty = existingLogs.sumOf { it.liters }
            if (totalQty > 0.0) existingLogs.sumOf { it.totalCost } / totalQty else 0.0
        }

        dataLines.forEachIndexed { idx, (rawLine, cols) ->
            val rowNum = idx + 1
            if (cols.size < 4) {
                parsedRows += ParsedPasteRow(
                    rowNumber = rowNum,
                    rawLine = rawLine,
                    date = cols.getOrElse(0) { "" },
                    odometerKm = null,
                    quantity = null,
                    totalCost = null,
                    station = "",
                    log = null,
                    error = "Expected at least 4 columns (date, odometer, ${fuelType.quantityUnit}, cost)."
                )
                return@forEachIndexed
            }

            val (isoDate, pattern) = parseDate(cols[0], preferMonthFirst = monthFirst)
            if (isoDate != null && pattern.isNotEmpty()) detectedPattern = pattern

            val odo = parseNumber(cols[1])?.toInt()
            val qty = parseNumber(cols[2])
            val cost = parseNumber(cols[3])
            val station = cols.getOrNull(4)?.trim().orEmpty()

            val err = when {
                isoDate == null -> "Invalid date '${cols[0]}'"
                odo == null || odo < 0 -> "Invalid odometer '${cols[1]}'"
                qty == null || qty <= 0.0 -> "Invalid ${fuelType.quantityUnit} '${cols[2]}'"
                cost == null || cost <= 0.0 -> "Invalid cost '${cols[3]}'"
                else -> null
            }

            if (err != null) {
                parsedRows += ParsedPasteRow(
                    rowNumber = rowNum,
                    rawLine = rawLine,
                    date = isoDate ?: cols[0],
                    odometerKm = odo,
                    quantity = qty,
                    totalCost = cost,
                    station = station,
                    log = null,
                    error = err
                )
            } else {
                val log = FuelLog(
                    date = isoDate!!,
                    odometerKm = odo!!,
                    liters = qty!!,
                    totalCost = cost!!,
                    isFullTank = true,
                    station = station,
                    isKwh = fuelType.isElectric
                )
                val warnings = fuelEntryWarnings(
                    others = runningLogs,
                    date = log.date,
                    odometerKm = log.odometerKm,
                    liters = log.liters,
                    totalCost = log.totalCost,
                    isFullTank = log.isFullTank,
                    avgPricePerLiter = runningAvgPrice,
                    today = today,
                    fuelType = fuelType
                )
                runningLogs += log
                parsedRows += ParsedPasteRow(
                    rowNumber = rowNum,
                    rawLine = rawLine,
                    date = log.date,
                    odometerKm = log.odometerKm,
                    quantity = log.liters,
                    totalCost = log.totalCost,
                    station = station,
                    log = log,
                    error = null,
                    warnings = warnings
                )
            }
        }

        return ParsedPasteResult(
            delimiter = delimiter,
            detectedDatePattern = detectedPattern,
            rows = parsedRows,
            skippedHeader = skipHeader
        )
    }
}
