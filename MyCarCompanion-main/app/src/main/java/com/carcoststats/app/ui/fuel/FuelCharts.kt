package com.carcoststats.app.ui.fuel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.economyUnitLabel
import com.carcoststats.app.data.model.formatEconomy
import com.carcoststats.app.data.model.formatQuantity
import com.carcoststats.app.data.model.priceUnitSuffix
import com.carcoststats.app.domain.costs.barIndexForX
import com.carcoststats.app.domain.costs.chartIndexForX
import com.carcoststats.app.domain.costs.describeMonthlyFuelChart
import com.carcoststats.app.domain.costs.describePriceChart
import com.carcoststats.app.domain.costs.normalizedYFraction
import com.carcoststats.app.domain.costs.prepareMonthlyFuelYoY
import com.carcoststats.app.domain.fuel.MonthlyFuel
import com.carcoststats.app.domain.fuel.PricePoint
import com.carcoststats.app.domain.fuel.VehicleFuelSummary
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatCurrencyDecimalMasked
import com.carcoststats.app.ui.common.formatCurrencyMasked
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private fun fuelMonthLabel(key: String): String = runCatching {
    val ym = YearMonth.parse(key)
    "${ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${ym.year % 100}"
}.getOrDefault(key)

/** Fuel/charging spend per month. Tap or drag to inspect a month, or toggle year-on-year comparison. */
@Composable
fun MonthlyFuelChart(
    months: List<MonthlyFuel>,
    cur: String,
    allFuelLogs: List<FuelLog> = emptyList(),
    maskAmounts: Boolean = false
) {
    val fmtCurrency = if (maskAmounts) ::formatCurrencyMasked else ::formatCurrency
    val fmtDecimal = if (maskAmounts) ::formatCurrencyDecimalMasked else ::formatCurrencyDecimal
    var selected by remember(months) { mutableIntStateOf(-1) }
    var compareYoY by remember { mutableStateOf(false) }
    val isEv = DisplayUnits.fuelType.isElectric
    val yoyBuckets = remember(allFuelLogs, months, compareYoY) {
        if (compareYoY) prepareMonthlyFuelYoY(allFuelLogs, months) else emptyList()
    }
    val maxCost = if (compareYoY && yoyBuckets.isNotEmpty()) {
        yoyBuckets.maxOf { maxOf(it.currentAmount, it.previousAmount) }.coerceAtLeast(1.0)
    } else {
        months.maxOf { it.cost }.coerceAtLeast(1.0)
    }
    val talkBackDesc = remember(months, isEv, maxCost, cur, maskAmounts) {
        describeMonthlyFuelChart(months, isEv, fmtCurrency(maxCost, cur))
    }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(if (isEv) R.string.fuel_chart_monthly_charging else R.string.fuel_chart_monthly_fuel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (allFuelLogs.isNotEmpty()) {
                    FilterChip(
                        selected = compareYoY,
                        onClick = { compareYoY = !compareYoY },
                        label = { Text(stringResource(R.string.fuel_chart_yoy_chip), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            val sel = months.getOrNull(selected)
            val selYoy = yoyBuckets.getOrNull(selected)
            if (sel != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            if (compareYoY && selYoy != null) {
                                stringResource(R.string.fuel_chart_yoy_month, fuelMonthLabel(sel.month), fmtCurrency(sel.cost, cur), fmtCurrency(selYoy.previousAmount, cur))
                            } else {
                                "${fuelMonthLabel(sel.month)}: ${fmtCurrency(sel.cost, cur)}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${formatQuantity(sel.liters)} • ${pluralStringResource(if (isEv) R.plurals.fuel_chart_charges_count else R.plurals.fuel_chart_fills_count, sel.fills, sel.fills)} • avg ${fmtDecimal(sel.avgPricePerLiter, cur)}$priceUnitSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else {
                Text(
                    "Tap or drag to inspect • last ${months.size} months",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val gridColor = MaterialTheme.colorScheme.outlineVariant
            val n = months.size
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .semantics { contentDescription = talkBackDesc }
                    .pointerInput(n) {
                        detectTapGestures { o ->
                            val idx = barIndexForX(o.x, size.width.toFloat(), n)
                            selected = if (selected == idx) -1 else idx
                        }
                    }
                    .pointerInput(n) {
                        detectHorizontalDragGestures { change, _ ->
                            selected = barIndexForX(change.position.x, size.width.toFloat(), n)
                        }
                    }
            ) {
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(gridColor.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                if (n <= 0) return@Canvas
                val slotW = size.width / n.toFloat()
                val gap = 4.dp.toPx().coerceAtMost(slotW * 0.25f)
                months.forEachIndexed { i, m ->
                    val alpha = if (selected == -1 || selected == i) 1f else 0.35f
                    val x0 = slotW * i + gap / 2f
                    val colW = (slotW - gap).coerceAtLeast(2f)
                    if (compareYoY && yoyBuckets.size == n) {
                        val b = yoyBuckets[i]
                        val halfW = ((colW - 2.dp.toPx()) / 2f).coerceAtLeast(2f)
                        val hCur = (size.height * (b.currentAmount / maxCost).toFloat()).coerceAtLeast(if (b.currentAmount > 0) 3f else 0f)
                        val hPrev = (size.height * (b.previousAmount / maxCost).toFloat()).coerceAtLeast(if (b.previousAmount > 0) 3f else 0f)
                        if (hPrev > 0f) {
                            drawRoundRect(
                                color = AmberAccent.copy(alpha = alpha * 0.85f),
                                topLeft = Offset(x0, size.height - hPrev),
                                size = Size(halfW, hPrev),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                        if (hCur > 0f) {
                            drawRoundRect(
                                color = TealSecondary.copy(alpha = alpha),
                                topLeft = Offset(x0 + halfW + 2.dp.toPx(), size.height - hCur),
                                size = Size(halfW, hCur),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    } else {
                        val h = (size.height * (m.cost / maxCost).toFloat()).coerceAtLeast(3f)
                        drawRoundRect(
                            color = TealSecondary.copy(alpha = alpha),
                            topLeft = Offset(x0, size.height - h),
                            size = Size(colW, h),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }

            val crossesYears = months.map { it.month.take(4) }.distinct().size > 1
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                months.forEachIndexed { idx, m ->
                    val lbl = runCatching {
                        val ym = YearMonth.parse(m.month)
                        val shortMon = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        if (crossesYears && (idx == 0 || ym.monthValue == 1)) "$shortMon '${ym.year % 100}" else shortMon
                    }.getOrDefault(m.month.takeLast(2))
                    Text(lbl, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
            if (compareYoY) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChartLegendChip(TealSecondary, stringResource(R.string.fuel_chart_this_period))
                    ChartLegendChip(AmberAccent, stringResource(R.string.fuel_chart_last_year))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.home_mid_val, fmtCurrency(maxCost / 2, cur)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.home_max_val, fmtCurrency(maxCost, cur)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ChartLegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** Price per litre/kWh over time. Tap or drag to inspect an entry with a tooltip. */
@Composable
fun FuelPriceChart(
    points: List<PricePoint>,
    cur: String,
    dateFormat: DateFormatOption,
    maskAmounts: Boolean = false
) {
    val fmtDecimal = if (maskAmounts) ::formatCurrencyDecimalMasked else ::formatCurrencyDecimal
    var selected by remember(points) { mutableIntStateOf(points.size - 1) }
    val n = points.size
    val minV = points.minOf { it.pricePerLiter }
    val maxV = points.maxOf { it.pricePerLiter }
    val lineColor = TealSecondary
    val isEv = DisplayUnits.fuelType.isElectric
    val si = selected.coerceIn(0, (n - 1).coerceAtLeast(0))
    val p = points[si]
    val talkBackDesc = remember(points, isEv, minV, maxV, cur, maskAmounts) {
        describePriceChart(
            points = points,
            isElectric = isEv,
            formattedMin = "${fmtDecimal(minV, cur)}$priceUnitSuffix",
            formattedMax = "${fmtDecimal(maxV, cur)}$priceUnitSuffix",
            formattedLatest = "${fmtDecimal(points.last().pricePerLiter, cur)}$priceUnitSuffix"
        )
    }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(if (isEv) R.string.fuel_chart_price_kwh else R.string.fuel_chart_price_litre), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "${formatDate(p.date, dateFormat)} • ${fmtDecimal(p.pricePerLiter, cur)}$priceUnitSuffix",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.home_min_val, "${fmtDecimal(minV, cur)}$priceUnitSuffix"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.home_max_val, "${fmtDecimal(maxV, cur)}$priceUnitSuffix"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(
                modifier = Modifier.fillMaxWidth().height(110.dp)
                    .semantics { contentDescription = talkBackDesc }
                    .pointerInput(n) {
                        detectTapGestures { o -> selected = chartIndexForX(o.x, size.width.toFloat(), n) }
                    }
                    .pointerInput(n) {
                        detectHorizontalDragGestures { change, _ ->
                            selected = chartIndexForX(change.position.x, size.width.toFloat(), n)
                        }
                    }
            ) {
                val stepX = if (n > 1) size.width / (n - 1) else 0f
                fun yFor(v: Double): Float = size.height * normalizedYFraction(v, minV, maxV)
                listOf(0.1f, 0.5f, 0.9f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(gridColor.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val path = Path()
                points.forEachIndexed { i, pt ->
                    val x = if (n > 1) stepX * i else size.width / 2f
                    if (i == 0) path.moveTo(x, yFor(pt.pricePerLiter)) else path.lineTo(x, yFor(pt.pricePerLiter))
                }
                if (n > 1) {
                    drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
                }
                val sx = if (n > 1) stepX * si else size.width / 2f
                val sy = yFor(points[si].pricePerLiter)
                drawLine(lineColor.copy(alpha = 0.4f), Offset(sx, 0f), Offset(sx, size.height), strokeWidth = 1.dp.toPx())
                drawCircle(color = lineColor, radius = 7.dp.toPx(), center = Offset(sx, sy))
                drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(sx, sy))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDate(points.first().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatDate(points.last().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Side-by-side fuel/charging figures for every vehicle (shown only when there are two or more). */
@Composable
fun VehicleFuelComparison(summaries: List<VehicleFuelSummary>, cur: String, maskAmounts: Boolean = false) {
    val fmtCurrency = if (maskAmounts) ::formatCurrencyMasked else ::formatCurrency
    val fmtDecimal = if (maskAmounts) ::formatCurrencyDecimalMasked else ::formatCurrencyDecimal
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.fuel_vehicle_comparison), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            summaries.forEach { v ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(v.name.ifBlank { stringResource(R.string.fuel_default_vehicle) }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val vUnit = v.fuelType.fixedEconomyUnit ?: economyUnitLabel
                    val vPriceSuffix = "/${v.fuelType.quantityUnit}"
                    Text(
                        buildString {
                            append(v.kmPerLiter?.let { formatEconomy(it, fuelType = v.fuelType) } ?: "$vUnit --")
                            append(" • ")
                            append(v.costPerKm?.let { "${fmtDecimal(it, cur)}/km" } ?: "cost/km --")
                            append(" • ")
                            append(if (v.avgPricePerLiter > 0) "${fmtDecimal(v.avgPricePerLiter, cur)}$vPriceSuffix" else "price --")
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    val fillsCount = pluralStringResource(if (v.fuelType.isElectric) R.plurals.fuel_chart_charges_count else R.plurals.fuel_chart_fills_count, v.fills, v.fills)
                    Text(
                        "${fmtCurrency(v.avgMonthlySpend, cur)}/month • ${fmtCurrency(v.totalCost, cur)} total • $fillsCount",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
