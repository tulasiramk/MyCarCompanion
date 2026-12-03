package com.carcoststats.app.data

/**
 * Pure logic behind the one-sheet "Smart Add" for costs: quick starting points, search-as-you-type
 * over the catalogue, and the final choice (title, category, classification) that is saved.
 * Kept free of Android classes so it can be unit-tested on the JVM.
 */

/** Label used for trip meals and stays: real spending, but not a vehicle cost, and never "needs review". */
const val TRIP_PERSONAL_LABEL = "Food & stay"

/** A one-tap starting point. [itemId] is a catalogue item; [fallback] is used when no catalogue item fits (food, stay). */
data class QuickEntryChip(val label: String, val itemId: String? = null, val fallback: ExpenseCategory? = null)

val QUICK_ENTRY_CHIPS: List<QuickEntryChip> = listOf(
    QuickEntryChip("Toll", "highway_toll"),
    QuickEntryChip("Parking", "public_parking"),
    QuickEntryChip("Service", "periodic_service"),
    QuickEntryChip("Oil change", "oil_change"),
    QuickEntryChip("Puncture", "puncture_repair"),
    QuickEntryChip("Insurance", "insurance_renewal"),
    QuickEntryChip("Challan", "challan"),
    QuickEntryChip("PUC", "puc_certificate"),
    QuickEntryChip("Food", fallback = ExpenseCategory.FOOD),
    QuickEntryChip("Stay", fallback = ExpenseCategory.ACCOMMODATION)
)

/** What the person picked, in the form the rest of the app saves. */
data class EntryChoice(
    val title: String,
    val category: ExpenseCategory,
    val item: CostCatalogueItem? = null,
    val purpose: TransactionPurpose = TransactionPurpose.DEFAULT,
    val accountingClass: String = "",
    /** True when the item can be either a repair or an upgrade and the person has not said which. */
    val needsPurpose: Boolean = false
) {
    val catalogueItemId: String get() = item?.id.orEmpty()
    val catalogueMainCategory: String get() = item?.mainCategory?.label.orEmpty()
    val catalogueSubcategory: String get() = item?.subcategory.orEmpty()
    val transactionPurpose: String get() = if (item == null) "" else purpose.name

    /** The same choice in the shape the full cost form expects; null for choices without a catalogue item. */
    val selection: ResolvedCatalogueSelection? get() = item?.let { CostCatalogue.resolvePurpose(it, purpose) }
}

/** A new cost ready to save. [tripId]: -1 = file under the automatic trip (if any), 0 = no trip, else that trip. */
data class NewExpense(
    val date: String,
    val odometerKm: Int,
    val category: ExpenseCategory,
    val title: String,
    val cost: Double,
    val vendor: String = "",
    val notes: String = "",
    val receiptUri: String = "",
    val insuranceClaim: Double = 0.0,
    val catalogueItemId: String = "",
    val catalogueMainCategory: String = "",
    val catalogueSubcategory: String = "",
    val accountingClass: String = "",
    val transactionPurpose: String = "",
    val insuranceEndDate: String = "",
    val tripId: Long = -1L
)

object EntrySuggest {

    /** Turns a quick-sheet choice into a saveable cost. Insurance gets a one-year cover end date, as the full form offers. */
    fun buildNewExpense(
        choice: EntryChoice,
        amount: Double,
        date: String,
        odometerKm: Int,
        vendor: String = "",
        tripId: Long = -1L
    ): NewExpense = NewExpense(
        date = date,
        odometerKm = odometerKm,
        category = choice.category,
        title = choice.title.trim().ifBlank { choice.category.label },
        cost = amount,
        vendor = vendor.trim(),
        catalogueItemId = choice.catalogueItemId,
        catalogueMainCategory = choice.catalogueMainCategory,
        catalogueSubcategory = choice.catalogueSubcategory,
        accountingClass = choice.accountingClass,
        transactionPurpose = choice.transactionPurpose,
        insuranceEndDate = if (choice.category == ExpenseCategory.INSURANCE) {
            runCatching { java.time.LocalDate.parse(date).plusYears(1).toString() }.getOrDefault("")
        } else "",
        tripId = tripId
    )

    /**
     * What typed text means when nothing was tapped: an exact catalogue name, else food / stay words,
     * else a plain "Other" entry with the typed title. Null when nothing was typed.
     */
    fun choiceForTyped(text: String, custom: List<CostCatalogueItem> = emptyList()): EntryChoice? {
        val typed = text.trim()
        if (typed.isEmpty()) return null
        suggest(typed, custom, limit = 3).firstOrNull { it.name.equals(typed, ignoreCase = true) }
            ?.let { return choiceFromItem(it) }
        fallbackForText(typed)?.let { return fallbackChoice(it, typed) }
        return EntryChoice(title = typed, category = ExpenseCategory.OTHER)
    }

