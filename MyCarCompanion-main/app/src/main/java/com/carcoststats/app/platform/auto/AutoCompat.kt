package com.carcoststats.app.platform.auto

import android.content.Context
import android.content.pm.ApplicationInfo

/**
 * Android Auto compatibility switches.
 *
 * The car screen normally accepts only Google's known car hosts. Some head units, Android Auto beta builds and
 * desktop test heads are signed differently and get refused, so the app never appears. The troubleshooting switch
 * lets any host bind. It is off by default, because it would let any app that claims to be a car host read the
 * summary shown on the car screen (odometer, next service, costs).
 */
object AutoCompat {
    private const val PREFS = "app_settings_prefs"
    private const val KEY_ALLOW_ALL = "auto_allow_all_hosts"
    const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"

    fun allowAllHosts(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ALLOW_ALL, false)

    fun setAllowAllHosts(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ALLOW_ALL, enabled).apply()
    }

    fun isDebuggable(context: Context): Boolean =
        context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** Version of the installed Android Auto app, or null when it cannot be found or seen. */
    fun androidAutoVersion(context: Context): String? = runCatching {
        context.packageManager.getPackageInfo(ANDROID_AUTO_PACKAGE, 0).versionName ?: "?"
    }.getOrNull()
}
