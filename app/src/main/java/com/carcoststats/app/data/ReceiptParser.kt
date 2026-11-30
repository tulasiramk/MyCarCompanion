package com.carcoststats.app.data

import java.time.LocalDate

/**
 * What the parser thinks a receipt says. These are suggestions only: the app shows them as tappable
 * options and never saves them without the user choosing and confirming.
 */
data class ReceiptSuggestions(
    val merchants: List<String>,
    /** ISO dates (yyyy-MM-dd), most likely first. */
    val dates: List<String>,
    /** Possible totals, most likely first. */
    val amounts: List<Double>,
    /** Possible fuel quantities in litres, most likely first. */
    val liters: List<Double>,
    val rawText: String
) {
    val isEmpty: Boolean get() = merchants.isEmpty() && dates.isEmpty() && amounts.isEmpty() && liters.isEmpty()
}

/** Turns raw OCR text into merchant / date / amount suggestions. Pure Kotlin so it can be unit-tested. */
object ReceiptParser {
    private val MONTHS = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12
    )
    private const val MONTH_NAMES = "jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec"

    fun parse(text: String, today: LocalDate = LocalDate.now()): ReceiptSuggestions = ReceiptSuggestions(
        merchants = findMerchants(text),
        dates = findDates(text, today),
        amounts = findAmounts(text),
        liters = findLiters(text),
        rawText = text.trim()
    )

    /**
     * Fixes common OCR letter/digit mix-ups inside tokens that are mostly numeric
     * (O -> 0, l / I / | -> 1), e.g. "1O/O3/2O26" -> "10/03/2026" and "Rs.1,2OO.OO" -> "Rs.1,200.00".
     * Ordinary words are left alone.
     */
    private val NUMERIC_TOKEN = Regex("""^((?:₹|Rs\.?|INR)?)([0-9OolI|,./\-:]+)$""", RegexOption.IGNORE_CASE)

    fun fixNumericTokens(text: String): String =
        Regex("\\S+").replace(text) { m ->
            val parts = NUMERIC_TOKEN.find(m.value)
            if (parts != null && parts.groupValues[2].any { it.isDigit() }) {
                val fixed = parts.groupValues[2].map { ch -> when (ch) { 'O', 'o' -> '0'; 'l', 'I', '|' -> '1'; else -> ch } }
                parts.groupValues[1] + fixed.joinToString("")
            } else m.value
        }

    // ------------------------------------------------------------------ dates

    fun findDates(text: String, today: LocalDate = LocalDate.now()): List<String> {
        val t = fixNumericTokens(text)
        val hits = mutableListOf<Pair<Int, String>>()

        fun add(index: Int, y: Int, m: Int, d: Int) {
            val date = runCatching { LocalDate.of(y, m, d) }.getOrNull() ?: return
            if (date.year < 2000 || date.isAfter(today.plusDays(1))) return
            hits += index to date.toString()
        }
        fun year(s: String): Int = if (s.length == 2) 2000 + s.toInt() else s.toInt()

        // 12/03/2026, 12-03-26, 12.03.2026 (day first, as on Indian receipts; swapped if only month-first makes sense)
        Regex("""(?<!\d)(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{4}|\d{2})(?!\d)""").findAll(t).forEach { m ->
            var d = m.groupValues[1].toInt()
            var mo = m.groupValues[2].toInt()
            if (mo > 12 && d <= 12) { val x = d; d = mo; mo = x }
            add(m.range.first, year(m.groupValues[3]), mo, d)
        }
        // 2026-03-12
        Regex("""(?<!\d)(\d{4})[/\-.](\d{1,2})[/\-.](\d{1,2})(?!\d)""").findAll(t).forEach { m ->
            add(m.range.first, m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        // 12 Mar 2026, 12-Mar-26
        Regex("""(?<!\d)(\d{1,2})(?:st|nd|rd|th)?[ \-.]*($MONTH_NAMES)[a-z]*[ ,\-.]*(\d{4}|\d{2})(?!\d)""", RegexOption.IGNORE_CASE).findAll(t).forEach { m ->
            add(m.range.first, year(m.groupValues[3]), MONTHS[m.groupValues[2].lowercase()] ?: return@forEach, m.groupValues[1].toInt())
        }
        // Mar 12, 2026
        Regex("""\b($MONTH_NAMES)[a-z]*\.?\s*(\d{1,2})(?:st|nd|rd|th)?,?\s*(\d{4})(?!\d)""", RegexOption.IGNORE_CASE).findAll(t).forEach { m ->
            add(m.range.first, m.groupValues[3].toInt(), MONTHS[m.groupValues[1].lowercase()] ?: return@forEach, m.groupValues[2].toInt())
        }
        return hits.sortedBy { it.first }.map { it.second }.distinct().take(3)
    }

    // ---------------------------------------------------------------- amounts

    private val NUMBER = Regex(
        """(?<![A-Za-z0-9/\-:])(?:(?:₹|Rs\.?|INR)\s*)?(\d{1,3}(?:,\d{2,3})+(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)(?![A-Za-z0-9/\-:]|[.,]\d)""",
        RegexOption.IGNORE_CASE
    )
    private val SKIP_LINE = Regex(
        """\b(gstin|gst\s*no|phone|ph|mob|mobile|tel|pin|pincode|invoice\s*no|bill\s*no|receipt\s*no|token|vehicle|veh|reg|order\s*no|trans(?:action)?\s*(?:id|no)|ref|rrn|utr|auth|card\s*no|a/c|call)\b"""
    )
    private val MONTH_WORD = Regex("""\b($MONTH_NAMES)[a-z]*\b""", RegexOption.IGNORE_CASE)

    /** Lines ready for number scanning: OCR digit fixes, "850/-" -> "850", and a space after "Total:850". */
    private fun prepareLines(text: String): List<String> =
        fixNumericTokens(text.replace(Regex("(?<=[A-Za-z]):(?=\\S)"), ": ")).lines().map { it.replace("/-", " ") }

    private fun keywordScore(lower: String): Int = when {
        "grand total" in lower -> 100
        Regex("""(total|net|bill)\s*(amount|amt|payable)|amount\s*(payable|due)|net\s*payable|payable""").containsMatchIn(lower) -> 90
        "total" in lower && listOf("sub total", "subtotal", "total qty", "total items", "total tax", "total gst", "total discount", "total saving")
            .none { it in lower } -> 70
        "amount" in lower || "amt" in lower -> 40
        "sub total" in lower || "subtotal" in lower -> 20
        else -> 0
    }

    private val PENALISED = Regex("""\b(cgst|sgst|igst|gst|tax|vat|discount|saving|savings|change|balance|rate|price|qty|quantity|mrp|round|per)\b|/\s*l\b|per\s*ltr""")

    fun findAmounts(text: String): List<Double> {
        val lines = prepareLines(text)
        val best = LinkedHashMap<Double, Int>()
        lines.forEachIndexed { i, line ->
            val lower = line.lowercase()
            if (SKIP_LINE.containsMatchIn(lower)) return@forEachIndexed
            // A label on its own line ("TOTAL") applies to the number on the next line
            val prev = lines.getOrNull(i - 1)?.lowercase().orEmpty()
            val kw = maxOf(keywordScore(lower), if (prev.none { it.isDigit() }) keywordScore(prev) else 0)
            val penalty = if (kw >= 90) 0 else if (PENALISED.containsMatchIn(lower)) 40 else 0
            val hasMonth = MONTH_WORD.containsMatchIn(line)
            NUMBER.findAll(line).forEach { m ->
                val raw = m.groupValues[1]
                val value = raw.replace(",", "").toDoubleOrNull() ?: return@forEach
                val isInteger = !raw.contains('.')
                if (value <= 0.0 || value >= 10_000_000.0) return@forEach
                if (isInteger && raw.replace(",", "").length >= 10) return@forEach     // phone numbers, ids
                if (isInteger && hasMonth && raw.length <= 4) return@forEach          // "12 Mar 2026"
                var score = kw - penalty + (i * 10 / lines.size.coerceAtLeast(1))
                if (m.value.length > raw.length) score += 10                           // had a currency marker
                if (!isInteger) score += 5
                if (score > (best[value] ?: Int.MIN_VALUE)) best[value] = score
            }
        }
        return best.entries.sortedWith(compareByDescending<Map.Entry<Double, Int>> { it.value }.thenByDescending { it.key })
            .map { it.key }.take(3)
    }

    // ----------------------------------------------------------------- litres

    private val LITER_LINE = Regex("""\b(qty|quantity|volume|vol|litres?|liters?|ltrs?|ltr)\b""", RegexOption.IGNORE_CASE)

    fun findLiters(text: String): List<Double> {
        val found = LinkedHashSet<Double>()
        prepareLines(text).forEach { line ->
            if (!LITER_LINE.containsMatchIn(line)) return@forEach
            NUMBER.findAll(line).forEach { m ->
                val raw = m.groupValues[1]
                val v = raw.replace(",", "").toDoubleOrNull() ?: return@forEach
                if (raw.contains('.') && v in 0.5..500.0) found += v
            }
        }
        return found.take(3)
    }

    // -------------------------------------------------------------- merchants

    
    private val NOT_A_NAME_PHRASES = listOf(
        "tax invoice",
        "invoice",
        "receipt",
        "cash memo",
        "bill",
        "gstin",
        "phone",
        "customer",
        "duplicate",
        "original",
        "thank",
        "welcome",
        "address"
    )

    private val NOT_A_NAME_WORDS = setOf(
        "gst", "vat", "tel", "mob", "mobile",
        "date", "time", "copy", "www", "http"
    )

    private fun isNotMerchantName(line: String): Boolean {
        val lower = line.lowercase()

        if ('@' in line) return true
        if ("www." in lower || "http" in lower) return true
        if ("ph:" in lower || "ph." in lower) return true

        if (NOT_A_NAME_PHRASES.any { lower.contains(it) }) return true

                val words = mutableListOf<String>()
        val currentWord = StringBuilder()

        for (ch in lower) {
            if (ch.isLetterOrDigit()) {
                currentWord.append(ch)
            } else {
                if (currentWord.isNotEmpty()) {
                    words.add(currentWord.toString())
                    currentWord.clear()
                }
            }
        }

        if (currentWord.isNotEmpty()) {
            words.add(currentWord.toString())
        }

        if (words.any { it in NOT_A_NAME_WORDS }) return true

        if (words.any { it in NOT_A_NAME_WORDS }) return true

        if (lower.startsWith("no:") || lower.startsWith("no.")) return true

        return false
    }

    fun findMerchants(text: String): List<String> {
        val candidates = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(8)

        val names = mutableListOf<String>()

        for (line in candidates) {
            val cleaned = line.trim { !it.isLetterOrDigit() }
            val letters = cleaned.count { it.isLetter() }
            val visible = cleaned.count { !it.isWhitespace() }

            if (letters < 3 || visible == 0 || letters * 2 < visible) continue
            if (cleaned.length > 40) continue
            if (isNotMerchantName(cleaned)) continue

            if (findDates(cleaned, LocalDate.of(2100, 1, 1)).isNotEmpty()) continue

            if (cleaned !in names) names += cleaned
            if (names.size == 3) break
        }

        return names
    }
}
