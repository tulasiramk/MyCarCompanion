package com.carcoststats.app.ui.expenses

import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.domain.costs.VehicleCostOptions
import com.carcoststats.app.domain.costs.VehicleCostStandard
import com.carcoststats.app.domain.costs.VehicleCostSummary
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.theme.TealSecondary

private enum class CellKind {
    INCLUDED, EXCLUDED, OPTIONAL, CASH_FLOW, DEDUCT, IN_DEPRECIATION
}

private data class ClassificationRow(
    val category: String,
    val running: CellKind,
    val netOwnership: CellKind,
    val tco: CellKind
)

private val GUIDE_ROWS = listOf(
    ClassificationRow("Fuel", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Maintenance", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Periodic Service", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Repairs", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Spare Parts", CellKind.INCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Purchase Cost", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.EXCLUDED),
    ClassificationRow("Depreciation", CellKind.EXCLUDED, CellKind.EXCLUDED, CellKind.INCLUDED),
    ClassificationRow("Loan Principal", CellKind.EXCLUDED, CellKind.CASH_FLOW, CellKind.EXCLUDED),
    ClassificationRow("Loan Interest", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Insurance", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Road Tax", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Registration", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Parking", CellKind.OPTIONAL, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Tolls", CellKind.OPTIONAL, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Accessories", CellKind.EXCLUDED, CellKind.INCLUDED, CellKind.INCLUDED),
    ClassificationRow("Resale Value", CellKind.EXCLUDED, CellKind.DEDUCT, CellKind.IN_DEPRECIATION),
    ClassificationRow("Carpool Income", CellKind.EXCLUDED, CellKind.DEDUCT, CellKind.EXCLUDED)
)

@Composable
fun CostClassificationGuideCard(
    state: CarCostDataState? = null,
    summary: VehicleCostSummary? = null,
    options: VehicleCostOptions = VehicleCostOptions(),
    modifier: Modifier = Modifier
) {
    var showDefinitions by remember { mutableStateOf(false) }
    var viewTab by remember { mutableIntStateOf(if (state != null && summary != null) 1 else 0) }
    val showValues = viewTab == 1 && state != null && summary != null
    val scrollState = rememberScrollState()
    val cur = state?.carProfile?.currencySymbol ?: ""

    FlatCard(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Cost Classification Guide",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "How every expense is grouped across Running Cost, Net Ownership Cost, and TCO without double-counting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state != null && summary != null) {
                SegmentedTabs(
                    titles = listOf("Rules", "Values"),
                    selectedIndex = viewTab,
                    onSelect = { viewTab = it }
                )
            }

            // Collapsible explanation of the four financial metrics
            Surface(
                onClick = { showDefinitions = !showDefinitions },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Metric definitions & formulas",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            if (showDefinitions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showDefinitions) "Collapse" else "Expand"
                        )
                    }
                    if (showDefinitions) {
                        VehicleCostStandard.DEFINITIONS.forEach { def ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(def.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(def.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(def.formula, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }

            // Comparison table: fixed Expense Category column + horizontally scrollable metric columns
            Row(modifier = Modifier.fillMaxWidth()) {
                // Sticky left column: Expense Category
                Column(modifier = Modifier.width(142.dp)) {
                    TableHeaderCell("Expense Category", TextAlign.Start)
                    HorizontalDivider()
                    GUIDE_ROWS.forEachIndexed { idx, row ->
                        val rowBg = if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.Transparent
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 6.dp, vertical = 7.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                row.category,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    if (showValues) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                "Total",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Horizontally scrollable metric columns
                Row(modifier = Modifier.weight(1f).horizontalScroll(scrollState)) {
                    Column {
                        Row {
                            TableHeaderCell("Running Cost", TextAlign.Center, Modifier.width(104.dp))
                            TableHeaderCell("Net Ownership Cost", TextAlign.Center, Modifier.width(126.dp))
                            TableHeaderCell("TCO", TextAlign.Center, Modifier.width(128.dp))
                        }
                        HorizontalDivider()
                        GUIDE_ROWS.forEachIndexed { idx, row ->
                            val rowBg = if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else Color.Transparent
                            Row(modifier = Modifier.background(rowBg)) {
                                if (showValues) {
                                    val values = rowValuesFor(row.category, state!!, summary!!, options, cur)
                                    GuideValueCell(row.running, values.first, Modifier.width(104.dp))
                                    GuideValueCell(row.netOwnership, values.second, Modifier.width(126.dp))
                                    GuideValueCell(row.tco, values.third, Modifier.width(128.dp))
                                } else {
                                    GuideStatusCell(row.running, Modifier.width(104.dp))
                                    GuideStatusCell(row.netOwnership, Modifier.width(126.dp))
                                    GuideStatusCell(row.tco, Modifier.width(128.dp))
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        if (showValues) {
                            Row(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))) {
                                TotalValueCell(formatCurrency(summary!!.runningCost, cur), Modifier.width(104.dp))
                                TotalValueCell(formatCurrency(summary.netOwnershipCost, cur), Modifier.width(126.dp))
                                TotalValueCell(formatCurrency(summary.tco, cur), Modifier.width(128.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun rowValuesFor(
    category: String,
    state: CarCostDataState,
    summary: VehicleCostSummary,
    options: VehicleCostOptions,
    cur: String
): Triple<String, String, String> {
    val stats = state.stats
    val profile = state.carProfile
    fun fmt(v: Double): String = formatCurrency(v, cur)
    fun neg(v: Double): String = if (v > 0.0) "-${formatCurrency(v, cur)}" else formatCurrency(0.0, cur)

    return when (category) {
        "Fuel" -> Triple(fmt(stats.totalFuelCost), fmt(stats.totalFuelCost), fmt(stats.totalFuelCost))
        "Maintenance" -> Triple(fmt(stats.totalMaintenanceCost), fmt(stats.totalMaintenanceCost), fmt(stats.totalMaintenanceCost))
        "Periodic Service" -> Triple(fmt(stats.totalServiceCost), fmt(stats.totalServiceCost), fmt(stats.totalServiceCost))
        "Repairs" -> Triple(fmt(stats.totalRepairCost), fmt(stats.totalRepairCost), fmt(stats.totalRepairCost))
        "Spare Parts" -> Triple(fmt(stats.totalSparesCost), fmt(stats.totalSparesCost), fmt(stats.totalSparesCost))
        "Purchase Cost" -> Triple("–", fmt(summary.purchaseCost), "–")
        "Depreciation" -> Triple("–", "–", fmt(summary.depreciation))
        "Loan Principal" -> Triple("–", fmt(stats.totalLoanPaid), "–")
        "Loan Interest" -> Triple("–", fmt(summary.loanInterest), fmt(summary.loanInterest))
        "Insurance" -> Triple("–", fmt(summary.insuranceCost), fmt(summary.insuranceCost))
        "Road Tax" -> Triple("–", fmt(summary.roadTaxAndOtherCost), fmt(summary.roadTaxAndOtherCost))
        "Registration" -> Triple("–", fmt(profile.registrationAndTax), if (options.includeRegistrationInDepreciation) "In Dep." else "–")
        "Parking" -> Triple(if (options.includeParkingInRunning) fmt(summary.parkingCost) else "–", fmt(summary.parkingCost), fmt(summary.parkingCost))
        "Tolls" -> Triple(if (options.includeTollsInRunning) fmt(summary.tollCost) else "–", fmt(summary.tollCost), fmt(summary.tollCost))
        "Accessories" -> Triple("–", fmt(summary.accessoriesCost), fmt(summary.accessoriesCost))
        "Resale Value" -> Triple("–", neg(summary.resaleValue), "In Dep.")
        "Carpool Income" -> Triple("–", neg(summary.carpoolIncome), "–")
        else -> Triple("–", "–", "–")
    }
}

@Composable
private fun TableHeaderCell(text: String, align: TextAlign, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = align,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun GuideValueCell(kind: CellKind, valueText: String, modifier: Modifier = Modifier) {
    val color = when {
        valueText == "–" -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        valueText == "In Dep." -> MaterialTheme.colorScheme.onSurfaceVariant
        kind == CellKind.DEDUCT -> MaterialTheme.colorScheme.error
        kind == CellKind.CASH_FLOW -> MaterialTheme.colorScheme.primary
        kind == CellKind.OPTIONAL -> AmberAccent
        else -> TealSecondary
    }
    Box(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (valueText == "–" || valueText == "In Dep.") FontWeight.Normal else FontWeight.SemiBold,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun TotalValueCell(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun GuideStatusCell(kind: CellKind, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        when (kind) {
            CellKind.INCLUDED -> Text(
                "✓",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = TealSecondary
            )
            CellKind.EXCLUDED -> Text(
                "–",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            )
            CellKind.OPTIONAL -> PillText(stringResource(R.string.costs_optional), AmberAccent)
            CellKind.CASH_FLOW -> PillText(stringResource(R.string.costs_cash_flow_only), MaterialTheme.colorScheme.primary)
            CellKind.DEDUCT -> PillText(stringResource(R.string.costs_deduct), MaterialTheme.colorScheme.error)
            CellKind.IN_DEPRECIATION -> Text(
                "In Depreciation",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PillText(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            textAlign = TextAlign.Center
        )
    }
}
