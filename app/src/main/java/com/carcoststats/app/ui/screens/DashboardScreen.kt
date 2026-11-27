package com.carcoststats.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary

@Composable
fun DashboardScreen(
    state: CarCostDataState,
    modifier: Modifier = Modifier
) {
    val stats = state.stats
    val profile = state.carProfile
    val cur = profile.currencySymbol

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Vehicle & Odometer Header
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(profile.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            val sub = buildString {
                                if (profile.registrationNumber.isNotBlank()) append("${profile.registrationNumber} • ")
                                append("Odo: ${formatKm(stats.currentOdometerKm)}")
                            }
                            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text("Driven", style = MaterialTheme.typography.labelSmall)
                            Text(
                                formatKm(stats.totalDistanceKm),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Total Ownership Cost Hero Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Total Cost of Ownership",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                    Text(
                        formatCurrency(stats.totalOwnershipCost, cur),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricColumn(
                            label = "Purchase Cost",
                            value = formatCurrency(stats.totalPurchaseCost, cur),
                            textColor = MaterialTheme.colorScheme.onPrimary
                        )
                        MetricColumn(
                            label = "Total Expenses",
                            value = formatCurrency(stats.totalRunningCost, cur),
                            textColor = MaterialTheme.colorScheme.onPrimary
                        )
                        MetricColumn(
                            label = "Expense / km",
                            value = formatCurrencyDecimal(stats.runningCostPerKm, cur),
                            textColor = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        // Fuel Economy & Fuel Price/L
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalGasStation, contentDescription = null, tint = TealSecondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Fuel, Price/L & Economy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatBadge("Avg Economy", if (stats.averageFuelEconomyKmPerL > 0) String.format("%.2f km/L", stats.averageFuelEconomyKmPerL) else "--")
                        StatBadge("Avg Price/L", if (stats.avgPricePerLiter > 0) "${formatCurrencyDecimal(stats.avgPricePerLiter, cur)}/L" else "--")
                        StatBadge("Fuel / km", formatCurrencyDecimal(stats.fuelCostPerKm, cur))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Latest Tank: ${stats.latestFuelEconomyKmPerL?.let { String.format("%.2f km/L", it) } ?: "--"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Total: ${String.format("%.1f L", stats.totalFuelLiters)} (${formatCurrency(stats.totalFuelCost, cur)})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Running Cost Breakdown (includes EMI Interest)
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Total Expense Breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    val totalRun = stats.totalRunningCost.coerceAtLeast(1.0)
                    CostBreakdownRow("Fuel", stats.totalFuelCost, totalRun, TealSecondary, cur)
                    CostBreakdownRow("Service", stats.totalServiceCost, totalRun, MaterialTheme.colorScheme.primary, cur)
                    CostBreakdownRow("Maintenance", stats.totalMaintenanceCost, totalRun, Color(0xFF0284C7), cur)
                    CostBreakdownRow("Spares", stats.totalSparesCost, totalRun, IndigoSpares, cur)
                    CostBreakdownRow("Repairs", stats.totalRepairCost, totalRun, CoralRepair, cur)
                    CostBreakdownRow("Accessories", stats.totalAccessoriesCost, totalRun, Color(0xFF9333EA), cur)
                    CostBreakdownRow("Insurance", stats.totalInsuranceCost, totalRun, TealSecondary.copy(alpha = 0.7f), cur)
                    CostBreakdownRow("EMI Interest Paid", stats.totalEmiInterestCost, totalRun, Color(0xFFB45309), cur)
                    CostBreakdownRow("Tax / Other", stats.totalOtherCost, totalRun, AmberAccent, cur)
                }
            }
        }

        // Loan, Depreciation & Insurance Summary
        item {
            ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ownership, Loan & Insurance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    KeyValueRow("Total On-Road Purchase", formatCurrency(profile.totalPurchaseCost, cur))
                    KeyValueRow("Loan Principal", formatCurrency(profile.loanPrincipal, cur))
                    KeyValueRow("EMIs Paid (${profile.emiMonthsPaid}/${profile.emiMonthsTotal})", formatCurrency(profile.effectiveMonthlyEmi * profile.emiMonthsPaid, cur))
                    KeyValueRow("EMI Interest Paid (in Expenses)", formatCurrency(stats.totalEmiInterestCost, cur), bold = true)
                    KeyValueRow("Remaining Loan Balance", formatCurrency(stats.remainingLoanBalance, cur))
                    KeyValueRow("Est. Resale Value", formatCurrency(profile.estimatedResaleValue, cur))
                    KeyValueRow("Est. Depreciation", formatCurrency(stats.estimatedDepreciation, cur), bold = true)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    KeyValueRow("Insurance Cycle", profile.insuranceCycle.label)
                    KeyValueRow("Next Insurance Due", profile.insuranceNextDueDate.ifBlank { "Not set" }, bold = true)
                    KeyValueRow("Total TCO / km (incl. Purchase)", formatCurrencyDecimal(stats.totalCostPerKm, cur), bold = true)
                }
            }
        }

        // Monthly Cost Summary
        if (stats.monthlyBreakdown.isNotEmpty()) {
            item {
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Monthly Cost Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        stats.monthlyBreakdown.take(6).forEach { m ->
                            KeyValueRow(
                                "${m.monthKey} (Fuel ${formatCurrency(m.fuelCost, cur)} + Maint ${formatCurrency(m.maintenanceCost, cur)})",
                                formatCurrency(m.totalCost, cur),
                                bold = true
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String, textColor: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textColor)
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CostBreakdownRow(
    label: String,
    amount: Double,
    total: Double,
    color: Color,
    cur: String
) {
    val fraction = (amount / total).toFloat().coerceIn(0f, 1f)
    val pct = if (total > 0) (amount / total * 100) else 0.0
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${formatCurrency(amount, cur)} (${String.format("%.0f%%", pct)})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}
