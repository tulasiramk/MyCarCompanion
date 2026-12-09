package com.carcoststats.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EvStation
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.carcoststats.app.R
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.FuelType

/** Centralized route constants and deep-link quick actions. */
object AppRoutes {
    const val EXTRA_QUICK_ACTION = "quick_action"
    const val ACTION_ADD_FUEL = "add_fuel"
    const val ACTION_ADD_EXPENSE = "add_expense"
    const val ACTION_OPEN_REMINDERS = "open_reminders"
}

enum class AppTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val iconSelected: ImageVector
) {
    DASHBOARD(R.string.nav_tab_home, Icons.Outlined.Dashboard, Icons.Default.Dashboard),
    TIMELINE(R.string.nav_tab_timeline, Icons.Outlined.History, Icons.Default.History),
    FUEL(R.string.home_tab_fuel, Icons.Outlined.LocalGasStation, Icons.Default.LocalGasStation),
    COSTS(R.string.nav_tab_costs, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    MORE(R.string.nav_tab_more, Icons.Outlined.MoreHoriz, Icons.Default.MoreHoriz);

    @Composable
    fun displayLabel(fuelType: FuelType = DisplayUnits.fuelType): String =
        stringResource(if (this == FUEL && fuelType.isElectric) R.string.nav_tab_charge else labelRes)

    fun displayIcon(selected: Boolean, fuelType: FuelType = DisplayUnits.fuelType): ImageVector =
        if (this == FUEL && fuelType.isElectric) {
            if (selected) Icons.Default.EvStation else Icons.Outlined.EvStation
        } else {
            if (selected) iconSelected else icon
        }
}

enum class MoreDestination(@StringRes val titleRes: Int) {
    HUB(R.string.nav_tab_more),
    MAINTENANCE(R.string.nav_maintenance_reminders),
    TRIPS(R.string.nav_trips),
    VEHICLE(R.string.nav_garage),
    DOCUMENTS(R.string.nav_documents),
    VALUE(R.string.nav_value_depreciation),
    ATTENTION(R.string.home_needs_attention),
    SETTINGS(R.string.nav_settings);

    @Composable
    fun displayTitle(): String = stringResource(titleRes)
}

enum class SpeedDialAction {
    FUEL,
    EXPENSE,
    TRIP
}

fun orderedSpeedDialActions(mostRecent: SpeedDialAction?): List<SpeedDialAction> {
    val defaultOrder = SpeedDialAction.entries
    return if (mostRecent == null) defaultOrder
    else listOf(mostRecent) + defaultOrder.filter { it != mostRecent }
}
