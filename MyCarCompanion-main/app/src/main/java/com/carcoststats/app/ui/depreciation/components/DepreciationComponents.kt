package com.carcoststats.app.ui.depreciation.components

import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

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
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationFrequency
import com.carcoststats.app.domain.depreciation.DepreciationMethod
import com.carcoststats.app.domain.depreciation.DepreciationProfile
import com.carcoststats.app.domain.depreciation.MARKET_BASED_15_YEAR_RATES
import com.carcoststats.app.domain.depreciation.PartialYearTreatment
import com.carcoststats.app.domain.depreciation.STANDARD_15_YEAR_RATES
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.VehicleCostStandard
import com.carcoststats.app.domain.depreciation.buildScheduleTable
import com.carcoststats.app.domain.depreciation.depreciationBasePrice
import com.carcoststats.app.domain.depreciation.estimateDepreciationForVehicle
import com.carcoststats.app.domain.depreciation.projectValues
import com.carcoststats.app.domain.depreciation.resolveAgeStartDate
import com.carcoststats.app.domain.depreciation.valueInYears
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
import com.carcoststats.app.ui.theme.TealSecondary
import kotlin.math.roundToInt
import com.carcoststats.app.ui.common.ScenarioAdjustFields
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatPerKm
import com.carcoststats.app.ui.common.formatSignedPercent
import com.carcoststats.app.ui.common.parseScenarioAdjustments
import com.carcoststats.app.ui.expenses.CostClassificationGuideCard


@Composable
internal fun ScenarioTile(label: String, sub: String, value: String, modifier: Modifier = Modifier) {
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
internal fun Line(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
internal fun ValueChart(points: List<com.carcoststats.app.domain.depreciation.ValuePoint>, ageYears: Double, cur: String) {
    if (points.size < 2) return
    val n = points.size
    var selected by remember(points) { mutableIntStateOf(ageYears.roundToInt().coerceIn(0, n - 1)) }
    val maxV = points.maxOf { it.value }.coerceAtLeast(1.0)
    val lineColor = TealSecondary
    val nowColor = AmberAccent
    val horizon = points.last().years.coerceAtLeast(1.0)
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.garage_15_year_value_projection), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
internal fun AssumptionsEditor(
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
    var consAdj by remember(current) { mutableStateOf(trimNumber(current.conservativeAdjustPercent)) }
    var avgAdj by remember(current) { mutableStateOf(trimNumber(current.averageAdjustPercent)) }
    var optAdj by remember(current) { mutableStateOf(trimNumber(current.optimisticAdjustPercent)) }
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
                    Text(stringResource(R.string.garage_depreciation_schedule_overrides), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (hasOverride) "Vehicle-specific override active" else "Following global default unless overridden",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = hasOverride, onCheckedChange = { hasOverride = it })
            }

            Text(stringResource(R.string.garage_depreciation_profile), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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

            Text(stringResource(R.string.garage_method), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DepreciationMethod.entries.forEach { m ->
                    FilterChip(selected = method == m, onClick = { method = m; hasOverride = true }, label = { Text(m.label) })
                }
            }

            Text(stringResource(R.string.garage_calculation_frequency_partial_year), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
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
                            Text(stringResource(R.string.dep_year_short, row.year), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(30.dp))
                            OutlinedTextField(
                                value = rateTexts[idx],
                                onValueChange = { v ->
                                    rateTexts[idx] = v.filter { ch -> ch.isDigit() || ch == '.' }
                                    profile = DepreciationProfile.CUSTOM
                                    hasOverride = true
                                },
                                label = { Text(stringResource(R.string.dep_default_pct, trimNumber(row.defaultPercent))) },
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
            Text(stringResource(R.string.garage_resale_scenarios_vs_estimated_value), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            ScenarioAdjustFields(
                conservative = consAdj, average = avgAdj, optimistic = optAdj,
                onConservative = { consAdj = it; hasOverride = true },
                onAverage = { avgAdj = it; hasOverride = true },
                onOptimistic = { optAdj = it; hasOverride = true }
            )
            NumberField("Extra-km penalty (% per 10k km)", penalty) { penalty = it; hasOverride = true }
            OutlinedTextField(
                value = startOverride,
                onValueChange = { startOverride = it; hasOverride = true },
                label = { Text(stringResource(R.string.garage_depreciation_start_date_override_yyyy_mm_d)) },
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
                    val scenarios = parseScenarioAdjustments(consAdj, avgAdj, optAdj)
                    val k = km.toIntOrNull()?.takeIf { it in 1000..100000 }
                    val pe = pct(penalty, 20.0)
                    val dateOk = startOverride.isBlank() || runCatching { java.time.LocalDate.parse(startOverride.trim()) }.isSuccess
                    if (cap == null || parsedRates.any { it == null } || p15 == null || fl == null || mrv == null || md == null ||
                        scenarios.values == null || k == null || pe == null || !dateOk
                    ) {
                        error = scenarios.error ?: "Check all values: percentages must be valid (0–100%, within annual cap), km 1,000–100,000, and optional date YYYY-MM-DD."
                    } else {
                        error = null
                        val cleanRates = parsedRates.filterNotNull()
                        val (ch, ah, oh) = scenarios.values!!
                        onSave(
                            DepreciationAssumptions(
                                method = method,
                                firstYearDropPercent = cleanRates[0],
                                annualRatePercent = cleanRates[1],
                                floorPercent = fl,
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
                                conservativeAdjustPercent = ch,
                                averageAdjustPercent = ah,
                                optimisticAdjustPercent = oh
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.garage_save_depreciation_settings)) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { confirmAction = "STANDARD" }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.garage_restore_standard), maxLines = 1)
                }
                OutlinedButton(onClick = { confirmAction = "MARKET" }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.garage_restore_market), maxLines = 1)
                }
            }
            if (isCustom) {
                OutlinedButton(onClick = { confirmAction = "RESET" }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.garage_clear_vehicle_override_use_global_default))
                }
            }
        }
    }

    confirmAction?.let { act ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(stringResource(R.string.garage_confirm_schedule_reset)) },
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
                }) { Text(stringResource(R.string.garage_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
internal fun NumberField(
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

internal fun trimNumber(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

@Composable
internal fun CostOptionsCard(
    options: VehicleCostOptions,
    onChange: (VehicleCostOptions) -> Unit
) {
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.garage_cost_calculation_options), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            OptionSwitchRow(
                title = stringResource(R.string.garage_include_registration_charges_in_depreciati),
                subtitle = "Adds registration charges and road tax to the depreciation base price.",
                checked = options.includeRegistrationInDepreciation,
                onCheckedChange = { onChange(options.copy(includeRegistrationInDepreciation = it)) }
            )
            OptionSwitchRow(
                title = stringResource(R.string.garage_include_parking_in_running_cost),
                subtitle = stringResource(R.string.garage_when_off_parking_is_counted_in_ownership_a),
                checked = options.includeParkingInRunning,
                onCheckedChange = { onChange(options.copy(includeParkingInRunning = it)) }
            )
            OptionSwitchRow(
                title = stringResource(R.string.garage_include_tolls_in_running_cost),
                subtitle = stringResource(R.string.garage_when_off_tolls_are_counted_in_ownership_an),
                checked = options.includeTollsInRunning,
                onCheckedChange = { onChange(options.copy(includeTollsInRunning = it)) }
            )
        }
    }
}

@Composable
internal fun OptionSwitchRow(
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
