package com.carcoststats.app.ui.screens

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
    onAddReminder: (title: String, type: ReminderType, dueDate: String, dueOdometerKm: Int, notes: String) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val profile = state.carProfile
    val cur = profile.currencySymbol
    val currentOdo = state.stats.currentOdometerKm

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Reminder")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Insurance Policy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                    Text("Service & Renewal Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (state.reminders.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No reminders yet. Tap + to schedule service, PUC, tyre rotation, or custom renewals.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(state.reminders, key = { it.id }) { item ->
                    ReminderCard(item = item, currentOdo = currentOdo, dateFormat = dateFormat, onDelete = { onDeleteReminder(item.id) })
                }
            }
        }
    }

    if (showAddDialog) {
        AddReminderDialog(
            currentOdo = currentOdo,
            onDismiss = { showAddDialog = false },
            onSave = { title, type, dueDate, dueOdo, notes ->
                onAddReminder(title, type, dueDate, dueOdo, notes)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ReminderCard(item: ReminderItem, currentOdo: Int, dateFormat: DateFormatOption, onDelete: () -> Unit) {
    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.type.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(dueDate = item.dueDate, dueOdo = item.dueOdometerKm, currentOdo = currentOdo)
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
            if (item.notes.isNotBlank()) {
                Text(item.notes, style = MaterialTheme.typography.bodySmall)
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
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun AddReminderDialog(
    currentOdo: Int,
    onDismiss: () -> Unit,
    onSave: (String, ReminderType, String, Int, String) -> Unit
) {
    var type by remember { mutableStateOf(ReminderType.SERVICE) }
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(LocalDate.now().plusMonths(6).toString()) }
    var dueOdoText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("Due Date (YYYY-MM-DD)") },
                        singleLine = true,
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
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    errorMsg = "Enter a reminder title."
                } else {
                    onSave(title.trim(), type, dueDate.trim(), dueOdoText.trim().toIntOrNull() ?: 0, notes.trim())
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
