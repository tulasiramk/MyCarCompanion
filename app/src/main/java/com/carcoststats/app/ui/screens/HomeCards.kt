package com.carcoststats.app.ui.screens

import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import com.carcoststats.app.data.formatEconomy
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.AttentionItem
import com.carcoststats.app.data.AttentionKind
import com.carcoststats.app.data.AttentionSeverity
import com.carcoststats.app.data.BudgetLevel
import com.carcoststats.app.data.BudgetStatus
import com.carcoststats.app.data.FuelTrendInsight
import com.carcoststats.app.data.FuelTrendKind
import com.carcoststats.app.data.SetupItem
import com.carcoststats.app.data.SetupStep
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary

// Cards shown on the Home (Stats) screen between the summary and the charts. Each one only
// appears when it has something useful to say.

private fun severityColor(severity: AttentionSeverity): Color = when (severity) {
    AttentionSeverity.OVERDUE -> CoralRepair
    AttentionSeverity.DUE_SOON -> AmberAccent
    AttentionSeverity.UPCOMING -> TealSecondary
}

private fun severityLabel(severity: AttentionSeverity): String = when (severity) {
    AttentionSeverity.OVERDUE -> "Overdue"
    AttentionSeverity.DUE_SOON -> "Due soon"
    AttentionSeverity.UPCOMING -> "Coming up"
}

/** Reminders, service due, document expiries and insurance renewal in one list. */
@Composable
fun NeedsAttentionCard(
    items: List<AttentionItem>,
    onOpen: (AttentionKind) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val shown = items.take(4)
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = severityColor(items.first().severity),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Needs attention",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${items.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            shown.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpen(item.kind) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(severityColor(item.severity))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (item.detail.isNotBlank()) {
                            Text(
                                item.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        severityLabel(item.severity),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = severityColor(item.severity)
                    )
                }
            }
            if (items.size > shown.size) {
                Text(
                    "+${items.size - shown.size} more",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** The ongoing trip, with a switch that files new fuel and expense entries under it. */
@Composable
fun OngoingTripCard(
    tripName: String,
    totalCost: Double,
    currency: String,
    autoAdd: Boolean,
    onAutoAddChange: (Boolean) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("On trip: $tripName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${formatCurrency(totalCost, currency)} so far",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(Icons.Default.ChevronRight, contentDescription = "Open trip")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Add new fuel and expense entries to this trip",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = autoAdd, onCheckedChange = onAutoAddChange)
            }
        }
    }
}

