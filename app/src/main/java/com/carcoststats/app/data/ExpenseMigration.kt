package com.carcoststats.app.data

/**
 * Non-destructive mapper that migrates legacy ExpenseLog records (and v1-v10 backups)
 * into the restructured 10-Main-Category Smart Cost Catalogue without altering IDs,
 * amounts, dates, odometers, vendors, notes, receipts, or insurance claims.
 */
object ExpenseMigration {

    const val UNMAPPED_LABEL = "Legacy / Unmapped"

    private val validMainLabels: Set<String> =
        CatalogueMainCategory.entries.map { it.label }.toSet()

    private val TITLE_TO_ITEM_ID: List<Pair<Regex, String>> = listOf(
        Regex("(?i)\\b(periodic service|1st free service|2nd free service|3rd free service|free service)\\b") to "periodic_service",
        Regex("(?i)\\b(general service)\\b") to "general_service",
        Regex("(?i)\\b(oil change)\\b") to "oil_change",
        Regex("(?i)\\b(engine oil)\\b") to "engine_oil",
        Regex("(?i)\\b(wheel alignment)\\b") to "wheel_alignment",
        Regex("(?i)\\b(wheel balancing)\\b") to "wheel_balancing",
        Regex("(?i)\\b(tyre rotation)\\b") to "tyre_rotation",
        Regex("(?i)\\b(puncture)\\b") to "puncture_repair",
        Regex("(?i)\\b(brake pad)\\b") to "brake_pads",
        Regex("(?i)\\b(brake service|brake servicing)\\b") to "brake_servicing",
        Regex("(?i)\\b(ac service|ac servicing)\\b") to "ac_service",
        Regex("(?i)\\b(ac gas)\\b") to "ac_gas_refill",
        Regex("(?i)\\b(air filter)\\b") to "air_filter",
        Regex("(?i)\\b(cabin filter|ac filter)\\b") to "cabin_air_filter",
        Regex("(?i)\\b(wiper)\\b") to "wiper_blade",
        Regex("(?i)\\b(windshield|windscreen)\\b") to "windshield",
        Regex("(?i)\\b(battery)\\b") to "battery_replacement",
        Regex("(?i)\\b(under\\s*body coat|underbody coat)\\b") to "underbody_coating",
        Regex("(?i)\\b(ceramic coat)\\b") to "ceramic_coating",
        Regex("(?i)\\b(ppf|paint protection film)\\b") to "paint_protection_film",
        Regex("(?i)\\b(car wash|foam wash|pressure wash)\\b") to "regular_car_wash",
        Regex("(?i)\\b(wash & polish|polishing)\\b") to "polishing",
        Regex("(?i)\\b(accident|accidental repair)\\b") to "accident_repair",
        Regex("(?i)\\b(dent|paint)\\b") to "dent_removal",
        Regex("(?i)\\b(clutch)\\b") to "clutch_repair",
        Regex("(?i)\\b(suspension)\\b") to "suspension_repair",
        Regex("(?i)\\b(dash\\s*cam)\\b") to "dash_cam",
        Regex("(?i)\\b(seat cover)\\b") to "seat_covers",
        Regex("(?i)\\b(floor mat|mats)\\b") to "floor_mats",
        Regex("(?i)\\b(mud\\s*flap|mudguard)\\b") to "mud_flaps",
        Regex("(?i)\\b(microfib(re|er))\\b") to "microfibre_cloth",
        Regex("(?i)\\b(air fresh(e)?ner|perfume)\\b") to "air_freshener",
        Regex("(?i)\\b(music system|infotainment|stereo)\\b") to "ambient_lighting",
        Regex("(?i)\\b(insurance)\\b") to "insurance_renewal",
        Regex("(?i)\\b(puc|pollution)\\b") to "puc_certificate",
        Regex("(?i)\\b(road tax)\\b") to "road_tax",
        Regex("(?i)\\b(fastag recharge|fastag topup|toll tag issuance)\\b") to "fastag_recharge",
        Regex("(?i)\\b(challan|fine)\\b") to "challan",
        Regex("(?i)\\b(ferry)\\b") to "ferry_charges",
        Regex("(?i)\\b(parking)\\b") to "public_parking",
        Regex("(?i)\\b(toll)\\b") to "highway_toll",
        Regex("(?i)\\b(tow|towing)\\b") to "towing"
    )

