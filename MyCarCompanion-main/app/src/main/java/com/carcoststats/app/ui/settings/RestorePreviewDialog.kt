package com.carcoststats.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.backup.RestoreMode

/** Shows what a validated backup contains and asks how to apply it before anything is changed. */
@Composable
fun RestorePreviewDialog(
    pending: PendingRestore,
    onConfirm: (RestoreMode) -> Unit,
    onCancel: () -> Unit
) {
    val p = pending.preview
    var replace by rememberSaveable { mutableStateOf(true) }
    val mode = if (replace) RestoreMode.REPLACE else RestoreMode.MERGE

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.settings_restore_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val date = if (p.createdAt.length >= 10) p.createdAt.take(10) else stringResource(R.string.settings_restore_unknown_date)
                val format = when {
                    p.isLegacySingle -> stringResource(R.string.settings_restore_legacy)
                    p.formatVersion >= 3 -> stringResource(R.string.settings_restore_v3, p.formatVersion)
                    else -> stringResource(R.string.settings_restore_vn, p.formatVersion)
                }
                Text(
                    stringResource(R.string.settings_restore_saved_meta, date, format),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                p.vehicles.forEach { v ->
                    Column {
                        val title = v.name.ifBlank { stringResource(R.string.fuel_default_vehicle) } +
                            if (v.registrationNumber.isNotBlank()) " (${v.registrationNumber})" else ""
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.settings_restore_vehicle_counts, v.fuelCount, v.expenseCount, v.reminderCount) +
                                (if (v.maintenanceCount > 0) stringResource(R.string.settings_restore_service_counts, v.maintenanceCount) else "") +
                                if (v.tripCount > 0) stringResource(R.string.settings_restore_trip_counts, v.tripCount) else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Text(pluralStringResource(R.plurals.settings_restore_receipts, p.receiptCount, p.receiptCount), style = MaterialTheme.typography.bodySmall)
                p.warnings.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                }
                if (pending.hasExistingData) {
                    ModeRow(
                        selected = replace,
                        title = stringResource(R.string.settings_restore_replace_title),
                        detail = if (p.isLegacySingle) stringResource(R.string.settings_restore_replace_single)
                        else stringResource(R.string.settings_restore_replace_all),
                        onClick = { replace = true }
                    )
                    ModeRow(
                        selected = !replace,
                        title = stringResource(R.string.settings_restore_merge_title),
                        detail = stringResource(R.string.settings_restore_merge_detail),
                        onClick = { replace = false }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(mode) },
                colors = if (pending.hasExistingData && replace)
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors()
            ) {
                Text(
                    when {
                        !pending.hasExistingData -> stringResource(R.string.settings_restore_btn)
                        replace -> stringResource(R.string.settings_replace_data_btn)
                        else -> stringResource(R.string.settings_merge_btn)
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
private fun ModeRow(selected: Boolean, title: String, detail: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.padding(top = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
