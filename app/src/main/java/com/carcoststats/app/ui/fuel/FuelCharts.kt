package com.carcoststats.app.ui.fuel

import com.carcoststats.app.data.model.priceUnitSuffix
import com.carcoststats.app.data.model.formatQuantity
import com.carcoststats.app.data.model.economyUnitLabel
import com.carcoststats.app.data.model.formatEconomy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.domain.fuel.MonthlyFuel
import com.carcoststats.app.domain.fuel.PricePoint
import com.carcoststats.app.domain.fuel.VehicleFuelSummary
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate

private fun fuelMonthLabel(key: String): String = runCatching {
    val ym = YearMonth.parse(key)
    "${ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${ym.year % 100}"
}.getOrDefault(key)

/** Fuel spend per month. Tap a bar for the month's litres, fills and average price. */
@Composable
fun MonthlyFuelChart(months: List<MonthlyFuel>, cur: String) {
    var selected by remember(months) { mutableIntStateOf(-1) }
    val maxCost = months.maxOf { it.cost }.coerceAtLeast(1.0)
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Monthly fuel spend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val sel = months.getOrNull(selected)
            if (sel != null) {
                Text(
                    "${fuelMonthLabel(sel.month)}: ${formatCurrency(sel.cost, cur)}",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "${formatQuantity(sel.liters)} \u2022 ${sel.fills} fill-up(s) \u2022 avg ${formatCurrencyDecimal(sel.avgPricePerLiter, cur)}$priceUnitSuffix",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("Tap a bar for details \u2022 last ${months.size} months", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Box(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                        val y = size.height * frac
                        drawLine(gridColor.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    months.forEachIndexed { i, m ->
                        val a = if (selected == -1 || selected == i) 1f else 0.35f
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().clickable { selected = if (selected == i) -1 else i },
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            val h = maxOf(110f * (m.cost / maxCost).toFloat(), 2f)
                            Box(modifier = Modifier.fillMaxWidth().height(h.dp).alpha(a).background(TealSecondary))
                        }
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mid ${formatCurrency(maxCost / 2, cur)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Max ${formatCurrency(maxCost, cur)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Price per litre over time. Tap or drag to inspect a fill-up. */
@Composable
fun FuelPriceChart(points: List<PricePoint>, cur: String, dateFormat: DateFormatOption) {
    var selected by remember(points) { mutableIntStateOf(points.size - 1) }
    val n = points.size
    val minV = points.minOf { it.pricePerLiter }
    val maxV = points.maxOf { it.pricePerLiter }
    val range = (maxV - minV).let { if (it < 0.0001) 1.0 else it }
    val lineColor = TealSecondary
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fuel price per litre", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val p = points[selected.coerceIn(0, n - 1)]
            Text(
                "${formatDate(p.date, dateFormat)} \u2022 ${formatCurrencyDecimal(p.pricePerLiter, cur)}$priceUnitSuffix",
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary
            )
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Min ${formatCurrencyDecimal(minV, cur)}$priceUnitSuffix", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Max ${formatCurrencyDecimal(maxV, cur)}$priceUnitSuffix", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(
                modifier = Modifier.fillMaxWidth().height(110.dp)
                    .pointerInput(n) {
                        detectTapGestures { o -> selected = ((o.x / (size.width.toFloat() / (n - 1))).roundToInt()).coerceIn(0, n - 1) }
                    }
                    .pointerInput(n) {
                        detectHorizontalDragGestures { change, _ ->
                            selected = ((change.position.x / (size.width.toFloat() / (n - 1))).roundToInt()).coerceIn(0, n - 1)
                        }
                    }
            ) {
                val stepX = size.width / (n - 1)
                fun yFor(v: Double): Float = size.height * (0.9f - 0.8f * ((v - minV) / range).toFloat())
                listOf(0.1f, 0.5f, 0.9f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(gridColor.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val path = Path()
                points.forEachIndexed { i, pt ->
                    if (i == 0) path.moveTo(0f, yFor(pt.pricePerLiter)) else path.lineTo(stepX * i, yFor(pt.pricePerLiter))
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
                val si = selected.coerceIn(0, n - 1)
                drawCircle(color = lineColor, radius = 7.dp.toPx(), center = Offset(stepX * si, yFor(points[si].pricePerLiter)))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDate(points.first().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatDate(points.last().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Side-by-side fuel figures for every vehicle (shown only when there are two or more). */
@Composable
fun VehicleFuelComparison(summaries: List<VehicleFuelSummary>, cur: String) {
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Vehicle comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            summaries.forEach { v ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(v.name.ifBlank { "Vehicle" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        buildString {
                            append(v.kmPerLiter?.let { formatEconomy(it) } ?: "${economyUnitLabel} --")
                            append(" \u2022 ")
                            append(v.costPerKm?.let { "${formatCurrencyDecimal(it, cur)}/km" } ?: "cost/km --")
                            append(" \u2022 ")
                            append(if (v.avgPricePerLiter > 0) "${formatCurrencyDecimal(v.avgPricePerLiter, cur)}$priceUnitSuffix" else "price --")
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "${formatCurrency(v.avgMonthlySpend, cur)}/month \u2022 ${formatCurrency(v.totalCost, cur)} total \u2022 ${v.fills} fill-ups",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
