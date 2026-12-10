package com.carcoststats.app.platform.report

import com.carcoststats.app.ui.common.FuelWords
import androidx.annotation.StringRes
import com.carcoststats.app.R
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.economyUnitLabel
import com.carcoststats.app.data.model.formatEconomy
import com.carcoststats.app.data.model.formatEconomyValue
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.documentStatus
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.domain.costs.TimelineDisplayItem
import com.carcoststats.app.domain.costs.TimelineLogic
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.domain.trips.summarizeAllTrips
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.VehicleCostStandard
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatPerKm
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatKm
import java.io.File
import java.time.LocalDate
import com.carcoststats.app.data.trips.Trip

fun interface PdfStringProvider {
    fun get(@StringRes resId: Int, vararg args: Any): String
}

class ContextPdfStringProvider(private val context: Context) : PdfStringProvider {
    override fun get(@StringRes resId: Int, vararg args: Any): String =
        if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
}

object PdfExporter {

    fun export(
        context: Context,
        state: CarCostDataState,
        range: DateRange = DateRange.ALL,
        costOptions: VehicleCostOptions = VehicleCostOptions(),
        strings: PdfStringProvider = ContextPdfStringProvider(context)
    ): Uri {
        val p = state.carProfile
        val s = state.stats
        val cur = p.currencySymbol
        val b = PdfBuilder()

        val periodFuel = state.fuelLogs.filter { inDateRange(it.log.date, range) }
        val periodExpenses = state.expenseLogs.filter { inDateRange(it.date, range) }
        val fuelTotal = periodFuel.sumOf { it.log.totalCost }
        val otherTotal = periodExpenses.sumOf { it.cost }
        val periodTotal = fuelTotal + otherTotal

        b.newPage()
        b.line(strings.get(R.string.pdf_report_title), b.title, 26f)
        val reg = if (p.registrationNumber.isNotBlank()) "  (${p.registrationNumber})" else ""
        b.line(strings.get(R.string.pdf_period_header, p.name, reg, range.label), b.bold, 16f)
        b.line(strings.get(R.string.pdf_generated_line, LocalDate.now().toString(), formatKm(s.currentOdometerKm), formatKm(s.totalDistanceKm)), b.text, 22f)

        val costSummary = VehicleCostCalculator.calculate(
            profile = p,
            fuelLogs = state.fuelLogs.map { it.log },
            expenseLogs = state.expenseLogs,
            assumptions = state.depreciation,
            options = costOptions,
            range = range,
            maintenanceRecords = state.maintenanceRecords,
            trips = state.trips
        )
        b.line(strings.get(R.string.pdf_summary_heading, range.label), b.heading, 18f)
        b.kv(strings.get(R.string.pdf_period_spend), formatCurrency(periodTotal, cur))
        b.kv(strings.get(R.string.pdf_period_fuel_spend), formatCurrency(fuelTotal, cur))
        b.kv(strings.get(R.string.pdf_period_other_spend), formatCurrency(otherTotal, cur))
        b.kv(VehicleCostStandard.RUNNING_COST, formatCurrency(costSummary.runningCost, cur))
        if (costSummary.recoveryIncome > 0) b.kv(strings.get(R.string.pdf_recovery_income), "-${formatCurrency(costSummary.recoveryIncome, cur)}")
        b.kv(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(costSummary.netOwnershipCost, cur))
        b.kv(VehicleCostStandard.TCO, formatCurrency(costSummary.tco, cur))
        b.kv(VehicleCostStandard.RUNNING_COST_PER_KM, formatPerKm(costSummary.runningCostPerKm, cur))
        b.kv(VehicleCostStandard.NET_OWNERSHIP_COST_PER_KM, formatPerKm(costSummary.netOwnershipCostPerKm, cur))
        b.kv(VehicleCostStandard.TCO_PER_KM, formatPerKm(costSummary.tcoPerKm, cur))
        if (range == DateRange.ALL) {
            b.kv(strings.get(R.string.pdf_purchase_cost), formatCurrency(s.totalPurchaseCost, cur))
            if (s.totalInsuranceBenefit > 0) b.kv(strings.get(R.string.pdf_insurance_benefit), formatCurrency(s.totalInsuranceBenefit, cur))
            if (s.totalEmiInterestCost > 0) b.kv(strings.get(R.string.pdf_loan_interest), formatCurrency(s.totalEmiInterestCost, cur))
            if (s.remainingLoanBalance > 0) b.kv(strings.get(R.string.pdf_remaining_loan), formatCurrency(s.remainingLoanBalance, cur))
        }
        if (costSummary.depreciation > 0) {
            b.kv(strings.get(R.string.pdf_depreciation), formatCurrency(costSummary.depreciation, cur))
        }
        val ft = state.carProfile.fuelType
        val fw = FuelWords.of(ft) { strings.get(it) }
        if (s.averageFuelEconomyKmPerL > 0) b.kv(strings.get(if (ft.isElectric) R.string.pdf_avg_efficiency else R.string.pdf_avg_fuel_economy), formatEconomy(s.averageFuelEconomyKmPerL, 2, fuelType = ft))
        if (s.avgPricePerLiter > 0) b.kv(strings.get(if (ft.isElectric) R.string.pdf_avg_energy_price else R.string.pdf_avg_fuel_price), "${formatCurrencyDecimal(s.avgPricePerLiter, cur)}/${ft.quantityUnit}")
        b.gap(10f)

        val catRows = buildList {
            if (fuelTotal > 0) add(fw.tabLabel to fuelTotal)
            ExpenseCategory.entries.forEach { cat ->
                val sum = periodExpenses.filter { it.category == cat }.sumOf { it.cost }
                if (sum > 0) add(cat.label to sum)
            }
        }.sortedByDescending { it.second }

        if (catRows.isNotEmpty()) {
            b.line(strings.get(R.string.pdf_spend_by_category), b.heading, 18f)
            b.drawCategoryBars(catRows, periodTotal, cur)
            b.gap(10f)
        }

        val monthlyFuel = periodFuel.groupBy { it.log.date.take(7) }.mapValues { (_, v) -> v.sumOf { it.log.totalCost } }
        val monthlyOther = periodExpenses.groupBy { it.date.take(7) }.mapValues { (_, v) -> v.sumOf { it.cost } }
        val months = (monthlyFuel.keys + monthlyOther.keys).distinct().sorted().takeLast(12)
        if (months.size >= 2) {
            b.line(strings.get(R.string.pdf_monthly_spend_trend), b.heading, 18f)
            b.drawMonthlyChart(months.map { m -> Triple(m, monthlyFuel[m] ?: 0.0, monthlyOther[m] ?: 0.0) }, cur, strings)
            b.gap(10f)
        }

        val rawFuel = state.fuelLogs.map { it.log }
        val trips = summarizeAllTrips(state.trips, state.tripLinks, rawFuel, state.expenseLogs)
            .filter { inDateRange(it.trip.startDate, range) }
        if (trips.isNotEmpty()) {
            b.line(strings.get(R.string.pdf_trips_heading, trips.size), b.heading, 18f)
            val xs = listOf(36f, 210f, 320f, 405f, 495f)
            b.row(listOf(strings.get(R.string.pdf_col_trip), strings.get(R.string.pdf_col_start_date), strings.get(R.string.pdf_col_distance), strings.get(R.string.pdf_col_total), strings.get(R.string.pdf_col_cost_per_km)), xs, b.bold)
            trips.forEach { t ->
                b.row(
                    listOf(
                        t.trip.name,
                        t.trip.startDate,
                        t.distanceKm?.let { formatKm(it) } ?: "-",
                        formatCurrency(t.totalCost, cur),
                        t.costPerKm?.let { formatCurrencyDecimal(it, cur) } ?: "-"
                    ),
                    xs, b.text
                )
                if (t.hasCarpool) {
                    b.line(strings.get(R.string.pdf_carpool_line, formatCurrency(t.carpoolIncome, cur), formatCurrency(t.netCost, cur)), b.text, 11f)
                }
            }
            b.gap(8f)
        }

        val categoryNames = state.maintenanceCategories.associate { it.id to it.name }
        val services = state.maintenanceRecords.filter { inDateRange(it.date, range) }
        if (services.isNotEmpty()) {
            b.line(strings.get(R.string.pdf_service_heading, services.size), b.heading, 18f)
            val xs = listOf(36f, 110f, 180f, 330f)
            b.row(listOf(strings.get(R.string.pdf_col_date), strings.get(R.string.pdf_col_odometer), strings.get(R.string.pdf_col_service), strings.get(R.string.pdf_col_notes)), xs, b.bold)
            services.forEach { r ->
                b.row(
                    listOf(r.date, if (r.odometerKm > 0) r.odometerKm.toString() else "-", categoryNames[r.categoryId] ?: strings.get(R.string.pdf_col_service), r.notes),
                    xs, b.text
                )
            }
            b.gap(8f)
        }

        // Documents: titles, types and expiry only (numbers are never printed)
        if (state.documents.isNotEmpty()) {
            b.line(strings.get(R.string.pdf_documents_heading, state.documents.size), b.heading, 18f)
            val xs = listOf(36f, 230f, 380f, 470f)
            b.row(listOf(strings.get(R.string.pdf_col_document), strings.get(R.string.pdf_col_type), strings.get(R.string.pdf_col_expiry), strings.get(R.string.pdf_col_status)), xs, b.bold)
            state.documents.forEach { d ->
                val status = when (documentStatus(d).status) {
                    DocStatus.EXPIRED -> strings.get(R.string.pdf_status_expired)
                    DocStatus.EXPIRING_SOON -> strings.get(R.string.pdf_status_expiring_soon)
                    DocStatus.VALID -> strings.get(R.string.pdf_status_valid)
                    DocStatus.NO_EXPIRY -> "-"
                }
                b.row(listOf(d.title, d.type.label, d.expiryDate.ifBlank { "-" }, status), xs, b.text)
            }
            b.gap(8f)
        }

        if (periodFuel.isNotEmpty()) {
            b.line("${fw.logSectionTitle} (${periodFuel.size})", b.heading, 18f)
            val xs = listOf(36f, 100f, 170f, 235f, 310f, 380f)
            b.row(listOf(strings.get(R.string.pdf_col_date), strings.get(R.string.pdf_col_odometer), if (ft.isElectric) "kWh" else fw.quantityName.substringBefore(" "), strings.get(R.string.pdf_col_cost), ft.fixedEconomyUnit ?: economyUnitLabel, strings.get(R.string.pdf_col_station)), xs, b.bold)
            periodFuel.forEach { item ->
                val l = item.log
                b.row(
                    listOf(
                        l.date,
                        l.odometerKm.toString(),
                        String.format("%.2f", l.liters),
                        formatCurrency(l.totalCost, cur),
                        item.economyKmPerLiter?.let { formatEconomyValue(it, fuelType = ft) } ?: "-",
                        l.station
                    ),
                    xs, b.text
                )
            }
            b.gap(8f)
        }

        if (periodExpenses.isNotEmpty()) {
            b.line(strings.get(R.string.pdf_expenses_heading, periodExpenses.size), b.heading, 18f)
            val xs = listOf(36f, 100f, 160f, 240f, 390f, 490f)
            b.row(listOf(strings.get(R.string.pdf_col_date), strings.get(R.string.pdf_col_odometer), strings.get(R.string.pdf_col_category), strings.get(R.string.pdf_col_title), strings.get(R.string.pdf_col_vendor), strings.get(R.string.pdf_col_cost)), xs, b.bold)
            periodExpenses.forEach { e ->
                b.row(
                    listOf(e.date, e.odometerKm.toString(), e.category.label, e.title, e.vendor, formatCurrency(e.cost, cur)),
                    xs, b.text
                )
            }
            b.gap(8f)
        }

        val timelineAll = TimelineLogic.build(rawFuel, state.expenseLogs, state.maintenanceRecords, categoryNames, state.trips, state.documents)
        val timelineFiltered = TimelineLogic.filter(timelineAll, emptySet(), "", range)
        val timelineItems = TimelineLogic.groupBills(timelineFiltered)
        if (timelineItems.isNotEmpty()) {
            b.line(strings.get(R.string.pdf_timeline_heading, timelineItems.size), b.heading, 18f)
            val xs = listOf(36f, 100f, 155f, 340f, 430f)
            b.row(listOf(strings.get(R.string.pdf_col_date), strings.get(R.string.pdf_col_kind), strings.get(R.string.pdf_col_title_details), strings.get(R.string.pdf_col_odometer), strings.get(R.string.pdf_col_amount)), xs, b.bold)
            timelineItems.forEach { item ->
                when (item) {
                    is TimelineDisplayItem.Single -> {
                        val e = item.entry
                        val titleText = listOf(e.title, e.detail).filter { it.isNotBlank() }.joinToString(" - ")
                        b.row(
                            listOf(
                                e.date,
                                e.kind.label,
                                titleText,
                                if (e.odometerKm > 0) formatKm(e.odometerKm) else "-",
                                e.amount?.let { formatCurrency(it, cur) } ?: "-"
                            ),
                            xs, b.text
                        )
                    }
                    is TimelineDisplayItem.BillGroup -> {
                        val first = item.entries.first()
                        b.row(
                            listOf(
                                first.date,
                                strings.get(R.string.pdf_bill_count, item.entries.size),
                                first.detail.ifBlank { strings.get(R.string.pdf_multi_item_bill) },
                                if (item.odometerKm > 0) formatKm(item.odometerKm) else "-",
                                formatCurrency(item.totalAmount, cur)
                            ),
                            xs, b.bold
                        )
                        item.entries.forEach { sub ->
                            b.row(
                                listOf("", "", "  • ${sub.title}", "", sub.amount?.let { formatCurrency(it, cur) } ?: "-"),
                                xs, b.small
                            )
                        }
                    }
                }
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
        val small = Paint(text).apply { textSize = 8.5f; color = Color.DKGRAY }
        val heading = Paint(bold).apply { textSize = 13f; color = Color.rgb(30, 58, 95) }
        val title = Paint(bold).apply { textSize = 20f; color = Color.rgb(30, 58, 95) }
        private val barTrack = Paint().apply { color = Color.rgb(232, 238, 245); style = Paint.Style.FILL }
        private val barTeal = Paint().apply { color = Color.rgb(13, 148, 136); style = Paint.Style.FILL }
        private val barAmber = Paint().apply { color = Color.rgb(245, 158, 11); style = Paint.Style.FILL }
        private val gridPaint = Paint().apply { color = Color.rgb(220, 226, 234); strokeWidth = 0.8f }

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo += 1
            val info = PdfDocument.PageInfo.Builder(595, 842, pageNo).create()
            val p = doc.startPage(info)
            page = p
            canvas = p.canvas
            y = 44f
        }

        private fun ensureRoom(needed: Float = 20f) {
            if (y + needed > 810f) newPage()
        }

        fun gap(h: Float) { y += h }

        fun line(s: String, paint: Paint, advance: Float) {
            ensureRoom(advance)
            canvas?.drawText(s, 36f, y, paint)
            y += advance
        }

        fun kv(label: String, value: String) {
            ensureRoom(16f)
            canvas?.drawText(label, 36f, y, text)
            canvas?.drawText(value, 300f, y, bold)
            y += 15f
        }

        fun drawCategoryBars(rows: List<Pair<String, Double>>, total: Double, cur: String) {
            val maxVal = rows.maxOf { it.second }.coerceAtLeast(1.0)
            val barLeft = 175f
            val barWidth = 220f
            rows.forEach { (label, amount) ->
                ensureRoom(18f)
                val pct = if (total > 0) (amount / total * 100).toInt() else 0
                canvas?.drawText(label.take(22), 36f, y, text)
                canvas?.drawRoundRect(RectF(barLeft, y - 9f, barLeft + barWidth, y + 1f), 3f, 3f, barTrack)
                val fillW = (barWidth * (amount / maxVal)).toFloat().coerceAtLeast(3f)
                canvas?.drawRoundRect(RectF(barLeft, y - 9f, barLeft + fillW, y + 1f), 3f, 3f, barTeal)
                canvas?.drawText("${formatCurrency(amount, cur)} ($pct%)", 410f, y, bold)
                y += 16f
            }
        }

        fun drawMonthlyChart(months: List<Triple<String, Double, Double>>, cur: String, strings: PdfStringProvider) {
            val chartH = 95f
            ensureRoom(chartH + 40f)
            val maxTotal = months.maxOf { it.second + it.third }.coerceAtLeast(1.0)
            val left = 36f
            val width = 520f
            val top = y + 6f
            val bottom = top + chartH

            listOf(0f, 0.5f, 1f).forEach { frac ->
                val gy = top + chartH * frac
                canvas?.drawLine(left, gy, left + width, gy, gridPaint)
            }
            val slotW = width / months.size
            val barW = (slotW * 0.58f).coerceAtMost(28f)
            months.forEachIndexed { idx, (ym, fuel, other) ->
                val cx = left + slotW * idx + (slotW - barW) / 2f
                val fuelH = (chartH * (fuel / maxTotal)).toFloat()
                val otherH = (chartH * (other / maxTotal)).toFloat()
                if (fuelH > 0f) {
                    canvas?.drawRect(cx, bottom - fuelH, cx + barW, bottom, barTeal)
                }
                if (otherH > 0f) {
                    canvas?.drawRect(cx, bottom - fuelH - otherH, cx + barW, bottom - fuelH, barAmber)
                }
                canvas?.drawText(ym.takeLast(5), cx - 2f, bottom + 11f, small)
            }
            canvas?.drawText(strings.get(R.string.pdf_chart_legend, formatCurrency(maxTotal, cur)), left, bottom + 24f, small)
            y = bottom + 34f
        }

        fun row(cols: List<String>, xs: List<Float>, paint: Paint) {
            ensureRoom(16f)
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
