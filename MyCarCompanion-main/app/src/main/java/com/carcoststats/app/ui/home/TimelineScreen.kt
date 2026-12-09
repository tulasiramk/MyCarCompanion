package com.carcoststats.app.ui.home

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.SortOrder
import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.DocumentStore
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.domain.costs.TimelineDisplayItem
import com.carcoststats.app.domain.costs.TimelineEntry
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.domain.costs.TimelineLogic
import com.carcoststats.app.domain.costs.attentionItems
import com.carcoststats.app.data.model.formatQuantity
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.AttachmentActionButton
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
import com.carcoststats.app.ui.theme.SwipeToDeleteRow
import com.carcoststats.app.ui.theme.TealSecondary
import com.carcoststats.app.ui.theme.semanticColors
import com.carcoststats.app.ui.common.LogFilterBar
import com.carcoststats.app.ui.common.SortMenuButton
import com.carcoststats.app.ui.common.displayLabel
import com.carcoststats.app.ui.common.MonthHeader
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm

@Composable
private fun kindColor(e: TimelineEntry): Color {
    val sem = MaterialTheme.semanticColors
    return when (e.kind) {
        TimelineKind.FUEL -> AmberAccent
        TimelineKind.COST -> e.expenseCategory?.let { CategoryColors.of(it) } ?: CategoryColors.Other
        TimelineKind.SERVICE -> TealSecondary
        TimelineKind.DOCUMENT -> when (e.docStatus) {
            DocStatus.EXPIRED -> sem.critical
            DocStatus.EXPIRING_SOON -> sem.warning
            else -> MaterialTheme.colorScheme.primary
        }
        TimelineKind.TRIP -> IndigoSpares
    }
}

private fun kindIcon(kind: TimelineKind): ImageVector = when (kind) {
    TimelineKind.FUEL -> Icons.Default.LocalGasStation
    TimelineKind.COST -> Icons.Default.Build
    TimelineKind.SERVICE -> Icons.Default.Settings
    TimelineKind.DOCUMENT -> Icons.Default.Description
    TimelineKind.TRIP -> Icons.Default.Place
}

private fun subtitleOf(e: TimelineEntry, dateFormat: DateFormatOption): String {
    val parts = mutableListOf(formatDate(e.date, dateFormat))
    when (e.kind) {
        TimelineKind.FUEL -> {
            if (e.liters > 0) parts += formatQuantity(e.liters, 1)
            if (e.detail.isNotBlank()) parts += e.detail
        }
        TimelineKind.TRIP -> {
            parts += "Trip"
            if (e.detail.isNotBlank()) parts += e.detail
        }
        TimelineKind.SERVICE -> {
            if (e.detail.isNotBlank()) parts += e.detail
        }
        TimelineKind.DOCUMENT -> {
            if (e.detail.isNotBlank()) parts += e.detail
        }
        TimelineKind.COST -> if (e.detail.isNotBlank()) parts += e.detail
    }
    if (e.odometerKm > 0) parts += formatKm(e.odometerKm)
    return parts.joinToString(" \u2022 ")
}

