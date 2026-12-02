package com.carcoststats.app.data

/** Shared transaction helpers used by dashboards and reports. */
fun ExpenseLog.isWalletTransfer(): Boolean =
    catalogueItemId.isNotBlank() &&
        CostCatalogue.byId(catalogueItemId)?.transactionType == TransactionType.WALLET_TRANSFER

fun ExpenseLog.isIncomeOrRecovery(): Boolean =
    accountingClass == AccountingClassification.INCOME_RECOVERY.name ||
        (catalogueItemId.isNotBlank() &&
            CostCatalogue.byId(catalogueItemId)?.transactionType == TransactionType.INCOME_RECOVERY)

fun ExpenseLog.isExcludedNonVehicle(): Boolean =
    accountingClass == AccountingClassification.EXCLUDED_NON_VEHICLE.name

/** Expenses suitable for cash-spend reporting; wallet movements are intentionally omitted. */
fun Iterable<ExpenseLog>.reportableExpenses(): List<ExpenseLog> = filterNot { it.isWalletTransfer() }
