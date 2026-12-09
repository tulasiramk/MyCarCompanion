package com.carcoststats.app.platform.app

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.ui.depreciation.DepreciationViewModel
import com.carcoststats.app.ui.expenses.ExpensesViewModel
import com.carcoststats.app.ui.fuel.FuelViewModel
import com.carcoststats.app.ui.home.DashboardViewModel
import com.carcoststats.app.ui.maintenance.MaintenanceViewModel
import com.carcoststats.app.ui.reminders.RemindersViewModel
import com.carcoststats.app.ui.settings.SettingsViewModel
import com.carcoststats.app.ui.trips.TripsViewModel
import com.carcoststats.app.ui.vehicle.VehicleViewModel

/**
 * Simple manual dependency container created once in [CarApp].
 * Provides the shared [CarCostRepository] and [ViewModelProvider.Factory] to all ViewModels.
 */
class AppContainer(val application: Application) {
    val prefs: SharedPreferences by lazy {
        application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
    }

    val repository: CarCostRepository by lazy {
        CarCostRepository.getInstance(application)
    }

    val viewModelFactory: ViewModelProvider.Factory by lazy {
        AppViewModelFactory(application, repository)
    }
}

class AppViewModelFactory(
    private val application: Application,
    private val repository: CarCostRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        DashboardViewModel::class.java -> DashboardViewModel(application, repository) as T
        FuelViewModel::class.java -> FuelViewModel(application, repository) as T
        ExpensesViewModel::class.java -> ExpensesViewModel(application, repository) as T
        TripsViewModel::class.java -> TripsViewModel(application, repository) as T
        DepreciationViewModel::class.java -> DepreciationViewModel(application, repository) as T
        MaintenanceViewModel::class.java -> MaintenanceViewModel(application, repository) as T
        RemindersViewModel::class.java -> RemindersViewModel(application, repository) as T
        VehicleViewModel::class.java -> VehicleViewModel(application, repository) as T
        SettingsViewModel::class.java -> SettingsViewModel(application, repository) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
