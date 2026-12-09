package com.carcoststats.app.ui.expenses.components

import com.carcoststats.app.data.catalogue.costBenchmark
import com.carcoststats.app.data.catalogue.CostBenchmark
import com.carcoststats.app.ui.theme.SwipeToDeleteRow
import androidx.compose.foundation.verticalScroll
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.data.model.matchesQuery

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.ui.theme.SummaryCard
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.catalogue.CatalogueMainCategory
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.data.catalogue.TRIP_PERSONAL_LABEL
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.catalogue.expenseGroupLabel
import com.carcoststats.app.data.catalogue.insuranceEndDateForEdit
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.data.catalogue.ResolvedCatalogueSelection
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary
import androidx.compose.material.icons.filled.Close
import com.carcoststats.app.data.model.CostLineItem
import com.carcoststats.app.data.model.mergeLineItemsIntoNotes
import com.carcoststats.app.data.model.parseLineItemsFromNotes
import com.carcoststats.app.data.model.sumCostLineItems
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.LogFilterBar
import com.carcoststats.app.ui.common.MonthHeader
import com.carcoststats.app.ui.common.TripChipRow
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.expenses.receipts.ReceiptField
import com.carcoststats.app.ui.expenses.receipts.ReceiptScanPanel


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExpenseLogCard(
    log: ExpenseLog,
    benchmark: CostBenchmark?,
    cur: String,
    dateFormat: DateFormatOption,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasManagedReceipt = ReceiptStore.isManaged(log.receiptUri)
    val badgeColor: Color = CategoryColors.of(log.category)
    var menuOpen by remember { mutableStateOf(false) }
    FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.combinedClickable(onClick = onEdit, onLongClick = { menuOpen = true })) {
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
                            log.catalogueMainCategory.ifBlank { log.category.label },
                            color = badgeColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(log.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    benchmark?.let { b ->
                        val pct = kotlin.math.abs(b.percentDiff).toInt()
                        Text(
                            stringResource(if (b.percentDiff > 0) R.string.costs_above_usual else R.string.costs_below_usual, pct, formatCurrency(b.typical, cur)),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (b.percentDiff > 0) CoralRepair else TealSecondary
                        )
                    }
                    Text(
                        buildString {
                            append(stringResource(R.string.costs_date_odo, formatDate(log.date, dateFormat), formatKm(log.odometerKm)))
                            if (log.vendor.isNotBlank()) append(" • ${log.vendor}")
                            if (log.receiptUri.isNotBlank()) append(" • " + stringResource(R.string.costs_receipt_suffix))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (log.insuranceClaim > 0) {
                        Text(
                            stringResource(R.string.costs_insurance_split, formatCurrency(log.billAmount, cur), formatCurrency(log.insuranceClaim, cur), formatCurrency(log.cost, cur)),
                            style = MaterialTheme.typography.labelMedium,
                            color = TealSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatCurrency(log.cost, cur),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.costs_more_actions_for, log.title))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.common_edit)) }, onClick = { menuOpen = false; onEdit() })
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; onRequestDelete() }
                                )
                            }
                        }
                    }
                    // The bill photo: one tap under the menu opens it
                    if (hasManagedReceipt) {
                        IconButton(
                            onClick = { ReceiptStore.openReceipt(context, log.receiptUri) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.AttachFile,
                                contentDescription = stringResource(R.string.costs_view_receipt_for, log.title),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (log.notes.isNotBlank()) {
                Text(log.notes, style = MaterialTheme.typography.bodySmall)
            }

        }
    }
}

internal val QUICK_TITLES: Map<ExpenseCategory, List<String>> = mapOf(
    ExpenseCategory.SERVICE to listOf("Periodic service", "Oil change", "General service", "Wash & polish"),
    ExpenseCategory.MAINTENANCE to listOf("Wheel alignment", "Tyre rotation", "Battery", "AC service"),
    ExpenseCategory.SPARES to listOf("Brake pads", "Air filter", "Wiper blades", "Bulb", "Tyre"),
    ExpenseCategory.REPAIR to listOf("Accident repair", "Dent & paint", "Clutch", "Suspension", "Windshield"),
    ExpenseCategory.ACCESSORIES to listOf("Seat covers", "Floor mats", "Music system", "Dash cam"),
    ExpenseCategory.INSURANCE to listOf("Insurance renewal"),
    ExpenseCategory.TOLL to listOf("Toll", "FASTag toll"),
    ExpenseCategory.PARKING to listOf("Parking"),
    ExpenseCategory.FINES to listOf("Challan"),
    ExpenseCategory.FOOD to listOf("Food"),
    ExpenseCategory.ACCOMMODATION to listOf("Hotel"),
    ExpenseCategory.OTHER to listOf("PUC", "Road tax")
)

/** Menu / header wording for a group label. */
internal fun groupDisplayName(label: String): String =
    if (label == ExpenseMigration.UNMAPPED_LABEL) "Needs review" else label

