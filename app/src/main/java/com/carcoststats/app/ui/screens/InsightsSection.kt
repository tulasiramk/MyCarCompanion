package com.carcoststats.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.DashboardStats
import com.carcoststats.app.data.MonthlyCostSummary
import com.carcoststats.app.data.YearlyCostSummary
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary

private data class Slice(val label: String, val amount: Double, val color: Color)

fun LazyListScope.backupWarningItem(message: String?) {
    if (message == null) return
    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = CoralRepair.copy(alpha = 0.12f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = CoralRepair)
                Spacer(modifier = Modifier.width(10.dp))
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

fun LazyListScope.insightsSection(state: CarCostDataState) {
    val stats = state.stats
    val cur = state.carProfile.currencySymbol

    val months = stats.monthlyBreakdown.take(12).reversed()
    if (months.isNotEmpty()) item { MonthlySpendCard(months, cur) }

    val trend = state.fuelLogs.mapNotNull { it.economyKmPerLiter }.take(15).reversed()
    if (trend.size >= 2) item { EconomyTrendCard(trend) }

    val slices = categorySlices(stats)
    if (slices.isNotEmpty()) item { CategoryCard(slices, cur) }

    if (stats.yearlyBreakdown.isNotEmpty()) item { YearlyCard(stats.yearlyBreakdown, cur) }

    item { OwnershipCard(state) }
}

private fun categorySlices(s: DashboardStats): List<Slice> = listOf(
    Slice("Fuel", s.totalFuelCost, TealSecondary),
    Slice("Service", s.totalServiceCost, Color(0xFF1E3A5F)),
    Slice("Maintenance", s.totalMaintenanceCost, Color(0xFF0284C7)),
    Slice("Spares", s.totalSparesCost, IndigoSpares),
    Slice("Repair", s.totalRepairCost, CoralRepair),
    Slice("Accessories", s.totalAccessoriesCost, Color(0xFF9333EA)),
    Slice("Insurance", s.totalInsuranceCost, Color(0xFF0D9488)),
    Slice("Toll", s.totalTollCost, Color(0xFFCA8A04)),
    Slice("Parking", s.totalParkingCost, Color(0xFF65A30D)),
    Slice("Fines", s.totalFinesCost, Color(0xFFBE123C)),
    Slice("Tax / Other", s.totalOtherCost, AmberAccent),
    Slice("EMI interest", s.totalEmiInterestCost, Color(0xFF64748B))
).filter { it.amount > 0.0 }

@Composable
private fun MonthlySpendCard(months: List<MonthlyCostSummary>, cur: String) {
    val maxTotal = months.maxOf { it.totalCost }.coerceAtLeast(1.0)
    val chartHeight = 140f
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Monthly spend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Peak month ${formatCurrency(maxTotal, cur)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                months.forEach { m ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        if (m.maintenanceCost > 0) {
                            val h = maxOf(chartHeight * (m.maintenanceCost / maxTotal).toFloat(), 2f)
                            Box(modifier = Modifier.fillMaxWidth().height(h.dp).background(AmberAccent))
                        }
                        if (m.fuelCost > 0) {
                            val h = maxOf(chartHeight * (m.fuelCost / maxTotal).toFloat(), 2f)
                            Box(modifier = Modifier.fillMaxWidth().height(h.dp).background(TealSecondary))
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                months.forEach { m ->
                    Text(
                        m.monthKey.takeLast(2),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(TealSecondary, "Fuel")
                LegendDot(AmberAccent, "Service & other")
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun EconomyTrendCard(values: List<Double>) {
    val lineColor = TealSecondary
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fuel economy trend (km/L)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                val minV = values.min()
                val maxV = values.max()
                val range = (maxV - minV).let { if (it < 0.0001) 1.0 else it }
                val stepX = size.width / (values.size - 1)
                val path = Path()
                values.forEachIndexed { i, v ->
                    val frac = ((v - minV) / range).toFloat()
                    val x = stepX * i
                    val y = size.height * (0.9f - 0.8f * frac)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
                values.forEachIndexed { i, v ->
                    val frac = ((v - minV) / range).toFloat()
                    drawCircle(
                        color = lineColor,
                        radius = 4.dp.toPx(),
                        center = Offset(stepX * i, size.height * (0.9f - 0.8f * frac))
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Latest ${String.format("%.1f", values.last())}", style = MaterialTheme.typography.labelMedium)
                Text("Avg ${String.format("%.1f", values.average())}", style = MaterialTheme.typography.labelMedium)
                Text("Best ${String.format("%.1f", values.max())}", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun CategoryCard(slices: List<Slice>, cur: String) {
    val total = slices.sumOf { it.amount }
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Where the money goes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Canvas(modifier = Modifier.size(120.dp)) {
                    val stroke = 24.dp.toPx()
                    var start = -90f
                    slices.forEach { sl ->
                        val sweep = (sl.amount / total * 360.0).toFloat()
                        drawArc(
                            color = sl.color,
                            startAngle = start,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke)
                        )
                        start += sweep
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    slices.forEach { sl ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).background(sl.color, RoundedCornerShape(3.dp)))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(sl.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                            Text(
                                "${formatCurrency(sl.amount, cur)} (${(sl.amount / total * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YearlyCard(years: List<YearlyCostSummary>, cur: String) {
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Yearly summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            years.forEach { y ->
                InsightRow(
                    "${y.year} (fuel ${formatCurrency(y.fuelCost, cur)} + other ${formatCurrency(y.otherCost, cur)})",
                    formatCurrency(y.totalCost, cur),
                    bold = true
                )
            }
        }
    }
}

@Composable
private fun OwnershipCard(state: CarCostDataState) {
    val s = state.stats
    val p = state.carProfile
    val cur = p.currencySymbol
    ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cost of ownership", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            InsightRow("Running cost / km", formatCurrencyDecimal(s.runningCostPerKm, cur))
            InsightRow("Total cost / km (incl. purchase)", formatCurrencyDecimal(s.totalCostPerKm, cur))
            if (p.estimatedResaleValue > 0) {
                InsightRow("Cost / km after depreciation", formatCurrencyDecimal(s.costPerKmAfterDepreciation, cur), bold = true)
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Text("If you sold today (estimate)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                InsightRow("Estimated resale value", formatCurrency(p.estimatedResaleValue, cur))
                if (s.remainingLoanBalance > 0) {
                    InsightRow("Loan balance to close", formatCurrency(s.remainingLoanBalance, cur))
                }
                InsightRow(
                    "Cash in hand after closing loan",
                    formatCurrency(p.estimatedResaleValue - s.remainingLoanBalance, cur),
                    bold = true
                )
                InsightRow(
                    "Net cost of owning so far",
                    formatCurrency(s.totalOwnershipCost - p.estimatedResaleValue, cur),
                    bold = true
                )
            } else {
                Text(
                    "Add an estimated resale value in the Car & Backup tab to see depreciation and sell-now numbers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InsightRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    }
}
