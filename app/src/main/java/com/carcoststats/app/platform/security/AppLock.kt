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

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)
}
