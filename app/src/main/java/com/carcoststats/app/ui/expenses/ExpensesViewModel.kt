package com.carcoststats.app.ui.expenses

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.common.UndoEvent
import kotlinx.coroutines.launch

class ExpensesViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
    private val repository = CarCostRepository.getInstance(application)

    private fun resolveTripId(requested: Long): Long = when {
        requested < 0L -> 0L
        requested > 0L -> requested
        else -> {
            val id = prefs.getLong("auto_trip_id", 0L)
            if (id > 0L && repository.state.value.trips.any { it.id == id }) id else 0L
        }
    }

    fun addExpenseLog(
        date: String,
        odometerKm: Int,
        category: ExpenseCategory,
        title: String,
        cost: Double,
        vendor: String,
        notes: String,
        receiptUri: String = "",
        insuranceClaim: Double = 0.0,
        catalogueItemId: String = "",
        catalogueMainCategory: String = "",
        catalogueSubcategory: String = "",
        accountingClass: String = "",
        transactionPurpose: String = "",
        insuranceEndDate: String = "",
        /** -1 = use the automatic trip (if any), 0 = no trip, otherwise file it under that trip. */
        tripId: Long = -1L
    ) {
        viewModelScope.launch {
            repository.addExpenseLog(
                ExpenseLog(
                    date = date,
                    odometerKm = odometerKm,
                    category = category,
                    title = title,
                    cost = cost,
                    vendor = vendor,
                    notes = notes,
                    receiptUri = receiptUri,
                    insuranceClaim = insuranceClaim,
                    catalogueItemId = catalogueItemId,
                    catalogueMainCategory = catalogueMainCategory,
                    catalogueSubcategory = catalogueSubcategory,
                    accountingClass = accountingClass,
                    transactionPurpose = transactionPurpose
                ),
                resolveTripId(tripId),
                insuranceEndDate = insuranceEndDate
            )
            AppEventBus.afterDataChange(appContext)
        }
    }

    /** Saves every line of one bill, in order. */
    fun addExpenses(list: List<NewExpense>) {
        viewModelScope.launch {
            list.forEach { e ->
                repository.addExpenseLog(
                    ExpenseLog(
                        date = e.date, odometerKm = e.odometerKm, category = e.category, title = e.title, cost = e.cost,
                        vendor = e.vendor, notes = e.notes, receiptUri = e.receiptUri, insuranceClaim = e.insuranceClaim,
                        catalogueItemId = e.catalogueItemId, catalogueMainCategory = e.catalogueMainCategory,
                        catalogueSubcategory = e.catalogueSubcategory, accountingClass = e.accountingClass,
                        transactionPurpose = e.transactionPurpose, billId = e.billId
                    ),
                    resolveTripId(e.tripId),
                    insuranceEndDate = e.insuranceEndDate
                )
            }
            AppEventBus.afterDataChange(appContext)
        }
    }

    /** Saves a cost built by the quick-add sheet. */
    fun addExpense(e: NewExpense) = addExpenseLog(
        date = e.date, odometerKm = e.odometerKm, category = e.category, title = e.title, cost = e.cost,
        vendor = e.vendor, notes = e.notes, receiptUri = e.receiptUri, insuranceClaim = e.insuranceClaim,
        catalogueItemId = e.catalogueItemId, catalogueMainCategory = e.catalogueMainCategory,
        catalogueSubcategory = e.catalogueSubcategory, accountingClass = e.accountingClass,
        transactionPurpose = e.transactionPurpose, insuranceEndDate = e.insuranceEndDate, tripId = e.tripId
    )

    /** Updates an existing multi-item bill in place: updates matched IDs, inserts new lines, and deletes removed lines. */
    fun saveBillChanges(existingIds: List<Long>, updated: List<NewExpense>) {
        viewModelScope.launch {
            val existingById = repository.state.value.expenseLogs.associateBy { it.id }
            val vehicleId = repository.state.value.activeVehicleId
            updated.forEachIndexed { idx, e ->
                val targetId = existingIds.getOrNull(idx)
                val prev = targetId?.let { existingById[it] }
                if (prev != null) {
                    repository.updateExpenseLog(
                        prev.copy(
                            date = e.date,
                            odometerKm = e.odometerKm,
                            category = e.category,
                            title = e.title,
                            cost = e.cost,
                            vendor = e.vendor,
                            notes = e.notes,
                            receiptUri = e.receiptUri,
                            insuranceClaim = e.insuranceClaim,
                            catalogueItemId = e.catalogueItemId,
                            catalogueMainCategory = e.catalogueMainCategory,
                            catalogueSubcategory = e.catalogueSubcategory,
                            accountingClass = e.accountingClass,
                            transactionPurpose = e.transactionPurpose,
                            billId = e.billId
                        ),
                        insuranceEndDate = e.insuranceEndDate
                    )
                } else {
                    repository.addExpenseLog(
                        ExpenseLog(
                            vehicleId = vehicleId,
                            date = e.date,
                            odometerKm = e.odometerKm,
                            category = e.category,
                            title = e.title,
                            cost = e.cost,
                            vendor = e.vendor,
                            notes = e.notes,
                            receiptUri = e.receiptUri,
                            insuranceClaim = e.insuranceClaim,
                            catalogueItemId = e.catalogueItemId,
                            catalogueMainCategory = e.catalogueMainCategory,
                            catalogueSubcategory = e.catalogueSubcategory,
                            accountingClass = e.accountingClass,
                            transactionPurpose = e.transactionPurpose,
                            billId = e.billId
                        ),
                        resolveTripId(e.tripId),
                        insuranceEndDate = e.insuranceEndDate
                    )
                }
            }
            if (existingIds.size > updated.size) {
                existingIds.drop(updated.size).forEach { removeId ->
                    repository.deleteExpenseLog(removeId)
                }
            }
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun updateExpenseLog(log: ExpenseLog, insuranceEndDate: String = "") {
        viewModelScope.launch {
            repository.updateExpenseLog(log, insuranceEndDate = insuranceEndDate)
            AppEventBus.afterDataChange(appContext)
        }
    }

    fun deleteExpenseLog(id: Long) {
        val removed = repository.state.value.expenseLogs.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteExpenseLog(id)
            AppEventBus.afterDataChange(appContext)
            if (removed != null) {
                AppEventBus.emitUndo(
                    UndoEvent("Expense deleted") {
                        repository.addExpenseLog(removed)
                        AppEventBus.afterDataChange(appContext)
                    }
                )
            }
        }
    }

}
