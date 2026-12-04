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
import androidx.compose.ui.graphics.vector.ImageVector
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
    val label: String,
    val icon: ImageVector,
    val iconSelected: ImageVector
) {
    DASHBOARD("Home", Icons.Outlined.Dashboard, Icons.Default.Dashboard),
    TIMELINE("Timeline", Icons.Outlined.History, Icons.Default.History),
    FUEL("Fuel", Icons.Outlined.LocalGasStation, Icons.Default.LocalGasStation),
    COSTS("Costs", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    MORE("More", Icons.Outlined.MoreHoriz, Icons.Default.MoreHoriz);

    fun displayLabel(fuelType: FuelType = DisplayUnits.fuelType): String =
        if (this == FUEL && fuelType.isElectric) "Charge" else label

    fun displayIcon(selected: Boolean, fuelType: FuelType = DisplayUnits.fuelType): ImageVector =
        if (this == FUEL && fuelType.isElectric) {
            if (selected) Icons.Default.EvStation else Icons.Outlined.EvStation
        } else {
            if (selected) iconSelected else icon
        }
}

enum class MoreDestination(val title: String) {
    HUB("More"),
    MAINTENANCE("Maintenance & Reminders"),
    TRIPS("Trips"),
    VEHICLE("Garage"),
    DOCUMENTS("Documents"),
    VALUE("Value & Depreciation"),
    SETTINGS("Reports & Settings")
}
