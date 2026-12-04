package com.carcoststats.app.platform.app

import android.app.Application
import android.content.Context
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.EconomyUnit
import com.carcoststats.app.data.model.NumberStyle
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import com.carcoststats.app.data.model.PREF_CURRENCY

/** Saves the stack trace of an uncaught crash so the next launch can show it (see MainActivity). */
class CarApp : Application() {
    lateinit var container: AppContainer
        private set
    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        runCatching {
            val prefs = getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
            prefs.getString("economy_unit", null)?.let { raw -> runCatching { EconomyUnit.valueOf(raw) }.getOrNull() }
                ?.let { DisplayUnits.economy = it }
            prefs.getString("number_style", null)?.let { raw -> runCatching { NumberStyle.valueOf(raw) }.getOrNull() }
                ?.let { DisplayUnits.numberStyle = it }
            prefs.getString(com.carcoststats.app.data.model.PREF_CURRENCY, null)?.takeIf { it.isNotBlank() }
                ?.let { DisplayUnits.currency = it }
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                File(filesDir, CRASH_FILE).writeText("Thread: ${thread.name}\n$sw")
            }
            previous?.uncaughtException(thread, error)
        }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"
    }
}
