package com.carcoststats.app

import android.app.Application
import android.content.Context
import com.carcoststats.app.data.BackupManager
import com.carcoststats.app.data.DisplayUnits
import com.carcoststats.app.data.EconomyUnit
import com.carcoststats.app.data.NumberStyle
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** Saves the stack trace of an uncaught crash so the next launch can show it (see MainActivity). */
class CarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching {
            val prefs = getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)
            prefs.getString("economy_unit", null)?.let { raw -> runCatching { EconomyUnit.valueOf(raw) }.getOrNull() }
                ?.let { DisplayUnits.economy = it }
            prefs.getString("number_style", null)?.let { raw -> runCatching { NumberStyle.valueOf(raw) }.getOrNull() }
                ?.let { DisplayUnits.numberStyle = it }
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
