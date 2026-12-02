package com.carcoststats.app.data

/**
 * Level 3 accounting classification for every vehicle-related transaction.
 */
enum class AccountingClassification(val label: String, val shortLabel: String) {
    RUNNING_COST("Running Cost", "Running"),
    OWNERSHIP_COST("Ownership Cost", "Ownership"),
    INCOME_RECOVERY("Income / Recovery", "Income"),
    EXCLUDED_NON_VEHICLE("Excluded / Non-vehicle Expense", "Excluded")
}

/**
 * Purpose disambiguation for items that can be either a replacement/repair of existing equipment
 * (Running Cost) or an additional upgrade (Ownership Cost).
 */
enum class TransactionPurpose(val label: String) {
    DEFAULT("Standard"),
    REPLACEMENT_REPAIR("Replacement / Repair"),
    UPGRADE_ADDITION("Additional Upgrade")
}

/**
 * Level 1 main categories (A-U) in the Smart Cost Catalogue.
 */
enum class CatalogueMainCategory(val code: String, val label: String) {
    FUEL_ENERGY("A", "Fuel and Energy"),
    ENGINE_LUBRICANTS("B", "Engine and Lubricants"),
    COOLING_SYSTEM("C", "Cooling System"),
    TRANSMISSION_CLUTCH("D", "Transmission and Clutch"),
    BRAKES("E", "Brakes"),
    SUSPENSION_STEERING("F", "Suspension and Steering"),
    TYRES_WHEELS("G", "Tyres and Wheels"),
    BATTERY_ELECTRICAL("H", "Battery and Electrical"),
    LIGHTS_VISIBILITY("I", "Lights and Visibility"),
    AC_CLIMATE("J", "AC and Climate Control"),
    BODY_EXTERIOR("K", "Body and Exterior Repairs"),
    INTERIOR_REPAIRS("L", "Interior Repairs"),
    ROUTINE_MAINTENANCE("M", "Routine Maintenance and Services"),
    ACCESSORIES_UPGRADES("N", "Accessories and Upgrades"),
    WASHING_DETAILING("O", "Washing and Detailing"),
    DOCUMENTS_COMPLIANCE("P", "Documents and Compliance"),
    INSURANCE_PROTECTION("Q", "Insurance and Protection"),
    TRIP_EXPENSES("R", "Trip Expenses"),
    REPAIRS_LABOUR("S", "Repairs and Labour"),
    OWNERSHIP_FINANCE("T", "Ownership and Finance"),
    INCOME_RECOVERIES("U", "Income and Recoveries")
}

data class CostCatalogueItem(
    val id: String,
    val name: String,
    val mainCategory: CatalogueMainCategory,
    val subcategory: String,
    val accountingClass: AccountingClassification,
    val legacyCategory: ExpenseCategory,
    val aliases: List<String> = emptyList(),
    val requiresPurposePrompt: Boolean = false,
    val note: String = ""
)

data class ResolvedCatalogueSelection(
    val item: CostCatalogueItem,
    val purpose: TransactionPurpose,
    val accountingClass: AccountingClassification,
    val legacyCategory: ExpenseCategory
)

/**
 * Single offline catalogue & 3-level classification registry (21 main categories A-U).
 * Every item has a deterministic Main Category, Subcategory, and Accounting Classification.
 */
object CostCatalogue {

    private fun item(
        id: String,
        name: String,
        main: CatalogueMainCategory,
        acc: AccountingClassification,
        legacy: ExpenseCategory,
        aliases: List<String> = emptyList(),
        requiresPurpose: Boolean = false,
        note: String = ""
    ) = CostCatalogueItem(
        id = id,
        name = name,
        mainCategory = main,
        subcategory = name,
        accountingClass = acc,
        legacyCategory = legacy,
        aliases = aliases,
        requiresPurposePrompt = requiresPurpose,
        note = note
    )

