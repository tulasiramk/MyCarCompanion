package com.carcoststats.app.data

/** Shared transaction helpers used by dashboards and reports. */
fun ExpenseLog.isWalletTransfer(): Boolean =
    catalogueItemId.isNotBlank() &&
        CostCatalogue.byId(catalogueItemId)?.transactionType == TransactionType.WALLET_TRANSFER

/** Expenses suitable for cash-spend reporting; wallet movements are intentionally omitted. */
fun Iterable<ExpenseLog>.reportableExpenses(): List<ExpenseLog> = filterNot { it.isWalletTransfer() }
