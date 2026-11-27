package com.carcoststats.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carcoststats.app.ui.CarCostViewModel
import com.carcoststats.app.ui.screens.DashboardScreen
import com.carcoststats.app.ui.screens.ExpensesScreen
import com.carcoststats.app.ui.screens.FirstVehicleOnboardingScreen
import com.carcoststats.app.ui.screens.FuelScreen
import com.carcoststats.app.ui.screens.RemindersScreen
import com.carcoststats.app.ui.screens.VehicleScreen
import com.carcoststats.app.ui.theme.CarCostStatsTheme

enum class AppTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Stats", Icons.Default.Dashboard),
    FUEL("Fuel", Icons.Default.LocalGasStation),
    EXPENSES("Service", Icons.Default.Build),
    REMINDERS("Reminders", Icons.Default.Notifications),
    VEHICLE("Car & Backup", Icons.Default.DirectionsCar)
}

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            CarCostStatsTheme {
                val vm: CarCostViewModel = viewModel()
                val state by vm.uiState.collectAsState()
                val backupStatus by vm.backupStatus.collectAsState()
                var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }

                val topBarColors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )

                if (!state.hasVehicles) {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text("My Car Companion") },
                                colors = topBarColors
                            )
                        }
                    ) { innerPadding ->
                        FirstVehicleOnboardingScreen(
                            backupStatus = backupStatus,
                            onCreateVehicle = vm::addVehicle,
                            onRestoreBackupUri = vm::restoreBackupFromUri,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                } else {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text("My Car Companion") },
                                colors = topBarColors
                            )
                        },
                        bottomBar = {
                            NavigationBar {
                                AppTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        when (currentTab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                state = state,
                                modifier = Modifier.padding(innerPadding)
                            )
                            AppTab.FUEL -> FuelScreen(
                                state = state,
                                onAddFuel = vm::addFuelLog,
                                onUpdateFuel = vm::updateFuelLog,
                                onDeleteFuel = vm::deleteFuelLog,
                                modifier = Modifier.padding(innerPadding)
                            )
                            AppTab.EXPENSES -> ExpensesScreen(
                                state = state,
                                onAddExpense = vm::addExpenseLog,
                                onUpdateExpense = vm::updateExpenseLog,
                                onDeleteExpense = vm::deleteExpenseLog,
                                modifier = Modifier.padding(innerPadding)
                            )
                            AppTab.REMINDERS -> RemindersScreen(
                                state = state,
                                onAddReminder = vm::addReminder,
                                onDeleteReminder = vm::deleteReminder,
                                modifier = Modifier.padding(innerPadding)
                            )
                            AppTab.VEHICLE -> VehicleScreen(
                                vehicles = state.vehicles,
                                activeVehicleId = state.activeVehicleId,
                                profile = state.carProfile,
                                backupStatus = backupStatus,
                                onSwitchVehicle = vm::switchVehicle,
                                onAddVehicle = vm::addVehicleByName,
                                onSaveProfile = vm::saveCarProfile,
                                onExportBackupUri = vm::exportBackupToUri,
                                onRestoreBackupUri = vm::restoreBackupFromUri,
                                onImportCsvUri = vm::importCsvFromUri,
                                onClearAllLogs = vm::clearAllLogs,
                                onGetCsvExport = vm::getCsvExportText,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }
    }
}
