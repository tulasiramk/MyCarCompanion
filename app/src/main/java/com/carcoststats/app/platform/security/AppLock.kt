package com.carcoststats.app.platform.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL

object AppLock {
    const val KEY_ENABLED = "app_lock_enabled"

    fun authenticators(): Int =
        if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK

    fun canAuthenticate(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS

    const val KEY_GRACE_MS = "app_lock_grace_ms"
    const val DEFAULT_GRACE_MS = 30_000L

    /** How long the app stays unlocked after you leave it (for example to pick a photo). */
    fun graceMs(context: Context): Long =
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
            .getLong(KEY_GRACE_MS, DEFAULT_GRACE_MS).coerceIn(0L, 10 * 60_000L)

    fun setGraceMs(context: Context, ms: Long) {
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
            .edit().putLong(KEY_GRACE_MS, ms).apply()
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)
}
