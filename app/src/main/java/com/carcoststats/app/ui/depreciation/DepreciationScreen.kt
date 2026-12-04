package com.carcoststats.app.ui.depreciation

import com.carcoststats.app.ui.depreciation.components.*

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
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
                stringResource(R.string.garage_dep_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (estimate == null) {
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.garage_dep_missing_price),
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
                            Text(stringResource(R.string.garage_dep_dashboard), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            StatusBadge(
                                text = if (a.hasVehicleOverride) stringResource(R.string.garage_dep_vehicle_override) else a.profile.label.substringBefore(" –").substringBefore(" Schedule"),
                                tone = if (a.hasVehicleOverride) SemanticTone.ACCENT else SemanticTone.NEUTRAL
                            )
                        }
                        Text(formatCurrency(estimate.currentValue, cur), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        Line(stringResource(R.string.garage_dep_orig_price), formatCurrency(estimate.originalPurchasePrice, cur))
                        if (profile.isUsedPurchase && estimate.acquisitionPrice != estimate.originalPurchasePrice) {
                            Line(stringResource(R.string.garage_dep_acq_price), formatCurrency(estimate.acquisitionPrice, cur))
                        }
                        Line(stringResource(R.string.garage_dep_age_start), effectiveStartDate)
                        Line(stringResource(R.string.garage_dep_vehicle_age), stringResource(R.string.garage_dep_age_year, estimate.ageLabel, estimate.applicableYear))
                        Line(stringResource(R.string.garage_dep_annual_rate), "${"%.1f".format(estimate.applicableAnnualRatePercent)}%")
                        Line(stringResource(R.string.garage_dep_accumulated), "${formatCurrency(estimate.depreciationAmount, cur)} (${"%.1f".format(estimate.depreciationPercent)}%)")
                        Line(stringResource(R.string.garage_dep_retained), "${"%.1f".format(estimate.valueRetainedPercent)}%")
                        Line(stringResource(R.string.garage_dep_floor), formatCurrency(estimate.residualValueEstimate, cur))
                        val nextYearVal = valueInYears(estimate.basePrice, estimate.ageYears, 1.0, a, kmDriven, kmPerYear)
                        Line(stringResource(R.string.garage_dep_next_year), formatCurrency(nextYearVal, cur))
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
                        Text(stringResource(R.string.garage_dep_scenarios), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScenarioTile(stringResource(R.string.garage_dep_conservative), formatSignedPercent(a.conservativeAdjustPercent), formatCurrency(estimate.conservativeResale, cur), Modifier.weight(1f))
                            ScenarioTile(stringResource(R.string.garage_dep_average), formatSignedPercent(a.averageAdjustPercent), formatCurrency(estimate.averageResale, cur), Modifier.weight(1f))
                            ScenarioTile(stringResource(R.string.garage_dep_optimistic), formatSignedPercent(a.optimisticAdjustPercent), formatCurrency(estimate.optimisticResale, cur), Modifier.weight(1f))
                        }
                    }
                }
            }

            if (profile.estimatedResaleValue > 0) {
                item {
                    val diff = profile.estimatedResaleValue - estimate.resaleEstimate
                    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.garage_dep_your_resale), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Line(stringResource(R.string.garage_dep_you_entered), formatCurrency(profile.estimatedResaleValue, cur))
                            Line(stringResource(R.string.garage_dep_calc_est), formatCurrency(estimate.resaleEstimate, cur))
                            Text(
                                stringResource(if (diff >= 0) R.string.garage_dep_diff_higher else R.string.garage_dep_diff_lower, formatCurrency(kotlin.math.abs(diff), cur)),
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
        item { CostClassificationGuideCard(state = state, summary = summary, options = localOptions) }
    }
}

