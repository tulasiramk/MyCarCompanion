package com.carcoststats.app.data.db

import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.catalogue.CatalogueMainCategory
import com.carcoststats.app.data.catalogue.CostCatalogue
import com.carcoststats.app.data.catalogue.CostCatalogueItem
import com.carcoststats.app.data.catalogue.TransactionPurpose
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.domain.costs.VehicleCostCalculator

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
        Regex("(?i)\\b(fastag issuance|toll tag issuance)\\b") to "fastag_issuance_fee",
        Regex("(?i)\\b(fastag replacement)\\b") to "fastag_replacement",
        Regex("(?i)\\b(fastag activation)\\b") to "fastag_activation_fee",
        Regex("(?i)\\b(fastag annual)\\b") to "fastag_annual_fee",
        Regex("(?i)\\b(fastag service fee)\\b") to "fastag_service_fee",
        Regex("(?i)\\b(fastag administrative)\\b") to "fastag_administrative_fee",
        Regex("(?i)\\b(fastag wallet top-up|fastag topup)\\b") to "fastag_wallet_top_up",
        Regex("(?i)\\b(fastag security deposit)\\b") to "fastag_security_deposit",
        Regex("(?i)\\b(fastag wallet refund)\\b") to "fastag_wallet_refund",
        Regex("(?i)\\b(fastag wallet balance)\\b") to "fastag_wallet_balance_adjustment",
        Regex("(?i)\\b(fastag recharge)\\b") to "fastag_recharge",
        Regex("(?i)\\b(challan|fine)\\b") to "challan",
        Regex("(?i)\\b(highway parking)\\b") to "highway_parking",
        Regex("(?i)\\b(valet parking)\\b") to "valet_parking",
        Regex("(?i)\\b(airport parking)\\b") to "airport_parking",
        Regex("(?i)\\b(hotel parking)\\b") to "hotel_parking",
        Regex("(?i)\\b(overnight parking)\\b") to "overnight_parking",
        Regex("(?i)\\b(railway station parking)\\b") to "railway_station_parking",
        Regex("(?i)\\b(mall parking)\\b") to "mall_parking",
        Regex("(?i)\\b(private parking)\\b") to "private_parking",
        Regex("(?i)\\b(fastag toll|fastag deduction)\\b") to "fastag_toll_deduction",
        Regex("(?i)\\b(expressway toll)\\b") to "expressway_toll",
        Regex("(?i)\\b(bridge toll)\\b") to "bridge_toll",
        Regex("(?i)\\b(tunnel toll)\\b") to "tunnel_toll",
        Regex("(?i)\\b(state border fee|border fee)\\b") to "state_border_fee",
        Regex("(?i)\\b(entry fee)\\b") to "entry_fee",
        Regex("(?i)\\b(road permit)\\b") to "road_permit_fee",
        Regex("(?i)\\b(congestion charge)\\b") to "congestion_charge",
        Regex("(?i)\\b(vehicle ferry)\\b") to "vehicle_ferry_charges",
        Regex("(?i)\\b(ferry)\\b") to "ferry_charges",
        Regex("(?i)\\b(car transport by trailer)\\b") to "car_transport_by_trailer",
        Regex("(?i)\\b(car transport by truck|car transport)\\b") to "car_transport_by_truck",
        Regex("(?i)\\b(vehicle carrier)\\b") to "vehicle_carrier_charges",
        Regex("(?i)\\b(transportation by train|car by train)\\b") to "vehicle_transportation_by_train",
        Regex("(?i)\\b(breakdown taxi|alternate transport|cab during breakdown)\\b") to "taxi_alternate_transport_breakdown",
        Regex("(?i)\\b(trip cleaning)\\b") to "trip_cleaning",
        Regex("(?i)\\b(trip inspection)\\b") to "trip_inspection",
        Regex("(?i)\\b(trip preparation)\\b") to "trip_preparation",
        Regex("(?i)\\b(trip repair)\\b") to "trip_repair",
        Regex("(?i)\\b(trip consumables)\\b") to "trip_consumables",
        Regex("(?i)\\b(carpool)\\b") to "carpooling_related_vehicle_expense",
        Regex("(?i)\\b(parking)\\b") to "public_parking",
        Regex("(?i)\\b(toll)\\b") to "highway_toll",
        Regex("(?i)\\b(tow|towing)\\b") to "towing"
    )

    fun needsMigration(log: ExpenseLog): Boolean {
        if (log.catalogueMainCategory == UNMAPPED_LABEL) return false
        if (log.catalogueMainCategory !in validMainLabels) return true
        if (log.catalogueItemId.isNotBlank()) {
            val item = CostCatalogue.byId(log.catalogueItemId) ?: return true
            if (item.subcategory != log.catalogueSubcategory) return true
        }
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

        // 3. Keep non-vehicle driver/rental expenses out of Running Cost
        val title = log.title.trim()
        if (Regex("(?i)\\b(driver food|driver accommodation|driver allowance|vehicle rental)\\b").containsMatchIn(title)) {
            return log.copy(
                catalogueItemId = "",
                catalogueMainCategory = UNMAPPED_LABEL,
                catalogueSubcategory = UNMAPPED_LABEL,
                accountingClass = AccountingClassification.EXCLUDED_NON_VEHICLE.name
            )
        }

        // 4. Deterministic regex match on known historical titles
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
