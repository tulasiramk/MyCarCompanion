package com.carcoststats.app

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carcoststats.app.data.backup.BackupJsonHelper
import com.carcoststats.app.data.backup.BackupPreview
import com.carcoststats.app.data.backup.BackupVehicleSummary
import com.carcoststats.app.data.backup.VehicleBackup
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.db.PendingRestore
import com.carcoststats.app.data.db.RestoreMode
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.CostSortOrder
import com.carcoststats.app.data.model.FuelSortOrder
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.ui.common.BrandLogo
import com.carcoststats.app.ui.common.MakePicker
import com.carcoststats.app.ui.expenses.ExpensesScreen
import com.carcoststats.app.ui.fuel.FuelScreen
import com.carcoststats.app.ui.onboarding.FirstVehicleOnboardingScreen
import com.carcoststats.app.ui.settings.RestorePreviewDialog
import com.carcoststats.app.ui.theme.CarCostStatsTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun onboardingCreatesVehicle() {
        var created: CarProfile? = null
        composeRule.setContent {
            CarCostStatsTheme {
                FirstVehicleOnboardingScreen(
                    dateFormat = DateFormatOption.deviceDefault(),
                    backupStatus = null,
                    onCreateVehicle = { profile, _ -> created = profile },
                    onRestoreBackupUri = {}
                )
            }
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.onboarding_car_name_label))
            .performTextInput("Swift VXi")
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.onboarding_add_vehicle_continue))
            .performClick()

        composeRule.runOnIdle {
            assertNotNull(created)
            assertEquals("Swift VXi", created?.name)
        }
    }

    @Test
    fun addFuelEntrySubmitsValidFuelLog() {
        var addedLog: FuelLog? = null
        val state = CarCostDataState(
            hasVehicles = true,
            carProfile = CarProfile(id = 1L, name = "Swift", fuelType = FuelType.PETROL, currencySymbol = "₹")
        )
        composeRule.setContent {
            CarCostStatsTheme {
                FuelScreen(
                    state = state,
                    dateFormat = DateFormatOption.deviceDefault(),
                    onAddFuel = { log, _ -> addedLog = log },
                    onUpdateFuel = {},
                    onDeleteFuel = {},
                    autoOpenAdd = true
                )
            }
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.fuel_total_amount_label, "₹"))
            .performTextInput("3000")
        composeRule.onNodeWithText(FuelType.PETROL.quantityName)
            .performTextInput("30")
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.fuel_odometer_km_label))
            .performTextInput("12000")
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.common_save))
            .performClick()

        composeRule.runOnIdle {
            assertNotNull(addedLog)
            assertEquals(12000, addedLog?.odometerKm)
            assertEquals(30.0, addedLog?.liters ?: 0.0, 0.01)
            assertEquals(3000.0, addedLog?.totalCost ?: 0.0, 0.01)
        }
    }

    @Test
    fun addExpenseSubmitsValidExpense() {
        var addedTitle = ""
        var addedCost = 0.0
        val state = CarCostDataState(
            hasVehicles = true,
            carProfile = CarProfile(id = 1L, name = "Swift", currencySymbol = "₹")
        )
        composeRule.setContent {
            CarCostStatsTheme {
                ExpensesScreen(
                    state = state,
                    dateFormat = DateFormatOption.deviceDefault(),
                    onAddExpense = { list ->
                        addedTitle = list.firstOrNull()?.title.orEmpty()
                        addedCost = list.firstOrNull()?.cost ?: 0.0
                    },
                    onUpdateExpense = {},
                    onDeleteExpense = {},
                    autoOpenAdd = true
                )
            }
        }
        composeRule.onNodeWithText("Toll").performClick()
        composeRule.onNodeWithText("Amount (₹)").performTextInput("250")
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.common_save)).performClick()

        composeRule.runOnIdle {
            assertEquals("Toll", addedTitle)
            assertEquals(250.0, addedCost, 0.01)
        }
    }

    @Test
    fun restoreBackupConfirmsDialogAndRestoresIntoRepository() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val backupJson = BackupJsonHelper.vehiclesToJsonString(
            listOf(
                VehicleBackup(
                    carProfile = CarProfile(name = "Creta SX", make = "Hyundai"),
                    fuelLogs = listOf(FuelLog(date = "2026-05-01", odometerKm = 5000, liters = 35.0, totalCost = 3500.0)),
                    expenseLogs = listOf(ExpenseLog(date = "2026-05-02", odometerKm = 5020, category = ExpenseCategory.SERVICE, title = "Service", cost = 4000.0)),
                    reminders = emptyList()
                )
            )
        )
        val parsed = BackupJsonHelper.parseBackup(backupJson)
        val pending = PendingRestore(
            payload = parsed.payload,
            preview = BackupPreview(
                formatVersion = parsed.meta.formatVersion,
                createdAt = parsed.meta.createdAt,
                isLegacySingle = false,
                vehicles = listOf(BackupVehicleSummary("Creta SX", "", 1, 1, 0, 0, 0)),
                receiptCount = 0
            ),
            hasExistingData = true
        )

        var confirmedReplace: Boolean? = null
        composeRule.setContent {
            CarCostStatsTheme {
                RestorePreviewDialog(
                    pending = pending,
                    onConfirm = { replace -> confirmedReplace = replace },
                    onCancel = {}
                )
            }
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.settings_replace_data_btn))
            .performClick()

        composeRule.runOnIdle {
            assertEquals(true, confirmedReplace)
        }

        val db = CarCostDatabaseHelper(ctx)
        val repo = CarCostRepository(db)
        val result = repo.restoreBackup(parsed.payload, RestoreMode.REPLACE)
        assertEquals(1, result.vehicles)
        assertTrue(repo.state.value.carProfile.name == "Creta SX")
        db.close()
    }

    @Test
    fun makePickerChangesLogo() {
        var selectedMake by mutableStateOf("")
        composeRule.setContent {
            CarCostStatsTheme {
                Row {
                    BrandLogo(vehicleName = "My Car", make = selectedMake)
                    MakePicker(make = selectedMake, vehicleName = "My Car", onMakeChange = { selectedMake = it })
                }
            }
        }
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.a11y_vehicle_logo))
            .assertIsDisplayed()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.common_make_label))
            .performClick()
        composeRule.onNodeWithText("Hyundai").performClick()

        composeRule.runOnIdle {
            assertEquals("Hyundai", selectedMake)
        }
        composeRule.onNodeWithContentDescription("Hyundai").assertIsDisplayed()
    }

    @Test
    fun costsSortMenuChangesSortOrder() {
        var sortOrder by mutableStateOf(CostSortOrder.NEWEST)
        val state = CarCostDataState(
            hasVehicles = true,
            carProfile = CarProfile(id = 1L, name = "Swift", currencySymbol = "₹"),
            expenseLogs = listOf(
                ExpenseLog(id = 1L, date = "2026-10-01", odometerKm = 1000, category = ExpenseCategory.TOLL, title = "Toll", cost = 120.0),
                ExpenseLog(id = 2L, date = "2026-10-05", odometerKm = 1100, category = ExpenseCategory.SERVICE, title = "Service", cost = 2500.0)
            )
        )
        composeRule.setContent {
            CarCostStatsTheme {
                ExpensesScreen(
                    state = state,
                    dateFormat = DateFormatOption.deviceDefault(),
                    onAddExpense = {},
                    onUpdateExpense = { _, _ -> },
                    onDeleteExpense = {},
                    sortOrder = sortOrder,
                    onSortOrderChange = { sortOrder = it }
                )
            }
        }
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.sort_label))
            .performClick()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.sort_highest_cost))
            .performClick()

        composeRule.runOnIdle {
            assertEquals(CostSortOrder.HIGHEST_COST, sortOrder)
        }
    }

    @Test
    fun collapsibleFiltersExpandAndRevealDateChips() {
        var filtersExpanded by mutableStateOf(false)
        val state = CarCostDataState(
            hasVehicles = true,
            carProfile = CarProfile(id = 1L, name = "Swift", currencySymbol = "₹"),
            expenseLogs = listOf(
                ExpenseLog(id = 1L, date = "2026-10-01", odometerKm = 1000, category = ExpenseCategory.TOLL, title = "Toll", cost = 120.0)
            )
        )
        composeRule.setContent {
            CarCostStatsTheme {
                ExpensesScreen(
                    state = state,
                    dateFormat = DateFormatOption.deviceDefault(),
                    onAddExpense = {},
                    onUpdateExpense = { _, _ -> },
                    onDeleteExpense = {},
                    filtersExpanded = filtersExpanded,
                    onToggleFilters = { filtersExpanded = !filtersExpanded }
                )
            }
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.range_30_days))
            .assertDoesNotExist()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.filter_filters))
            .performClick()

        composeRule.runOnIdle {
            assertTrue(filtersExpanded)
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.range_30_days))
            .assertIsDisplayed()
    }

    @Test
    fun fuelSortMenuIncludesPricePerLitre() {
        var sortOrder by mutableStateOf(FuelSortOrder.NEWEST)
        val state = CarCostDataState(
            hasVehicles = true,
            carProfile = CarProfile(id = 1L, name = "Swift", fuelType = FuelType.PETROL, currencySymbol = "₹")
        )
        composeRule.setContent {
            CarCostStatsTheme {
                FuelScreen(
                    state = state,
                    dateFormat = DateFormatOption.deviceDefault(),
                    onAddFuel = { _, _ -> },
                    onUpdateFuel = {},
                    onDeleteFuel = {},
                    sortOrder = sortOrder,
                    onSortOrderChange = { sortOrder = it }
                )
            }
        }
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.sort_label))
            .performClick()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.sort_price_per_litre))
            .performClick()

        composeRule.runOnIdle {
            assertEquals(FuelSortOrder.PRICE_PER_LITRE, sortOrder)
        }
    }
}
