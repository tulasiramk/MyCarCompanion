package com.carcoststats.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carcoststats.app.ui.theme.AdaptiveWidthClass
import com.carcoststats.app.ui.theme.LocalAdaptiveWidthClass

private data class AddAction(val title: String, val subtitle: String, val icon: ImageVector, val action: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalAddSheet(
    onDismiss: () -> Unit,
    onFuel: () -> Unit,
    onExpense: () -> Unit,
    onTrip: () -> Unit,
    onMaintenance: () -> Unit,
    onReminder: () -> Unit,
    onDocument: () -> Unit,
    onScanReceipt: (() -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    val widthClass = LocalAdaptiveWidthClass.current
    val actions = remember(onFuel, onExpense, onTrip, onMaintenance, onReminder, onDocument, onScanReceipt) {
        buildList {
            add(AddAction("Fuel / Charge", "Record a fuel fill-up or EV charge", Icons.Default.LocalGasStation, onFuel))
            add(AddAction("Cost / Expense", "Toll, parking, service, FASTag or other cost", Icons.Default.ReceiptLong, onExpense))
            add(AddAction("Trip", "Create a trip and track its expenses", Icons.Default.DirectionsCar, onTrip))
            add(AddAction("Maintenance / Service", "Log completed work and service costs", Icons.Default.Build, onMaintenance))
            add(AddAction("Reminder", "Schedule service, insurance or document reminders", Icons.Default.Notifications, onReminder))
            add(AddAction("Vehicle Document", "Add insurance, PUC, registration or other document", Icons.Default.Description, onDocument))
            if (onScanReceipt != null) {
                add(AddAction("Scan Receipt", "Attach a receipt photo and read text on-device", Icons.Default.DocumentScanner, onScanReceipt))
            }
        }
    }
    val filtered = actions.filter { (it.title + " " + it.subtitle).contains(query, ignoreCase = true) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Add to your vehicle", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Choose what you want to record. The app will open the relevant form.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search entries") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(16.dp)
            )
            if (widthClass != AdaptiveWidthClass.COMPACT && filtered.isNotEmpty()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.title }) { item ->
                        UniversalAddActionCard(item = item, onDismiss = onDismiss)
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.title }) { item ->
                        UniversalAddActionCard(item = item, onDismiss = onDismiss)
                    }
                    if (filtered.isEmpty()) item {
                        Text(
                            "No matching entry type",
                            modifier = Modifier.padding(20.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.size(2.dp))
        }
    }
}

@Composable
private fun UniversalAddActionCard(
    item: AddAction,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable { onDismiss(); item.action() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(11.dp)
                        .size(23.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
