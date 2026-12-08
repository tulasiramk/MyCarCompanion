package com.carcoststats.app.ui.expenses

import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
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
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.TealSecondary
import java.util.UUID
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.catalogue.CatalogueMainCategory
import com.carcoststats.app.data.catalogue.CataloguePrefs
import com.carcoststats.app.data.catalogue.CostCatalogue
import com.carcoststats.app.data.catalogue.CostCatalogueItem
import com.carcoststats.app.data.catalogue.CustomCatalogueItem
import com.carcoststats.app.data.catalogue.ResolvedCatalogueSelection
import com.carcoststats.app.data.catalogue.TransactionPurpose
import com.carcoststats.app.data.model.ExpenseCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CostCataloguePickerSheet(
    initialItemId: String = "",
    initialMainCategoryLabel: String = "",
    initialSubcategoryLabel: String = "",
    onSelect: (ResolvedCatalogueSelection) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE) }

    val preselectedItem = remember(initialItemId) { CostCatalogue.byId(initialItemId) }
    var selectedMain by remember(initialMainCategoryLabel, preselectedItem) {
        mutableStateOf(
            preselectedItem?.mainCategory
                ?: CatalogueMainCategory.entries.firstOrNull { it.label == initialMainCategoryLabel }
        )
    }
    var selectedSub by remember(selectedMain, initialSubcategoryLabel, preselectedItem) {
        mutableStateOf(
            preselectedItem?.let {
                CostCatalogue.subcategoriesFor(it.mainCategory).firstOrNull { s -> s.code == it.subcategoryCode }
            } ?: selectedMain?.let { m ->
                CostCatalogue.subcategoriesFor(m).firstOrNull { s -> s.label == initialSubcategoryLabel }
            }
        )
    }

    var query by remember { mutableStateOf("") }
    var favourites by remember { mutableStateOf(CataloguePrefs.getFavourites(prefs)) }
    val recentIds = remember { CataloguePrefs.getRecentIds(prefs) }
    var customItems by remember { mutableStateOf(CataloguePrefs.getCustomItems(prefs)) }
    var pendingPurposeItem by remember { mutableStateOf<CostCatalogueItem?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val allBuiltInAndCustom = remember(customItems) {
        CostCatalogue.ITEMS + customItems.map { it.toCatalogueItem() }
    }
    val byId = remember(allBuiltInAndCustom) { allBuiltInAndCustom.associateBy { it.id } }

    val favItems = remember(favourites, byId) { favourites.mapNotNull { byId[it] } }
    val recentItems = remember(recentIds, byId) { recentIds.mapNotNull { byId[it] }.take(5) }

    val searchResults = remember(query, customItems) {
        if (query.isBlank()) emptyList()
        else {
            val builtIn = CostCatalogue.search(query)
            val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val customMatches = customItems.map { it.toCatalogueItem() }.filter { item ->
                val h = "${item.name} ${item.subcategory} ${item.mainCategory.label}".lowercase()
                tokens.all { h.contains(it) }
            }
            builtIn + customMatches
        }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isBlank() && (selectedSub != null || selectedMain != null)) {
                        IconButton(onClick = {
                            if (selectedSub != null) selectedSub = null else selectedMain = null
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.costs_back))
                        }
                    }
                    Text(
                        when {
                            query.isNotBlank() -> "Search Catalogue"
                            selectedSub != null -> "${selectedSub!!.code} ${selectedSub!!.label}"
                            selectedMain != null -> "${selectedMain!!.number}. ${selectedMain!!.label}"
                            else -> "Select Cost Category"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(onClick = { showCustomDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.costs_custom))
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.costs_search_item_or_alias_e_g_brake_ppf_fastag)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.costs_clear))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (query.isNotBlank()) {
                    item { SectionHeader("Matching Items (${searchResults.size})") }
                    if (searchResults.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(stringResource(R.string.catalogue_no_match, query), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(onClick = { showCustomDialog = true }) { Text(stringResource(R.string.catalogue_create_custom)) }
                            }
                        }
                    } else {
                        items(searchResults, key = { "srch_${it.id}" }) { item ->
                            CatalogueRow(
                                item = item,
                                subtitle = "${item.mainCategory.number}. ${item.mainCategory.label} › ${item.subcategoryCode} ${item.subcategory}",
                                isFavourite = item.id in favourites,
                                onToggleFav = { favourites = CataloguePrefs.toggleFavourite(prefs, item.id) },
                                onClick = { handleItemClick(item) }
                            )
                        }
                    }
                } else if (selectedMain == null) {
                    // Step 1: Favourites, Recents, and the 10 Main Categories
                    if (favItems.isNotEmpty()) {
                        item { SectionHeader("Favourites") }
                        items(favItems, key = { "fav_${it.id}" }) { item ->
                            CatalogueRow(
                                item = item,
                                subtitle = "${item.mainCategory.number}. ${item.mainCategory.label} › ${item.subcategory}",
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
                                subtitle = "${item.mainCategory.number}. ${item.mainCategory.label} › ${item.subcategory}",
                                isFavourite = item.id in favourites,
                                onToggleFav = { favourites = CataloguePrefs.toggleFavourite(prefs, item.id) },
                                onClick = { handleItemClick(item) }
                            )
                        }
                    }
                    item { SectionHeader("Main Categories (1–10)") }
                    items(CatalogueMainCategory.entries, key = { it.name }) { main ->
                        val subCount = CostCatalogue.subcategoriesFor(main).size
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedMain = main
                                    selectedSub = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${main.number}. ${main.label}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text("$subCount subcategories", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                } else if (selectedSub == null) {
                    // Step 2: Subcategories of selected Main Category
                    val subs = CostCatalogue.subcategoriesFor(selectedMain!!)
                    item { SectionHeader("Subcategories") }
                    items(subs, key = { it.code }) { sub ->
                        val itemCount = CostCatalogue.itemsForSubcategory(selectedMain!!, sub.code).size
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSub = sub }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${sub.code} ${sub.label}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text("$itemCount items", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                } else {
                    // Step 3: Items in selected Subcategory
                    val subItems = CostCatalogue.itemsForSubcategory(selectedMain!!, selectedSub!!.code)
                    item { SectionHeader("Select Item (${subItems.size})") }
                    items(subItems, key = { it.id }) { item ->
                        CatalogueRow(
                            item = item,
                            subtitle = "${item.subcategoryCode} ${item.subcategory}",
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
            title = { Text(stringResource(R.string.catalogue_purpose_title, item.name)) },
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
                }) { Text(stringResource(R.string.costs_replacement_repair_2)) }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    pendingPurposeItem = null
                    CataloguePrefs.recordUse(prefs, item.id)
                    onSelect(CostCatalogue.resolvePurpose(item, TransactionPurpose.UPGRADE_ADDITION))
                }) { Text(stringResource(R.string.costs_additional_upgrade)) }
            }
        )
    }

    if (showCustomDialog) {
        CustomCatalogueItemDialog(
            initialName = query.trim(),
            initialMain = selectedMain,
            onDismiss = { showCustomDialog = false },
            onSave = { name, mainCat, subLabel, accClass ->
                val legacy = when (accClass) {
                    AccountingClassification.RUNNING_COST -> when (mainCat) {
                        CatalogueMainCategory.MAINTENANCE_SERVICING -> ExpenseCategory.SERVICE
                        CatalogueMainCategory.CLEANING_DETAILING -> ExpenseCategory.MAINTENANCE
                        CatalogueMainCategory.VEHICLE_SERVICES_EMERGENCY,
                        CatalogueMainCategory.BODY_GLASS_INTERIOR -> ExpenseCategory.REPAIR
                        CatalogueMainCategory.TOLL_PARKING_CHARGES -> ExpenseCategory.TOLL
                        else -> ExpenseCategory.SPARES
                    }
                    AccountingClassification.OWNERSHIP_COST -> when (mainCat) {
                        CatalogueMainCategory.DOCUMENTS_INSURANCE -> ExpenseCategory.INSURANCE
                        CatalogueMainCategory.ACCESSORIES_UPGRADES -> ExpenseCategory.ACCESSORIES
                        else -> ExpenseCategory.OTHER
                    }
                    AccountingClassification.INCOME_RECOVERY,
                    AccountingClassification.BREAKDOWN_ALTERNATE_TRANSPORT,
                    AccountingClassification.EXCLUDED_NON_VEHICLE -> ExpenseCategory.OTHER
                }
                val custom = CustomCatalogueItem(
                    id = "custom_${UUID.randomUUID()}",
                    name = name,
                    mainCategory = mainCat,
                    subcategory = subLabel.ifBlank { name },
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
    subtitle: String,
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
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.note.isNotBlank()) {
                    Text(item.note, style = MaterialTheme.typography.labelSmall, color = AmberAccent)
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
    AccountingClassification.BREAKDOWN_ALTERNATE_TRANSPORT -> AmberAccent
    AccountingClassification.EXCLUDED_NON_VEHICLE -> CoralRepair
}

@Composable
private fun CustomCatalogueItemDialog(
    initialName: String,
    initialMain: CatalogueMainCategory?,
    onDismiss: () -> Unit,
    onSave: (String, CatalogueMainCategory, String, AccountingClassification) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedMain by remember { mutableStateOf(initialMain) }
    var selectedSub by remember(selectedMain) {
        mutableStateOf(selectedMain?.let { CostCatalogue.subcategoriesFor(it).firstOrNull() })
    }
    var selectedClass by remember { mutableStateOf<AccountingClassification?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.costs_create_custom_cost_item)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.costs_item_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.costs_main_category_required), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CatalogueMainCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedMain == cat,
                            onClick = { selectedMain = cat },
                            label = { Text("${cat.number}. ${cat.label}") }
                        )
                    }
                }
                selectedMain?.let { main ->
                    val subs = CostCatalogue.subcategoriesFor(main)
                    Text(stringResource(R.string.costs_subcategory), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subs.forEach { sub ->
                            FilterChip(
                                selected = selectedSub?.code == sub.code,
                                onClick = { selectedSub = sub },
                                label = { Text("${sub.code} ${sub.label}") }
                            )
                        }
                    }
                }
                Text(stringResource(R.string.costs_accounting_classification_required), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(
                        AccountingClassification.RUNNING_COST,
                        AccountingClassification.OWNERSHIP_COST,
                        AccountingClassification.EXCLUDED_NON_VEHICLE
                    ).forEach { acc ->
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
                    onSave(cleanName, main, selectedSub?.label.orEmpty(), acc)
                }
            }) { Text(stringResource(R.string.costs_use_item)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
