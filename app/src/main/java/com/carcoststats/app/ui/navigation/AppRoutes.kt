package com.carcoststats.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.ui.graphics.vector.ImageVector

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
    MORE("More", Icons.Outlined.MoreHoriz, Icons.Default.MoreHoriz)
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
