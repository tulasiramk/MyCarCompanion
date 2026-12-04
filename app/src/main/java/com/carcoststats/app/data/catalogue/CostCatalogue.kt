package com.carcoststats.app.data.catalogue

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.trips.Trip

object CostCatalogue {
    val SUBCATEGORIES: List<CatalogueSubcategory> = listOf(
        CatalogueSubcategory(CatalogueMainCategory.MAINTENANCE_SERVICING, "1.1", "Engine & Mechanical Consumables"),
        CatalogueSubcategory(CatalogueMainCategory.MAINTENANCE_SERVICING, "1.2", "Preventive Maintenance & Periodic Service"),
        CatalogueSubcategory(CatalogueMainCategory.MECHANICAL_PARTS_REPAIRS, "2.1", "Engine & Engine-Related Spare Parts"),
        CatalogueSubcategory(CatalogueMainCategory.MECHANICAL_PARTS_REPAIRS, "2.2", "Cooling System Parts"),
        CatalogueSubcategory(CatalogueMainCategory.MECHANICAL_PARTS_REPAIRS, "2.3", "Air Intake, Fuel & Exhaust Parts"),
        CatalogueSubcategory(CatalogueMainCategory.MECHANICAL_PARTS_REPAIRS, "2.4", "Transmission & Clutch"),
        CatalogueSubcategory(CatalogueMainCategory.MECHANICAL_PARTS_REPAIRS, "2.5", "Suspension & Steering"),
        CatalogueSubcategory(CatalogueMainCategory.MECHANICAL_PARTS_REPAIRS, "2.6", "Braking System"),
        CatalogueSubcategory(CatalogueMainCategory.TYRES_WHEELS, "3.1", "Tyres, Wheels & Puncture Items"),
        CatalogueSubcategory(CatalogueMainCategory.ELECTRICAL_ELECTRONICS_AC, "4.1", "Battery & Electrical System"),
        CatalogueSubcategory(CatalogueMainCategory.ELECTRICAL_ELECTRONICS_AC, "4.2", "Lights & Visibility"),
        CatalogueSubcategory(CatalogueMainCategory.ELECTRICAL_ELECTRONICS_AC, "4.3", "Sensors, Electronics & Computer Modules"),
        CatalogueSubcategory(CatalogueMainCategory.ELECTRICAL_ELECTRONICS_AC, "4.4", "AC & Climate Control"),
        CatalogueSubcategory(CatalogueMainCategory.BODY_GLASS_INTERIOR, "5.1", "Body, Exterior & Interior Parts"),
        CatalogueSubcategory(CatalogueMainCategory.ACCESSORIES_UPGRADES, "6.1", "Functional & Safety Accessories"),
        CatalogueSubcategory(CatalogueMainCategory.ACCESSORIES_UPGRADES, "6.2", "Comfort & Convenience Accessories"),
        CatalogueSubcategory(CatalogueMainCategory.ACCESSORIES_UPGRADES, "6.3", "Appearance & Styling Accessories"),
        CatalogueSubcategory(CatalogueMainCategory.ACCESSORIES_UPGRADES, "6.4", "Small Accessories & Consumables"),
        CatalogueSubcategory(CatalogueMainCategory.CLEANING_DETAILING, "7.1", "Washing, Cleaning & Detailing"),
        CatalogueSubcategory(CatalogueMainCategory.VEHICLE_SERVICES_EMERGENCY, "8.1", "Repairs & Breakdown Services"),
        CatalogueSubcategory(CatalogueMainCategory.VEHICLE_SERVICES_EMERGENCY, "8.2", "Specialized Services"),
        CatalogueSubcategory(CatalogueMainCategory.VEHICLE_SERVICES_EMERGENCY, "8.3", "Roadside & Emergency"),
        CatalogueSubcategory(CatalogueMainCategory.DOCUMENTS_INSURANCE, "9.1", "Documents & Compliance"),
        CatalogueSubcategory(CatalogueMainCategory.DOCUMENTS_INSURANCE, "9.2", "Insurance & Protection"),
        CatalogueSubcategory(CatalogueMainCategory.DOCUMENTS_INSURANCE, "9.3", "FASTag & Account Services"),
        CatalogueSubcategory(CatalogueMainCategory.TOLL_PARKING_CHARGES, "10.1", "Toll Charges"),
        CatalogueSubcategory(CatalogueMainCategory.TOLL_PARKING_CHARGES, "10.2", "Parking Charges"),
        CatalogueSubcategory(CatalogueMainCategory.TOLL_PARKING_CHARGES, "10.3", "Ferry & Border Charges"),
        CatalogueSubcategory(CatalogueMainCategory.TOLL_PARKING_CHARGES, "10.4", "Vehicle Transport & Alternate Transport"),
        CatalogueSubcategory(CatalogueMainCategory.TOLL_PARKING_CHARGES, "10.5", "Trip-Related Vehicle Expenses")
    )

