package com.carcoststats.app.platform.auto

import android.content.Intent
import androidx.car.app.CarAppService

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.carcoststats.app.domain.costs.attentionItems
import androidx.car.app.validation.HostValidator
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.domain.costs.buildAutoSummaryRows
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.carcoststats.app.data.db.CarCostDataState
import androidx.core.graphics.drawable.IconCompat
import com.carcoststats.app.ui.common.brandLogoBitmap
import com.carcoststats.app.ui.common.formatKm
import kotlinx.coroutines.launch

class CarCompanionCarAppService : CarAppService() {
    /**
     * Only genuine car hosts (Android Auto, cars with Google built-in) may bind to this service. The
     * list is the one shipped with the Car App Library. The "allow all hosts" validator is not used,
     * because it would let any app on the phone bind and read the screen's content.
     */
    override fun createHostValidator(): HostValidator =
        if (AutoCompat.isDebuggable(applicationContext) || AutoCompat.allowAllHosts(applicationContext)) {
            // Debug builds and the troubleshooting switch in Settings accept any host.
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }

    override fun onCreateSession(): Session {
        return object : Session() {
            override fun onCreateScreen(intent: Intent): Screen {
                return CarCompanionAutoScreen(carContext)
            }
        }
    }
}

class CarCompanionAutoScreen(carContext: CarContext) : Screen(carContext) {

    // The same shared repository the phone app uses: one database connection, no second helper on the file.
    private val repo by lazy { CarCostRepository.getInstance(carContext.applicationContext) }
    private var loadedState: CarCostDataState? = null
    private var loadError: String? = null
    private var logo: CarIcon? = null
    private var logoFor: String? = null
    private var loaded = false
    private var updatedAt: String = ""

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                reload()
            }
        })
        // Live updates: when the phone app saves something, the car screen follows without a manual refresh.
        // Guarded: an exception escaping from here would close the app on the car display.
        lifecycleScope.launch {
            runCatching {
                repo.state.collect { fresh ->
                    if (loaded) {
                        loadedState = fresh
                        stamp()
                        invalidate()
                    }
                }
            }.onFailure { loadError = it.message ?: it.javaClass.simpleName }
        }
    }

    private fun stamp() {
        updatedAt = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    }

    /**
     * Loads data off the main thread, then asks the car host for a fresh template. Any failure is shown on
     * the car screen instead of escaping: an exception thrown here would close the app on the car display.
     */
    private fun reload() {
        lifecycleScope.launch {
            runCatching { repo.refresh() }
                .onSuccess { loadedState = repo.state.value; loadError = null; loaded = true; stamp() }
                .onFailure { loadError = it.message ?: it.javaClass.simpleName }
            invalidate()
        }
    }

    private fun message(title: String, detail: String): Template =
        ListTemplate.Builder()
            .setTitle(carContext.getString(R.string.auto_app_title))
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(
                ItemList.Builder().addItem(Row.Builder().setTitle(title).addText(detail).build()).build()
            )
            .setActionStrip(refreshStrip())
            .build()

    private fun refreshStrip(): ActionStrip = ActionStrip.Builder()
        .addAction(
            Action.Builder()
                .setTitle(if (updatedAt.isBlank()) carContext.getString(R.string.auto_refresh) else carContext.getString(R.string.auto_refresh_at, updatedAt))
                .setOnClickListener { reload() }
                .build()
        )
        .build()

    /** How many rows this car allows in a list; exceeding it makes the host reject the template. */
    private fun listLimit(): Int = runCatching {
        carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
    }.getOrDefault(6).coerceIn(1, 12)

    /** The maker's logo for the vehicle name, cached so the bitmap is not rebuilt on every template. */
    private fun logoFor(vehicleName: String, make: String): CarIcon? {
        val key = "$make|$vehicleName"
        if (logoFor == key) return logo
        logo = runCatching {
            brandLogoBitmap(carContext, vehicleName, make)?.let { CarIcon.Builder(IconCompat.createWithBitmap(it)).build() }
        }.getOrNull()
        logoFor = key
        return logo
    }

    override fun onGetTemplate(): Template {
        loadError?.let { err -> if (loadedState == null) return message(carContext.getString(R.string.auto_load_error_title), err.take(120)) }
        val state = loadedState ?: return message(carContext.getString(R.string.auto_loading_title), carContext.getString(R.string.auto_loading_detail))

        if (!state.hasVehicles) {
            return MessageTemplate.Builder("Open My Car Companion on your phone to add your first vehicle.")
                .setTitle(carContext.getString(R.string.auto_app_title))
                .setHeaderAction(Action.APP_ICON)
                .setActionStrip(refreshStrip())
                .build()
        }

        // Car name with the last odometer reading beside it
        val title = "${state.carProfile.name.ifBlank { carContext.getString(R.string.auto_default_car_name) }} \u2022 ${formatKm(state.odometerKm)}"
        val icon = logoFor(state.carProfile.name, state.carProfile.make)
        val attention = state.attentionItems()

        val listBuilder = ItemList.Builder()
        buildAutoSummaryRows(state, limit = listLimit()).forEachIndexed { index, row ->
            val builder = Row.Builder().setTitle(row.title.take(120))
            if (row.detail.isNotBlank()) builder.addText(row.detail.take(160))   // the host rejects empty text lines
            if (index == 0) {
                if (icon != null) builder.setImage(icon, Row.IMAGE_TYPE_ICON)
                if (attention.isNotEmpty()) {
                    builder.setBrowsable(true).setOnClickListener {
                        screenManager.push(CarCompanionAttentionScreen(carContext, state))
                    }
                }
            }
            listBuilder.addItem(builder.build())
        }

        return ListTemplate.Builder()
            .setTitle(title)
            .setHeaderAction(Action.APP_ICON)
            .setActionStrip(refreshStrip())
            .setSingleList(listBuilder.build())
            .build()
    }
}

class CarCompanionAttentionScreen(
    carContext: CarContext,
    private val state: CarCostDataState
) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val items = state.attentionItems()
        val limit = runCatching {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
        }.getOrDefault(6).coerceIn(1, 12)
        val listBuilder = ItemList.Builder()
        if (items.isEmpty()) {
            listBuilder.addItem(Row.Builder().setTitle("Everything is up to date").build())
        } else {
            items.take(limit).forEach { item ->
                val b = Row.Builder().setTitle(item.title.take(120))
                if (item.detail.isNotBlank()) b.addText(item.detail.take(160))
                listBuilder.addItem(b.build())
            }
        }
        return ListTemplate.Builder()
            .setTitle("Needs attention")
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}