private fun openTimelineAttachment(context: Context, uri: String, kind: TimelineKind) {
    when {
        kind == TimelineKind.DOCUMENT && DocumentStore.isManaged(uri) -> {
            val contentUri = DocumentStore.contentUri(context, uri)
            if (contentUri == null) {
                Toast.makeText(context, context.getString(R.string.timeline_doc_missing), Toast.LENGTH_SHORT).show()
                return
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, DocumentStore.mimeType(uri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(intent) }.onFailure {
                Toast.makeText(context, context.getString(R.string.timeline_no_app), Toast.LENGTH_SHORT).show()
            }
        }
        ReceiptStore.isManaged(uri) -> ReceiptStore.openReceipt(context, uri)
        uri.isNotBlank() -> Toast.makeText(context, context.getString(R.string.timeline_attachment_note, uri), Toast.LENGTH_SHORT).show()
    }
}

/**
 * Central Timeline for all vehicle activity: Fuel, Costs, Maintenance, Document expiry markers, and Trips.
 * Includes a compact Due Soon strip, receipt/needs-review filters, expandable multi-item bills,
 * clickable attachment icons, swipe-to-delete, and long-press Edit / Duplicate / Delete.
 */
@Composable
fun TimelineScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onOpen: (TimelineEntry) -> Unit,
    onOpenBill: (String) -> Unit = {},
    onOpenAttention: (AttentionKind) -> Unit = {},
    onDuplicate: (TimelineEntry) -> Unit = {},
    onDelete: (TimelineEntry) -> Unit = {},
    onDeleteBill: (List<TimelineEntry>) -> Unit = {},
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    range: DateRange = DateRange.ALL,
    onRangeChange: (DateRange) -> Unit = {},
    kinds: Set<TimelineKind> = emptySet(),
    onKindsChange: (Set<TimelineKind>) -> Unit = {},
    onlyWithReceipt: Boolean = false,
    onOnlyWithReceiptChange: (Boolean) -> Unit = {},
    onlyNeedsReview: Boolean = false,
    onOnlyNeedsReviewChange: (Boolean) -> Unit = {},
    onClearTypeFilters: () -> Unit = {},
    sortOrder: SortOrder = SortOrder.NEWEST,
    onSortOrderChange: (SortOrder) -> Unit = {},
    searchExpanded: Boolean = false,
    filtersExpanded: Boolean = false,
    onToggleFilters: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cur = state.carProfile.currencySymbol
    val categoryNames = remember(state.maintenanceCategories) { state.maintenanceCategories.associate { it.id to it.name } }
    val all = remember(state.fuelLogs, state.expenseLogs, state.maintenanceRecords, categoryNames, state.trips, state.documents) {
        TimelineLogic.build(
            fuel = state.fuelLogs.map { it.log },
            expenses = state.expenseLogs,
            records = state.maintenanceRecords,
            categoryNames = categoryNames,
            trips = state.trips,
            documents = state.documents
        )
    }
    val attention = remember(state) { state.attentionItems() }
    val filtered = remember(all, kinds, query, range, onlyWithReceipt, onlyNeedsReview, sortOrder) {
        val matching = TimelineLogic.filter(
            entries = all,
            kinds = kinds,
            query = query,
            range = range,
            onlyWithReceipt = onlyWithReceipt,
            onlyNeedsReview = onlyNeedsReview
        )
        TimelineLogic.sort(matching, sortOrder)
    }
    val expandedBills = remember { mutableStateMapOf<String, Boolean>() }
    var pendingDeleteSingle by remember { mutableStateOf<TimelineEntry?>(null) }
    var pendingDeleteBill by remember { mutableStateOf<TimelineDisplayItem.BillGroup?>(null) }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = AppSpacing.ScreenHorizontal)) {
        if (attention.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                stringResource(R.string.home_due_soon),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(attention, key = { "${it.kind.name}-${it.title}-${it.detail}" }) { item ->
                    val tone = when (item.severity) {
                        AttentionSeverity.OVERDUE -> SemanticTone.CRITICAL
                        AttentionSeverity.DUE_SOON -> SemanticTone.WARNING
                        AttentionSeverity.UPCOMING -> SemanticTone.ACCENT
                    }
                    FlatCard(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .widthIn(min = 160.dp, max = 230.dp)
                            .clickable { onOpenAttention(item.kind) }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (item.detail.isNotBlank()) {
                                Text(
                                    item.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusBadge(
                                text = when (item.severity) {
                                    AttentionSeverity.OVERDUE -> stringResource(R.string.home_overdue)
                                    AttentionSeverity.DUE_SOON -> stringResource(R.string.home_due_soon)
                                    AttentionSeverity.UPCOMING -> stringResource(R.string.timeline_upcoming)
                                },
                                tone = tone
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        val activeFilterCount = (if (range != DateRange.ALL) 1 else 0) +
            kinds.size +
            (if (onlyWithReceipt) 1 else 0) +
            (if (onlyNeedsReview) 1 else 0)
        LogFilterBar(
            query = query,
            onQueryChange = onQueryChange,
            range = range,
            onRangeChange = onRangeChange,
            placeholder = stringResource(R.string.timeline_search_hint),
            searchExpanded = searchExpanded,
            filtersExpanded = filtersExpanded,
            onToggleFilters = onToggleFilters,
            activeFilterCount = activeFilterCount,
            sortControl = {
                SortMenuButton(
                    options = SortOrder.entries,
                    selected = sortOrder,
                    labelOf = { it.displayLabel() },
                    onSelect = onSortOrderChange
                )
            },
            extraFilterContent = {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = kinds.isEmpty() && !onlyWithReceipt && !onlyNeedsReview,
                        onClick = onClearTypeFilters,
                        label = { Text(stringResource(R.string.common_all)) }
                    )
                    TimelineKind.entries.forEach { k ->
                        FilterChip(
                            selected = k in kinds,
                            onClick = { onKindsChange(if (k in kinds) kinds - k else kinds + k) },
                            label = { Text(k.label) }
                        )
                    }
                    FilterChip(
                        selected = onlyWithReceipt,
                        onClick = { onOnlyWithReceiptChange(!onlyWithReceipt) },
                        label = { Text(stringResource(R.string.timeline_has_receipt)) }
                    )
                    FilterChip(
                        selected = onlyNeedsReview,
                        onClick = { onOnlyNeedsReviewChange(!onlyNeedsReview) },
                        label = { Text(stringResource(R.string.timeline_needs_review)) }
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (all.isEmpty()) R.string.timeline_empty_none else R.string.timeline_empty_filtered),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)
            ) {
                if (sortOrder.isDateSorted) {
                    val groups = TimelineLogic.groupByMonth(filtered)
                    groups.forEach { (month, entries) ->
                        val displayItems = TimelineLogic.groupBills(entries)
                        item(key = "month-$month") {
                            MonthHeader(month, TimelineLogic.total(entries), displayItems.size, cur)
                        }
                        timelineDisplayItems(
                            displayItems = displayItems,
                            cur = cur,
                            dateFormat = dateFormat,
                            context = context,
                            expandedBills = expandedBills,
                            onOpen = onOpen,
                            onOpenBill = onOpenBill,
                            onDuplicate = onDuplicate,
                            onRequestDeleteSingle = { pendingDeleteSingle = it },
                            onRequestDeleteBill = { pendingDeleteBill = it }
                        )
                    }
                } else {
                    val displayItems = TimelineLogic.groupBills(filtered)
                    timelineDisplayItems(
                        displayItems = displayItems,
                        cur = cur,
                        dateFormat = dateFormat,
                        context = context,
                        expandedBills = expandedBills,
                        onOpen = onOpen,
                        onOpenBill = onOpenBill,
                        onDuplicate = onDuplicate,
                        onRequestDeleteSingle = { pendingDeleteSingle = it },
                        onRequestDeleteBill = { pendingDeleteBill = it }
                    )
                }
            }
        }
    }

    pendingDeleteSingle?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSingle = null },
            title = { Text(stringResource(R.string.timeline_delete_entry_title, target.kind.label.lowercase())) },
            text = { Text(stringResource(R.string.timeline_remove_entry_body, target.title, formatDate(target.date, dateFormat))) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target)
                        pendingDeleteSingle = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSingle = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    pendingDeleteBill?.let { group ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBill = null },
            title = { Text(stringResource(R.string.timeline_delete_bill_title)) },
            text = { Text(pluralStringResource(R.plurals.timeline_remove_bill_body, group.entries.size, group.entries.size, formatCurrency(group.totalAmount, cur))) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBill(group.entries)
                        pendingDeleteBill = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.timeline_delete_bill_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBill = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineCard(
    e: TimelineEntry,
    cur: String,
    dateFormat: DateFormatOption,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onOpenAttachment: () -> Unit
) {
    val color = kindColor(e)
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        FlatCard(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuOpen = true }
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(kindIcon(e.kind), contentDescription = e.kind.label, tint = color, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        e.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        subtitleOf(e, dateFormat),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (e.needsReview) {
                        StatusBadge(text = stringResource(R.string.timeline_needs_review), tone = SemanticTone.WARNING)
                    } else if (e.kind == TimelineKind.DOCUMENT && e.docStatus != null && e.docStatus != DocStatus.NO_EXPIRY) {
                        val tone = when (e.docStatus) {
                            DocStatus.EXPIRED -> SemanticTone.CRITICAL
                            DocStatus.EXPIRING_SOON -> SemanticTone.WARNING
                            DocStatus.VALID -> SemanticTone.HEALTHY
                            DocStatus.NO_EXPIRY -> SemanticTone.NEUTRAL
                        }
                        val label = when (e.docStatus) {
                            DocStatus.EXPIRED -> stringResource(R.string.documents_status_expired)
                            DocStatus.EXPIRING_SOON -> stringResource(R.string.home_due_soon)
                            DocStatus.VALID -> stringResource(R.string.documents_status_valid)
                            DocStatus.NO_EXPIRY -> ""
                        }
                        if (label.isNotBlank()) StatusBadge(text = label, tone = tone)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    e.amount?.let {
                        Text(
                            formatCurrency(it, cur),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (e.hasReceipt) {
                        AttachmentActionButton(
                            onClick = onOpenAttachment,
                            contentDescription = stringResource(R.string.timeline_open_attachment, e.kind.label.lowercase())
                        )
                    }
                }
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_edit)) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = { menuOpen = false; onClick() }
            )
            if (e.kind == TimelineKind.FUEL || e.kind == TimelineKind.COST || e.kind == TimelineKind.SERVICE) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.timeline_duplicate)) },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                    onClick = { menuOpen = false; onDuplicate() }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_delete)) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                onClick = { menuOpen = false; onDelete() }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineBillCard(
    group: TimelineDisplayItem.BillGroup,
    cur: String,
    dateFormat: DateFormatOption,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEditBill: () -> Unit,
    onDeleteBill: () -> Unit,
    onOpenAttachment: () -> Unit
) {
    val first = group.entries.first()
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        FlatCard(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .combinedClickable(
                    onClick = onToggleExpand,
                    onLongClick = { menuOpen = true }
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(TealSecondary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = stringResource(R.string.timeline_bill_label), tint = TealSecondary, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                pluralStringResource(R.plurals.timeline_bill_items, group.entries.size, group.entries.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Icon(
                                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = stringResource(if (expanded) R.string.timeline_collapse_bill else R.string.timeline_expand_bill),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        val vendor = first.detail.substringAfter(" \u2022 ", "").takeIf { it.isNotBlank() }
                        val meta = listOfNotNull(
                            formatDate(group.date, dateFormat),
                            vendor,
                            if (group.odometerKm > 0) formatKm(group.odometerKm) else null
                        ).joinToString(" \u2022 ")
                        Text(
                            meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (group.needsReview) {
                            StatusBadge(text = stringResource(R.string.timeline_needs_review), tone = SemanticTone.WARNING)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            formatCurrency(group.totalAmount, cur),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (group.hasReceipt) {
                            AttachmentActionButton(
                                onClick = onOpenAttachment,
                                contentDescription = stringResource(R.string.timeline_open_bill_receipt)
                            )
                        }
                    }
                }

                if (expanded) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    group.entries.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "\u2022 ${item.title}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onEditBill) {
                            Text(stringResource(R.string.timeline_edit_bill))
                        }
                    }
                }
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.timeline_edit_bill)) },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                onClick = { menuOpen = false; onEditBill() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.timeline_delete_bill_btn)) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                onClick = { menuOpen = false; onDeleteBill() }
            )
        }
    }
}

