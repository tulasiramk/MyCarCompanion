package com.carcoststats.app.ui.depreciation

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationPreferences
import com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings
import com.carcoststats.app.ui.common.AppEventBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DepreciationViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
    private val repository = CarCostRepository.getInstance(application)

    private val _globalDepreciation = MutableStateFlow(DepreciationPreferences.load(prefs))
    val globalDepreciation: StateFlow<GlobalDepreciationSettings> = _globalDepreciation.asStateFlow()

    fun saveDepreciation(assumptions: DepreciationAssumptions) {
        viewModelScope.launch { repository.saveDepreciation(assumptions); AppEventBus.afterDataChange(appContext) }
    }

    fun resetDepreciation() {
        viewModelScope.launch { repository.resetDepreciation(); AppEventBus.afterDataChange(appContext) }
    }

    fun saveGlobalDepreciation(settings: GlobalDepreciationSettings) {
        DepreciationPreferences.save(prefs, settings)
        _globalDepreciation.value = settings
        viewModelScope.launch { repository.refresh(); AppEventBus.afterDataChange(appContext) }
    }

}
