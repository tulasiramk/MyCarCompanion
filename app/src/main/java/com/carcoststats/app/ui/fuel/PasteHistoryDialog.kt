package com.carcoststats.app.ui.fuel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.backup.ParsedPasteRow
import com.carcoststats.app.data.backup.SpreadsheetPasteParser
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.AppRadius

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasteHistoryDialog(
    fuelType: FuelType,
    existingLogs: List<FuelLog>,
    avgPrice: Double,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onImport: (validLogs: List<FuelLog>, errorCount: Int, warningCount: Int) -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    val parsed = remember(rawText, fuelType, existingLogs, avgPrice) {
        SpreadsheetPasteParser.parse(
            rawText = rawText,
            fuelType = fuelType,
            existingLogs = existingLogs,
            avgPrice = avgPrice
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.fuel_paste_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.fuel_paste_hint, fuelType.quantityUnit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                label = { Text(stringResource(R.string.fuel_paste_input_label)) },
                placeholder = { Text("15/03/2026	12400	32.5	3300	Shell") },
                shape = RoundedCornerShape(AppRadius.Input),
                minLines = 4,
                maxLines = 7,
                modifier = Modifier.fillMaxWidth()
            )

            if (rawText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Detected: ${SpreadsheetPasteParser.delimiterLabel(parsed.delimiter)} • Date: ${parsed.detectedDatePattern}" +
                                if (parsed.skippedHeader) " • Header skipped" else "",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${parsed.validCount} valid • ${parsed.errorCount} error(s) • ${parsed.warningCount} flagged",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (parsed.rows.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item(key = "header") {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                                Text(stringResource(R.string.fuel_paste_col_date), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.2f))
                                Text(stringResource(R.string.fuel_paste_col_odo), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.9f))
                                Text(fuelType.quantityUnit, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.8f))
                                Text(stringResource(R.string.fuel_paste_col_cost), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.9f))
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                        }
                        items(parsed.rows, key = { it.rowNumber }) { row ->
                            PastePreviewRow(row = row, cur = currencySymbol)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.common_cancel))
                }
                Button(
                    onClick = { onImport(parsed.validLogs, parsed.errorCount, parsed.warningCount) },
                    enabled = parsed.validCount > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.fuel_paste_import_btn, parsed.validCount))
                }
            }
        }
    }
}

@Composable
private fun PastePreviewRow(row: ParsedPasteRow, cur: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                row.date.ifBlank { "--" },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.2f)
            )
            Text(
                row.odometerKm?.let { formatKm(it) } ?: "--",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.9f)
            )
            Text(
                row.quantity?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                modifier = Modifier.weight(0.8f)
            )
            Text(
                row.totalCost?.let { formatCurrency(it, cur) } ?: "--",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.9f)
            )
        }
        if (row.station.isNotBlank()) {
            Text(
                row.station,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        row.error?.let { err ->
            Text(
                stringResource(R.string.fuel_paste_row_error, row.rowNumber, err),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        row.warnings.forEach { w ->
            Text(
                stringResource(R.string.fuel_paste_row_flagged, w),
                style = MaterialTheme.typography.labelSmall,
                color = AmberAccent
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    }
}
