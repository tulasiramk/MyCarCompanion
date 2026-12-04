package com.carcoststats.app.ui.home

import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.formatEconomy
import com.carcoststats.app.data.model.priceUnitSuffix
import androidx.compose.foundation.background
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.domain.costs.AttentionItem
import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.domain.costs.BudgetLevel
import com.carcoststats.app.domain.costs.BudgetStatus
import com.carcoststats.app.domain.costs.FuelTrendInsight
import com.carcoststats.app.domain.costs.FuelTrendKind
import com.carcoststats.app.domain.costs.SetupItem
import com.carcoststats.app.domain.costs.SetupStep
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
import com.carcoststats.app.ui.theme.TealSecondary
import com.carcoststats.app.ui.theme.semanticColors
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal

// Cards shown on the Home (Stats) screen between the summary and the charts. Each one only
// appears when it has something useful to say.

@Composable
private fun severityColor(severity: AttentionSeverity): Color {
    val sem = MaterialTheme.semanticColors
    return when (severity) {
        AttentionSeverity.OVERDUE -> sem.critical
        AttentionSeverity.DUE_SOON -> sem.warning
        AttentionSeverity.UPCOMING -> MaterialTheme.colorScheme.primary
    }
}

private fun severityTone(severity: AttentionSeverity): SemanticTone = when (severity) {
    AttentionSeverity.OVERDUE -> SemanticTone.CRITICAL
    AttentionSeverity.DUE_SOON -> SemanticTone.WARNING
    AttentionSeverity.UPCOMING -> SemanticTone.NEUTRAL
}

@Composable
private fun severityLabel(severity: AttentionSeverity): String = when (severity) {
    AttentionSeverity.OVERDUE -> stringResource(R.string.home_overdue)
    AttentionSeverity.DUE_SOON -> stringResource(R.string.home_due_soon)
    AttentionSeverity.UPCOMING -> stringResource(R.string.home_coming_up)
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
                    stringResource(R.string.home_needs_attention),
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
                    StatusBadge(
                        text = severityLabel(item.severity),
                        tone = severityTone(item.severity)
                    )
                }
            }
            if (items.size > shown.size) {
                Text(
                    stringResource(R.string.home_more_items, items.size - shown.size),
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
                    Text(stringResource(R.string.home_on_trip, tripName), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.home_spent_so_far, formatCurrency(totalCost, currency)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.home_open_trip))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_add_entries_to_trip),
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
                        Text(stringResource(R.string.home_this_month), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            buildString {
                                append(stringResource(R.string.home_spent, formatCurrency(spentThisMonth, currency)))
                                if (typicalMonth != null) append(" \u2022 " + stringResource(R.string.home_typical_month, formatCurrency(typicalMonth, currency)))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onEdit) { Text(stringResource(R.string.home_set_budget)) }
                }
            } else {
                val status = BudgetStatus(budget, spentThisMonth)
                val color = when (status.level) {
                    BudgetLevel.OK -> MaterialTheme.colorScheme.primary
                    BudgetLevel.NEAR -> AmberAccent
                    BudgetLevel.OVER -> CoralRepair
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.home_monthly_budget), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.home_of_budget, formatCurrency(spentThisMonth, currency), formatCurrency(budget, currency)),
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
                    if (remaining >= 0) stringResource(R.string.home_left_this_month, formatCurrency(remaining, currency))
                    else stringResource(R.string.home_over_budget_by, formatCurrency(-remaining, currency)),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.level == BudgetLevel.OVER) CoralRepair else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (projectedMonth != null) {
                    Text(
                        stringResource(R.string.home_pace_estimate, formatCurrency(projectedMonth, currency)),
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
        title = { Text(stringResource(R.string.home_monthly_budget)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.home_budget_desc),
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() }.take(9) },
                    label = { Text(stringResource(R.string.home_amount_label, currency)) },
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
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            Row {
                if (current > 0) TextButton(onClick = { onSave(0.0) }) { Text(stringResource(R.string.common_remove)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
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
                    Text(stringResource(R.string.home_complete_garage), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.home_done_progress, doneCount, items.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.home_dismiss), modifier = Modifier.size(18.dp))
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
            Text(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_charging_insights else R.string.home_fuel_insights), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            insights.forEach { i ->
                val pct = String.format("%.0f", i.percent)
                val (text, good) = when (i.kind) {
                    FuelTrendKind.MILEAGE_DOWN -> Pair(
                        stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_eff_dropped else R.string.home_mileage_dropped, pct, formatEconomy(i.latest), formatEconomy(i.baseline)),
                        false
                    )
                    FuelTrendKind.MILEAGE_UP -> Pair(
                        stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_eff_improved else R.string.home_mileage_improved, pct, formatEconomy(i.latest), formatEconomy(i.baseline)),
                        true
                    )
                    FuelTrendKind.PRICE_UP -> Pair(
                        stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_rate_up else R.string.home_price_up, "${formatCurrencyDecimal(i.latest, currency)}$priceUnitSuffix", pct),
                        false
                    )
                    FuelTrendKind.PRICE_DOWN -> Pair(
                        stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_rate_down else R.string.home_price_down, "${formatCurrencyDecimal(i.latest, currency)}$priceUnitSuffix", pct),
                        true
                    )
                }
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.semantics(mergeDescendants = true) {}
                ) {
                    Text(
                        text = if (good) "▲" else "▼",
                        color = if (good) TealSecondary else AmberAccent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 1.dp)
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
            Text(stringResource(R.string.home_this_month), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (status.remaining >= 0) stringResource(R.string.home_left_of_budget, formatCurrency(status.remaining, currency), formatCurrency(budget, currency))
                else stringResource(R.string.home_over_budget_by, formatCurrency(-status.remaining, currency)),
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
        Text(stringResource(R.string.home_more_insights), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (count > 0) {
            Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = stringResource(if (open) R.string.home_hide_insights else R.string.home_show_insights),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
