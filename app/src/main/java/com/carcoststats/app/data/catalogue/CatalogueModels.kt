package com.carcoststats.app.data.catalogue

import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.trips.Trip

enum class AccountingClassification(val label: String, val shortLabel: String) {
    RUNNING_COST("Running Cost", "Running"),
    OWNERSHIP_COST("Ownership Cost", "Ownership"),
    INCOME_RECOVERY("Income / Recovery", "Income"),
    BREAKDOWN_ALTERNATE_TRANSPORT("Breakdown / Alternate Transport", "Alt. Transport"),
    EXCLUDED_NON_VEHICLE("Excluded / Non-vehicle Expense", "Excluded")
}

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME_RECOVERY("Income / Recovery"),
    WALLET_TRANSFER("Wallet Top-up / Transfer"),
    CASH_FLOW_FINANCE("Cash Flow / Finance"),
    PERSONAL_TRIP("Trip / Personal Expense")
}

enum class TransactionPurpose(val label: String) {
    DEFAULT("Standard"),
    REPLACEMENT_REPAIR("Replacement / Repair"),
    UPGRADE_ADDITION("Additional Upgrade")
}

enum class CatalogueMainCategory(val number: Int, val code: String, val label: String) {
    MAINTENANCE_SERVICING(1, "1", "Maintenance & Servicing"),
    MECHANICAL_PARTS_REPAIRS(2, "2", "Mechanical Parts & Repairs"),
    TYRES_WHEELS(3, "3", "Tyres & Wheels"),
    ELECTRICAL_ELECTRONICS_AC(4, "4", "Electrical, Electronics & AC"),
    BODY_GLASS_INTERIOR(5, "5", "Body, Glass & Interior"),
    ACCESSORIES_UPGRADES(6, "6", "Accessories & Upgrades"),
    CLEANING_DETAILING(7, "7", "Cleaning & Detailing"),
    VEHICLE_SERVICES_EMERGENCY(8, "8", "Vehicle Services & Emergency"),
    DOCUMENTS_INSURANCE(9, "9", "Documents & Insurance"),
    TOLL_PARKING_CHARGES(10, "10", "Road, Toll, Parking & Trip Vehicle Charges")
}

data class CatalogueSubcategory(val mainCategory: CatalogueMainCategory, val code: String, val label: String)

data class CostCatalogueItem(
    val id: String,
    val name: String,
    val mainCategory: CatalogueMainCategory,
    val subcategoryCode: String,
    val subcategory: String,
    val accountingClass: AccountingClassification,
    val legacyCategory: ExpenseCategory,
    val transactionType: TransactionType = TransactionType.EXPENSE,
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

