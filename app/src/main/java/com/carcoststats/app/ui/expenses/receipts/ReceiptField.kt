package com.carcoststats.app.ui.expenses.receipts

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.receipts.ReceiptStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val scope = rememberCoroutineScope()

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Copying (and shrinking) a large photo can take a moment: keep it off the main thread.
            scope.launch {
                when (val res = withContext(Dispatchers.IO) { ReceiptStore.importUriWithResult(context, uri) }) {
                    is ReceiptStore.ImportResult.Success -> onValueChange(res.path)
                    is ReceiptStore.ImportResult.Failure ->
                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = cameraPath
        if (path != null) {
            if (ok) {
                scope.launch {
                    withContext(Dispatchers.IO) { ReceiptStore.downscaleImage(context, path) }
                    onValueChange(path)
                }
            } else {
                ReceiptStore.delete(context, path)
            }
        }
        cameraPath = null
    }

    val managed = ReceiptStore.isManaged(value)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.costs_receipt_optional), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (value.isNotBlank()) {
            Text(
                if (managed) stringResource(R.string.fuel_receipt_attached) else stringResource(R.string.costs_receipt_note_val, value),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { pickLauncher.launch(arrayOf("image/*", "application/pdf")) }) {
                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(if (value.isBlank()) R.string.costs_attach else R.string.costs_replace))
            }
            OutlinedButton(onClick = {
                val path = ReceiptStore.newCameraPath(context)
                val uri = ReceiptStore.contentUri(context, path)
                if (uri != null) {
                    cameraPath = path
                    cameraLauncher.launch(uri)
                } else {
                    Toast.makeText(context, context.getString(R.string.costs_camera_unavailable), Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.costs_photo))
            }
        }
        if (value.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (managed) {
                    TextButton(onClick = { ReceiptStore.openReceipt(context, value) }) { Text(stringResource(R.string.common_view)) }
                }
                TextButton(onClick = { onValueChange("") }) { Text(stringResource(R.string.common_remove)) }
            }
        }
    }
}
