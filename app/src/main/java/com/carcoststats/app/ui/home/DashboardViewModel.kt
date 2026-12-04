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
import com.carcoststats.app.platform.widget.QuickAddWidgetProvider
import com.carcoststats.app.platform.work.Scheduler
import com.carcoststats.app.ui.common.AppEventBus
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

    private val _setupCardDismissed = MutableStateFlow(prefs.getBoolean("setup_card_dismissed", false))
    val setupCardDismissed: StateFlow<Boolean> = _setupCardDismissed.asStateFlow()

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
            AppEventBus.restoreCompleted.collect { _monthlyBudgets.value = loadMonthlyBudgets()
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

    fun dismissSetupCard() {
        prefs.edit().putBoolean("setup_card_dismissed", true).apply()
        _setupCardDismissed.value = true
    }


    fun setHeroRange(range: DateRange) {
        prefs.edit().putString("hero_date_range", range.name).apply()
        _heroRange.value = range
    }
}
