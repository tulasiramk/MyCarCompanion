package com.carcoststats.app.platform.auto

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.domain.costs.buildAutoSummaryRows
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.carcoststats.app.data.db.CarCostDataState
import kotlinx.coroutines.launch

class CarCompanionCarAppService : CarAppService() {
    /**
     * Only genuine car hosts (Android Auto, cars with Google built-in) may bind to this service. The
     * list is the one shipped with the Car App Library. The "allow all hosts" validator is not used,
     * because it would let any app on the phone bind and read the screen's content.
     */
    override fun createHostValidator(): HostValidator =
        HostValidator.Builder(applicationContext)
            .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
            .build()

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

    /** How many rows this car allows in a list; exceeding it makes the host reject the template. */
    private fun listLimit(): Int = runCatching {
        carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
    }.getOrDefault(6).coerceIn(1, 12)

    override fun onGetTemplate(): Template {
        val state = loadedState ?: return loadingTemplate()

        val listBuilder = ItemList.Builder()
        buildAutoSummaryRows(state, limit = listLimit()).forEach { row ->
            val builder = Row.Builder().setTitle(row.title)
            if (row.detail.isNotBlank()) builder.addText(row.detail)   // the host rejects empty text lines
            listBuilder.addItem(builder.build())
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
