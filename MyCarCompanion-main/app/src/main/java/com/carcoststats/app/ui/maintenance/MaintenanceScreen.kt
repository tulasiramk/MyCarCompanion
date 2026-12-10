package com.carcoststats.app.ui.maintenance

import com.carcoststats.app.ui.common.localizedLabel
import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.domain.maintenance.MaintenanceStatus
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.domain.maintenance.buildMaintenanceStatuses
import com.carcoststats.app.domain.maintenance.SuggestedInterval
import com.carcoststats.app.domain.maintenance.effectiveInterval
import com.carcoststats.app.domain.maintenance.suggestedServiceInterval
import com.carcoststats.app.domain.maintenance.vehicleAgeYears
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.data.reminders.reminderStageLabel
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm

@Composable
fun MaintenanceScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onAddRecord: (categoryId: Long, date: String, odometerKm: Int, cost: Double, notes: String) -> Unit,
    onUpdateRecord: (MaintenanceRecord, Double) -> Unit,
    onDeleteRecord: (MaintenanceRecord) -> Unit,
    onAddCategory: (name: String, intervalKm: Int, intervalMonths: Int) -> Unit,
    onUpdateCategory: (MaintenanceCategory) -> Unit,
    onDeleteCategory: (MaintenanceCategory) -> Unit,
    onSetInterval: (categoryId: Long, intervalKm: Int, intervalMonths: Int) -> Unit,
    onResetInterval: (categoryId: Long) -> Unit,
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cur = state.carProfile.currencySymbol
    val odo = state.odometerKm
    val categories = state.maintenanceCategories
    val expenseById = remember(state.expenseLogs) { state.expenseLogs.associateBy { it.id } }
    val statuses = remember(state.maintenanceCategories, state.maintenanceIntervals, state.maintenanceRecords, odo, state.kmPerDay) {
        buildMaintenanceStatuses(categories, state.maintenanceIntervals, state.maintenanceRecords, odo, state.kmPerDay)
    }
    val scheduled = statuses.filter { it.isTracked && it.hasSchedule }
    val untracked = statuses.filter { !it.isTracked && it.hasSchedule }
    val attention = scheduled.count { it.stage != ReminderStage.NONE }
    val totalSpent = state.maintenanceRecords.sumOf { expenseById[it.expenseId]?.cost ?: 0.0 }

    var logFor by remember { mutableStateOf<Long?>(null) }          // category id, or -1 for stringResource(R.string.maint_pick_one)
    var editing by remember { mutableStateOf<MaintenanceRecord?>(null) }
    var deleting by remember { mutableStateOf<MaintenanceRecord?>(null) }
    var showManager by remember { mutableStateOf(false) }
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            logFor = -1L
            onAutoOpenHandled()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.nav_maintenance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (attention == 0) stringResource(R.string.maint_nothing_due_soon) else stringResource(R.string.maint_items_need_attention, attention),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (attention == 0) TealSecondary else CoralRepair
                        )
                        Text(
                            stringResource(R.string.maint_spent_on_services, formatCurrency(totalSpent, cur)),
                            style = MaterialTheme.typography.bodySmall
                        )
                        state.kmPerDay?.let {
                            Text(
                                stringResource(R.string.maint_driving_estimate_note, "%.0f".format(it)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (scheduled.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.maint_schedule)) }
                items(scheduled, key = { "s${it.category.id}" }) { st ->
                    StatusCard(st, cur, dateFormat, state.kmPerDay != null) { logFor = st.category.id }
                }
            }
            if (untracked.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.maint_not_tracked_yet)) }
                items(untracked, key = { "u${it.category.id}" }) { st ->
                    FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.category.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    stringResource(R.string.maint_start_tracking_hint, intervalText(st.intervalKm, st.intervalMonths)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { logFor = st.category.id }) { Text(stringResource(R.string.maint_log_btn)) }
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { showManager = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Text("  " + stringResource(R.string.maint_categories_intervals))
                }
            }

            item { SectionTitle(stringResource(R.string.maint_service_history)) }
            if (state.maintenanceRecords.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.maint_empty_history),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(state.maintenanceRecords, key = { "r${it.id}" }) { r ->
                val cat = categories.firstOrNull { it.id == r.categoryId }
                val expense = expenseById[r.expenseId]
                FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat?.name ?: stringResource(R.string.maint_service_fallback), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                buildString {
                                    append(formatDate(r.date, dateFormat))
                                    if (r.odometerKm > 0) append(" \u2022 ${formatKm(r.odometerKm)}")
                                    if (expense != null) append(" \u2022 ${formatCurrency(expense.cost, cur)}")
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (r.notes.isNotBlank()) {
                                Text(r.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { editing = r }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit)) }
                        IconButton(onClick = { deleting = r }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.common_delete)) }
                    }
                }
            }
    }

    logFor?.let { preselect ->
        RecordDialog(
            title = stringResource(R.string.garage_log_service),
            categories = categories,
            initial = null,
            initialCategoryId = preselect.takeIf { it > 0 } ?: categories.firstOrNull()?.id ?: 0L,
            initialOdo = odo,
            initialCost = 0.0,
            dateFormat = dateFormat,
            onDismiss = { logFor = null },
            onSave = { catId, date, km, cost, notes ->
                onAddRecord(catId, date, km, cost, notes)
                logFor = null
            }
        )
    }
    editing?.let { rec ->
        RecordDialog(
            title = stringResource(R.string.garage_edit_service),
            categories = categories,
            initial = rec,
            initialCategoryId = rec.categoryId,
            initialOdo = rec.odometerKm,
            initialCost = expenseById[rec.expenseId]?.cost ?: 0.0,
            dateFormat = dateFormat,
            onDismiss = { editing = null },
            onSave = { catId, date, km, cost, notes ->
                onUpdateRecord(rec.copy(categoryId = catId, date = date, odometerKm = km, notes = notes), cost)
                editing = null
            }
        )
    }
    deleting?.let { rec ->
        val linked = expenseById[rec.expenseId]
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.garage_delete_this_service_record)) },
            text = {
                Text(
                    if (linked != null) stringResource(R.string.maint_delete_linked_expense, formatCurrency(linked.cost, cur))
                    else stringResource(R.string.maint_delete_only_record)
                )
            },
            confirmButton = { TextButton(onClick = { onDeleteRecord(rec); deleting = null }) { Text(stringResource(R.string.common_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
    if (showManager) {
        CategoryManagerDialog(
            state = state,
            onDismiss = { showManager = false },
            onAddCategory = onAddCategory,
            onUpdateCategory = onUpdateCategory,
            onDeleteCategory = onDeleteCategory,
            onSetInterval = onSetInterval,
            onResetInterval = onResetInterval
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun intervalText(km: Int, months: Int): String = when {
    km > 0 && months > 0 -> stringResource(R.string.maint_every_km_or_months, formatKm(km), months)
    km > 0 -> stringResource(R.string.maint_every_km, formatKm(km))
    months > 0 -> stringResource(R.string.maint_every_months, months)
    else -> stringResource(R.string.maint_no_interval)
}

@Composable
private fun StatusCard(
    st: MaintenanceStatus,
    cur: String,
    dateFormat: DateFormatOption,
    hasPrediction: Boolean,
    onLog: () -> Unit
) {
    val urgent = st.stage == ReminderStage.OVERDUE || st.stage == ReminderStage.TODAY
    val color = when {
        urgent -> CoralRepair
        st.stage == ReminderStage.NONE -> TealSecondary
        else -> AmberAccent
    }
    FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(st.category.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    if (st.stage == ReminderStage.NONE) stringResource(R.string.maint_on_track) else reminderStageLabel(st.stage),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color
                )
            }
            st.last?.let { last ->
                Text(
                    stringResource(R.string.maint_last_date, formatDate(last.date, dateFormat)) + if (last.odometerKm > 0) " \u2022 ${formatKm(last.odometerKm)}" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val next = buildString {
                if (st.dueDate.isNotBlank()) append(formatDate(st.dueDate, dateFormat))
                if (st.dueOdometerKm > 0) {
                    if (isNotEmpty()) append(" \u2022 ")
                    append(formatKm(st.dueOdometerKm))
                }
            }
            if (next.isNotBlank()) Text(stringResource(R.string.maint_next_due, next), style = MaterialTheme.typography.bodySmall)
            st.kmRemaining?.let {
                Text(
                    if (it >= 0) stringResource(R.string.maint_km_to_go, formatKm(it)) else stringResource(R.string.maint_km_overdue, formatKm(-it)),
                    style = MaterialTheme.typography.bodySmall, color = color
                )
            }
            if (hasPrediction && st.expectedDate.isNotBlank() && st.stage != ReminderStage.OVERDUE) {
                Text(
                    stringResource(R.string.maint_expected_around, formatDate(st.expectedDate, dateFormat)),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                intervalText(st.intervalKm, st.intervalMonths),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onLog) { Text(stringResource(R.string.maint_log_service)) }
        }
    }
}

@Composable
private fun RecordDialog(
    title: String,
    categories: List<MaintenanceCategory>,
    initial: MaintenanceRecord?,
    initialCategoryId: Long,
    initialOdo: Int,
    initialCost: Double,
    dateFormat: DateFormatOption,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long, date: String, odometerKm: Int, cost: Double, notes: String) -> Unit
) {
    var categoryId by remember { mutableStateOf(initialCategoryId) }
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now().toString()) }
    var odo by remember { mutableStateOf(if (initialOdo > 0) initialOdo.toString() else "") }
    var cost by remember { mutableStateOf(if (initialCost > 0) initialCost.toString().removeSuffix(".0") else "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    val valid = categories.any { it.id == categoryId } && isValidIsoDate(date)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // One tap per service type instead of a dropdown
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { c ->
                        FilterChip(selected = categoryId == c.id, onClick = { categoryId = c.id }, label = { Text(c.name) })
                    }
                }
                DatePickerField(value = date, onValueChange = { date = it }, label = stringResource(R.string.common_date), dateFormat = dateFormat, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = odo, onValueChange = { odo = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.fuel_odometer_km_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cost, onValueChange = { cost = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(stringResource(R.string.garage_amount_you_paid_optional_added_to_expenses)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(stringResource(R.string.common_notes)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = { onSave(categoryId, date, odo.toIntOrNull() ?: 0, cost.toDoubleOrNull() ?: 0.0, notes.trim()) }) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
private fun CategoryManagerDialog(
    state: CarCostDataState,
    onDismiss: () -> Unit,
    onAddCategory: (String, Int, Int) -> Unit,
    onUpdateCategory: (MaintenanceCategory) -> Unit,
    onDeleteCategory: (MaintenanceCategory) -> Unit,
    onSetInterval: (Long, Int, Int) -> Unit,
    onResetInterval: (Long) -> Unit
) {
    var editTarget by remember { mutableStateOf<MaintenanceCategory?>(null) }
    var adding by remember { mutableStateOf(false) }
    val ageYears = remember(state.carProfile) { vehicleAgeYears(state.carProfile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.garage_categories_intervals)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.maint_intervals_hint),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.maintenanceCategories.forEach { c ->
                    val (km, months) = effectiveInterval(c, state.maintenanceIntervals.firstOrNull { it.categoryId == c.id })
                    val suggested = if (c.isBuiltIn) suggestedServiceInterval(c.key, state.carProfile.fuelType, ageYears) else null
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyMedium)
                            Text(intervalText(km, months), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (suggested != null) {
                                Text(
                                    stringResource(R.string.maint_suggested_with_age, state.carProfile.fuelType.localizedLabel(), ageYears, intervalText(suggested.intervalKm, suggested.intervalMonths)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { editTarget = c }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.maint_edit_category_title, c.name)) }
                    }
                }
                OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(stringResource(R.string.garage_add_custom_category))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } }
    )

    if (adding) {
        IntervalEditDialog(
            title = stringResource(R.string.garage_new_category), showName = true, initialName = "", initialKm = 0, initialMonths = 0,
            canDelete = false, canReset = false,
            onDismiss = { adding = false },
            onSave = { name, km, months -> onAddCategory(name, km, months); adding = false },
            onDelete = {}, onReset = {}
        )
    }
    editTarget?.let { c ->
        val override = state.maintenanceIntervals.firstOrNull { it.categoryId == c.id }
        val (km, months) = effectiveInterval(c, override)
        val hasRecords = state.maintenanceRecords.any { it.categoryId == c.id }
        val suggested = if (c.isBuiltIn) suggestedServiceInterval(c.key, state.carProfile.fuelType, ageYears) else null
        IntervalEditDialog(
            title = c.name, showName = !c.isBuiltIn, initialName = c.name, initialKm = km, initialMonths = months,
            canDelete = !c.isBuiltIn && !hasRecords, canReset = override != null, suggested = suggested,
            onDismiss = { editTarget = null },
            onSave = { name, newKm, newMonths ->
                if (c.isBuiltIn) {
                    onSetInterval(c.id, newKm, newMonths)
                } else {
                    onUpdateCategory(c.copy(name = name, defaultIntervalKm = newKm, defaultIntervalMonths = newMonths))
                    onResetInterval(c.id)
                }
                editTarget = null
            },
            onDelete = { onDeleteCategory(c); editTarget = null },
            onReset = { onResetInterval(c.id); editTarget = null }
        )
    }
}

@Composable
private fun IntervalEditDialog(
    title: String,
    showName: Boolean,
    initialName: String,
    initialKm: Int,
    initialMonths: Int,
    canDelete: Boolean,
    canReset: Boolean,
    suggested: SuggestedInterval? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, km: Int, months: Int) -> Unit,
    onDelete: () -> Unit,
    onReset: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var km by remember { mutableStateOf(initialKm.toString()) }
    var months by remember { mutableStateOf(initialMonths.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showName) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.costs_name_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(
                    value = km, onValueChange = { km = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.reminders_every_km_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = months, onValueChange = { months = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.reminders_every_months_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                suggested?.let { s ->
                    Text(
                        stringResource(R.string.maint_suggested_short, intervalText(s.intervalKm, s.intervalMonths)) + if (s.note.isNotBlank()) " • ${s.note}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = { km = s.intervalKm.toString(); months = s.intervalMonths.toString() }) {
                        Text(stringResource(R.string.garage_use_suggested))
                    }
                }
                if (canReset) TextButton(onClick = onReset) { Text(stringResource(R.string.maint_reset_default)) }
                if (canDelete) TextButton(onClick = onDelete) { Text(stringResource(R.string.maint_delete_category)) }
            }
        },
        confirmButton = {
            Button(
                enabled = !showName || name.isNotBlank(),
                onClick = { onSave(name.trim(), km.toIntOrNull() ?: 0, months.toIntOrNull() ?: 0) }
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
