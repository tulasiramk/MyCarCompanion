package com.carcoststats.app.ui.home

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.domain.costs.NewVehicleBudgetPlan
import com.carcoststats.app.data.model.SortOrder
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.platform.widget.QuickAddWidgetProvider
import com.carcoststats.app.platform.work.Scheduler
import com.carcoststats.app.ui.common.AppEventBus
import com.carcoststats.app.ui.navigation.SpeedDialAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DashboardViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)

    val uiState: StateFlow<CarCostDataState> = repository.state
    val dateFormat: StateFlow<DateFormatOption> = MutableStateFlow(DateFormatOption.deviceDefault()).asStateFlow()
    val undoEvents = AppEventBus.undoEvents
    val startupError = AppEventBus.startupError

    private val _heroRange = MutableStateFlow(loadHeroRange())
    val heroRange: StateFlow<DateRange> = _heroRange.asStateFlow()

    private val _monthlyBudgets = MutableStateFlow(loadMonthlyBudgets())
    val monthlyBudgets: StateFlow<Map<Long, Double>> = _monthlyBudgets.asStateFlow()

    private val _categoryBudgets = MutableStateFlow(loadCategoryBudgets())
    val categoryBudgets: StateFlow<Map<Long, Map<ExpenseCategory, Double>>> = _categoryBudgets.asStateFlow()

    private val _fuelBudgets = MutableStateFlow(loadPrefMap("fuel_budget_"))
    val fuelBudgets: StateFlow<Map<Long, Double>> = _fuelBudgets.asStateFlow()

    private val _expensesBudgets = MutableStateFlow(loadPrefMap("expenses_budget_"))
    val expensesBudgets: StateFlow<Map<Long, Double>> = _expensesBudgets.asStateFlow()

    private val _newVehiclePlan = MutableStateFlow(loadNewVehiclePlan())
    val newVehiclePlan: StateFlow<NewVehicleBudgetPlan> = _newVehiclePlan.asStateFlow()

    private val _hideAmounts = MutableStateFlow(prefs.getBoolean("hide_amounts", false))
    val hideAmounts: StateFlow<Boolean> = _hideAmounts.asStateFlow()
    init { com.carcoststats.app.ui.common.AmountPrivacy.hidden = _hideAmounts.value }

    private val _setupCardDismissed = MutableStateFlow(prefs.getBoolean("setup_card_dismissed", false))
    val setupCardDismissed: StateFlow<Boolean> = _setupCardDismissed.asStateFlow()

    private val _timelineQuery = MutableStateFlow("")
    val timelineQuery: StateFlow<String> = _timelineQuery.asStateFlow()

    private val _timelineRange = MutableStateFlow(DateRange.ALL)
    val timelineRange: StateFlow<DateRange> = _timelineRange.asStateFlow()

    private val _timelineKinds = MutableStateFlow<Set<TimelineKind>>(emptySet())
    val timelineKinds: StateFlow<Set<TimelineKind>> = _timelineKinds.asStateFlow()

    private val _timelineOnlyWithReceipt = MutableStateFlow(false)
    val timelineOnlyWithReceipt: StateFlow<Boolean> = _timelineOnlyWithReceipt.asStateFlow()

    private val _timelineOnlyNeedsReview = MutableStateFlow(false)
    val timelineOnlyNeedsReview: StateFlow<Boolean> = _timelineOnlyNeedsReview.asStateFlow()

    private val _timelineSortOrder = MutableStateFlow(SortOrder.NEWEST)
    val timelineSortOrder: StateFlow<SortOrder> = _timelineSortOrder.asStateFlow()

    private val _timelineSearchExpanded = MutableStateFlow(false)
    val timelineSearchExpanded: StateFlow<Boolean> = _timelineSearchExpanded.asStateFlow()

    private val _timelineFiltersExpanded = MutableStateFlow(false)
    val timelineFiltersExpanded: StateFlow<Boolean> = _timelineFiltersExpanded.asStateFlow()

    private val _lastSpeedDialAction = MutableStateFlow(loadLastSpeedDialAction())
    val lastSpeedDialAction: StateFlow<SpeedDialAction?> = _lastSpeedDialAction.asStateFlow()

    fun setTimelineQuery(value: String) { _timelineQuery.value = value }
    fun setTimelineRange(value: DateRange) { _timelineRange.value = value }
    fun setTimelineKinds(value: Set<TimelineKind>) { _timelineKinds.value = value }
    fun setTimelineOnlyWithReceipt(value: Boolean) { _timelineOnlyWithReceipt.value = value }
    fun setTimelineOnlyNeedsReview(value: Boolean) { _timelineOnlyNeedsReview.value = value }
    fun setTimelineSortOrder(value: SortOrder) { _timelineSortOrder.value = value }
    fun toggleTimelineSearch() { _timelineSearchExpanded.value = !_timelineSearchExpanded.value }
    fun toggleTimelineFilters() { _timelineFiltersExpanded.value = !_timelineFiltersExpanded.value }
    fun clearTimelineFilters() {
        _timelineKinds.value = emptySet()
        _timelineOnlyWithReceipt.value = false
        _timelineOnlyNeedsReview.value = false
    }

    init {
        viewModelScope.launch {
            runCatching { repository.refresh() }.onFailure { err ->
                AppEventBus.setStartupError(
                    "Your saved data could not be read (${err.message ?: err.javaClass.simpleName}). " +
                        "Nothing was deleted. Restore a backup file below, or reinstall the previous version and export a backup first."
                )
            }
        }
        viewModelScope.launch {
            AppEventBus.restoreCompleted.collect { _monthlyBudgets.value = loadMonthlyBudgets(); _fuelBudgets.value = loadPrefMap("fuel_budget_"); _expensesBudgets.value = loadPrefMap("expenses_budget_"); _categoryBudgets.value = loadCategoryBudgets()
        runCatching { QuickAddWidgetProvider.refresh(appContext) } }
        }
        runCatching { Scheduler.ensureScheduled(appContext) }
    }

    private fun loadHeroRange(): DateRange {
        val raw = prefs.getString("hero_date_range", DateRange.THIS_YEAR.name) ?: DateRange.THIS_YEAR.name
        return runCatching { DateRange.valueOf(raw) }.getOrDefault(DateRange.THIS_YEAR)
    }

    /** Every data change: queue a background Drive backup and re-check reminder notifications. */

    private fun loadMonthlyBudgets(): Map<Long, Double> {
        val out = mutableMapOf<Long, Double>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("monthly_budget_")) {
                val id = key.removePrefix("monthly_budget_").toLongOrNull()
                val amount = (value as? String)?.toDoubleOrNull()
                if (id != null && amount != null && amount > 0.0) out[id] = amount
            }
        }
        return out
    }

    /** Sets (or, with 0, clears) the monthly budget for a vehicle. */
    fun setMonthlyBudget(vehicleId: Long, amount: Double) {
        val key = "monthly_budget_$vehicleId"
        if (amount > 0.0) prefs.edit().putString(key, amount.toString()).apply()
        else prefs.edit().remove(key).apply()
        _monthlyBudgets.value = loadMonthlyBudgets()
    }

    private fun loadCategoryBudgets(): Map<Long, Map<ExpenseCategory, Double>> {
        val out = mutableMapOf<Long, MutableMap<ExpenseCategory, Double>>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("cat_budget_")) {
                val rest = key.removePrefix("cat_budget_")
                val idx = rest.indexOf('_')
                if (idx > 0) {
                    val vid = rest.substring(0, idx).toLongOrNull()
                    val cat = runCatching { ExpenseCategory.valueOf(rest.substring(idx + 1)) }.getOrNull()
                    val amount = (value as? String)?.toDoubleOrNull()
                    if (vid != null && cat != null && amount != null && amount > 0.0) {
                        out.getOrPut(vid) { mutableMapOf() }[cat] = amount
                    }
                }
            }
        }
        return out
    }

    fun setCategoryBudget(vehicleId: Long, category: ExpenseCategory, amount: Double) {
        val key = "cat_budget_${vehicleId}_${category.name}"
        if (amount > 0.0) prefs.edit().putString(key, amount.toString()).apply()
        else prefs.edit().remove(key).apply()
        _categoryBudgets.value = loadCategoryBudgets()
    }

    private fun loadPrefMap(prefix: String): Map<Long, Double> {
        val out = mutableMapOf<Long, Double>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(prefix)) {
                val id = key.removePrefix(prefix).toLongOrNull()
                val amount = (value as? String)?.toDoubleOrNull()
                if (id != null && amount != null && amount > 0.0) out[id] = amount
            }
        }
        return out
    }

    fun setFuelBudget(vehicleId: Long, amount: Double) {
        val key = "fuel_budget_$vehicleId"
        if (amount > 0.0) prefs.edit().putString(key, amount.toString()).apply()
        else prefs.edit().remove(key).apply()
        _fuelBudgets.value = loadPrefMap("fuel_budget_")
    }

    fun setExpensesBudget(vehicleId: Long, amount: Double) {
        val key = "expenses_budget_$vehicleId"
        if (amount > 0.0) prefs.edit().putString(key, amount.toString()).apply()
        else prefs.edit().remove(key).apply()
        _expensesBudgets.value = loadPrefMap("expenses_budget_")
    }

    private fun loadNewVehiclePlan(): NewVehicleBudgetPlan = NewVehicleBudgetPlan(
        enabled = prefs.getBoolean("nv_budget_enabled", false),
        vehiclePrice = prefs.getString("nv_budget_price", null)?.toDoubleOrNull() ?: 0.0,
        downPayment = prefs.getString("nv_budget_down", null)?.toDoubleOrNull() ?: 0.0,
        monthlyEmi = prefs.getString("nv_budget_emi", null)?.toDoubleOrNull() ?: 0.0,
        monthlyFuel = prefs.getString("nv_budget_fuel", null)?.toDoubleOrNull() ?: 0.0,
        monthlyExpenses = prefs.getString("nv_budget_expenses", null)?.toDoubleOrNull() ?: 0.0,
        horizonMonths = prefs.getInt("nv_budget_months", 12).coerceAtLeast(1)
    )

    fun saveNewVehiclePlan(plan: NewVehicleBudgetPlan) {
        prefs.edit()
            .putBoolean("nv_budget_enabled", plan.enabled)
            .putString("nv_budget_price", plan.vehiclePrice.toString())
            .putString("nv_budget_down", plan.downPayment.toString())
            .putString("nv_budget_emi", plan.monthlyEmi.toString())
            .putString("nv_budget_fuel", plan.monthlyFuel.toString())
            .putString("nv_budget_expenses", plan.monthlyExpenses.toString())
            .putInt("nv_budget_months", plan.horizonMonths.coerceAtLeast(1))
            .apply()
        _newVehiclePlan.value = plan
    }

    fun toggleHideAmounts() {
        val next = !_hideAmounts.value
        prefs.edit().putBoolean("hide_amounts", next).apply()
        _hideAmounts.value = next
        com.carcoststats.app.ui.common.AmountPrivacy.hidden = next
    }

    fun dismissSetupCard() {
        prefs.edit().putBoolean("setup_card_dismissed", true).apply()
        _setupCardDismissed.value = true
    }


    fun setHeroRange(range: DateRange) {
        prefs.edit().putString("hero_date_range", range.name).apply()
        _heroRange.value = range
    }

    private fun loadLastSpeedDialAction(): SpeedDialAction? {
        val raw = prefs.getString("last_speed_dial_action", null) ?: return null
        return runCatching { SpeedDialAction.valueOf(raw) }.getOrNull()
    }

    fun recordSpeedDialAction(action: SpeedDialAction) {
        prefs.edit().putString("last_speed_dial_action", action.name).apply()
        _lastSpeedDialAction.value = action
    }
}
