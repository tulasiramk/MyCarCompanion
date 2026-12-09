package com.carcoststats.app.ui.expenses

import com.carcoststats.app.R
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.CostSortOrder
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.common.UndoEvent
import kotlinx.coroutines.launch

class ExpensesViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _range = MutableStateFlow(DateRange.ALL)
    val range: StateFlow<DateRange> = _range.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _sortOrder = MutableStateFlow(CostSortOrder.NEWEST)
    val sortOrder: StateFlow<CostSortOrder> = _sortOrder.asStateFlow()

    private val _searchExpanded = MutableStateFlow(false)
    val searchExpanded: StateFlow<Boolean> = _searchExpanded.asStateFlow()

    private val _filtersExpanded = MutableStateFlow(false)
    val filtersExpanded: StateFlow<Boolean> = _filtersExpanded.asStateFlow()

    fun setQuery(value: String) { _query.value = value }
    fun setRange(value: DateRange) { _range.value = value }
    fun setSelectedCategory(value: String?) { _selectedCategory.value = value }
    fun setSortOrder(value: CostSortOrder) { _sortOrder.value = value }
    fun toggleSearch() { _searchExpanded.value = !_searchExpanded.value }
    fun toggleFilters() { _filtersExpanded.value = !_filtersExpanded.value }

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
                    UndoEvent(R.string.undo_expense_deleted) {
                        repository.addExpenseLog(removed)
                        AppEventBus.afterDataChange(appContext)
                    }
                )
            }
        }
    }

    fun bulkDeleteExpenses(ids: Set<Long>) {
        if (ids.isEmpty()) return
        val removed = repository.state.value.expenseLogs.filter { it.id in ids }
        viewModelScope.launch {
            ids.forEach { repository.deleteExpenseLog(it) }
            AppEventBus.afterDataChange(appContext)
            if (removed.isNotEmpty()) {
                AppEventBus.emitUndo(
                    UndoEvent(pluralRes = R.plurals.undo_expenses_deleted, count = removed.size) {
                        removed.forEach { repository.addExpenseLog(it) }
                        AppEventBus.afterDataChange(appContext)
                    }
                )
            }
        }
    }

    fun bulkRecategorizeExpenses(ids: Set<Long>, category: ExpenseCategory) {
        if (ids.isEmpty()) return
        val targets = repository.state.value.expenseLogs.filter { it.id in ids }
        viewModelScope.launch {
            targets.forEach { exp ->
                repository.updateExpenseLog(
                    exp.copy(
                        category = category,
                        catalogueMainCategory = "",
                        catalogueSubcategory = "",
                        catalogueItemId = ""
                    )
                )
            }
            AppEventBus.afterDataChange(appContext)
            // Re-categorising clears the catalogue item, so offer a way back to the originals.
            AppEventBus.emitUndo(
                UndoEvent(pluralRes = R.plurals.undo_expenses_recategorized, count = targets.size) {
                    targets.forEach { repository.updateExpenseLog(it) }
                    AppEventBus.afterDataChange(appContext)
                }
            )
        }
    }

    fun bulkLinkExpensesToTrip(ids: Set<Long>, tripId: Long) {
        if (ids.isEmpty() || tripId <= 0L) return
        viewModelScope.launch {
            repository.linkToTrip(tripId, emptyList(), ids.toList())
            AppEventBus.afterDataChange(appContext)
        }
    }
}