    /** Starts from a catalogue item. Repair-or-upgrade items start as a repair (running cost) and flag [EntryChoice.needsPurpose]. */
    fun choiceFromItem(item: CostCatalogueItem, purpose: TransactionPurpose = TransactionPurpose.DEFAULT): EntryChoice {
        val effective = if (item.requiresPurposePrompt && purpose == TransactionPurpose.DEFAULT) TransactionPurpose.REPLACEMENT_REPAIR else purpose
        val resolved = CostCatalogue.resolvePurpose(item, effective)
        return EntryChoice(
            title = item.name,
            category = resolved.legacyCategory,
            item = item,
            purpose = effective,
            accountingClass = resolved.accountingClass.name,
            needsPurpose = item.requiresPurposePrompt
        )
    }

    /** A choice already resolved elsewhere (the full catalogue browser). */
    fun choiceFromSelection(sel: ResolvedCatalogueSelection): EntryChoice = EntryChoice(
        title = sel.item.name,
        category = sel.legacyCategory,
        item = sel.item,
        purpose = sel.purpose,
        accountingClass = sel.accountingClass.name,
        needsPurpose = sel.item.requiresPurposePrompt
    )

    /** Food and stays have no catalogue item; they are saved by category and are not a vehicle cost. */
    fun fallbackChoice(category: ExpenseCategory, title: String = category.label): EntryChoice = EntryChoice(
        title = title,
        category = category,
        accountingClass = when (category) {
            ExpenseCategory.FOOD, ExpenseCategory.ACCOMMODATION -> AccountingClassification.EXCLUDED_NON_VEHICLE.name
            else -> ""
        }
    )

    fun choiceFromChip(chip: QuickEntryChip): EntryChoice? {
        chip.itemId?.let { id -> return CostCatalogue.byId(id)?.let { choiceFromItem(it) } }
        return chip.fallback?.let { fallbackChoice(it, chip.label) }
    }

    /**
     * Catalogue items that match what was typed, best first: exact name, then names that start with it,
     * then alias matches, then anything that merely contains it. [custom] are the person's own items.
     */
    fun suggest(query: String, custom: List<CostCatalogueItem> = emptyList(), limit: Int = 6): List<CostCatalogueItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val customMatches = custom.filter { item ->
            val hay = "${item.name} ${item.subcategory} ${item.mainCategory.label}".lowercase()
            tokens.all { hay.contains(it) }
        }
        fun rank(item: CostCatalogueItem): Int {
            val name = item.name.lowercase()
            return when {
                name == q -> 0
                name.startsWith(q) -> 1
                item.aliases.any { it.lowercase() == q } -> 2
                item.aliases.any { it.lowercase().startsWith(q) } -> 3
                name.contains(q) -> 4
                else -> 5
            }
        }
        return (CostCatalogue.search(q) + customMatches)
            .distinctBy { it.id }
            .sortedWith(compareBy<CostCatalogueItem> { rank(it) }.thenBy { it.name.length })
            .take(limit)
    }

    /** Food and stay words typed with no catalogue match still land in the right place. */
    fun fallbackForText(text: String): ExpenseCategory? {
        val t = text.trim().lowercase()
        if (t.isEmpty()) return null
        return when {
            Regex("\\b(food|meal|lunch|dinner|breakfast|snack|tea|coffee|restaurant|dhaba)\\b").containsMatchIn(t) -> ExpenseCategory.FOOD
            Regex("\\b(hotel|stay|lodge|resort|homestay|room|accommodation)\\b").containsMatchIn(t) -> ExpenseCategory.ACCOMMODATION
            else -> null
        }
    }
}

/**
 * The group an expense is listed under in Costs. Meals and stays are not "needs review";
 * entries with no category at all are.
 */
fun expenseGroupLabel(log: ExpenseLog): String {
    val main = log.catalogueMainCategory
    val unmapped = main.isBlank() || main == ExpenseMigration.UNMAPPED_LABEL
    return when {
        !unmapped -> main
        log.category == ExpenseCategory.FOOD || log.category == ExpenseCategory.ACCOMMODATION -> TRIP_PERSONAL_LABEL
        else -> ExpenseMigration.UNMAPPED_LABEL
    }
}

/**
 * The insurance end date to offer when editing an insurance entry. Only the newest policy matches the vehicle's
 * current due date; an older entry starts one year after its own start date instead.
 */
fun insuranceEndDateForEdit(
    entryDate: String,
    isNewestInsurance: Boolean,
    vehicleDueDate: String
): String {
    if (isNewestInsurance && vehicleDueDate.isNotBlank()) return vehicleDueDate
    return runCatching { java.time.LocalDate.parse(entryDate).plusYears(1).toString() }.getOrDefault("")
}