    fun needsMigration(log: ExpenseLog): Boolean {
        if (log.catalogueMainCategory == UNMAPPED_LABEL) return false
        if (log.catalogueMainCategory !in validMainLabels) return true
        if (log.catalogueItemId.isNotBlank() && CostCatalogue.byId(log.catalogueItemId) == null) return true
        return false
    }

    fun migrateLog(log: ExpenseLog): ExpenseLog {
        if (!needsMigration(log)) return log

        // 1. Direct ID match in new catalogue
        CostCatalogue.byId(log.catalogueItemId)?.let { item ->
            return applyItem(log, item)
        }

        // 2. Exact listed name or alias match in MASTER_MANIFEST
        CostCatalogue.resolveListedName(log.title.trim())?.let { item ->
            return applyItem(log, item)
        }

        // 3. Deterministic regex match on known historical titles
        val title = log.title.trim()
        for ((pattern, itemId) in TITLE_TO_ITEM_ID) {
            if (pattern.containsMatchIn(title)) {
                CostCatalogue.byId(itemId)?.let { item ->
                    return applyItem(log, item)
                }
            }
        }

        // 4. Category-level fallback where unambiguous; otherwise mark as Legacy / Unmapped
        val fallbackMain: String = when (log.category) {
            ExpenseCategory.SERVICE -> CatalogueMainCategory.MAINTENANCE_SERVICING.label
            ExpenseCategory.MAINTENANCE -> CatalogueMainCategory.MAINTENANCE_SERVICING.label
            ExpenseCategory.SPARES -> CatalogueMainCategory.MECHANICAL_PARTS_REPAIRS.label
            ExpenseCategory.REPAIR -> CatalogueMainCategory.VEHICLE_SERVICES_EMERGENCY.label
            ExpenseCategory.ACCESSORIES -> CatalogueMainCategory.ACCESSORIES_UPGRADES.label
            ExpenseCategory.INSURANCE -> CatalogueMainCategory.DOCUMENTS_INSURANCE.label
            ExpenseCategory.FINES -> CatalogueMainCategory.DOCUMENTS_INSURANCE.label
            ExpenseCategory.TOLL -> CatalogueMainCategory.TOLL_PARKING_CHARGES.label
            ExpenseCategory.PARKING -> CatalogueMainCategory.TOLL_PARKING_CHARGES.label
            ExpenseCategory.FOOD,
            ExpenseCategory.ACCOMMODATION,
            ExpenseCategory.OTHER -> UNMAPPED_LABEL
        }

        val preservedAcc = log.accountingClass.ifBlank {
            VehicleCostCalculator.classifyExpense(log).name
        }

        return log.copy(
            catalogueItemId = "",
            catalogueMainCategory = fallbackMain,
            catalogueSubcategory = if (fallbackMain == UNMAPPED_LABEL) UNMAPPED_LABEL else log.category.label,
            accountingClass = preservedAcc
        )
    }

    private fun applyItem(log: ExpenseLog, item: CostCatalogueItem): ExpenseLog {
        val purpose = runCatching {
            if (log.transactionPurpose.isNotBlank()) TransactionPurpose.valueOf(log.transactionPurpose)
            else TransactionPurpose.DEFAULT
        }.getOrDefault(TransactionPurpose.DEFAULT)
        val resolved = CostCatalogue.resolvePurpose(item, purpose)
        return log.copy(
            catalogueItemId = item.id,
            catalogueMainCategory = item.mainCategory.label,
            catalogueSubcategory = item.subcategory,
            accountingClass = resolved.accountingClass.name
        )
    }
}