    val ITEMS: List<CostCatalogueItem> = listOf(
        // A. Fuel and Energy (Running Cost)
        item("fuel_petrol", "Petrol", CatalogueMainCategory.FUEL_ENERGY, AccountingClassification.RUNNING_COST, ExpenseCategory.OTHER, listOf("gasoline", "ms", "xp95")),
        item("fuel_diesel", "Diesel", CatalogueMainCategory.FUEL_ENERGY, AccountingClassification.RUNNING_COST, ExpenseCategory.OTHER, listOf("hsd")),
        item("fuel_cng", "CNG", CatalogueMainCategory.FUEL_ENERGY, AccountingClassification.RUNNING_COST, ExpenseCategory.OTHER, listOf("compressed natural gas")),
        item("fuel_lpg", "LPG", CatalogueMainCategory.FUEL_ENERGY, AccountingClassification.RUNNING_COST, ExpenseCategory.OTHER, listOf("autogas")),
        item("fuel_ev", "EV charging", CatalogueMainCategory.FUEL_ENERGY, AccountingClassification.RUNNING_COST, ExpenseCategory.OTHER, listOf("electric", "kwh", "fast charger", "dc charging")),
        item("fuel_adblue", "AdBlue/DEF", CatalogueMainCategory.FUEL_ENERGY, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("adblue", "def", "diesel exhaust fluid", "urea")),
        item("fuel_additives", "Fuel additives", CatalogueMainCategory.FUEL_ENERGY, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("injector cleaner", "octane booster", "system g")),

        // B. Engine and Lubricants (Running Cost)
        item("eng_oil", "Engine oil", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE, listOf("motor oil", "synthetic oil", "5w30", "0w20", "lube")),
        item("eng_oil_filter", "Oil filter", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("lube filter")),
        item("eng_air_filter", "Air filter", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("intake filter")),
        item("eng_fuel_filter", "Fuel filter", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("diesel filter", "petrol filter")),
        item("eng_cabin_filter", "Cabin filter", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("ac filter", "pollen filter", "hepa")),
        item("eng_spark_plugs", "Spark plugs", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("ignition plug", "iridium")),
        item("eng_glow_plugs", "Glow plugs", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("heater plug")),
        item("eng_coolant", "Engine coolant", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("antifreeze")),
        item("eng_flush", "Engine flush", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("decarbonising")),
        item("eng_timing_belt", "Timing belt", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("cam belt", "drive belt")),
        item("eng_timing_chain", "Timing chain", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("eng_gaskets", "Gaskets", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("head gasket", "valve cover gasket")),
        item("eng_seals", "Seals", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("oil seal", "crank seal")),
        item("eng_mounts", "Engine mounts", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("motor mount")),
        item("eng_overhaul", "Engine overhaul", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("engine rebuild")),
        item("eng_replacement", "Engine replacement", CatalogueMainCategory.ENGINE_LUBRICANTS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("engine swap")),

        // C. Cooling System (Running Cost)
        item("cool_radiator", "Radiator", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("cool_hose", "Radiator hose", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("coolant pipe")),
        item("cool_reservoir", "Coolant reservoir", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("expansion tank")),
        item("cool_thermostat", "Thermostat", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("thermostat valve")),
        item("cool_cap", "Radiator cap", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("cool_water_pump", "Water pump", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("coolant pump")),
        item("cool_fan", "Cooling fan", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("radiator fan")),
        item("cool_fan_motor", "Fan motor", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("cool_replacement", "Coolant replacement", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("coolant flush")),
        item("cool_cleaning", "Radiator cleaning", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("radiator flush")),
        item("cool_repair", "Cooling system repair", CatalogueMainCategory.COOLING_SYSTEM, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("overheating repair")),

        // D. Transmission and Clutch (Running Cost)
        item("tr_clutch_plate", "Clutch plate", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("clutch disc", "clutch kit")),
        item("tr_pressure_plate", "Pressure plate", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("tr_release_bearing", "Release bearing", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("throwout bearing", "csc")),
        item("tr_clutch_cable", "Clutch cable", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("tr_clutch_fluid", "Clutch fluid", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("tr_gearbox_oil", "Gearbox oil", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("atf", "transmission fluid", "cvt oil", "dsg oil", "mtf")),
        item("tr_filter", "Transmission filter", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("atf filter", "dsg filter")),
        item("tr_mount", "Gearbox mount", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("transmission mount")),
        item("tr_repair", "Gearbox repair", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("transmission repair")),
        item("tr_replacement", "Transmission replacement", CatalogueMainCategory.TRANSMISSION_CLUTCH, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("gearbox replacement")),

        // E. Brakes (Running Cost)
        item("brk_pads", "Brake pads", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("front pads", "rear pads")),
        item("brk_shoes", "Brake shoes", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("rear brake shoe")),
        item("brk_discs", "Brake discs", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("rotors", "brake rotor")),
        item("brk_drums", "Brake drums", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("brk_calipers", "Brake calipers", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("brk_fluid", "Brake fluid", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("dot4", "dot3")),
        item("brk_hoses", "Brake hoses", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("brake line")),
        item("brk_master_cyl", "Master cylinder", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("brake master")),
        item("brk_abs", "ABS repair", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("abs sensor", "abs module")),
        item("brk_servicing", "Brake servicing", CatalogueMainCategory.BRAKES, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE, listOf("brake cleaning", "caliper greasing")),

        // F. Suspension and Steering (Running Cost)
        item("susp_shocks", "Shock absorbers", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("shocker", "dampers")),
        item("susp_struts", "Struts", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("strut mount")),
        item("susp_springs", "Springs", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("coil spring")),
        item("susp_control_arms", "Control arms", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("lower arm", "wishbone")),
        item("susp_ball_joints", "Ball joints", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES),
        item("susp_tie_rods", "Tie rods", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("tie rod end")),
        item("susp_steering_rack", "Steering rack", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("eps rack")),
        item("susp_steering_pump", "Steering pump", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("power steering pump")),
        item("susp_wheel_bearings", "Wheel bearings", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("hub bearing")),
        item("susp_stab_links", "Stabiliser links", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("link rod", "sway bar link")),
        item("susp_bushes", "Suspension bushes", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("bushings")),
        item("susp_alignment", "Wheel alignment", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("camber", "toe")),
        item("susp_repair", "Suspension repair", CatalogueMainCategory.SUSPENSION_STEERING, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("suspension overhaul")),

        // G. Tyres and Wheels (Running Cost)
        item("tyre_purchase", "Tyre purchase", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("new tyre", "tire")),
        item("tyre_replacement", "Tyre replacement", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("tire change")),
        item("tyre_puncture", "Puncture repair", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("tubeless plug", "mushroom patch")),
        item("tyre_balancing", "Wheel balancing", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("wb", "wheel weights")),
        item("tyre_alignment", "Wheel alignment (Tyres)", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("wa", "4 wheel alignment")),
        item("tyre_rotation", "Tyre rotation", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("tire rotation")),
        item("tyre_rim", "Wheel rim replacement", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("steel rim", "alloy rim")),
        item("tyre_alloy_repair", "Alloy wheel repair", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("rim straightening")),
        item("tyre_spare", "Spare tyre replacement", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("stepney")),
        item("tyre_nuts", "Wheel nuts", CatalogueMainCategory.TYRES_WHEELS, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("lug nuts", "wheel studs")),

        // H. Battery and Electrical (Running Cost)
        item("elec_battery_rep", "Battery replacement", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("amaron", "exide", "12v battery", "oem battery")),
        item("elec_battery_chg", "Battery charging", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("jump start")),
        item("elec_alternator", "Alternator repair/replacement", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("charging coil")),
        item("elec_starter", "Starter motor repair/replacement", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("self motor")),
        item("elec_wiring", "Wiring repair", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("harness", "rat bite")),
        item("elec_fuse", "Fuse and relay replacement", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("fuse box")),
        item("elec_sensor", "Sensor repair/replacement", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("o2 sensor", "crank sensor", "tpms sensor")),
        item("elec_ecu", "ECU repair", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("ecm", "bcm")),
        item("elec_diag", "Electrical diagnosis", CatalogueMainCategory.BATTERY_ELECTRICAL, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("obd scan", "fault scan")),

        // I. Lights and Visibility (Running Cost when replacing/repairing existing equipment)
        item("vis_headlamp", "Headlamp replacement", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("headlight"), requiresPurpose = true),
        item("vis_taillamp", "Tail lamp replacement", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("taillight", "brake light")),
        item("vis_foglamp", "Fog lamp replacement", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("fog light"), requiresPurpose = true),
        item("vis_indicator", "Indicator replacement", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("turn signal", "blinker")),
        item("vis_bulbs", "Bulbs", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("halogen", "led bulb", "h4", "h7")),
        item("vis_wiper", "Wiper blades", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("windscreen wiper")),
        item("vis_washer", "Washer fluid", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("windshield fluid")),
        item("vis_windshield", "Windshield repair/replacement", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("windscreen", "front glass")),
        item("vis_rearglass", "Rear glass repair/replacement", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("back glass", "defogger glass")),
        item("vis_mirror", "Mirror replacement", CatalogueMainCategory.LIGHTS_VISIBILITY, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("orvm", "side mirror", "irvm")),

        // J. AC and Climate Control (Running Cost)
        item("ac_gas", "AC gas refill", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("refrigerant", "r134a", "r1234yf")),
        item("ac_service", "AC servicing", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE, listOf("ac clean", "cooling coil clean")),
        item("ac_compressor", "AC compressor repair/replacement", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("ac_condenser", "Condenser", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("ac condenser")),
        item("ac_evaporator", "Evaporator", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("cooling coil")),
        item("ac_blower", "Blower motor", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("ac fan")),
        item("ac_cabin_filter", "Cabin filter (AC)", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("ac filter")),
        item("ac_leak", "AC leak repair", CatalogueMainCategory.AC_CLIMATE, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("ac pipe", "o ring")),

        // K. Body and Exterior Repairs (Running Cost)
        item("body_bumper", "Bumper repair/replacement", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("front bumper", "rear bumper")),
        item("body_fender", "Fender repair", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("body_bonnet", "Bonnet repair", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("hood repair")),
        item("body_door", "Door repair", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("door panel")),
        item("body_dent", "Dent removal", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("pdr", "denting")),
        item("body_accident", "Accident repair", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("collision repair", "insurance repair")),
        item("body_painting", "Painting", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("touch up", "repaint")),
        item("body_rust", "Rust treatment", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("anti rust", "underbody coating")),
        item("body_bodywork", "Bodywork", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("tinkering")),
        item("body_windshield", "Windshield repair", CatalogueMainCategory.BODY_EXTERIOR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("crack repair")),

        // L. Interior Repairs (Running Cost when restoring/maintaining existing equipment)
        item("int_seat_repair", "Seat repair", CatalogueMainCategory.INTERIOR_REPAIRS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("seat frame", "recliner")),
        item("int_upholstery", "Upholstery repair", CatalogueMainCategory.INTERIOR_REPAIRS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("seat fabric"), requiresPurpose = true),
        item("int_dashboard", "Dashboard repair", CatalogueMainCategory.INTERIOR_REPAIRS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("int_carpet", "Floor carpet replacement", CatalogueMainCategory.INTERIOR_REPAIRS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, requiresPurpose = true),
        item("int_door_trim", "Door trim repair", CatalogueMainCategory.INTERIOR_REPAIRS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("door pad")),
        item("int_roof_lining", "Roof lining repair", CatalogueMainCategory.INTERIOR_REPAIRS, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("headliner")),
        item("int_cleaning", "Interior cleaning (Repair)", CatalogueMainCategory.INTERIOR_REPAIRS, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("deep clean")),

        // M. Routine Maintenance and Services (Running Cost)
        item("mnt_periodic", "Periodic service", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE, listOf("10k service", "20k service", "pms")),
        item("mnt_general", "General service", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE, listOf("annual service")),
        item("mnt_oil_labour", "Oil change labour", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE),
        item("mnt_filter_labour", "Filter replacement labour", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE),
        item("mnt_ac_service", "AC service", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE),
        item("mnt_brake_service", "Brake service", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE),
        item("mnt_battery_check", "Battery check", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("mnt_tyre_inspect", "Tyre inspection", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("mnt_vehicle_inspect", "Vehicle inspection", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("pdi", "checkup")),
        item("mnt_preventive", "Preventive maintenance", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("mnt_wa_wb_labour", "Wheel alignment and balancing labour", CatalogueMainCategory.ROUTINE_MAINTENANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("wa wb")),

        // N. Accessories and Upgrades (Ownership Cost; items that could be replacement ask user)
        item("acc_dashcam", "Dash cam", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("dashcam", "dvr"), requiresPurpose = true),
        item("acc_reverse_cam", "Reverse camera (additional installation)", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("rear camera", "backup camera"), requiresPurpose = true),
        item("acc_parking_sensors", "Parking sensors (additional installation)", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("reverse sensors"), requiresPurpose = true),
        item("acc_infotainment", "Infotainment system upgrade", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("android auto", "carplay", "stereo", "head unit"), requiresPurpose = true),
        item("acc_speakers", "Additional speakers", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("subwoofer", "tweeters", "audio"), requiresPurpose = true),
        item("acc_gps", "GPS device", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("gps tracker")),
        item("acc_phone_holder", "Phone holder", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("mobile mount")),
        item("acc_charger", "Mobile charger", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("usb charger", "car charger")),
        item("acc_seat_covers", "Seat covers", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("leatherette covers"), requiresPurpose = true),
        item("acc_floor_mats", "Additional floor mats", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("7d mats", "3d mats", "gfx mats"), requiresPurpose = true),
        item("acc_boot_mat", "Boot mat", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("trunk mat")),
        item("acc_mud_flaps", "Mud flaps", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("mudguards"), requiresPurpose = true),
        item("acc_roof_carrier", "Roof carrier", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("roof rack", "luggage carrier")),
        item("acc_side_steps", "Side steps", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("foot step")),
        item("acc_ambient", "Ambient lighting", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("interior lights")),
        item("acc_extra_fog", "Additional fog lamps", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("aux lights", "projector fog"), requiresPurpose = true),
        item("acc_safety", "Additional safety accessories", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("tpms", "fire extinguisher", "air inflator")),
        item("acc_sunshade", "Sunshade", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("window blinds", "sun film")),
        item("acc_storage", "Additional storage accessories", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("organiser", "armrest")),
        item("acc_other", "Other vehicle upgrades", CatalogueMainCategory.ACCESSORIES_UPGRADES, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("alloy upgrade", "horn upgrade")),

        // O. Washing and Detailing
        item("wash_regular", "Regular wash", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("car wash")),
        item("wash_pressure", "Pressure wash", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("wash_foam", "Foam wash", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("wash_interior", "Interior cleaning", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("wash_vacuum", "Vacuuming", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("wash_polish", "Polishing", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE, listOf("rubbing polish")),
        item("wash_wax", "Waxing", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("wash_ceramic", "Ceramic coating", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("nano coating", "graphene coating")),
        item("wash_ppf", "Paint protection film", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.ACCESSORIES, listOf("ppf")),
        item("wash_underbody", "Underbody wash", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),
        item("wash_engine_bay", "Engine bay cleaning", CatalogueMainCategory.WASHING_DETAILING, AccountingClassification.RUNNING_COST, ExpenseCategory.MAINTENANCE),

        // P. Documents and Compliance
        item("doc_ins_renewal", "Insurance renewal", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.INSURANCE, listOf("policy renewal")),
        item("doc_ins_tp", "Third-party insurance", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.INSURANCE, listOf("tp insurance")),
        item("doc_ins_comp", "Comprehensive insurance", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.INSURANCE, listOf("od insurance", "bumper to bumper")),
        item("doc_road_tax", "Road tax", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("rto tax", "life tax")),
        item("doc_registration", "Registration", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("rc", "rto fee", "smart card")),
        item("doc_permit", "Permit", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("national permit", "state permit")),
        item("doc_fitness", "Fitness certificate", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("fc")),
        item("doc_puc", "PUC", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("pollution certificate", "emission test")),
        item("doc_fastag_topup", "FASTag recharge", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.EXCLUDED_NON_VEHICLE, ExpenseCategory.OTHER, listOf("fastag topup", "wallet recharge"), note = "Wallet top-up: excluded from expenses to avoid double-counting actual toll deductions."),
        item("doc_challan", "Challan/fine", CatalogueMainCategory.DOCUMENTS_COMPLIANCE, AccountingClassification.RUNNING_COST, ExpenseCategory.FINES, listOf("traffic fine", "echallan", "speeding ticket")),

        // Q. Insurance and Protection
        item("ins_comprehensive", "Comprehensive insurance (Protection)", CatalogueMainCategory.INSURANCE_PROTECTION, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.INSURANCE),
        item("ins_third_party", "Third-party insurance (Protection)", CatalogueMainCategory.INSURANCE_PROTECTION, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.INSURANCE),
        item("ins_zero_dep", "Zero-depreciation add-on", CatalogueMainCategory.INSURANCE_PROTECTION, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.INSURANCE, listOf("nil dep", "rti", "engine protect")),
        item("ins_rsa", "Roadside assistance cover", CatalogueMainCategory.INSURANCE_PROTECTION, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.INSURANCE, listOf("rsa plan")),
        item("ins_deductible", "Insurance deductible", CatalogueMainCategory.INSURANCE_PROTECTION, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("compulsory excess", "file charge")),
        item("ins_claim_charges", "Claim processing charges", CatalogueMainCategory.INSURANCE_PROTECTION, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("surveyor fee", "salvage")),

        // R. Trip Expenses
        item("trip_toll", "Toll", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.RUNNING_COST, ExpenseCategory.TOLL, listOf("fastag toll", "highway toll", "nhai")),
        item("trip_parking", "Parking", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.RUNNING_COST, ExpenseCategory.PARKING, listOf("valet", "mall parking", "airport parking")),
        item("trip_fuel", "Fuel (Trip)", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.RUNNING_COST, ExpenseCategory.OTHER, listOf("enroute fuel")),
        item("trip_food", "Food during trip", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.EXCLUDED_NON_VEHICLE, ExpenseCategory.FOOD, listOf("meals", "snacks", "tea"), note = "Personal/trip expense: excluded from vehicle Running Cost & TCO."),
        item("trip_accomm", "Accommodation", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.EXCLUDED_NON_VEHICLE, ExpenseCategory.ACCOMMODATION, listOf("hotel", "stay", "lodge"), note = "Personal/trip expense: excluded from vehicle Running Cost & TCO."),
        item("trip_rsa", "Roadside assistance", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("emergency rsa")),
        item("trip_emergency", "Emergency vehicle purchases", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.RUNNING_COST, ExpenseCategory.SPARES, listOf("tow rope", "emergency coolant")),
        item("trip_other", "Other travel expenses", CatalogueMainCategory.TRIP_EXPENSES, AccountingClassification.EXCLUDED_NON_VEHICLE, ExpenseCategory.OTHER, listOf("entry ticket", "boating"), note = "Personal/trip expense: excluded from vehicle Running Cost & TCO."),

        // S. Repairs and Labour (Running Cost)
        item("lab_general", "General labour", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.SERVICE, listOf("workshop labour")),
        item("lab_mechanical", "Mechanical labour", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("lab_electrical", "Electrical labour", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("lab_engine", "Engine labour", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("lab_bodywork", "Bodywork labour", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("lab_accident", "Accident repair labour", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),
        item("lab_roadside", "Roadside repair", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("mechanic callout")),
        item("lab_towing", "Towing", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR, listOf("flatbed", "tow truck")),
        item("lab_breakdown", "Breakdown assistance", CatalogueMainCategory.REPAIRS_LABOUR, AccountingClassification.RUNNING_COST, ExpenseCategory.REPAIR),

        // T. Ownership and Finance (Ownership Cost)
        item("own_loan_interest", "Loan interest", CatalogueMainCategory.OWNERSHIP_FINANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("emi interest", "finance interest")),
        item("own_loan_proc", "Loan processing fees", CatalogueMainCategory.OWNERSHIP_FINANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("hypothecation", "hp fee")),
        item("own_depreciation", "Depreciation", CatalogueMainCategory.OWNERSHIP_FINANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER),
        item("own_reg_costs", "Registration-related ownership costs", CatalogueMainCategory.OWNERSHIP_FINANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER, listOf("fancy number", "transfer fee")),
        item("own_other", "Other ownership expenses", CatalogueMainCategory.OWNERSHIP_FINANCE, AccountingClassification.OWNERSHIP_COST, ExpenseCategory.OTHER),

        // U. Income and Recoveries (Income/Recovery — separate transaction type, never negative expense)
        item("inc_carpool", "Occasional carpool income", CatalogueMainCategory.INCOME_RECOVERIES, AccountingClassification.INCOME_RECOVERY, ExpenseCategory.OTHER, listOf("blablacar", "quickride", "ride share")),
        item("inc_insurance_claim", "Insurance claim received", CatalogueMainCategory.INCOME_RECOVERIES, AccountingClassification.INCOME_RECOVERY, ExpenseCategory.OTHER, listOf("claim payout", "reimbursement")),
        item("inc_mfg_warranty", "Manufacturer warranty reimbursement", CatalogueMainCategory.INCOME_RECOVERIES, AccountingClassification.INCOME_RECOVERY, ExpenseCategory.OTHER, listOf("oem warranty")),
        item("inc_svc_warranty", "Service warranty reimbursement", CatalogueMainCategory.INCOME_RECOVERIES, AccountingClassification.INCOME_RECOVERY, ExpenseCategory.OTHER, listOf("goodwill warranty")),
        item("inc_expense_reimb", "Expense reimbursement", CatalogueMainCategory.INCOME_RECOVERIES, AccountingClassification.INCOME_RECOVERY, ExpenseCategory.OTHER, listOf("company reimbursement", "allowance")),
        item("inc_parts_sale", "Sale of removed/replaced parts", CatalogueMainCategory.INCOME_RECOVERIES, AccountingClassification.INCOME_RECOVERY, ExpenseCategory.OTHER, listOf("scrap battery", "old tyres", "old parts")),
        item("inc_other", "Other vehicle-related recovery", CatalogueMainCategory.INCOME_RECOVERIES, AccountingClassification.INCOME_RECOVERY, ExpenseCategory.OTHER)
    )

    private val byIdMap: Map<String, CostCatalogueItem> = ITEMS.associateBy { it.id }

    fun byId(id: String): CostCatalogueItem? = byIdMap[id]

    fun itemsForCategory(mainCategory: CatalogueMainCategory): List<CostCatalogueItem> =
        ITEMS.filter { it.mainCategory == mainCategory }

    /**
     * Case-insensitive, partial-word search across item name, aliases, subcategory, and main category.
     */
    fun search(query: String, mainCategory: CatalogueMainCategory? = null): List<CostCatalogueItem> {
        val base = if (mainCategory != null) ITEMS.filter { it.mainCategory == mainCategory } else ITEMS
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

    /**
     * Enforces Replacement vs Upgrade classification rules:
     * - Replacement / Repair -> Running Cost (mapped to Repair/Spares/Maintenance)
     * - Additional Upgrade -> Ownership Cost (mapped to Accessories)
     */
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
