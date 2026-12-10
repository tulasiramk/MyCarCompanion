package com.carcoststats.app.ui.expenses.receipts

import com.carcoststats.app.ui.common.LocalFuelWords
import com.carcoststats.app.data.model.formatQuantity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.receipts.ReceiptOcr
import com.carcoststats.app.data.receipts.ReceiptParser
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.data.receipts.ReceiptSuggestions
import kotlinx.coroutines.launch
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate

private sealed interface ScanState {
    data object Idle : ScanState
    data object Reading : ScanState
    data class Done(val suggestions: ReceiptSuggestions) : ScanState
    data class Failed(val message: String) : ScanState
}

/**
 * Reads the attached receipt photo on the device and offers what it found as tappable suggestions.
 * Nothing is applied until the user taps a suggestion, the fields stay editable, and the entry is
 * only saved when the user presses the form's own Save button.
 */
@Composable
fun ReceiptScanPanel(
    receiptPath: String,
    dateFormat: DateFormatOption,
    currencySymbol: String,
    onUseMerchant: ((String) -> Unit)?,
    onUseDate: ((String) -> Unit)?,
    onUseAmount: ((Double) -> Unit)?,
    modifier: Modifier = Modifier,
    onUseLiters: ((Double) -> Unit)? = null
) {
    if (!ReceiptStore.isManaged(receiptPath)) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember(receiptPath) { mutableStateOf<ScanState>(ScanState.Idle) }
    var used by remember(receiptPath) { mutableStateOf(setOf<String>()) }
    var showText by remember(receiptPath) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (val st = state) {
            ScanState.Idle -> OutlinedButton(
                onClick = {
                    state = ScanState.Reading
                    scope.launch {
                        state = when (val r = ReceiptOcr.recognize(context, receiptPath)) {
                            is ReceiptOcr.Result.Success -> ScanState.Done(ReceiptParser.parse(r.text))
                            is ReceiptOcr.Result.Failure -> ScanState.Failed(r.message)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.costs_read_receipt_text)) }

            ScanState.Reading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.padding(4.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.costs_reading_receipt), style = MaterialTheme.typography.bodySmall)
            }

            is ScanState.Failed -> {
                Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { state = ScanState.Idle }) { Text(stringResource(R.string.costs_try_again)) }
            }

            is ScanState.Done -> {
                val s = st.suggestions
                if (s.isEmpty) {
                    Text(
                        stringResource(R.string.costs_receipt_no_fields),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        stringResource(R.string.costs_receipt_suggestions_hint),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onUseMerchant != null && s.merchants.isNotEmpty()) {
                    SuggestionRow(stringResource(R.string.costs_name_label)) {
                        s.merchants.forEach { m ->
                            FilterChip(selected = "m:$m" in used, onClick = { onUseMerchant(m); used = used + "m:$m" }, label = { Text(m, maxLines = 1) })
                        }
                    }
                }
                if (onUseDate != null && s.dates.isNotEmpty()) {
                    SuggestionRow(stringResource(R.string.common_date)) {
                        s.dates.forEach { d ->
                            FilterChip(selected = "d:$d" in used, onClick = { onUseDate(d); used = used + "d:$d" }, label = { Text(formatDate(d, dateFormat)) })
                        }
                    }
                }
                if (onUseAmount != null && s.amounts.isNotEmpty()) {
                    SuggestionRow(stringResource(R.string.home_total_label)) {
                        s.amounts.forEach { a ->
                            FilterChip(selected = "a:$a" in used, onClick = { onUseAmount(a); used = used + "a:$a" }, label = { Text(formatCurrencyDecimal(a, currencySymbol)) })
                        }
                    }
                }
                if (onUseLiters != null && s.liters.isNotEmpty()) {
                    SuggestionRow(LocalFuelWords.current.quantityName) {
                        s.liters.forEach { l ->
                            FilterChip(selected = "l:$l" in used, onClick = { onUseLiters(l); used = used + "l:$l" }, label = { Text(formatQuantity(l, 2)) })
                        }
                    }
                }
                Row {
                    TextButton(onClick = { showText = !showText }) { Text(stringResource(if (showText) R.string.costs_hide_recognised else R.string.costs_show_recognised)) }
                    TextButton(onClick = { state = ScanState.Idle; used = emptySet() }) { Text(stringResource(R.string.costs_read_again)) }
                }
                if (showText) {
                    SelectionContainer {
                        Text(s.rawText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(label: String, chips: @Composable () -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}
