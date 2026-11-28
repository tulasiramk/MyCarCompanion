package com.carcoststats.app.auto

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import com.carcoststats.app.data.CarCostDatabaseHelper
import com.carcoststats.app.data.CarCostRepository
import com.carcoststats.app.ui.screens.formatCurrency
import com.carcoststats.app.ui.screens.formatCurrencyDecimal
import com.carcoststats.app.ui.screens.formatKm
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.carcoststats.app.data.CarCostDataState
import kotlinx.coroutines.launch

class CarCompanionCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session {
        return object : Session() {
            override fun onCreateScreen(intent: Intent): Screen {
                return CarCompanionAutoScreen(carContext)
            }
        }
    }
}

class CarCompanionAutoScreen(carContext: CarContext) : Screen(carContext) {

    private val repo by lazy { CarCostRepository(CarCostDatabaseHelper(carContext)) }
    private var loadedState: CarCostDataState? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                reload()
            }
        })
    }

    /** Loads data off the main thread, then asks the car host for a fresh template. */
    private fun reload() {
        lifecycleScope.launch {
            repo.refresh()
            loadedState = repo.state.value
            invalidate()
        }
    }

    private fun loadingTemplate(): Template {
        val list = ItemList.Builder()
            .addItem(Row.Builder().setTitle("Loading...").build())
            .build()
        return ListTemplate.Builder()
            .setTitle("My Car Companion")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(list)
            .build()
    }

    override fun onGetTemplate(): Template {
        val state = loadedState ?: return loadingTemplate()

        val listBuilder = ItemList.Builder()

        if (!state.hasVehicles) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("No vehicle added yet")
                    .addText("Open My Car Companion on your phone to add your first vehicle.")
                    .build()
            )
        } else {
            val profile = state.carProfile
            val stats = state.stats
            val cur = profile.currencySymbol

            listBuilder.addItem(
                Row.Builder()
                    .setTitle("${profile.name} • Odo: ${formatKm(stats.currentOdometerKm)}")
                    .addText("Driven: ${formatKm(stats.totalDistanceKm)}")
                    .build()
            )

            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Total Cost: ${formatCurrency(stats.totalOwnershipCost, cur)}")
                    .addText("Running (incl. EMI Int.): ${formatCurrency(stats.totalRunningCost, cur)} (${formatCurrencyDecimal(stats.runningCostPerKm, cur)}/km)")
                    .build()
            )

            val avgEcon = if (stats.averageFuelEconomyKmPerL > 0) String.format("%.2f km/L", stats.averageFuelEconomyKmPerL) else "--"
            val avgPpl = if (stats.avgPricePerLiter > 0) "${formatCurrencyDecimal(stats.avgPricePerLiter, cur)}/L" else "--"
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Fuel Economy: $avgEcon")
                    .addText("Avg Price: $avgPpl • Fuel/km: ${formatCurrencyDecimal(stats.fuelCostPerKm, cur)}")
                    .build()
        )

            val insDue = profile.insuranceNextDueDate.ifBlank { "Not set" }
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Insurance (${profile.insuranceTermLabel})")
                    .addText("Next Due: $insDue")
                    .build()
            )

            state.reminders.take(2).forEach { rem ->
                val dueInfo = buildString {
                    if (rem.dueDate.isNotBlank()) append("Due: ${rem.dueDate}")
                    if (rem.dueOdometerKm > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("Odo: ${formatKm(rem.dueOdometerKm)}")
                    }
                }.ifBlank { rem.type.label }
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("Reminder: ${rem.title}")
                        .addText(dueInfo)
                        .build()
                )
            }
        }

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { reload() }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setTitle("My Car Companion")
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(actionStrip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
