package com.carcoststats.app.ui.screens

import androidx.compose.foundation.verticalScroll
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.inDateRange
import com.carcoststats.app.data.isValidIsoDate
import com.carcoststats.app.data.matchesQuery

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
import androidx.compose.material.icons.filled.Edit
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
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate

@Composable
fun ExpensesScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onAddExpense: (date: String, odometerKm: Int, category: ExpenseCategory, title: String, cost: Double, vendor: String, notes: String, receiptUri: String) -> Unit,
    onUpdateExpense: (ExpenseLog) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseLog?>(null) }
    var pendingDeleteExpense by remember { mutableStateOf<ExpenseLog?>(null) }
    val cur = state.carProfile.currencySymbol
    var query by remember { mutableStateOf("") }
    var range by remember { mutableStateOf(DateRange.ALL) }
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            showAddDialog = true
            onAutoOpenHandled()
        }
    }

    val filtered = remember(state.expenseLogs, selectedCategory, query, range) {
        state.expenseLogs.filter {
            (selectedCategory == null || it.category == selectedCategory) &&
                matchesQuery(query, it.title, it.vendor, it.notes, it.date) &&
                inDateRange(it.date, range)
        }
    }
    val filteredTotal = filtered.sumOf { it.cost }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") }
                )
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            LogFilterBar(
                query = query,
                onQueryChange = { query = it },
                range = range,
                onRangeChange = { range = it },
                placeholder = "Search title, vendor, notes or date"
            )
            Spacer(modifier = Modifier.height(8.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${selectedCategory?.label ?: "All Maintenance"} (${filtered.size})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        formatCurrency(filteredTotal, cur),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (state.expenseLogs.isEmpty()) "No entries yet. Tap + to log service, spares, insurance, tolls or repairs." else "No entries match your filters.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        ExpenseLogCard(
                            log = item,
                            cur = cur,
                            dateFormat = dateFormat,
                            onEdit = { editingExpense = item },
                            onRequestDelete = { pendingDeleteExpense = item }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditExpenseDialog(
            existing = null,
            lastOdometer = state.stats.currentOdometerKm,
            initialCategory = selectedCategory ?: ExpenseCategory.SERVICE,
            onDismiss = { showAddDialog = false },
            onSave = { date, odo, cat, title, cost, vendor, notes, receipt ->
                onAddExpense(date, odo, cat, title, cost, vendor, notes, receipt)
                showAddDialog = false
            }
        )
    }

    editingExpense?.let { expToEdit ->
        AddEditExpenseDialog(
            existing = expToEdit,
            lastOdometer = state.stats.currentOdometerKm,
            initialCategory = expToEdit.category,
            onDismiss = { editingExpense = null },
            onSave = { date, odo, cat, title, cost, vendor, notes, receipt ->
                onUpdateExpense(
                    expToEdit.copy(
                        date = date,
                        odometerKm = odo,
                        category = cat,
                        title = title,
                        cost = cost,
                        vendor = vendor,
                        notes = notes,
                        receiptUri = receipt
                    )
                )
                editingExpense = null
            }
        )
    }

    pendingDeleteExpense?.let { expToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteExpense = null },
            title = { Text("Delete Expense Entry?") },
            text = {
                Text("Delete '${expToDelete.title}' (${formatCurrency(expToDelete.cost, cur)})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExpense(expToDelete.id)
                        pendingDeleteExpense = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExpense = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ExpenseLogCard(
    log: ExpenseLog,
    cur: String,
    dateFormat: DateFormatOption,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val badgeColor: Color = when (log.category) {
        ExpenseCategory.SERVICE -> MaterialTheme.colorScheme.primary
        ExpenseCategory.MAINTENANCE -> Color(0xFF0284C7)
        ExpenseCategory.SPARES -> IndigoSpares
        ExpenseCategory.REPAIR -> CoralRepair
        ExpenseCategory.ACCESSORIES -> Color(0xFF9333EA)
        ExpenseCategory.INSURANCE -> TealSecondary
        ExpenseCategory.TOLL -> Color(0xFFCA8A04)
        ExpenseCategory.PARKING -> Color(0xFF65A30D)
        ExpenseCategory.FINES -> Color(0xFFBE123C)
        ExpenseCategory.OTHER -> AmberAccent
    }
    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = badgeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            log.category.label,
                            color = badgeColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(log.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        buildString {
                            append("${formatDate(log.date, dateFormat)} • Odo: ${formatKm(log.odometerKm)}")
                            if (log.vendor.isNotBlank()) append(" • ${log.vendor}")
                            if (log.receiptUri.isNotBlank()) append(" • Receipt")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    formatCurrency(log.cost, cur),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (log.notes.isNotBlank()) {
                Text(log.notes, style = MaterialTheme.typography.bodySmall)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            // Separated Edit (left) and Delete (right) to prevent accidental deletes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit")
                }
                TextButton(
                    onClick = onRequestDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
private fun AddEditExpenseDialog(
    existing: ExpenseLog?,
    lastOdometer: Int,
    initialCategory: ExpenseCategory,
    onDismiss: () -> Unit,
    onSave: (String, Int, ExpenseCategory, String, Double, String, String, String) -> Unit
) {
    var category by remember { mutableStateOf(existing?.category ?: initialCategory) }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var odoText by remember { mutableStateOf(existing?.odometerKm?.let { if (it > 0) it.toString() else "" } ?: "") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var costText by remember { mutableStateOf(existing?.cost?.let { String.format("%.2f", it) } ?: "") }
    var vendor by remember { mutableStateOf(existing?.vendor ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var receiptUri by remember { mutableStateOf(existing?.receiptUri ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Log Service / Spares / Repair" else "Edit Expense") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Description (e.g., Oil Change, Insurance)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = odoText,
                        onValueChange = { odoText = it },
                        label = { Text("Odo (km)") },
                        placeholder = { if (existing == null && lastOdometer > 0) Text("Last: $lastOdometer") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Cost") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = vendor,
                        onValueChange = { vendor = it },
                        label = { Text("Workshop / Insurer") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                ReceiptField(value = receiptUri, onValueChange = { receiptUri = it })
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val odo = odoText.trim().toIntOrNull() ?: 0
                val cost = costText.trim().toDoubleOrNull()
                if (!isValidIsoDate(date.trim())) {
                    errorMsg = "Date must be in YYYY-MM-DD format."
                } else if (title.isBlank() || cost == null || cost <= 0) {
                    errorMsg = "Enter a description and valid cost."
                } else {
                    onSave(date.trim(), odo, category, title.trim(), cost, vendor.trim(), notes.trim(), receiptUri.trim())
                }
            }) { Text(if (existing == null) "Save" else "Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
