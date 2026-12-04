package com.carcoststats.app.ui.documents

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.DocumentStore
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.documents.documentStatus
import com.carcoststats.app.data.documents.documentsNeedingAttention
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.data.documents.sortDocumentsByUrgency
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.formatDate

@Composable
fun DocumentsScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    message: String?,
    onMessageShown: () -> Unit,
    onSave: (draft: VehicleDocument, pickedUri: Uri?, removeFile: Boolean) -> Unit,
    onDelete: (VehicleDocument) -> Unit,
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf<DocumentType?>(null) }
    var editing by remember { mutableStateOf<VehicleDocument?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<VehicleDocument?>(null) }
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            creating = true
            onAutoOpenHandled()
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            onMessageShown()
        }
    }

    val sorted = remember(state.documents) { sortDocumentsByUrgency(state.documents) }
    val shown = sorted.filter { filter == null || it.type == filter }
    val attention = documentsNeedingAttention(state.documents)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Document locker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (attention == 0) "Nothing expiring soon" else "$attention document(s) expired or due for renewal",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (attention == 0) TealSecondary else CoralRepair
                        )
                        Text(
                            "Files are stored only inside this app. They are included in your app backup, but kept out of Google cloud backup.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") })
                    DocumentType.entries.forEach { t ->
                        FilterChip(selected = filter == t, onClick = { filter = if (filter == t) null else t }, label = { Text(t.label) })
                    }
                }
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        if (state.documents.isEmpty()) "No documents yet. Tap + to add your RC, insurance, PUC, licence or invoices."
                        else "No documents of this type.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(shown, key = { it.id }) { d ->
                DocumentCard(
                    doc = d, dateFormat = dateFormat,
                    onView = { viewDocument(context, d) },
                    onEdit = { editing = d },
                    onDelete = { deleting = d }
                )
            }
    }

    if (creating) {
        DocumentFormDialog(
            title = "Add document", initial = null, activeVehicleId = state.activeVehicleId, dateFormat = dateFormat,
            onDismiss = { creating = false },
            onSave = { d, uri, remove -> onSave(d, uri, remove); creating = false }
        )
    }
    editing?.let { doc ->
        DocumentFormDialog(
            title = "Edit document", initial = doc, activeVehicleId = state.activeVehicleId, dateFormat = dateFormat,
            onDismiss = { editing = null },
            onSave = { d, uri, remove -> onSave(d, uri, remove); editing = null }
        )
    }
    deleting?.let { doc ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${doc.title}\"?") },
            text = { Text(if (doc.hasFile) "The details and the stored file are permanently removed from this device." else "The details are removed.") },
            confirmButton = { TextButton(onClick = { onDelete(doc); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

/** Opens the stored file in a viewer app through a temporary read grant (the file is never copied out). */
private fun viewDocument(context: android.content.Context, doc: VehicleDocument) {
    val uri = DocumentStore.contentUri(context, doc.filePath)
    if (uri == null) {
        Toast.makeText(context, "The file is missing. Edit the document to attach it again.", Toast.LENGTH_LONG).show()
        return
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, DocumentStore.mimeType(doc.filePath))
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun DocumentCard(
    doc: VehicleDocument,
    dateFormat: DateFormatOption,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val status = documentStatus(doc)
    val color = when (status.status) {
        DocStatus.EXPIRED -> CoralRepair
        DocStatus.EXPIRING_SOON -> AmberAccent
        DocStatus.VALID -> TealSecondary
        DocStatus.NO_EXPIRY -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusText = when (status.status) {
        DocStatus.EXPIRED -> "Expired"
        DocStatus.EXPIRING_SOON -> "Renew soon"
        DocStatus.VALID -> "Valid"
        DocStatus.NO_EXPIRY -> ""
    }
    val fileMissing = doc.hasFile && DocumentStore.file(context, doc.filePath)?.exists() != true
    FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(doc.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (statusText.isNotEmpty()) Text(statusText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color)
            }
            Text(
                buildString {
                    append(doc.type.label)
                    if (doc.number.isNotBlank()) append(" \u2022 ${doc.number}")
                    if (doc.isGeneral) append(" \u2022 all vehicles")
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (doc.expiryDate.isNotBlank()) {
                val days = status.daysLeft
                Text(
                    "Expires ${formatDate(doc.expiryDate, dateFormat)}" + when {
                        days == null -> ""
                        days < 0 -> " (${-days} days ago)"
                        days == 0L -> " (today)"
                        else -> " (in $days days)"
                    },
                    style = MaterialTheme.typography.bodySmall, color = color
                )
            }
            Text(
                when {
                    !doc.hasFile -> "No file attached"
                    fileMissing -> "File missing - edit to attach it again"
                    else -> doc.fileName.ifBlank { "File attached" }
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (fileMissing) CoralRepair else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (doc.hasFile && !fileMissing) TextButton(onClick = onView) { Text("View") }
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun DocumentFormDialog(
    title: String,
    initial: VehicleDocument?,
    activeVehicleId: Long,
    dateFormat: DateFormatOption,
    onDismiss: () -> Unit,
    onSave: (VehicleDocument, Uri?, Boolean) -> Unit
) {
    var type by remember { mutableStateOf(initial?.type ?: DocumentType.REGISTRATION) }
    var docTitle by remember { mutableStateOf(initial?.title ?: "") }
    var number by remember { mutableStateOf(initial?.number ?: "") }
    var issue by remember { mutableStateOf(initial?.issueDate ?: "") }
    var expiry by remember { mutableStateOf(initial?.expiryDate ?: "") }
    var remind by remember { mutableStateOf((initial?.remindDaysBefore ?: 30).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var general by remember { mutableStateOf(initial?.isGeneral ?: DocumentType.REGISTRATION.generalByDefault) }
    var picked by remember { mutableStateOf<Uri?>(null) }
    var pickedLabel by remember { mutableStateOf("") }
    var removeFile by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            picked = uri
            removeFile = false
            pickedLabel = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull().orEmpty().ifBlank { "Selected file" }
        }
    }

    val expiryOk = expiry.isBlank() || isValidIsoDate(expiry)
    val issueOk = issue.isBlank() || isValidIsoDate(issue)
    val valid = (docTitle.isNotBlank() || type != DocumentType.OTHER) && expiryOk && issueOk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) { Text(type.label) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DocumentType.entries.forEach { t ->
                            DropdownMenuItem(text = { Text(t.label) }, onClick = {
                                type = t; menu = false
                                if (initial == null) general = t.generalByDefault
                            })
                        }
                    }
                }
                OutlinedTextField(
                    value = docTitle, onValueChange = { docTitle = it }, label = { Text("Title (optional)") },
                    placeholder = { Text(type.label) }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Number / policy no.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DatePickerField(value = issue, onValueChange = { issue = it }, label = "Issue date (optional)", dateFormat = dateFormat)
                DatePickerField(value = expiry, onValueChange = { expiry = it }, label = "Expiry date (optional)", dateFormat = dateFormat)
                if (expiry.isNotBlank()) TextButton(onClick = { expiry = "" }) { Text("Clear expiry date") }
                if (expiry.isNotBlank()) {
                    OutlinedTextField(
                        value = remind, onValueChange = { remind = it.filter(Char::isDigit).take(3) },
                        label = { Text("Remind me this many days before") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = general, onCheckedChange = { general = it })
                    Text("  Applies to all vehicles", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())

                val currentFile = when {
                    picked != null -> pickedLabel
                    removeFile -> ""
                    else -> initial?.takeIf { it.hasFile }?.fileName?.ifBlank { "File attached" } ?: ""
                }
                Text(
                    if (currentFile.isBlank()) "No file attached" else "File: $currentFile",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf", "image/*")) }) {
                        Text(if (currentFile.isBlank()) "Choose file" else "Replace file")
                    }
                    if (currentFile.isNotBlank()) {
                        TextButton(onClick = { picked = null; removeFile = true }) { Text("Remove file") }
                    }
                }
                if (!expiryOk || !issueOk) Text("Check the dates.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = {
                val base = initial ?: VehicleDocument(title = "")
                onSave(
                    base.copy(
                        vehicleId = if (general) 0L else activeVehicleId,
                        type = type,
                        title = docTitle.trim().ifEmpty { type.label },
                        number = number.trim(), issueDate = issue, expiryDate = expiry,
                        remindDaysBefore = remind.toIntOrNull() ?: 30,
                        notes = notes.trim()
                    ),
                    picked, removeFile && picked == null
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