    val ITEMS: List<CostCatalogueItem> = (
        maintenanceAndMechanicalItems +
        tyresElectricalAndBodyItems +
        accessoriesCleaningAndServicesItems +
        documentsAndTravelItems
    )

    val MASTER_MANIFEST: Map<String, String> = masterCatalogueManifest

    private val byIdMap: Map<String, CostCatalogueItem> = ITEMS.associateBy { it.id }

    fun byId(id: String): CostCatalogueItem? = byIdMap[id]

    fun subcategoriesFor(mainCategory: CatalogueMainCategory): List<CatalogueSubcategory> =
        SUBCATEGORIES.filter { it.mainCategory == mainCategory }

    fun itemsForSubcategory(mainCategory: CatalogueMainCategory, subcategoryCode: String): List<CostCatalogueItem> =
        ITEMS.filter { it.mainCategory == mainCategory && it.subcategoryCode == subcategoryCode }

    fun itemsForCategory(mainCategory: CatalogueMainCategory): List<CostCatalogueItem> =
        ITEMS.filter { it.mainCategory == mainCategory }

    fun resolveListedName(name: String): CostCatalogueItem? =
        MASTER_MANIFEST[name]?.let { byIdMap[it] }

    fun search(
        query: String,
        mainCategory: CatalogueMainCategory? = null,
        subcategoryCode: String? = null
    ): List<CostCatalogueItem> {
        val base = ITEMS.filter {
            (mainCategory == null || it.mainCategory == mainCategory) &&
                (subcategoryCode == null || it.subcategoryCode == subcategoryCode)
        }
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return base
        return base.filter { item ->
            val haystack = buildString {
                append(item.name.lowercase()).append(' ')
                append(item.subcategory.lowercase()).append(' ')
                append(item.mainCategory.label.lowercase()).append(' ')
                item.aliases.forEach { append(it.lowercase()).append(' ') }
            }
            tokens.all { token -> haystack.contains(token) }
        }
    }

    fun resolvePurpose(item: CostCatalogueItem, purpose: TransactionPurpose): ResolvedCatalogueSelection {
        if (!item.requiresPurposePrompt || purpose == TransactionPurpose.DEFAULT) {
            return ResolvedCatalogueSelection(item, purpose, item.accountingClass, item.legacyCategory)
        }
        return when (purpose) {
            TransactionPurpose.REPLACEMENT_REPAIR -> ResolvedCatalogueSelection(
                item = item,
                purpose = purpose,
                accountingClass = AccountingClassification.RUNNING_COST,
                legacyCategory = if (item.legacyCategory == ExpenseCategory.ACCESSORIES) ExpenseCategory.SPARES else item.legacyCategory
            )
            TransactionPurpose.UPGRADE_ADDITION -> ResolvedCatalogueSelection(
                item = item,
                purpose = purpose,
                accountingClass = AccountingClassification.OWNERSHIP_COST,
                legacyCategory = ExpenseCategory.ACCESSORIES
            )
            TransactionPurpose.DEFAULT -> ResolvedCatalogueSelection(item, purpose, item.accountingClass, item.legacyCategory)
        }
    }
}
