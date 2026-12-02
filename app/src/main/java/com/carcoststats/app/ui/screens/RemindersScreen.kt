package com.carcoststats.app.ui.screens

import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import com.carcoststats.app.data.isValidIsoDate
import com.carcoststats.app.data.nextDueAfterDone

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.carcoststats.app.ui.theme.SummaryCard
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.ReminderItem
import com.carcoststats.app.data.ReminderType
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun RemindersScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onAddReminder: (title: String, type: ReminderType, dueDate: String, dueOdometerKm: Int, notes: String, repeatKm: Int, repeatMonths: Int) -> Unit,
    onUpdateReminder: (ReminderItem) -> Unit,
    onCompleteReminder: (item: ReminderItem, doneDate: String, doneOdometerKm: Int, cost: Double) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ReminderItem?>(null) }
    var completing by remember { mutableStateOf<ReminderItem?>(null) }
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            showAddDialog = true
            onAutoOpenHandled()
        }
    }
    val profile = state.carProfile
    val cur = profile.currencySymbol
    val currentOdo = state.stats.currentOdometerKm

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val today = LocalDate.now()
                val overdueCount = state.reminders.count { r ->
                    val dOver = r.dueDate.isNotBlank() && runCatching { LocalDate.parse(r.dueDate).isBefore(today) }.getOrDefault(false)
                    val oOver = r.dueOdometerKm > 0 && currentOdo >= r.dueOdometerKm
                    dOver || oOver
                }
                val recurringCount = state.reminders.count { it.repeatEveryKm > 0 || it.repeatEveryMonths > 0 }
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Reminders Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.carcoststats.app.ui.theme.MetricTile(
                                label = "Active",
                                value = state.reminders.size.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            com.carcoststats.app.ui.theme.MetricTile(
                                label = "Overdue",
                                value = overdueCount.toString(),
                                valueColor = if (overdueCount > 0) CoralRepair else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            com.carcoststats.app.ui.theme.MetricTile(
                                label = "Recurring",
                                value = recurringCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Insurance Policy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            StatusPill(dueDate = profile.insuranceNextDueDate, dueOdo = 0, currentOdo = currentOdo)
                        }
                        Text(
                            "Term: ${profile.insuranceTermLabel}" +
                                if (profile.insuranceProvider.isNotBlank()) " • ${profile.insuranceProvider}" else "",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Last: ${formatDate(profile.insuranceLastDate, dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Next Due: ${formatDate(profile.insuranceNextDueDate, dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (profile.insurancePremium > 0) {
                            Text(
                                "Renewal Premium: ${formatCurrency(profile.insurancePremium, cur)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AmberAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Service & Renewal Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            if (state.reminders.isEmpty()) {
                item {
                    SummaryCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No reminders yet. Tap + to schedule service, PUC, tyre rotation, or custom renewals.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(state.reminders, key = { it.id }) { item ->
                    ReminderCard(
                        item = item,
                        currentOdo = currentOdo,
                        dateFormat = dateFormat,
                        onDone = { completing = item },
                        onEdit = { editing = item },
                        onDelete = { onDeleteReminder(item.id) }
                    )
                }
            }
    }

    if (showAddDialog) {
        ReminderDialog(
            existing = null,
            dateFormat = dateFormat,
            currentOdo = currentOdo,
            onDismiss = { showAddDialog = false },
            onSave = { title, type, dueDate, dueOdo, notes, repKm, repMonths ->
                onAddReminder(title, type, dueDate, dueOdo, notes, repKm, repMonths)
                showAddDialog = false
            }
        )
    }

    editing?.let { item ->
        ReminderDialog(
            existing = item,
            dateFormat = dateFormat,
            currentOdo = currentOdo,
            onDismiss = { editing = null },
            onSave = { title, type, dueDate, dueOdo, notes, repKm, repMonths ->
                onUpdateReminder(
                    item.copy(
                        title = title,
                        type = type,
                        dueDate = dueDate,
                        dueOdometerKm = dueOdo,
                        notes = notes,
                        repeatEveryKm = repKm,
                        repeatEveryMonths = repMonths
                    )
                )
                editing = null
            }
        )
    }

    completing?.let { item ->
        CompleteReminderDialog(
            item = item,
            currentOdo = currentOdo,
            cur = cur,
            dateFormat = dateFormat,
            onDismiss = { completing = null },
            onConfirm = { date, odo, cost ->
                onCompleteReminder(item, date, odo, cost)
                completing = null
            }
        )
    }
}

@Composable
private fun ReminderCard(
    item: ReminderItem,
    currentOdo: Int,
    dateFormat: DateFormatOption,
    onDone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val stage = com.carcoststats.app.data.reminderStage(item.dueDate, item.dueOdometerKm, currentOdo)
    val accent = when (stage) {
        com.carcoststats.app.data.ReminderStage.OVERDUE,
        com.carcoststats.app.data.ReminderStage.TODAY -> androidx.compose.ui.graphics.Color(0xFFEF4444)
        com.carcoststats.app.data.ReminderStage.TOMORROW,
        com.carcoststats.app.data.ReminderStage.WEEK,
        com.carcoststats.app.data.ReminderStage.ODO_SOON -> androidx.compose.ui.graphics.Color(0xFFF59E0B)
        else -> androidx.compose.ui.graphics.Color.Unspecified
    }
    FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(), accent = accent) {
        Column(modifier = Modifier.padding(start = 18.dp, top = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.type.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                StatusPill(dueDate = item.dueDate, dueOdo = item.dueOdometerKm, currentOdo = currentOdo)
            }
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val details = buildString {
                if (item.dueDate.isNotBlank()) append("Due Date: ${formatDate(item.dueDate, dateFormat)}")
                if (item.dueOdometerKm > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("Due Odo: ${formatKm(item.dueOdometerKm)}")
                }
            }
            if (details.isNotBlank()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val repeat = buildString {
                if (item.repeatEveryMonths > 0) append("every ${item.repeatEveryMonths} months")
                if (item.repeatEveryKm > 0) {
                    if (isNotEmpty()) append(" / ")
                    append("every ${formatKm(item.repeatEveryKm)}")
                }
            }
            if (repeat.isNotBlank()) {
                Text("Repeats $repeat", style = MaterialTheme.typography.labelSmall, color = TealSecondary)
            }
            if (item.notes.isNotBlank()) {
                Text(item.notes, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    TextButton(onClick = onDone) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mark done")
                    }
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun StatusPill(dueDate: String, dueOdo: Int, currentOdo: Int) {
    val daysLeft = remember(dueDate) {
        runCatching {
            if (dueDate.isBlank()) null
            else ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(dueDate))
        }.getOrNull()
    }
    val odoLeft = if (dueOdo > 0) dueOdo - currentOdo else null

    val (label, color) = when {
        (daysLeft != null && daysLeft < 0) || (odoLeft != null && odoLeft <= 0) -> "Overdue" to CoralRepair
        (daysLeft != null && daysLeft <= 30) || (odoLeft != null && odoLeft <= 500) ->
            (daysLeft?.let { "Due in ${it}d" } ?: "Due soon") to AmberAccent
        daysLeft != null -> "${daysLeft}d left" to TealSecondary
        odoLeft != null -> "${odoLeft} km left" to TealSecondary
        else -> "Not set" to Color.Gray
    }

    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
        Text(
            label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderDialog(
    existing: ReminderItem?,
    dateFormat: DateFormatOption,
    currentOdo: Int,
    onDismiss: () -> Unit,
    onSave: (String, ReminderType, String, Int, String, Int, Int) -> Unit
) {
    var type by remember { mutableStateOf(existing?.type ?: ReminderType.SERVICE) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var dueDate by remember { mutableStateOf(existing?.dueDate ?: LocalDate.now().plusMonths(6).toString()) }
    var dueOdoText by remember { mutableStateOf(existing?.dueOdometerKm?.takeIf { it > 0 }?.toString() ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var repeatKmText by remember { mutableStateOf(existing?.repeatEveryKm?.takeIf { it > 0 }?.toString() ?: "") }
    var repeatMonthsText by remember { mutableStateOf(existing?.repeatEveryMonths?.takeIf { it > 0 }?.toString() ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (existing == null) "Add Reminder" else "Edit Reminder",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            if (existing == null) {
                // Quick starts for the things people most often forget: tyres, battery and fines
                Text("Quick start", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple("Tyre rotation", ReminderType.TYRES, Pair(10000, 0)),
                        Triple("Tyre pressure check", ReminderType.TYRES, Pair(0, 1)),
                        Triple("Battery check", ReminderType.BATTERY, Pair(0, 6)),
                        Triple("Pay fine / challan", ReminderType.CHALLAN, Pair(0, 0))
                    ).forEach { (name, preset, repeat) ->
                        androidx.compose.material3.SuggestionChip(
                            onClick = {
                                type = preset
                                title = name
                                repeatKmText = if (repeat.first > 0) repeat.first.toString() else ""
                                repeatMonthsText = if (repeat.second > 0) repeat.second.toString() else ""
                                dueOdoText = if (repeat.first > 0 && currentOdo > 0) (currentOdo + repeat.first).toString() else dueOdoText
                                dueDate = when {
                                    repeat.second > 0 -> LocalDate.now().plusMonths(repeat.second.toLong()).toString()
                                    preset == ReminderType.CHALLAN -> LocalDate.now().plusDays(30).toString()
                                    else -> dueDate
                                }
                            },
                            label = { Text(name) }
                        )
                    }
                }
            }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReminderType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. 20,000 km Service, PUC)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = "Due Date",
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueOdoText,
                        onValueChange = { dueOdoText = it },
                        label = { Text("Due Odo (km)") },
                        placeholder = { if (currentOdo > 0) Text("Now: $currentOdo") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    "Repeat (optional): when you mark it done, the next due date / odometer is set automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = repeatMonthsText,
                        onValueChange = { repeatMonthsText = it },
                        label = { Text("Every (months)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = repeatKmText,
                        onValueChange = { repeatKmText = it },
                        label = { Text("Every (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            errorMsg = "Enter a reminder title."
                        } else if (dueDate.isNotBlank() && !isValidIsoDate(dueDate.trim())) {
                            errorMsg = "Date must be in YYYY-MM-DD format (or leave it empty)."
                        } else {
                            onSave(
                                title.trim(),
                                type,
                                dueDate.trim(),
                                dueOdoText.trim().toIntOrNull() ?: 0,
                                notes.trim(),
                                repeatKmText.trim().toIntOrNull() ?: 0,
                                repeatMonthsText.trim().toIntOrNull() ?: 0
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(if (existing == null) "Save" else "Update") }
            }
        }
    }
}

@Composable
private fun CompleteReminderDialog(
    item: ReminderItem,
    currentOdo: Int,
    cur: String,
    dateFormat: DateFormatOption,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Double) -> Unit
) {
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var odoText by remember { mutableStateOf(if (currentOdo > 0) currentOdo.toString() else "") }
    var costText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val next = remember(date, odoText) {
        if (isValidIsoDate(date.trim())) nextDueAfterDone(item, date.trim(), odoText.trim().toIntOrNull() ?: 0) else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark done: ${item.title}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Done on (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = odoText,
                        onValueChange = { odoText = it },
                        label = { Text("Odo (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Cost ($cur) - optional, logs an expense") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val summary = when {
                    next == null -> "This reminder does not repeat, so it will be removed."
                    else -> buildString {
                        append("Next reminder: ")
                        if (next.first.isNotBlank()) append(formatDate(next.first, dateFormat))
                        if (next.second > 0) {
                            if (next.first.isNotBlank()) append(" or ")
                            append(formatKm(next.second))
                        }
                    }
                }
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val cost = if (costText.isBlank()) 0.0 else costText.trim().toDoubleOrNull()
                if (!isValidIsoDate(date.trim())) {
                    errorMsg = "Date must be in YYYY-MM-DD format."
                } else if (cost == null || cost < 0) {
                    errorMsg = "Enter a valid cost or leave it empty."
                } else {
                    onConfirm(date.trim(), odoText.trim().toIntOrNull() ?: 0, cost)
                }
            }) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
