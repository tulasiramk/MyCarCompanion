package com.carcoststats.app.ui.home.components

import com.carcoststats.app.ui.common.LocalFuelWords
import com.carcoststats.app.data.model.priceUnitSuffix
import com.carcoststats.app.data.model.formatQuantity
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.economyUnitLabel
import com.carcoststats.app.data.model.formatEconomy
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.ui.theme.AppRadius
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.semanticColors
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.PaddingValues as BtnPaddingValues
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.domain.costs.YearOverYearComparison
import com.carcoststats.app.domain.costs.barIndexForX
import com.carcoststats.app.domain.costs.buildDonutArcs
import com.carcoststats.app.domain.costs.chartIndexForX
import com.carcoststats.app.domain.costs.describeCategoryDonut
import com.carcoststats.app.domain.costs.describeEconomyChart
import com.carcoststats.app.domain.costs.describeMonthlySpendChart
import com.carcoststats.app.domain.costs.hitTestDonutArc
import com.carcoststats.app.domain.costs.normalizedYFraction
import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.domain.costs.SetupStep
import com.carcoststats.app.domain.costs.attentionItems
import com.carcoststats.app.domain.costs.fuelTrendInsights
import com.carcoststats.app.domain.costs.inPreviousPeriod
import com.carcoststats.app.domain.costs.percentChange
import com.carcoststats.app.domain.costs.projectMonthSpend
import com.carcoststats.app.domain.costs.setupChecklist
import com.carcoststats.app.domain.costs.spentThisMonth
import com.carcoststats.app.domain.trips.summarizeAllTrips
import com.carcoststats.app.domain.costs.typicalMonthlySpend
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.MonthlyCostSummary
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.domain.fuel.fillsWithoutOdometer
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.VehicleCostStandard
import com.carcoststats.app.domain.fuel.fuelCostPerKm
import com.carcoststats.app.domain.fuel.monthlyFuelSpend
import com.carcoststats.app.domain.fuel.priceTrend
import com.carcoststats.app.data.reminders.reminderStageLabel
import com.carcoststats.app.data.reminders.upcomingReminders
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.roundToInt
import com.carcoststats.app.ui.common.AmountPrivacy
import com.carcoststats.app.ui.common.formatCurrencyMasked as formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimalMasked as formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.common.formatPerKmMasked as formatPerKm
import com.carcoststats.app.ui.fuel.FuelPriceChart
import com.carcoststats.app.ui.fuel.MonthlyFuelChart
import com.carcoststats.app.ui.fuel.VehicleFuelComparison


internal data class EntryLine(val date: String, val title: String, val amount: Double)

internal data class Slice(
    val label: String,
    val amount: Double,
    val color: Color,
    val entries: List<EntryLine>,
    val note: String? = null
)

internal data class EconPoint(val date: String, val value: Double, val fills: Int)

internal fun categoryColor(cat: ExpenseCategory): Color = CategoryColors.of(cat)

internal fun buildSlices(
    fuelEntries: List<EntryLine>,
    expenses: List<com.carcoststats.app.data.model.ExpenseLog>,
    fuelLabel: String = "Fuel"
): List<Slice> {
    val out = mutableListOf<Slice>()
    val fuelSum = fuelEntries.sumOf { it.amount }
    if (fuelSum > 0) out.add(Slice(fuelLabel, fuelSum, TealSecondary, fuelEntries.sortedByDescending { it.date }))
    ExpenseCategory.entries.forEach { cat ->
        val items = expenses.filter { it.category == cat }
        val sum = items.sumOf { it.cost }
        if (sum > 0) {
            out.add(
                Slice(
                    cat.label, sum, categoryColor(cat),
                    items.sortedByDescending { it.date }.map { EntryLine(it.date, it.title.ifBlank { cat.label }, it.cost) }
                )
            )
        }
    }
    return out.sortedByDescending { it.amount }
}

internal fun monthLabel(key: String): String = runCatching {
    val ym = YearMonth.parse(key)
    "${ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${ym.year % 100}"
}.getOrDefault(key)

// ---------- small building blocks ----------

