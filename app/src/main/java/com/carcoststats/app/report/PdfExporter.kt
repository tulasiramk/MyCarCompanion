package com.carcoststats.app.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.ui.screens.formatCurrency
import com.carcoststats.app.ui.screens.formatCurrencyDecimal
import com.carcoststats.app.ui.screens.formatKm
import java.io.File
import java.time.LocalDate

object PdfExporter {

    fun export(context: Context, state: CarCostDataState): Uri {
        val p = state.carProfile
        val s = state.stats
        val cur = p.currencySymbol
        val b = PdfBuilder()

        b.newPage()
        b.line("My Car Companion - Cost Report", b.title, 28f)
        val reg = if (p.registrationNumber.isNotBlank()) "  (${p.registrationNumber})" else ""
        b.line("${p.name}$reg", b.bold, 16f)
        b.line("Generated ${LocalDate.now()}   |   Odometer ${formatKm(s.currentOdometerKm)}   |   Driven ${formatKm(s.totalDistanceKm)}", b.text, 22f)

        b.line("Summary", b.heading, 18f)
        b.kv("Purchase cost", formatCurrency(s.totalPurchaseCost, cur))
        b.kv("Running cost", formatCurrency(s.totalRunningCost, cur))
        if (s.totalInsuranceBenefit > 0) b.kv("Insurance benefit (paid by insurer)", formatCurrency(s.totalInsuranceBenefit, cur))
        if (s.totalEmiInterestCost > 0) b.kv("Loan interest", formatCurrency(s.totalEmiInterestCost, cur))
        if (s.remainingLoanBalance > 0) b.kv("Remaining loan balance", formatCurrency(s.remainingLoanBalance, cur))
        b.kv("Total cost of ownership (purchase + running + interest)", formatCurrency(s.totalOwnershipCost, cur))
        b.kv("Running cost per km", formatCurrencyDecimal(s.runningCostPerKm, cur))
        b.kv("Total cost per km", formatCurrencyDecimal(s.totalCostPerKm, cur))
        if (s.averageFuelEconomyKmPerL > 0) b.kv("Average fuel economy", String.format("%.2f km/L", s.averageFuelEconomyKmPerL))
        if (s.avgPricePerLiter > 0) b.kv("Average fuel price", formatCurrencyDecimal(s.avgPricePerLiter, cur) + "/L")
        b.gap(8f)

        b.line("Spend by category", b.heading, 18f)
        listOf(
            "Fuel" to s.totalFuelCost,
            "Service" to s.totalServiceCost,
            "Maintenance" to s.totalMaintenanceCost,
            "Spares" to s.totalSparesCost,
            "Repair" to s.totalRepairCost,
            "Accessories" to s.totalAccessoriesCost,
            "Insurance" to s.totalInsuranceCost,
            "Toll" to s.totalTollCost,
            "Parking" to s.totalParkingCost,
            "Fines" to s.totalFinesCost,
            "Tax / Other" to s.totalOtherCost
        ).filter { it.second > 0 }.forEach { (label, amount) -> b.kv(label, formatCurrency(amount, cur)) }
        b.gap(8f)

        if (s.yearlyBreakdown.isNotEmpty()) {
            b.line("By year", b.heading, 18f)
            s.yearlyBreakdown.forEach { y ->
                b.kv(y.year, "${formatCurrency(y.totalCost, cur)}  (fuel ${formatCurrency(y.fuelCost, cur)})")
            }
            b.gap(8f)
        }

        if (state.fuelLogs.isNotEmpty()) {
            b.line("Fuel log", b.heading, 18f)
            val xs = listOf(36f, 100f, 170f, 235f, 310f, 380f)
            b.row(listOf("Date", "Odometer", "Litres", "Cost", "km/L", "Station"), xs, b.bold)
            state.fuelLogs.forEach { item ->
                val l = item.log
                b.row(
                    listOf(
                        l.date,
                        l.odometerKm.toString(),
                        String.format("%.2f", l.liters),
                        formatCurrency(l.totalCost, cur),
                        item.economyKmPerLiter?.let { String.format("%.1f", it) } ?: "-",
                        l.station
                    ),
                    xs, b.text
                )
            }
            b.gap(8f)
        }

        if (state.expenseLogs.isNotEmpty()) {
            b.line("Expenses", b.heading, 18f)
            val xs = listOf(36f, 100f, 160f, 240f, 390f, 490f)
            b.row(listOf("Date", "Odometer", "Category", "Title", "Vendor", "Cost"), xs, b.bold)
            state.expenseLogs.forEach { e ->
                b.row(
                    listOf(e.date, e.odometerKm.toString(), e.category.label, e.title, e.vendor, formatCurrency(e.cost, cur)),
                    xs, b.text
                )
            }
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = p.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "car" }
        val file = File(dir, "MyCarCompanion_${safeName}_${LocalDate.now()}.pdf")
        b.finish(file)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private class PdfBuilder {
        private val doc = PdfDocument()
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var pageNo = 0
        private var y = 0f

        val text = Paint().apply { textSize = 10f; isAntiAlias = true; color = Color.BLACK }
        val bold = Paint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        val heading = Paint(bold).apply { textSize = 13f; color = Color.rgb(30, 58, 95) }
        val title = Paint(bold).apply { textSize = 20f; color = Color.rgb(30, 58, 95) }

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo += 1
            val info = PdfDocument.PageInfo.Builder(595, 842, pageNo).create()
            val p = doc.startPage(info)
            page = p
            canvas = p.canvas
            y = 44f
        }

        private fun ensureRoom() {
            if (y > 800f) newPage()
        }

        fun gap(h: Float) { y += h }

        fun line(s: String, paint: Paint, advance: Float) {
            ensureRoom()
            canvas?.drawText(s, 36f, y, paint)
            y += advance
        }

        fun kv(label: String, value: String) {
            ensureRoom()
            canvas?.drawText(label, 36f, y, text)
            canvas?.drawText(value, 300f, y, bold)
            y += 15f
        }

        fun row(cols: List<String>, xs: List<Float>, paint: Paint) {
            ensureRoom()
            cols.forEachIndexed { i, c ->
                val maxChars = if (i + 1 < xs.size) ((xs[i + 1] - xs[i]) / 5.2f).toInt().coerceAtLeast(4) else 18
                canvas?.drawText(c.take(maxChars), xs[i], y, paint)
            }
            y += 14f
        }

        fun finish(file: File) {
            page?.let { doc.finishPage(it) }
            file.outputStream().use { doc.writeTo(it) }
            doc.close()
        }
    }
}