/** This month's spend against an optional monthly budget, plus a typical-month reference. */
@Composable
fun BudgetCard(
    budget: Double,
    spentThisMonth: Double,
    projectedMonth: Double?,
    typicalMonth: Double?,
    currency: String,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.clickable(onClick = onEdit).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (budget <= 0.0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("This month", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            buildString {
                                append("${formatCurrency(spentThisMonth, currency)} spent")
                                if (typicalMonth != null) append(" \u2022 typical month ${formatCurrency(typicalMonth, currency)}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onEdit) { Text("Set budget") }
                }
            } else {
                val status = BudgetStatus(budget, spentThisMonth)
                val color = when (status.level) {
                    BudgetLevel.OK -> MaterialTheme.colorScheme.primary
                    BudgetLevel.NEAR -> AmberAccent
                    BudgetLevel.OVER -> CoralRepair
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Monthly budget", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${formatCurrency(spentThisMonth, currency)} of ${formatCurrency(budget, currency)}",
                        style = MaterialTheme.typography.labelLarge,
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
                            .fillMaxHeight()
                            .fillMaxWidth(status.fraction.toFloat().coerceIn(0.02f, 1f))
                            .background(color, RoundedCornerShape(4.dp))
                    )
                }
                val remaining = status.remaining
                Text(
                    if (remaining >= 0) "${formatCurrency(remaining, currency)} left this month"
                    else "Over budget by ${formatCurrency(-remaining, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.level == BudgetLevel.OVER) CoralRepair else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (projectedMonth != null) {
                    Text(
                        "At this pace: about ${formatCurrency(projectedMonth, currency)} by month end (rough estimate)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Dialog for setting or clearing the monthly budget. */
@Composable
fun BudgetDialog(
    current: Double,
    currency: String,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(if (current > 0) current.toLong().toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Fuel plus all expenses for this vehicle. The Stats screen shows how much is left each month.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() }.take(9) },
                    label = { Text("Amount ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.toDoubleOrNull() ?: 0.0) },
                enabled = text.isNotEmpty()
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (current > 0) TextButton(onClick = { onSave(0.0) }) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

/** "Complete your garage": the things not filled in yet, each opening the right screen. */
@Composable
fun SetupChecklistCard(
    items: List<SetupItem>,
    onStep: (SetupStep) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pending = items.filter { !it.done }
    if (pending.isEmpty()) return
    val doneCount = items.size - pending.size
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 14.dp, top = 8.dp, end = 4.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Complete your garage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "$doneCount of ${items.size} done",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(end = 10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((doneCount.toFloat() / items.size).coerceIn(0.03f, 1f))
                            .background(TealSecondary, RoundedCornerShape(3.dp))
                    )
                }
            }
            pending.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onStep(item.step) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item.step.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Plain-language notes about mileage and fuel price changes. */
@Composable
fun FuelInsightsCard(
    insights: List<FuelTrendInsight>,
    currency: String,
    modifier: Modifier = Modifier
) {
    if (insights.isEmpty()) return
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fuel insights", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            insights.forEach { i ->
                val pct = String.format("%.0f", i.percent)
                val (text, good) = when (i.kind) {
                    FuelTrendKind.MILEAGE_DOWN -> Pair(
                        "Mileage dropped $pct% (${formatEconomy(i.latest)} vs ${formatEconomy(i.baseline)} recently). Worth checking tyre pressure and the air filter.",
                        false
                    )
                    FuelTrendKind.MILEAGE_UP -> Pair(
                        "Mileage improved $pct% (${formatEconomy(i.latest)} vs ${formatEconomy(i.baseline)} recently).",
                        true
                    )
                    FuelTrendKind.PRICE_UP -> Pair(
                        "Your latest fuel price (${formatCurrencyDecimal(i.latest, currency)}/L) is $pct% above your recent average.",
                        false
                    )
                    FuelTrendKind.PRICE_DOWN -> Pair(
                        "Your latest fuel price (${formatCurrencyDecimal(i.latest, currency)}/L) is $pct% below your recent average.",
                        true
                    )
                }
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (good) TealSecondary else AmberAccent)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}


/** One thin budget line for the hero card: spent of budget with a slim progress bar. Tap to edit. */
@Composable
fun HeroBudgetLine(
    budget: Double,
    spentThisMonth: Double,
    currency: String,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (budget <= 0.0) return
    val status = BudgetStatus(budget, spentThisMonth)
    val color = when (status.level) {
        BudgetLevel.OK -> MaterialTheme.colorScheme.primary
        BudgetLevel.NEAR -> AmberAccent
        BudgetLevel.OVER -> CoralRepair
    }
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onEdit).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("This month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (status.remaining >= 0) "${formatCurrency(status.remaining, currency)} left of ${formatCurrency(budget, currency)}"
                else "Over budget by ${formatCurrency(-status.remaining, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (status.level == BudgetLevel.OVER) CoralRepair else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier.fillMaxHeight().fillMaxWidth(status.fraction.toFloat().coerceIn(0.02f, 1f)).background(color, RoundedCornerShape(2.dp))
            )
        }
    }
}

/** Single quiet row that opens or closes the secondary Home cards (budget details, insights, checklist). */
@Composable
fun InsightsToggle(
    count: Int,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("More insights", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (count > 0) {
            Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (open) "Hide insights" else "Show insights",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Vehicle identity header card for the Home command centre. */
@Composable
fun VehicleIdentityCard(
    vehicleName: String,
    registrationNumber: String,
    fuelTypeLabel: String,
    currentOdometerKm: Int,
    distanceDrivenKm: Int,
    ownershipStatus: String,
    onOpenGarage: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenGarage)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsCar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = vehicleName.ifBlank { "My Car" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (fuelTypeLabel.isNotBlank()) {
                        com.carcoststats.app.ui.theme.StatusBadge(
                            label = fuelTypeLabel,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Text(
                    text = buildString {
                        if (registrationNumber.isNotBlank()) append("$registrationNumber \u2022 ")
                        append("Odo ${formatKm(currentOdometerKm)}")
                        if (distanceDrivenKm > 0) append(" \u2022 ${formatKm(distanceDrivenKm)} driven")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ownershipStatus.isNotBlank()) {
                    Text(
                        text = ownershipStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open Garage",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Quick-action strip for all 7 primary entry points from Home. */
@Composable
fun QuickActionsStrip(
    onAddFuel: () -> Unit,
    onAddExpense: () -> Unit,
    onAddTrip: () -> Unit,
    onAddMaintenance: () -> Unit,
    onAddReminder: () -> Unit,
    onAddDocument: () -> Unit,
    onScanReceipt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = listOf(
        "Add Fuel" to onAddFuel,
        "Add Expense" to onAddExpense,
        "Scan Receipt" to onScanReceipt,
        "Add Trip" to onAddTrip,
        "Maintenance" to onAddMaintenance,
        "Reminder" to onAddReminder,
        "Document" to onAddDocument
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        actions.forEach { (label, onClick) ->
            androidx.compose.material3.FilledTonalButton(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

/** Central accounting cost summary card (Running, Net Ownership, TCO + /km). */
@Composable
fun CostSummaryCommandCard(
    summary: com.carcoststats.app.data.VehicleCostSummary,
    rangeLabel: String,
    currency: String,
    onOpenOwnership: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .clickable(onClick = onOpenOwnership)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cost Summary ($rangeLabel)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Details",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.carcoststats.app.ui.theme.MetricTile(
                    label = com.carcoststats.app.data.VehicleCostStandard.RUNNING_COST,
                    value = formatCurrency(summary.runningCost, currency),
                    subtitle = formatPerKm(summary.runningCostPerKm, currency),
                    modifier = Modifier.weight(1f)
                )
                com.carcoststats.app.ui.theme.MetricTile(
                    label = "Net Ownership",
                    value = formatCurrency(summary.netOwnershipCost, currency),
                    subtitle = formatPerKm(summary.netOwnershipCostPerKm, currency),
                    modifier = Modifier.weight(1f)
                )
                com.carcoststats.app.ui.theme.MetricTile(
                    label = com.carcoststats.app.data.VehicleCostStandard.TCO_SHORT,
                    value = formatCurrency(summary.tco, currency),
                    subtitle = formatPerKm(summary.tcoPerKm, currency),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Compact Fuel & Trip summary cards for the Home command centre. */
@Composable
fun FuelSummaryCommandCard(
    latestEconomy: Double?,
    avgEconomy: Double,
    fuelSpend: Double,
    fuelCostPerKm: Double?,
    currency: String,
    onOpenFuel: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .clickable(onClick = onOpenFuel)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Fuel Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.ChevronRight, contentDescription = "Open Fuel", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Latest / Avg", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${latestEconomy?.let { formatEconomy(it, 1) } ?: "--"} / ${if (avgEconomy > 0) formatEconomy(avgEconomy, 1) else "--"}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total fuel spend", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatCurrency(fuelSpend, currency), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Fuel cost / km", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    fuelCostPerKm?.let { "${formatCurrencyDecimal(it, currency)}/km" } ?: "--",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun TripSummaryCommandCard(
    tripCount: Int,
    totalDistanceKm: Int,
    tripExpenditure: Double,
    currency: String,
    onOpenTrips: () -> Unit,
    modifier: Modifier = Modifier
) {
    val costPerKm = if (totalDistanceKm > 0) tripExpenditure / totalDistanceKm else null
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .clickable(onClick = onOpenTrips)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Trip Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.ChevronRight, contentDescription = "Open Trips", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Trips / Distance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "$tripCount trip(s) \u2022 ${formatKm(totalDistanceKm)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Trip expenditure", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatCurrency(tripExpenditure, currency), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Trip cost / km", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    costPerKm?.let { "${formatCurrencyDecimal(it, currency)}/km" } ?: "--",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

data class RecentActivityItem(
    val date: String,
    val kind: String,
    val title: String,
    val detail: String,
    val amountText: String = ""
)

@Composable
fun RecentActivityCard(
    items: List<RecentActivityItem>,
    dateFormat: com.carcoststats.app.data.DateFormatOption,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Recent Activity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    com.carcoststats.app.ui.theme.StatusBadge(
                        label = item.kind,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${formatDate(item.date, dateFormat)}${if (item.detail.isNotBlank()) " \u2022 ${item.detail}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.amountText.isNotBlank()) {
                        Text(item.amountText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