@Composable
internal fun StatTile(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    FlatCard(
        shape = RoundedCornerShape(AppRadius.Card),
        modifier = modifier
            .clip(RoundedCornerShape(AppRadius.Card))
            .semantics(mergeDescendants = true) {}
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun KeyValue(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
internal fun ExpandCard(
    title: String,
    summary: String? = null,
    startExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(startExpanded) }
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (summary != null && !expanded) {
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = stringResource(if (expanded) R.string.home_collapse else R.string.home_expand))
            }
            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
internal fun CostBar(label: String, value: Double, maxValue: Double, color: Color, cur: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("${formatCurrencyDecimal(value, cur)} / km", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
        Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((value / maxValue).toFloat().coerceIn(0.02f, 1f))
                    .background(color, RoundedCornerShape(4.dp))
            )
        }
    }
}

// ---------- interactive charts ----------

@Composable
internal fun MonthlyChart(
    months: List<MonthlyCostSummary>,
    cur: String,
    yoyComparison: YearOverYearComparison? = null
) {
    var selected by remember(months) { mutableIntStateOf(-1) }
    var compareYoY by remember { mutableStateOf(false) }
    val activeYoy = if (compareYoY) yoyComparison else null
    val yoyBuckets = activeYoy?.buckets.orEmpty()
    val maxTotal = if (activeYoy != null && yoyBuckets.isNotEmpty()) {
        yoyBuckets.maxOf { maxOf(it.currentAmount, it.previousAmount) }.coerceAtLeast(1.0)
    } else {
        months.maxOf { it.totalCost }.coerceAtLeast(1.0)
    }
    val chartHeight = 130f
    val talkBackDesc = remember(months, maxTotal, cur, AmountPrivacy.hidden) {
        val latest = months.lastOrNull()?.let { formatCurrency(it.totalCost, cur) } ?: "--"
        describeMonthlySpendChart(months, formatCurrency(maxTotal, cur), latest)
    }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.home_monthly_spend), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (yoyComparison != null && yoyComparison.buckets.isNotEmpty()) {
                    FilterChip(
                        selected = compareYoY,
                        onClick = { compareYoY = !compareYoY; selected = -1 },
                        label = { Text(stringResource(R.string.home_compare_yoy), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (activeYoy != null) {
                val deltaText = activeYoy.deltaPercent?.let { d ->
                    val sign = if (d >= 0) "+" else ""
                    stringResource(R.string.home_yoy_delta, sign, d.roundToInt())
                } ?: ""
                Text(
                    stringResource(R.string.home_yoy_summary, activeYoy.currentLabel, formatCurrency(activeYoy.currentTotal, cur), activeYoy.previousLabel, formatCurrency(activeYoy.previousTotal, cur), deltaText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val barCount = if (activeYoy != null) yoyBuckets.size else months.size
            val selMonth = if (activeYoy == null) months.getOrNull(selected) else null
            val selBucket = if (activeYoy != null) yoyBuckets.getOrNull(selected) else null

            if (selMonth != null) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            "${monthLabel(selMonth.monthKey)}: ${formatCurrency(selMonth.totalCost, cur)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${LocalFuelWords.current.tabLabel} ${formatCurrency(selMonth.fuelCost, cur)} • Service & other ${formatCurrency(selMonth.maintenanceCost, cur)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else if (selBucket != null) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        stringResource(R.string.home_yoy_bucket, selBucket.label, formatCurrency(selBucket.currentAmount, cur), formatCurrency(selBucket.previousAmount, cur)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Text(
                    "Tap or drag to inspect • ${if (activeYoy != null) "${barCount} periods" else "last ${months.size} months"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight.dp)
                    .semantics { contentDescription = talkBackDesc }
                    .pointerInput(barCount, compareYoY) {
                        detectTapGestures { o ->
                            val idx = barIndexForX(o.x, size.width.toFloat(), barCount)
                            selected = if (selected == idx) -1 else idx
                        }
                    }
                    .pointerInput(barCount, compareYoY) {
                        detectHorizontalDragGestures { change, _ ->
                            selected = barIndexForX(change.position.x, size.width.toFloat(), barCount)
                        }
                    }
            ) {
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    val y = size.height * frac
                    drawLine(gridColor.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                if (barCount <= 0) return@Canvas
                val slotW = size.width / barCount.toFloat()
                val gap = 4.dp.toPx().coerceAtMost(slotW * 0.25f)
                if (activeYoy != null) {
                    yoyBuckets.forEachIndexed { i, b ->
                        val alpha = if (selected == -1 || selected == i) 1f else 0.35f
                        val x0 = slotW * i + gap / 2f
                        val colW = (slotW - gap).coerceAtLeast(4f)
                        val halfW = ((colW - 2.dp.toPx()) / 2f).coerceAtLeast(2f)
                        val hPrev = (size.height * (b.previousAmount / maxTotal).toFloat()).coerceAtLeast(if (b.previousAmount > 0) 3f else 0f)
                        val hCur = (size.height * (b.currentAmount / maxTotal).toFloat()).coerceAtLeast(if (b.currentAmount > 0) 3f else 0f)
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
                    }
                } else {
                    months.forEachIndexed { i, m ->
                        val alpha = if (selected == -1 || selected == i) 1f else 0.35f
                        val x0 = slotW * i + gap / 2f
                        val colW = (slotW - gap).coerceAtLeast(2f)
                        val fuelH = if (m.fuelCost > 0) (size.height * (m.fuelCost / maxTotal).toFloat()).coerceAtLeast(2f) else 0f
                        val maintH = if (m.maintenanceCost > 0) (size.height * (m.maintenanceCost / maxTotal).toFloat()).coerceAtLeast(2f) else 0f
                        if (fuelH > 0f) {
                            drawRect(
                                color = TealSecondary.copy(alpha = alpha),
                                topLeft = Offset(x0, size.height - fuelH),
                                size = Size(colW, fuelH)
                            )
                        }
                        if (maintH > 0f) {
                            drawRect(
                                color = AmberAccent.copy(alpha = alpha),
                                topLeft = Offset(x0, (size.height - fuelH - maintH).coerceAtLeast(0f)),
                                size = Size(colW, maintH)
                            )
                        }
                    }
                }
            }

            if (activeYoy != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    yoyBuckets.forEach { b ->
                        Text(b.label, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
            } else {
                val crossesYears = months.map { it.monthKey.take(4) }.distinct().size > 1
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    months.forEachIndexed { idx, m ->
                        val lbl = runCatching {
                            val ym = YearMonth.parse(m.monthKey)
                            val shortMon = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                            if (crossesYears && (idx == 0 || ym.monthValue == 1)) "$shortMon '${ym.year % 100}" else shortMon
                        }.getOrDefault(m.monthKey.takeLast(2))
                        Text(lbl, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.home_mid_val, formatCurrency(maxTotal / 2, cur)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.home_max_val, formatCurrency(maxTotal, cur)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (activeYoy != null) {
                    LegendDot(TealSecondary, activeYoy.currentLabel)
                    LegendDot(AmberAccent, activeYoy.previousLabel)
                } else {
                    LegendDot(TealSecondary, LocalFuelWords.current.tabLabel)
                    LegendDot(AmberAccent, stringResource(R.string.home_service_and_other))
                }
            }
        }
    }
}

@Composable
internal fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun EconomyChart(points: List<EconPoint>, dateFormat: DateFormatOption) {
    var selected by remember(points) { mutableIntStateOf(points.size - 1) }
    val lineColor = TealSecondary
    val n = points.size
    val minV = points.minOf { it.value }
    val maxV = points.maxOf { it.value }
    val isEv = DisplayUnits.fuelType.isElectric
    val si = selected.coerceIn(0, (n - 1).coerceAtLeast(0))
    val p = points[si]
    val talkBackDesc = remember(points, isEv, minV, maxV) {
        describeEconomyChart(n, isEv, formatEconomy(minV), formatEconomy(maxV), formatEconomy(points.last().value))
    }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(if (isEv) R.string.home_efficiency_trend else R.string.home_mileage_trend, economyUnitLabel), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                Text(
                    "${formatDate(p.date, dateFormat)} • ${formatEconomy(p.value)}" +
                        if (p.fills > 1) pluralStringResource(if (isEv) R.plurals.home_avg_of_charges else R.plurals.home_avg_of_fills, p.fills, p.fills) else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.home_min_val, formatEconomy(minV)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.home_max_val, formatEconomy(maxV)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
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
                    val x = stepX * i
                    if (i == 0) path.moveTo(x, yFor(pt.value)) else path.lineTo(x, yFor(pt.value))
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
                points.forEachIndexed { i, pt ->
                    drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(stepX * i, yFor(pt.value)))
                }
                val si = selected.coerceIn(0, n - 1)
                val sx = stepX * si
                drawLine(
                    color = lineColor.copy(alpha = 0.4f),
                    start = Offset(sx, 0f),
                    end = Offset(sx, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(color = lineColor, radius = 8.dp.toPx(), center = Offset(sx, yFor(points[si].value)))
                drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(sx, yFor(points[si].value)))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDate(points.first().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatDate(points.last().date, dateFormat), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(R.string.home_tap_drag_tank), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun CategoryCard(
    slices: List<Slice>,
    total: Double,
    range: DateRange,
    cur: String,
    dateFormat: DateFormatOption
) {
    var selected by remember(slices) { mutableStateOf<String?>(null) }
    val sliceTotal = slices.sumOf { it.amount }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.home_where_money_went, range.label), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (slices.isEmpty() || sliceTotal <= 0.0) {
                Text(stringResource(R.string.home_no_spending_period), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val sel = slices.firstOrNull { it.label == selected }
            val arcs = remember(slices) { buildDonutArcs(slices.map { it.label to it.amount }) }
            val colorByLabel = remember(slices) { slices.associate { it.label to it.color } }
            val donutDesc = remember(range, arcs, total, cur, AmountPrivacy.hidden) {
                describeCategoryDonut(range.label, arcs, formatCurrency(total, cur))
            }

            Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                Canvas(
                    modifier = Modifier
                        .size(150.dp)
                        .semantics { contentDescription = donutDesc }
                        .pointerInput(arcs) {
                            detectTapGestures { o ->
                                val dx = o.x - size.width / 2f
                                val dy = o.y - size.height / 2f
                                val hit = hitTestDonutArc(dx, dy, arcs)
                                selected = if (hit == null || hit == selected) null else hit
                            }
                        }
                ) {
                    val stroke = 26.dp.toPx()
                    val pad = (stroke + 6.dp.toPx()) / 2f
                    arcs.forEach { arc ->
                        val isSel = arc.label == selected
                        val dim = selected != null && !isSel
                        val col = colorByLabel[arc.label] ?: TealSecondary
                        drawArc(
                            color = col.copy(alpha = if (dim) 0.35f else 1f),
                            startAngle = arc.startAngle,
                            sweepAngle = (arc.sweepAngle - 1f).coerceAtLeast(0.5f),
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = Size(size.width - 2 * pad, size.height - 2 * pad),
                            style = Stroke(width = if (isSel) stroke + 6.dp.toPx() else stroke)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(sel?.label ?: stringResource(R.string.home_total_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        formatCurrency(sel?.amount ?: total, cur),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (sel != null) {
                        Text("${(sel.amount / sliceTotal * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            slices.forEach { sl ->
                val isSel = sl.label == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { selected = if (isSel) null else sl.label }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(10.dp).background(sl.color, RoundedCornerShape(3.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(sl.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        "${formatCurrency(sl.amount, cur)}  ${(sl.amount / sliceTotal * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (sel != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                if (sel.entries.isEmpty()) {
                    Text(sel.note ?: stringResource(R.string.home_no_individual_entries), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text(stringResource(R.string.home_latest_category_entries, sel.label.lowercase()), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    sel.entries.take(6).forEach { e ->
                        KeyValue("${formatDate(e.date, dateFormat)} • ${e.title}", formatCurrency(e.amount, cur))
                    }
                    if (sel.entries.size > 6) {
                        Text(
                            stringResource(R.string.home_more_in_tab, sel.entries.size - 6, if (sel.label == LocalFuelWords.current.tabLabel) sel.label else stringResource(R.string.home_service_tab)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
