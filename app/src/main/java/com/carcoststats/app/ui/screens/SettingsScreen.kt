package com.carcoststats.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.AppThemeMode
import com.carcoststats.app.data.CarProfile
import com.carcoststats.app.data.DateRange

/**
 * App-level settings: appearance, backup and data, app lock, archived vehicles and the danger zone.
 * Opened from the gear icon in the top bar; vehicle details stay in Garage.
 */
@Composable
fun SettingsScreen(
    vehicles: List<CarProfile>,
    activeVehicleId: Long,
    profile: CarProfile,
    themeMode: AppThemeMode,
    autoBackupEnabled: Boolean,
    autoBackupUri: String?,
    backupStatus: String?,
    lastBackupMs: Long,
    lastBackupError: String?,
    appLockEnabled: Boolean,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onExportPdf: (DateRange, (Uri?) -> Unit) -> Unit,
    onSetVehicleArchived: (Long, Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onRegisterAutoBackupUri: (Uri) -> Unit,
    onExportBackupUri: (Uri, String?) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onImportCsvUri: (Uri) -> Unit,
    onClearAllLogs: () -> Unit,
    onGetCsvExport: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showPdfRangeDialog by remember { mutableStateOf(false) }
    var showEncryptPrompt by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf<String?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportBackupUri(uri, backupPassphrase)
        }
        backupPassphrase = null
    }

    val selectAutoBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(onRegisterAutoBackupUri) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onRestoreBackupUri) }

    val openCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportCsvUri) }


    var expandAppearanceFolder by remember { mutableStateOf(true) }
    var expandBackupFolder by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Folder 5: App Appearance
        item {
            FolderCard(
                title = "App Appearance",
                subtitle = "${themeMode.label} Theme",
                expanded = expandAppearanceFolder,
                onToggle = { expandAppearanceFolder = !expandAppearanceFolder }
            ) {
                Text("App Theme", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }


        // Folder 6: Auto-Backup, CSV Import & Data
        item {
            FolderCard(
                title = "Auto-Backup, CSV Import & Data",
                subtitle = if (autoBackupEnabled && autoBackupUri != null) "Auto-backup ON" else "Android OS Backup + JSON/CSV",
                expanded = expandBackupFolder,
                onToggle = { expandBackupFolder = !expandBackupFolder }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-backup on every change", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (autoBackupUri != null) "Linked to backup file" else "Pick a file to enable auto-overwrite",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoBackupEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && autoBackupUri == null) {
                                selectAutoBackupLauncher.launch("my_car_companion_autobackup.zip")
                            } else {
                                onSetAutoBackupEnabled(enabled)
                            }
                        }
                    )
                }
                OutlinedButton(
                    onClick = { selectAutoBackupLauncher.launch("my_car_companion_autobackup.zip") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (autoBackupUri == null) "Choose Backup File (pick Google Drive)" else "Change Backup File") }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showEncryptPrompt = true },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Backup") }
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore Backup") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { openCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Import CSV") }
                    OutlinedButton(
                        onClick = {
                            val csv = onGetCsvExport()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "${profile.name} Cost Stats CSV")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Car Cost CSV"))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Export CSV") }
                }
                Text(
                    "Tip: in the file picker choose Drive > My Drive. Every change is then uploaded in the background (waits for internet if offline). Backups include all vehicles and receipts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (autoBackupEnabled && autoBackupUri != null) {
                    val lastText = if (lastBackupMs > 0L) {
                        "Last auto-backup: " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(lastBackupMs))
                    } else "No auto-backup completed yet."
                    Text(lastText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    lastBackupError?.let {
                        Text(
                            "Last attempt failed: $it (will retry automatically)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                backupStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedButton(
                    onClick = { showPdfRangeDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Export PDF Report") }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App lock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Ask for fingerprint / screen lock when opening the app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = appLockEnabled, onCheckedChange = onSetAppLockEnabled)
                }
            }
        }

        // Archived Vehicles (restore any archived vehicle)
        val archivedVehicles = vehicles.filter { it.isArchived }
        if (archivedVehicles.isNotEmpty()) {
            item {
                var expandArchived by remember { mutableStateOf(false) }
                FolderCard(
                    title = "Archived Vehicles (${archivedVehicles.size})",
                    subtitle = "Hidden from switcher; all history preserved",
                    expanded = expandArchived,
                    onToggle = { expandArchived = !expandArchived }
                ) {
                    archivedVehicles.forEach { v ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (v.registrationNumber.isNotBlank()) {
                                    Text(v.registrationNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            OutlinedButton(onClick = { onSetVehicleArchived(v.id, false) }) {
                                Text("Restore")
                            }
                        }
                    }
                }
            }
        }

        // Danger Zone (separated from normal backup/export actions)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Danger Zone",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        "Deletes fuel, expense, and reminder logs for ${profile.name}. Vehicle profile, documents, and service history stay intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val canArchive = vehicles.count { !it.isArchived } > 1 && !profile.isArchived
                    if (canArchive) {
                        OutlinedButton(
                            onClick = { showArchiveConfirm = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Archive Vehicle")
                        }
                    }
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Clear All Logs")
                    }
                }
            }
        }
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text("Archive ${profile.name}?") },
            text = {
                Text("This hides ${profile.name} from the top-bar vehicle switcher and switches to another active vehicle. All fuel, expense, trip, maintenance, and document records are preserved and can be restored anytime.")
            },
            confirmButton = {
                Button(onClick = {
                    showArchiveConfirm = false
                    onSetVehicleArchived(activeVehicleId, true)
                }) { Text("Archive") }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showPdfRangeDialog) {
        var selectedRange by remember { mutableStateOf(DateRange.ALL) }
        AlertDialog(
            onDismissRequest = { showPdfRangeDialog = false },
            title = { Text("Export PDF Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Choose the period to include:", style = MaterialTheme.typography.bodySmall)
                    DateRange.entries.forEach { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedRange = r }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedRange == r, onClick = { selectedRange = r })
                            Text(r.label, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showPdfRangeDialog = false
                    onExportPdf(selectedRange) { uri ->
                        if (uri == null) {
                            Toast.makeText(context, "Could not create the PDF", Toast.LENGTH_SHORT).show()
                        } else {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "Share cost report"))
                        }
                    }
                }) { Text("Export") }
            },
            dismissButton = {
                TextButton(onClick = { showPdfRangeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEncryptPrompt) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEncryptPrompt = false },
            title = { Text("Save Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Optional: enter a passphrase to encrypt this backup with AES-256. Leave blank for a standard ZIP.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Passphrase (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    backupPassphrase = pass.takeIf { it.isNotEmpty() }
                    showEncryptPrompt = false
                    val ext = if (backupPassphrase != null) "mccbackup" else "zip"
                    createBackupLauncher.launch("my_car_companion_backup.$ext")
                }) { Text(if (pass.isNotEmpty()) "Save Encrypted" else "Save ZIP") }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptPrompt = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all logs?") },
            text = {
                Text(
                    "This permanently deletes this vehicle's fuel, expense and reminder entries. " +
                        "Service history is kept, and trips stay but lose their linked entries. Consider making a backup first."
                )
            },
            confirmButton = {
                Button(
                    onClick = { showClearConfirm = false; onClearAllLogs() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear Logs") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}
