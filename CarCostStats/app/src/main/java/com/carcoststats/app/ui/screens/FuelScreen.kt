package com.carcoststats.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.FuelLogWithEconomy
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate

@Composable
fun FuelScreen(
    state: CarCostDataState,
    onAddFuel: (date: String, odometerKm: Int, liters: Double, totalCost: Double, isFullTank: Boolean, station: String, notes: String, receiptUri: String) -> Unit,
    onDeleteFuel: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val cur = state.carProfile.currencySymbol

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Fuel Log")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Fuel", style = MaterialTheme.typography.labelSmall)
                        Text(formatCurrency(state.stats.totalFuelCost, cur), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("Avg Price/L", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (state.stats.avgPricePerLiter > 0) "${formatCurrencyDecimal(state.stats.avgPricePerLiter, cur)}/L" else "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Avg Economy", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (state.stats.averageFuelEconomyKmPerL > 0) String.format("%.2f km/L", state.stats.averageFuelEconomyKmPerL) else "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (state.fuelLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No fuel fill-ups logged yet. Tap + to add one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(state.fuelLogs, key = { it.log.id }) { item ->
                        FuelLogCard(item = item, cur = cur, onDelete = { onDeleteFuel(item.log.id) })
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddFuelDialog(
            suggestedOdometer = state.stats.currentOdometerKm,
            onDismiss = { showAddDialog = false },
            onSave = { date, odo, liters, cost, fullTank, station, notes, receipt ->
                onAddFuel(date, odo, liters, cost, fullTank, station, notes, receipt)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun FuelLogCard(
    item: FuelLogWithEconomy,
    cur: String,
    onDelete: () -> Unit
) {
    val log = item.log
    ElevatedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(log.date, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        buildString {
                            append("Odo: ${formatKm(log.odometerKm)}")
                            if (item.distanceSincePreviousKm != null && item.distanceSincePreviousKm > 0) {
                                append(" (+${item.distanceSincePreviousKm} km)")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    item.economyKmPerLiter?.let { econ ->
                        Surface(
                            color = TealSecondary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                String.format("%.2f km/L", econ),
                                color = TealSecondary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "${String.format("%.2f", log.liters)} L @ ${formatCurrencyDecimal(log.pricePerLiter, cur)}/L",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    formatCurrency(log.totalCost, cur),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (log.station.isNotBlank() || !log.isFullTank || log.receiptUri.isNotBlank()) {
                Text(
                    buildString {
                        if (log.station.isNotBlank()) append(log.station)
                        if (!log.isFullTank) {
                            if (isNotEmpty()) append(" • ")
                            append("Partial fill")
                        }
                        if (log.receiptUri.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("Receipt attached")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AddFuelDialog(
    suggestedOdometer: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int, Double, Double, Boolean, String, String, String) -> Unit
) {
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var odoText by remember { mutableStateOf(if (suggestedOdometer > 0) suggestedOdometer.toString() else "") }
    var litersText by remember { mutableStateOf("") }
    var pricePerLText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var station by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf("") }
    var isFullTank by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Fuel Fill-up") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Date") },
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = litersText,
                        onValueChange = { v ->
                            litersText = v
                            val l = v.toDoubleOrNull()
                            val p = pricePerLText.toDoubleOrNull()
                            if (l != null && p != null && l > 0 && p > 0) {
                                costText = String.format("%.2f", l * p)
                            }
                        },
                        label = { Text("Liters") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pricePerLText,
                        onValueChange = { v ->
                            pricePerLText = v
                            val l = litersText.toDoubleOrNull()
                            val p = v.toDoubleOrNull()
                            if (l != null && p != null && l > 0 && p > 0) {
                                costText = String.format("%.2f", l * p)
                            }
                        },
                        label = { Text("Cost/L") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { v ->
                            costText = v
                            val l = litersText.toDoubleOrNull()
                            val c = v.toDoubleOrNull()
                            if (l != null && c != null && l > 0 && c > 0) {
                                pricePerLText = String.format("%.2f", c / l)
                            }
                        },
                        label = { Text("Total") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = station,
                    onValueChange = { station = it },
                    label = { Text("Fuel Station (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receiptUri,
                    onValueChange = { receiptUri = it },
                    label = { Text("Receipt URL / Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isFullTank, onCheckedChange = { isFullTank = it })
                    Text("Full tank (for tank-to-tank km/L)")
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val odo = odoText.trim().toIntOrNull()
                val liters = litersText.trim().toDoubleOrNull()
                val cost = costText.trim().toDoubleOrNull()
                if (odo == null || liters == null || liters <= 0 || cost == null || cost <= 0) {
                    errorMsg = "Enter valid odometer, liters, and cost."
                } else {
                    onSave(date.trim(), odo, liters, cost, isFullTank, station.trim(), "", receiptUri.trim())
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
