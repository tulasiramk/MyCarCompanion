package com.carcoststats.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.carcoststats.app.data.DepreciationAssumptions
import com.carcoststats.app.data.DepreciationFrequency
import com.carcoststats.app.data.DepreciationMethod
import com.carcoststats.app.data.DepreciationProfile
import com.carcoststats.app.data.MARKET_BASED_15_YEAR_RATES
import com.carcoststats.app.data.PartialYearTreatment
import com.carcoststats.app.data.STANDARD_15_YEAR_RATES
import com.carcoststats.app.data.VehicleCostCalculator
import com.carcoststats.app.data.VehicleCostOptions
import com.carcoststats.app.data.VehicleCostStandard
import com.carcoststats.app.data.buildScheduleTable
import com.carcoststats.app.data.depreciationBasePrice
import com.carcoststats.app.data.estimateDepreciationForVehicle
import com.carcoststats.app.data.projectValues
import com.carcoststats.app.data.resolveAgeStartDate
import com.carcoststats.app.data.valueInYears
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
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
            range = DateRange.ALL,
            maintenanceRecords = state.maintenanceRecords,
            trips = state.trips
        )
    }
    val estimate = remember(profile, a, kmDriven, summary, localOptions.includeRegistrationInDepreciation) {
        estimateDepreciationForVehicle(profile, a, kmDriven, state.stats.totalOwnershipCost, localOptions.includeRegistrationInDepreciation)
    }
    val effectiveStartDate = remember(profile, a) {
        resolveAgeStartDate(profile, a)?.toString() ?: profile.purchaseDate
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(AppSpacing.ScreenHorizontal, 8.dp, AppSpacing.ScreenHorizontal, 32.dp),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)
    ) {
        item {
            Text(
                "These are app-defined planning assumptions, not statutory tax depreciation rates or guaranteed resale offers. Actual resale depends on condition, service history, and local market demand.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (estimate == null) {
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Add a purchase price (ex-showroom or acquisition cost) and a valid purchase/registration/manufacturing date in Garage & Vehicle to calculate depreciation.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Valuation dashboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            StatusBadge(
                                text = if (a.hasVehicleOverride) "Vehicle override" else a.profile.label.substringBefore(" –").substringBefore(" Schedule"),
                                tone = if (a.hasVehicleOverride) SemanticTone.ACCENT else SemanticTone.NEUTRAL
                            )
                        }
                        Text(formatCurrency(estimate.currentValue, cur), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        Line("Original purchase price", formatCurrency(estimate.originalPurchasePrice, cur))
                        if (profile.isUsedPurchase && estimate.acquisitionPrice != estimate.originalPurchasePrice) {
                            Line("Current acquisition price", formatCurrency(estimate.acquisitionPrice, cur))
                        }
                        Line("Age start date", effectiveStartDate)
                        Line("Vehicle age", "${estimate.ageLabel} (Year ${estimate.applicableYear})")
                        Line("Applicable annual rate", "${"%.1f".format(estimate.applicableAnnualRatePercent)}%")
                        Line("Accumulated depreciation", "${formatCurrency(estimate.depreciationAmount, cur)} (${"%.1f".format(estimate.depreciationPercent)}%)")
                        Line("Value retained", "${"%.1f".format(estimate.valueRetainedPercent)}%")
                        Line("Estimated residual floor", formatCurrency(estimate.residualValueEstimate, cur))
                        val nextYearVal = valueInYears(estimate.basePrice, estimate.ageYears, 1.0, a, kmDriven, kmPerYear)
                        Line("Next year projected value", formatCurrency(nextYearVal, cur))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Line(VehicleCostStandard.RUNNING_COST, formatCurrency(summary.runningCost, cur))
                        Line(VehicleCostStandard.RUNNING_COST_PER_KM, formatPerKm(summary.runningCostPerKm, cur))
                        Line(VehicleCostStandard.NET_OWNERSHIP_COST, formatCurrency(summary.netOwnershipCost, cur), bold = true)
                        Line(VehicleCostStandard.NET_OWNERSHIP_COST_PER_KM, formatPerKm(summary.netOwnershipCostPerKm, cur))
                        Line(VehicleCostStandard.TCO, formatCurrency(summary.tco, cur), bold = true)
                        Line(VehicleCostStandard.TCO_PER_KM, formatPerKm(summary.tcoPerKm, cur))
                    }
                }
            }

            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Resale scenarios", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScenarioTile("Conservative", "-${trimNumber(a.conservativeHaircutPercent)}%", formatCurrency(estimate.conservativeResale, cur), Modifier.weight(1f))
                            ScenarioTile("Average", "-${trimNumber(a.averageHaircutPercent)}%", formatCurrency(estimate.averageResale, cur), Modifier.weight(1f))
                            ScenarioTile("Optimistic", "-${trimNumber(a.optimisticHaircutPercent)}%", formatCurrency(estimate.optimisticResale, cur), Modifier.weight(1f))
                        }
                    }
                }
            }

            if (profile.estimatedResaleValue > 0) {
                item {
                    val diff = profile.estimatedResaleValue - estimate.resaleEstimate
                    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Your own resale figure", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Line("You entered (Vehicle tab)", formatCurrency(profile.estimatedResaleValue, cur))
                            Line("This calculator estimates", formatCurrency(estimate.resaleEstimate, cur))
                            Text(
                                if (diff >= 0) "Your figure is ${formatCurrency(diff, cur)} higher than the model." else "Your figure is ${formatCurrency(-diff, cur)} lower than the model.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                val points = remember(estimate.basePrice, estimate.ageYears, a, kmDriven, kmPerYear) {
                    projectValues(estimate.basePrice, estimate.ageYears, a, kmDriven, kmPerYear, minYears = 15)
                }
                ValueChart(points = points, ageYears = estimate.ageYears, cur = cur)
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
        item {
            AssumptionsEditor(
                current = a,
                basePrice = estimate?.basePrice ?: base,
                cur = cur,
                isCustom = state.hasCustomDepreciation,
                onSave = onSave,
                onReset = onReset
            )
        }
        item { CostClassificationGuideCard() }
    }
}