private fun LazyListScope.timelineDisplayItems(
    displayItems: List<TimelineDisplayItem>,
    cur: String,
    dateFormat: DateFormatOption,
    context: Context,
    expandedBills: MutableMap<String, Boolean>,
    onOpen: (TimelineEntry) -> Unit,
    onOpenBill: (String) -> Unit,
    onDuplicate: (TimelineEntry) -> Unit,
    onRequestDeleteSingle: (TimelineEntry) -> Unit,
    onRequestDeleteBill: (TimelineDisplayItem.BillGroup) -> Unit
) {
    items(displayItems, key = { it.key }) { item ->
        when (item) {
            is TimelineDisplayItem.Single -> {
                val canDelete = item.entry.kind != TimelineKind.DOCUMENT || item.entry.id > 0L
                if (canDelete) {
                    SwipeToDeleteRow(onRequestDelete = { onRequestDeleteSingle(item.entry) }) {
                        TimelineCard(
                            e = item.entry,
                            cur = cur,
                            dateFormat = dateFormat,
                            onClick = { onOpen(item.entry) },
                            onDuplicate = { onDuplicate(item.entry) },
                            onDelete = { onRequestDeleteSingle(item.entry) },
                            onOpenAttachment = {
                                openTimelineAttachment(context, item.entry.receiptUri, item.entry.kind)
                            }
                        )
                    }
                } else {
                    TimelineCard(
                        e = item.entry,
                        cur = cur,
                        dateFormat = dateFormat,
                        onClick = { onOpen(item.entry) },
                        onDuplicate = { onDuplicate(item.entry) },
                        onDelete = { onRequestDeleteSingle(item.entry) },
                        onOpenAttachment = {
                            openTimelineAttachment(context, item.entry.receiptUri, item.entry.kind)
                        }
                    )
                }
            }
            is TimelineDisplayItem.BillGroup -> {
                val expanded = expandedBills[item.billId] ?: false
                SwipeToDeleteRow(onRequestDelete = { onRequestDeleteBill(item) }) {
                    TimelineBillCard(
                        group = item,
                        cur = cur,
                        dateFormat = dateFormat,
                        expanded = expanded,
                        onToggleExpand = { expandedBills[item.billId] = !expanded },
                        onEditBill = { onOpenBill(item.billId) },
                        onDeleteBill = { onRequestDeleteBill(item) },
                        onOpenAttachment = {
                            openTimelineAttachment(context, item.receiptUri, TimelineKind.COST)
                        }
                    )
                }
            }
        }
    }
}
