package com.carcoststats.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.ReceiptStore
import com.carcoststats.app.data.TimelineDisplayItem
import com.carcoststats.app.data.TimelineEntry
import com.carcoststats.app.data.TimelineKind
import com.carcoststats.app.data.TimelineLogic
import com.carcoststats.app.data.formatQuantity
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary

private fun kindColor(e: TimelineEntry): Color = when (e.kind) {
    TimelineKind.FUEL -> AmberAccent
    TimelineKind.COST -> e.expenseCategory?.let { CategoryColors.of(it) } ?: CategoryColors.Other
    TimelineKind.SERVICE -> TealSecondary
    TimelineKind.TRIP -> IndigoSpares
}

private fun kindIcon(kind: TimelineKind): ImageVector = when (kind) {
    TimelineKind.FUEL -> Icons.Default.LocalGasStation
    TimelineKind.COST -> Icons.Default.Build
    TimelineKind.SERVICE -> Icons.Default.Settings
    TimelineKind.TRIP -> Icons.Default.Place
}

/** "Oct" for 2026-10-14, in the phone's language; blank if the date is not valid. */
private fun monthShort(date: String): String = runCatching {
    java.time.LocalDate.parse(date).month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
}.getOrDefault("")

/** Second line of a row: the bits worth knowing at a glance, joined by dots. */
private fun subtitleOf(e: TimelineEntry): String {
    val parts = mutableListOf<String>()
    when (e.kind) {
        TimelineKind.FUEL -> {
            if (e.liters > 0) parts += formatQuantity(e.liters, 1)
            if (e.detail.isNotBlank()) parts += e.detail
        }
        TimelineKind.TRIP -> {
            parts += "Trip started"
            if (e.detail.isNotBlank()) parts += e.detail
        }
        TimelineKind.SERVICE -> {
            parts += "Service"
            if (e.detail.isNotBlank()) parts += e.detail
        }
        TimelineKind.COST -> if (e.detail.isNotBlank()) parts += e.detail
    }
    if (e.odometerKm > 0) parts += formatKm(e.odometerKm)
    return parts.joinToString(" \u2022 ")
}

/**
 * Every log in one place, newest first: fuel, costs, service and trips, grouped by month.
 * Tapping a row hands it to [onOpen], which jumps to where it can be edited; tapping a grouped bill
 * hands its billId to [onOpenBill]; tapping an attachment icon opens the receipt directly.
 */
@Composable
fun TimelineScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onOpen: (TimelineEntry) -> Unit,
    onOpenBill: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cur = state.carProfile.currencySymbol
    val categoryNames = remember(state.maintenanceCategories) { state.maintenanceCategories.associate { it.id to it.name } }
    val all = remember(state.fuelLogs, state.expenseLogs, state.maintenanceRecords, categoryNames, state.trips) {
        TimelineLogic.build(state.fuelLogs.map { it.log }, state.expenseLogs, state.maintenanceRecords, categoryNames, state.trips)
    }
    var kinds by remember { mutableStateOf(emptySet<TimelineKind>()) }
    var query by remember { mutableStateOf("") }
    var range by remember { mutableStateOf(DateRange.ALL) }
    val filtered = remember(all, kinds, query, range) { TimelineLogic.filter(all, kinds, query, range) }
    val groups = remember(filtered) { TimelineLogic.groupByMonth(filtered) }

    fun openAttachment(uri: String, fallback: () -> Unit) {
        if (ReceiptStore.isManaged(uri)) {
            ReceiptStore.openReceipt(context, uri)
        } else if (uri.isNotBlank()) {
            Toast.makeText(context, "Receipt note: $uri", Toast.LENGTH_SHORT).show()
        } else {
            fallback()
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = kinds.isEmpty(), onClick = { kinds = emptySet() }, label = { Text("All") })
            TimelineKind.entries.forEach { k ->
                FilterChip(
                    selected = k in kinds,
                    onClick = { kinds = if (k in kinds) kinds - k else kinds + k },
                    label = { Text(k.label) }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        LogFilterBar(
            query = query,
            onQueryChange = { query = it },
            range = range,
            onRangeChange = { range = it },
            placeholder = "Search item, station, trip or date"
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (all.isEmpty()) "Nothing logged yet. Tap + to add fuel, a cost or a trip." else "Nothing matches your filters.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 84.dp)) {
                groups.forEach { (month, entries) ->
                    val displayItems = TimelineLogic.groupBills(entries)
                    item(key = "month-$month") {
                        MonthHeader(month, TimelineLogic.total(entries), entries.size, cur)
                    }
                    items(displayItems, key = { it.key }) { item ->
                        when (item) {
                            is TimelineDisplayItem.Single -> TimelineRow(
                                e = item.entry,
                                cur = cur,
                                dateFormat = dateFormat,
                                onClick = { onOpen(item.entry) },
                                onOpenAttachment = { openAttachment(item.entry.receiptUri) { onOpen(item.entry) } }
                            )
                            is TimelineDisplayItem.BillGroup -> TimelineBillRow(
                                group = item,
                                cur = cur,
                                onClick = { onOpenBill(item.billId) },
                                onOpenAttachment = { openAttachment(item.receiptUri) { onOpenBill(item.billId) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(
    e: TimelineEntry,
    cur: String,
    dateFormat: DateFormatOption,
    onClick: () -> Unit,
    onOpenAttachment: () -> Unit
) {
    val color = kindColor(e)
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(modifier = Modifier.width(44.dp).padding(top = 12.dp), horizontalAlignment = Alignment.End) {
            Text(
                TimelineLogic.dayOf(e.date)?.toString() ?: "",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                monthShort(e.date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Box(modifier = Modifier.width(24.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(line))
            Box(modifier = Modifier.padding(top = 16.dp).size(10.dp).clip(CircleShape).background(color))
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.weight(1f).padding(vertical = 5.dp).clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(kindIcon(e.kind), contentDescription = e.kind.label, tint = color, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(e.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    val sub = subtitleOf(e)
                    if (sub.isNotBlank()) {
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    e.amount?.let {
                        Text(formatCurrency(it, cur), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    if (e.hasReceipt) {
                        IconButton(onClick = onOpenAttachment, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Default.AttachFile,
                                contentDescription = "Open receipt",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineBillRow(
    group: TimelineDisplayItem.BillGroup,
    cur: String,
    onClick: () -> Unit,
    onOpenAttachment: () -> Unit
) {
    val first = group.entries.first()
    val color = TealSecondary
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(modifier = Modifier.width(44.dp).padding(top = 12.dp), horizontalAlignment = Alignment.End) {
            Text(
                TimelineLogic.dayOf(group.date)?.toString() ?: "",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                monthShort(group.date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Box(modifier = Modifier.width(24.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(line))
            Box(modifier = Modifier.padding(top = 16.dp).size(10.dp).clip(CircleShape).background(color))
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.weight(1f).padding(vertical = 5.dp).clickable(onClick = onClick)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = "Bill", tint = color, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Bill \u2022 ${group.entries.size} items",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        val meta = listOfNotNull(
                            first.detail.substringAfter(" \u2022 ", "").takeIf { it.isNotBlank() },
                            if (group.odometerKm > 0) formatKm(group.odometerKm) else null
                        ).joinToString(" \u2022 ")
                        if (meta.isNotBlank()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            formatCurrency(group.totalAmount, cur),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (group.hasReceipt) {
                            IconButton(onClick = onOpenAttachment, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Default.AttachFile,
                                    contentDescription = "Open receipt",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                group.entries.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "\u2022 ${item.title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1
                        )
                        item.amount?.let {
                            Text(
                                formatCurrency(it, cur),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
