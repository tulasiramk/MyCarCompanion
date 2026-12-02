package com.carcoststats.app.ui.screens

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.*
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.TealSecondary
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CostCataloguePickerSheet(
    onSelect: (ResolvedCatalogueSelection) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE) }

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<CatalogueMainCategory?>(null) }
    var favourites by remember { mutableStateOf(CataloguePrefs.getFavourites(prefs)) }
    val recentIds = remember { CataloguePrefs.getRecentIds(prefs) }
    val usageCounts = remember { CataloguePrefs.getUsageCounts(prefs) }
    var customItems by remember { mutableStateOf(CataloguePrefs.getCustomItems(prefs)) }
    var pendingPurposeItem by remember { mutableStateOf<CostCatalogueItem?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val allItems = remember(customItems) {
        CostCatalogue.ITEMS + customItems.map { it.toCatalogueItem() }
    }
    val byId = remember(allItems) { allItems.associateBy { it.id } }

    val filteredItems = remember(query, selectedCategory, customItems) {
        val builtIn = CostCatalogue.search(query, selectedCategory)
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val customMatches = customItems
            .map { it.toCatalogueItem() }
            .filter { selectedCategory == null || it.mainCategory == selectedCategory }
            .filter { item ->
                if (tokens.isEmpty()) true
                else {
                    val h = "${item.name} ${item.subcategory} ${item.mainCategory.label}".lowercase()
                    tokens.all { h.contains(it) }
                }
            }
        builtIn + customMatches
    }

    val favItems = remember(favourites, byId) { favourites.mapNotNull { byId[it] } }
    val recentItems = remember(recentIds, byId) { recentIds.mapNotNull { byId[it] }.take(5) }
    val frequentItems = remember(usageCounts, byId) {
        usageCounts.entries.sortedByDescending { it.value }.mapNotNull { byId[it.key] }.take(5)
    }

    fun handleItemClick(item: CostCatalogueItem) {
        if (item.requiresPurposePrompt) {
            pendingPurposeItem = item
        } else {
            CataloguePrefs.recordUse(prefs, item.id)
            onSelect(CostCatalogue.resolvePurpose(item, TransactionPurpose.DEFAULT))
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Smart Cost Catalogue",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(onClick = { showCustomDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Custom")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search item, alias (e.g. ppf, puc, fastag, brake)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${allItems.size})") }
                )
                CatalogueMainCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text("${cat.code}. ${cat.label}") }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (query.isBlank() && selectedCategory == null) {
                    if (favItems.isNotEmpty()) {
                        item { SectionHeader("Favourites") }
                        items(favItems, key = { "fav_${it.id}" }) { item ->
                            CatalogueRow(
                                item = item,
                                isFavourite = true,
                                onToggleFav = { favourites = CataloguePrefs.toggleFavourite(prefs, item.id) },
                                onClick = { handleItemClick(item) }
                            )
                        }
                    }
                    if (recentItems.isNotEmpty()) {
                        item { SectionHeader("Recently Used") }
                        items(recentItems, key = { "rec_${it.id}" }) { item ->
                            CatalogueRow(
                                item = item,
                                isFavourite = item.id in favourites,
                                onToggleFav = { favourites = CataloguePrefs.toggleFavourite(prefs, item.id) },
                                onClick = { handleItemClick(item) }
                            )
                        }
                    }
                    if (frequentItems.isNotEmpty()) {
                        item { SectionHeader("Frequently Used") }
                        items(frequentItems, key = { "freq_${it.id}" }) { item ->
                            CatalogueRow(
                                item = item,
                                isFavourite = item.id in favourites,
                                onToggleFav = { favourites = CataloguePrefs.toggleFavourite(prefs, item.id) },
                                onClick = { handleItemClick(item) }
                            )
                        }
                    }
                    item { SectionHeader("All Catalogue Items (${filteredItems.size})") }
                } else {
                    item {
                        SectionHeader("Matching Items (${filteredItems.size})")
                    }
                }

                if (filteredItems.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No catalogue item matched \"$query\".", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { showCustomDialog = true }) {
                                Text("Create Custom Item")
                            }
                        }
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        CatalogueRow(
                            item = item,
                            isFavourite = item.id in favourites,
                            onToggleFav = { favourites = CataloguePrefs.toggleFavourite(prefs, item.id) },
                            onClick = { handleItemClick(item) }
                        )
                    }
                }
            }
        }
    }

    pendingPurposeItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingPurposeItem = null },
            title = { Text("Purpose of \"${item.name}\"") },
            text = {
                Text(
                    "Is this replacing/repairing existing vehicle equipment (Running Cost) or installing an additional upgrade/accessory (Ownership Cost)?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingPurposeItem = null
                    CataloguePrefs.recordUse(prefs, item.id)
                    onSelect(CostCatalogue.resolvePurpose(item, TransactionPurpose.REPLACEMENT_REPAIR))
                }) { Text("Replacement / Repair") }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    pendingPurposeItem = null
                    CataloguePrefs.recordUse(prefs, item.id)
                    onSelect(CostCatalogue.resolvePurpose(item, TransactionPurpose.UPGRADE_ADDITION))
                }) { Text("Additional Upgrade") }
            }
        )
    }

    if (showCustomDialog) {
        CustomCatalogueItemDialog(
            initialName = query.trim(),
            onDismiss = { showCustomDialog = false },
            onSave = { name, mainCat, accClass ->
                val legacy = when (accClass) {
                    AccountingClassification.RUNNING_COST -> when (mainCat) {
                        CatalogueMainCategory.PREVENTIVE_MAINTENANCE -> ExpenseCategory.SERVICE
                        CatalogueMainCategory.WASHING_DETAILING,
                        CatalogueMainCategory.ENGINE_CONSUMABLES,
                        CatalogueMainCategory.SMALL_ACCESSORIES_CONSUMABLES -> ExpenseCategory.MAINTENANCE
                        CatalogueMainCategory.REPAIRS_BREAKDOWN,
                        CatalogueMainCategory.ROADSIDE_EMERGENCY,
                        CatalogueMainCategory.BODY_EXTERIOR_INTERIOR -> ExpenseCategory.REPAIR
                        else -> ExpenseCategory.SPARES
                    }
                    AccountingClassification.OWNERSHIP_COST -> when (mainCat) {
                        CatalogueMainCategory.INSURANCE_PROTECTION -> ExpenseCategory.INSURANCE
                        CatalogueMainCategory.FUNCTIONAL_SAFETY_ACC,
                        CatalogueMainCategory.COMFORT_CONVENIENCE_ACC,
                        CatalogueMainCategory.APPEARANCE_STYLING_ACC -> ExpenseCategory.ACCESSORIES
                        else -> ExpenseCategory.OTHER
                    }
                    AccountingClassification.INCOME_RECOVERY,
                    AccountingClassification.EXCLUDED_NON_VEHICLE -> ExpenseCategory.OTHER
                }
                val custom = CustomCatalogueItem(
                    id = "custom_${UUID.randomUUID()}",
                    name = name,
                    mainCategory = mainCat,
                    subcategory = name,
                    accountingClass = accClass,
                    legacyCategory = legacy
                )
                customItems = CataloguePrefs.addCustomItem(prefs, custom)
                val catItem = custom.toCatalogueItem()
                CataloguePrefs.recordUse(prefs, catItem.id)
                showCustomDialog = false
                onSelect(CostCatalogue.resolvePurpose(catItem, TransactionPurpose.DEFAULT))
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun CatalogueRow(
    item: CostCatalogueItem,
    isFavourite: Boolean,
    onToggleFav: () -> Unit,
    onClick: () -> Unit
) {
    val classColor = classificationColor(item.accountingClass)
    Surface(
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "${item.mainCategory.code}. ${item.mainCategory.label} • ${item.transactionType.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.note.isNotBlank()) {
                    Text(
                        item.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAccent
                    )
                }
            }
            Surface(
                color = classColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    item.accountingClass.shortLabel,
                    color = classColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            IconButton(onClick = onToggleFav) {
                Icon(
                    if (isFavourite) Icons.Default.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (isFavourite) "Remove favourite" else "Add favourite",
                    tint = if (isFavourite) AmberAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun classificationColor(classification: AccountingClassification): Color = when (classification) {
    AccountingClassification.RUNNING_COST -> TealSecondary
    AccountingClassification.OWNERSHIP_COST -> MaterialTheme.colorScheme.primary
    AccountingClassification.INCOME_RECOVERY -> Color(0xFF16A34A)
    AccountingClassification.EXCLUDED_NON_VEHICLE -> CoralRepair
}

@Composable
private fun CustomCatalogueItemDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String, CatalogueMainCategory, AccountingClassification) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedMain by remember { mutableStateOf<CatalogueMainCategory?>(null) }
    var selectedClass by remember { mutableStateOf<AccountingClassification?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Custom Cost Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Main category (required)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CatalogueMainCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedMain == cat,
                            onClick = { selectedMain = cat },
                            label = { Text("${cat.code}. ${cat.label}") }
                        )
                    }
                }
                Text("Accounting classification (required)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AccountingClassification.entries.forEach { acc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedClass = acc },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedClass == acc, onClick = { selectedClass = acc })
                            Text(acc.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val cleanName = name.trim()
                val main = selectedMain
                val acc = selectedClass
                if (cleanName.isBlank()) {
                    error = "Enter an item name."
                } else if (main == null || acc == null) {
                    error = "Select both a main category and an accounting classification."
                } else {
                    onSave(cleanName, main, acc)
                }
            }) { Text("Use Item") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
