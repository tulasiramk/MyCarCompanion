package com.carcoststats.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.ReceiptStore

/**
 * Receipt attach control: pick a photo/PDF or take a picture. The file is copied into the app's
 * private storage (and therefore included in backups). Older free-text values are shown as a note.
 */
@Composable
fun ReceiptField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val stored = ReceiptStore.importUri(context, uri)
            if (stored != null) onValueChange(stored)
            else Toast.makeText(context, "Could not attach that file", Toast.LENGTH_SHORT).show()
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = cameraPath
        if (path != null) {
            if (ok) onValueChange(path) else ReceiptStore.delete(context, path)
        }
        cameraPath = null
    }

    val managed = ReceiptStore.isManaged(value)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Receipt (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (value.isNotBlank()) {
            Text(
                if (managed) "Receipt attached" else "Note: $value",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { pickLauncher.launch(arrayOf("image/*", "application/pdf")) }) {
                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (value.isBlank()) "Attach" else "Replace")
            }
            OutlinedButton(onClick = {
                val path = ReceiptStore.newCameraPath(context)
                val uri = ReceiptStore.contentUri(context, path)
                if (uri != null) {
                    cameraPath = path
                    cameraLauncher.launch(uri)
                } else {
                    Toast.makeText(context, "Camera is not available", Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Photo")
            }
        }
        if (value.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (managed) {
                    TextButton(onClick = {
                        val uri = ReceiptStore.contentUri(context, value)
                        if (uri == null) {
                            Toast.makeText(context, "Receipt file not found", Toast.LENGTH_SHORT).show()
                        } else {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, ReceiptStore.mimeType(value))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            try {
                                context.startActivity(intent)
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, "No app can open this receipt", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Text("View") }
                }
                TextButton(onClick = { onValueChange("") }) { Text("Remove") }
            }
        }
    }
}