@Composable
private fun ScenarioTile(label: String, sub: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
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
            Text("15-year value projection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                val nowX = (ageYears / horizon).toFloat().coerceIn(0f, 1f) * size.width
                drawLine(
                    color = nowColor, start = Offset(nowX, 0f), end = Offset(nowX, size.height),
                    strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )
                val si = selected.coerceIn(0, n - 1)
                drawCircle(color = lineColor, radius = 7.dp.toPx(), center = Offset(stepX * si, yFor(points[si].value)))
            }
            Text(
                "Dashed line = current vehicle age. Tap or drag to inspect any year.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AssumptionsEditor(
    current: DepreciationAssumptions,
    basePrice: Double,
    cur: String,
    isCustom: Boolean,
    onSave: (DepreciationAssumptions) -> Unit,
    onReset: () -> Unit
) {
    var profile by remember(current) { mutableStateOf(current.profile) }
    var method by remember(current) { mutableStateOf(current.method) }
    var frequency by remember(current) { mutableStateOf(current.frequency) }
    var partialYear by remember(current) { mutableStateOf(current.partialYearTreatment) }
    var hasOverride by remember(current) { mutableStateOf(current.hasVehicleOverride) }
    val rateTexts = remember(current) {
        mutableStateListOf<String>().apply {
            addAll(current.effectiveRates().map { trimNumber(it) })
        }
    }
    var postY15 by remember(current) { mutableStateOf(trimNumber(current.postYear15RatePercent)) }
    var floor by remember(current) { mutableStateOf(trimNumber(current.floorPercent)) }
    var minResVal by remember(current) { mutableStateOf(if (current.minResidualValue > 0) trimNumber(current.minResidualValue) else "0") }
    var maxDep by remember(current) { mutableStateOf(trimNumber(current.maxDepreciationPercent)) }
    var annualCap by remember(current) { mutableStateOf(trimNumber(current.annualCapPercent)) }
    var startOverride by remember(current) { mutableStateOf(current.startDateOverride) }
    var consHaircut by remember(current) { mutableStateOf(trimNumber(current.conservativeHaircutPercent)) }
    var avgHaircut by remember(current) { mutableStateOf(trimNumber(current.averageHaircutPercent)) }
    var optHaircut by remember(current) { mutableStateOf(trimNumber(current.optimisticHaircutPercent)) }
    var km by remember(current) { mutableStateOf(current.expectedKmPerYear.toString()) }
    var penalty by remember(current) { mutableStateOf(trimNumber(current.extraKmPenaltyPercentPer10k)) }
    var showRatesTable by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var error by remember(current) { mutableStateOf<String?>(null) }

    fun pct(text: String, max: Double): Double? = text.toDoubleOrNull()?.takeIf { it in 0.0..max }

    val previewRates = rateTexts.mapIndexed { idx, s -> s.toDoubleOrNull() ?: STANDARD_15_YEAR_RATES[idx] }
    val previewAssumptions = current.copy(
        profile = profile,
        method = method,
        annualRates = previewRates,
        postYear15RatePercent = postY15.toDoubleOrNull() ?: 2.0,
        floorPercent = floor.toDoubleOrNull() ?: 10.0
    )
    val tableRows = remember(basePrice, previewRates, method, floor, postY15) {
        buildScheduleTable(basePrice, previewAssumptions)
    }

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Depreciation schedule & overrides", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (hasOverride) "Vehicle-specific override active" else "Following global default unless overridden",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = hasOverride, onCheckedChange = { hasOverride = it })
            }

            Text("Depreciation profile", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DepreciationProfile.entries.forEach { p ->
                    FilterChip(
                        selected = profile == p,
                        onClick = {
                            profile = p
                            hasOverride = true
                            val preset = when (p) {
                                DepreciationProfile.STANDARD_15_YEAR -> STANDARD_15_YEAR_RATES
                                DepreciationProfile.MARKET_BASED -> MARKET_BASED_15_YEAR_RATES
                                DepreciationProfile.CUSTOM -> previewRates
                            }
                            if (p != DepreciationProfile.CUSTOM) {
                                rateTexts.clear()
                                rateTexts.addAll(preset.map { trimNumber(it) })
                            }
                        },
                        label = { Text(p.label.substringBefore(" –").substringBefore(" Schedule")) }
                    )
                }
            }

            Text("Method", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DepreciationMethod.entries.forEach { m ->
                    FilterChip(selected = method == m, onClick = { method = m; hasOverride = true }, label = { Text(m.label) })
                }
            }

            Text("Calculation frequency & partial year", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DepreciationFrequency.entries.forEach { f ->
                    FilterChip(selected = frequency == f, onClick = { frequency = f; hasOverride = true }, label = { Text(f.label) })
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PartialYearTreatment.entries.forEach { pt ->
                    FilterChip(selected = partialYear == pt, onClick = { partialYear = pt; hasOverride = true }, label = { Text(pt.label) })
                }
            }

            OutlinedButton(
                onClick = { showRatesTable = !showRatesTable },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (showRatesTable) "Hide 15-year schedule table" else "Edit 15-year annual rates (Years 1–15)")
            }

            if (showRatesTable) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tableRows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Y${row.year}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(30.dp))
                            OutlinedTextField(
                                value = rateTexts[idx],
                                onValueChange = { v ->
                                    rateTexts[idx] = v.filter { ch -> ch.isDigit() || ch == '.' }
                                    profile = DepreciationProfile.CUSTOM
                                    hasOverride = true
                                },
                                label = { Text("Def ${trimNumber(row.defaultPercent)}%") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text(
                                    if (row.resultingValue > 0) formatCurrency(row.resultingValue, cur) else "-",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "-${"%.1f".format(row.cumulativePercent)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Post-Y15 rate (%)", postY15, Modifier.weight(1f)) { postY15 = it; hasOverride = true }
                NumberField("Residual floor (%)", floor, Modifier.weight(1f)) { floor = it; hasOverride = true }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Min residual ($cur)", minResVal, Modifier.weight(1f)) { minResVal = it; hasOverride = true }
                NumberField("Max dep. (%)", maxDep, Modifier.weight(1f)) { maxDep = it; hasOverride = true }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Annual cap (%)", annualCap, Modifier.weight(1f)) { annualCap = it; hasOverride = true }
                NumberField("Expected km/yr", km, Modifier.weight(1f), decimal = false) { km = it; hasOverride = true }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Conservative (-%)", consHaircut, Modifier.weight(1f)) { consHaircut = it; hasOverride = true }
                NumberField("Average (-%)", avgHaircut, Modifier.weight(1f)) { avgHaircut = it; hasOverride = true }
                NumberField("Optimistic (-%)", optHaircut, Modifier.weight(1f)) { optHaircut = it; hasOverride = true }
            }
            NumberField("Extra-km penalty (% per 10k km)", penalty) { penalty = it; hasOverride = true }
            OutlinedTextField(
                value = startOverride,
                onValueChange = { startOverride = it; hasOverride = true },
                label = { Text("Depreciation start date override (YYYY-MM-DD, optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Button(
                onClick = {
                    val cap = pct(annualCap, 100.0)
                    val parsedRates = rateTexts.map { pct(it, cap ?: 90.0) }
                    val p15 = pct(postY15, cap ?: 90.0)
                    val fl = pct(floor, 100.0)
                    val mrv = minResVal.toDoubleOrNull()?.takeIf { it >= 0.0 }
                    val md = pct(maxDep, 100.0)
                    val ch = pct(consHaircut, 90.0)
                    val ah = pct(avgHaircut, 90.0)
                    val oh = pct(optHaircut, 90.0)
                    val k = km.toIntOrNull()?.takeIf { it in 1000..100000 }
                    val pe = pct(penalty, 20.0)
                    val dateOk = startOverride.isBlank() || runCatching { java.time.LocalDate.parse(startOverride.trim()) }.isSuccess
                    if (cap == null || parsedRates.any { it == null } || p15 == null || fl == null || mrv == null || md == null ||
                        ch == null || ah == null || oh == null || k == null || pe == null || !dateOk
                    ) {
                        error = "Check all values: percentages must be valid (0–100%, within annual cap), km 1,000–100,000, and optional date YYYY-MM-DD."
                    } else {
                        error = null
                        val cleanRates = parsedRates.filterNotNull()
                        onSave(
                            DepreciationAssumptions(
                                method = method,
                                firstYearDropPercent = cleanRates[0],
                                annualRatePercent = cleanRates[1],
                                floorPercent = fl,
                                resaleHaircutPercent = ah,
                                expectedKmPerYear = k,
                                extraKmPenaltyPercentPer10k = pe,
                                profile = profile,
                                annualRates = cleanRates,
                                postYear15RatePercent = p15,
                                minResidualValue = mrv,
                                maxDepreciationPercent = md,
                                annualCapPercent = cap,
                                startDateOverride = startOverride.trim(),
                                frequency = frequency,
                                partialYearTreatment = partialYear,
                                hasVehicleOverride = hasOverride,
                                conservativeHaircutPercent = ch,
                                averageHaircutPercent = ah,
                                optimisticHaircutPercent = oh
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save depreciation settings") }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { confirmAction = "STANDARD" }, modifier = Modifier.weight(1f)) {
                    Text("Restore Standard", maxLines = 1)
                }
                OutlinedButton(onClick = { confirmAction = "MARKET" }, modifier = Modifier.weight(1f)) {
                    Text("Restore Market", maxLines = 1)
                }
            }
            if (isCustom) {
                OutlinedButton(onClick = { confirmAction = "RESET" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Clear vehicle override (use global default)")
                }
            }
        }
    }

    confirmAction?.let { act ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text("Confirm schedule reset") },
            text = {
                Text(
                    when (act) {
                        "STANDARD" -> "Restore the 15-year Standard Schedule rates for this vehicle?"
                        "MARKET" -> "Restore the Market-Based Depreciation – Assistant Estimate rates for this vehicle?"
                        else -> "Clear this vehicle's custom override and follow the global default?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    when (act) {
                        "STANDARD" -> {
                            profile = DepreciationProfile.STANDARD_15_YEAR
                            rateTexts.clear(); rateTexts.addAll(STANDARD_15_YEAR_RATES.map { trimNumber(it) })
                            hasOverride = true
                        }
                        "MARKET" -> {
                            profile = DepreciationProfile.MARKET_BASED
                            rateTexts.clear(); rateTexts.addAll(MARKET_BASED_15_YEAR_RATES.map { trimNumber(it) })
                            hasOverride = true
                        }
                        else -> onReset()
                    }
                    confirmAction = null
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    decimal: Boolean = true,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || (decimal && ch == '.') }) },
        label = { Text(label, maxLines = 1) },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        singleLine = true,
        modifier = modifier
    )
}

private fun trimNumber(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

@Composable
private fun CostOptionsCard(
    options: VehicleCostOptions,
    onChange: (VehicleCostOptions) -> Unit
) {
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Cost Calculation Options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            OptionSwitchRow(
                title = "Include registration charges in depreciation",
                subtitle = "Adds registration charges and road tax to the depreciation base price.",
                checked = options.includeRegistrationInDepreciation,
                onCheckedChange = { onChange(options.copy(includeRegistrationInDepreciation = it)) }
            )
            OptionSwitchRow(
                title = "Include Parking in Running Cost",
                subtitle = "When off, parking is counted in Ownership and TCO only.",
                checked = options.includeParkingInRunning,
                onCheckedChange = { onChange(options.copy(includeParkingInRunning = it)) }
            )
            OptionSwitchRow(
                title = "Include Tolls in Running Cost",
                subtitle = "When off, tolls are counted in Ownership and TCO only.",
                checked = options.includeTollsInRunning,
                onCheckedChange = { onChange(options.copy(includeTollsInRunning = it)) }
            )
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
