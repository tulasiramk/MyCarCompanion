package com.carcoststats.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.VehicleCostCalculator
import com.carcoststats.app.data.VehicleCostOptions
import com.carcoststats.app.data.VehicleCostStandard
import com.carcoststats.app.data.DepreciationAssumptions
import com.carcoststats.app.data.DepreciationMethod
import com.carcoststats.app.data.depreciationBasePrice
import com.carcoststats.app.data.estimateDepreciation
import com.carcoststats.app.data.projectValues
import com.carcoststats.app.data.valueInYears
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import kotlin.math.roundToInt

@Composable
fun DepreciationScreen(
    state: CarCostDataState,
    onSave: (DepreciationAssumptions) -> Unit,
    onReset: () -> Unit,
    costOptions: VehicleCostOptions = VehicleCostOptions(),
    onUpdateCostOptions: (VehicleCostOptions) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profile = state.carProfile
    val cur = profile.currencySymbol
    val a = state.depreciation
    var localOptions by remember(profile.id, costOptions) { mutableStateOf(costOptions) }
    val base = depreciationBasePrice(profile, localOptions.includeRegistrationInDepreciation)
    val kmDriven = state.stats.totalDistanceKm
    val kmPerYear = state.kmPerDay?.times(365.0) ?: a.expectedKmPerYear.toDouble()
    val summary = remember(state, a, localOptions) {
        VehicleCostCalculator.calculate(
            profile = profile,
            fuelLogs = state.fuelLogs.map { it.log },
            expenseLogs = state.expenseLogs,
            assumptions = a,
            options = localOptions,
            range = DateRange.ALL
        )
    }
    val estimate = remember(profile, a, kmDriven, summary, localOptions.includeRegistrationInDepreciation) {
        estimateDepreciation(base, profile.purchaseDate, a, kmDriven, state.stats.totalOwnershipCost)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Everything here is an estimate worked out from the assumptions below. It is not a market valuation " +
                    "or a real offer: actual resale prices depend on condition, service history, demand and location.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (estimate == null) {
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "To estimate the value, add the ex-showroom price or registration charges and a valid purchase date in the Vehicle tab.",
                        modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Estimated value", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(formatCurrency(estimate.currentValue, cur), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        Text("Vehicle age: ${estimate.ageLabel}", style = MaterialTheme.typography.bodySmall)
                        Line(if (localOptions.includeRegistrationInDepreciation) "Purchase basis (ex-showroom + reg.)" else "Purchase basis (ex-showroom only)", formatCurrency(estimate.basePrice, cur))
                        Line("Estimated resale value*", formatCurrency(estimate.resaleEstimate, cur), bold = true)
                        Line("Depreciation so far", "${formatCurrency(estimate.depreciationAmount, cur)} (${"%.1f".format(estimate.depreciationPercent)}%)")
                        estimate.effectiveAnnualPercent?.let { Line("Works out to per year", "${"%.1f".format(it)}%") }
                        Line(VehicleCostStandard.RUNNING_COST, formatCurrency(summary.runningCost, cur))
                        Line(VehicleCostStandard.RUNNING_COST_PER_KM, formatPerKm(summary.runningCostPerKm, cur))
                        Line(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(summary.netOwnershipCost, cur), bold = true)
                        Line(VehicleCostStandard.NET_OWNERSHIP_COST_PER_KM, formatPerKm(summary.netOwnershipCostPerKm, cur))
                        Line(VehicleCostStandard.TCO, formatCurrency(summary.tco, cur), bold = true)
                        Line(VehicleCostStandard.TCO_PER_KM, formatPerKm(summary.tcoPerKm, cur))
                        Line(VehicleCostStandard.TRUE_COST, formatCurrency(summary.trueCost, cur), bold = true)
                        Line(VehicleCostStandard.TRUE_COST_PER_KM, formatPerKm(summary.trueCostPerKm, cur))
                        Text(
                            "*Estimated value less ${"%.0f".format(a.resaleHaircutPercent)}% for dealer margin and negotiation.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (profile.estimatedResaleValue > 0) {
                item {
                    val diff = profile.estimatedResaleValue - estimate.resaleEstimate
                    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Your own resale figure", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Line("You entered (Vehicle tab)", formatCurrency(profile.estimatedResaleValue, cur))
                            Line("This calculator estimates", formatCurrency(estimate.resaleEstimate, cur))
                            Text(
                                if (diff >= 0) "Your figure is ${formatCurrency(diff, cur)} higher than the model." else "Your figure is ${formatCurrency(-diff, cur)} lower than the model.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "The dashboard keeps using the figure you entered. A real quote from a dealer or buyer is a better guide than either number.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                val points = remember(base, estimate.ageYears, a, kmDriven, kmPerYear) {
                    projectValues(base, estimate.ageYears, a, kmDriven, kmPerYear)
                }
                ValueChart(points = points, ageYears = estimate.ageYears, cur = cur)
            }

            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Estimated value ahead", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        listOf(1, 2, 3, 5).forEach { y ->
                            val v = valueInYears(base, estimate.ageYears, y.toDouble(), a, kmDriven, kmPerYear)
                            Line("In $y year${if (y > 1) "s" else ""}", "${formatCurrency(v, cur)} (resale ~${formatCurrency(v * (1 - a.resaleHaircutPercent / 100), cur)})")
                        }
                        Text(
                            "Assumes you keep driving at about ${"%,.0f".format(kmPerYear)} km a year.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            CostOptionsCard(
                options = localOptions,
                onChange = { updated ->
                    localOptions = updated
                    onUpdateCostOptions(updated)
                }
            )
        }
        item { AssumptionsEditor(a, state.hasCustomDepreciation, onSave, onReset) }
        item { CostClassificationGuideCard() }
    }
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun ValueChart(points: List<com.carcoststats.app.data.ValuePoint>, ageYears: Double, cur: String) {
    if (points.size < 2) return
    val n = points.size
    var selected by remember(points) { mutableIntStateOf(ageYears.roundToInt().coerceIn(0, n - 1)) }
    val maxV = points.maxOf { it.value }.coerceAtLeast(1.0)
    val lineColor = TealSecondary
    val nowColor = AmberAccent
    val horizon = points.last().years.coerceAtLeast(1.0)
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Value over time (estimate)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val p = points[selected.coerceIn(0, n - 1)]
            Text(
                "Year ${p.years.toInt()}: about ${formatCurrency(p.value, cur)}",
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary
            )
            Canvas(
                modifier = Modifier.fillMaxWidth().height(150.dp)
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
                fun yFor(v: Double): Float = size.height * (0.95f - 0.85f * (v / maxV).toFloat())
                val path = Path()
                points.forEachIndexed { i, pt ->
                    if (i == 0) path.moveTo(0f, yFor(pt.value)) else path.lineTo(stepX * i, yFor(pt.value))
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
                // Where the vehicle is today
                val nowX = (ageYears / horizon).toFloat().coerceIn(0f, 1f) * size.width
                drawLine(
                    color = nowColor, start = Offset(nowX, 0f), end = Offset(nowX, size.height),
                    strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )
                val si = selected.coerceIn(0, n - 1)
                drawCircle(color = lineColor, radius = 7.dp.toPx(), center = Offset(stepX * si, yFor(points[si].value)))
            }
            Text(
                "Dashed line = today. Tap or drag to see another year. Years beyond today assume your current driving pace.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AssumptionsEditor(
    current: DepreciationAssumptions,
    isCustom: Boolean,
    onSave: (DepreciationAssumptions) -> Unit,
    onReset: () -> Unit
) {
    var method by remember(current) { mutableStateOf(current.method) }
    var first by remember(current) { mutableStateOf(trimNumber(current.firstYearDropPercent)) }
    var annual by remember(current) { mutableStateOf(trimNumber(current.annualRatePercent)) }
    var floor by remember(current) { mutableStateOf(trimNumber(current.floorPercent)) }
    var haircut by remember(current) { mutableStateOf(trimNumber(current.resaleHaircutPercent)) }
    var km by remember(current) { mutableStateOf(current.expectedKmPerYear.toString()) }
    var penalty by remember(current) { mutableStateOf(trimNumber(current.extraKmPenaltyPercentPer10k)) }
    var error by remember(current) { mutableStateOf<String?>(null) }

    fun pct(text: String, max: Double): Double? = text.toDoubleOrNull()?.takeIf { it in 0.0..max }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your assumptions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                if (isCustom) "Using your saved assumptions for this vehicle." else "Using generic starting values. Change them to match your car and market.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DepreciationMethod.entries.forEach { m ->
                    FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                }
            }
            NumberField("First-year drop (%)", first) { first = it }
            NumberField(if (method == DepreciationMethod.DECLINING_BALANCE) "Yearly drop after year 1 (% of remaining value)" else "Yearly drop after year 1 (% of price)", annual) { annual = it }
            NumberField("Never below (% of price)", floor) { floor = it }
            NumberField("Resale haircut (%)", haircut) { haircut = it }
            NumberField("Expected km per year", km, decimal = false) { km = it }
            NumberField("Extra-km penalty (% per 10,000 km above expected; 0 = off)", penalty) { penalty = it }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val f = pct(first, 90.0)
                    val an = pct(annual, 90.0)
                    val fl = pct(floor, 100.0)
                    val h = pct(haircut, 90.0)
                    val k = km.toIntOrNull()?.takeIf { it in 1000..100000 }
                    val pe = pct(penalty, 20.0)
                    if (f == null || an == null || fl == null || h == null || k == null || pe == null) {
                        error = "Check the values: percentages must be 0-90 (floor up to 100, penalty up to 20) and km per year 1,000-100,000."
                    } else {
                        error = null
                        onSave(DepreciationAssumptions(method, f, an, fl, h, k, pe))
                    }
                }) { Text("Save assumptions") }
                if (isCustom) OutlinedButton(onClick = onReset) { Text("Reset to defaults") }
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, decimal: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || (decimal && ch == '.') }) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun trimNumber(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

@Composable
private fun CostOptionsCard(
    options: VehicleCostOptions,
    onChange: (VehicleCostOptions) -> Unit
) {
    var rateText by remember(options.opportunityCostRatePercent) {
        mutableStateOf(trimNumber(options.opportunityCostRatePercent))
    }
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Cost Calculation Options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OptionSwitchRow(
                title = "Include registration charges in depreciation",
                subtitle = "Adds registration charges and road tax to the depreciation base price.",
                checked = options.includeRegistrationInDepreciation,
                onCheckedChange = { onChange(options.copy(includeRegistrationInDepreciation = it)) }
            )
            OptionSwitchRow(
                title = "Include Parking in Running Cost",
                subtitle = "When off, parking is counted in Ownership, TCO, and True Cost only.",
                checked = options.includeParkingInRunning,
                onCheckedChange = { onChange(options.copy(includeParkingInRunning = it)) }
            )
            OptionSwitchRow(
                title = "Include Tolls in Running Cost",
                subtitle = "When off, tolls are counted in Ownership, TCO, and True Cost only.",
                checked = options.includeTollsInRunning,
                onCheckedChange = { onChange(options.copy(includeTollsInRunning = it)) }
            )
            OptionSwitchRow(
                title = "Include Opportunity Cost of Capital",
                subtitle = "Optional annual return on invested capital added only to True Cost of Ownership.",
                checked = options.includeOpportunityCost,
                onCheckedChange = { onChange(options.copy(includeOpportunityCost = it)) }
            )
            if (options.includeOpportunityCost) {
                NumberField("Opportunity cost rate (% per year)", rateText) { v ->
                    rateText = v
                    v.toDoubleOrNull()?.takeIf { it in 0.0..50.0 }?.let { r ->
                        onChange(options.copy(opportunityCostRatePercent = r))
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
