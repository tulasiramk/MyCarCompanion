package com.carcoststats.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.carcoststats.app.platform.security.AppLock
import com.carcoststats.app.ui.navigation.AppNavigation
import com.carcoststats.app.ui.navigation.AppRoutes

class MainActivity : FragmentActivity() {

    private var locked by mutableStateOf(false)
    private var pendingAction by mutableStateOf<String?>(null)
    private var lastStopElapsed = 0L
    private var promptShowing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        locked = AppLock.isEnabled(this) && AppLock.canAuthenticate(this)
        pendingAction = intent?.getStringExtra(EXTRA_QUICK_ACTION)

        setContent {
            AppNavigation(
                locked = locked,
                pendingAction = pendingAction,
                onPendingActionConsumed = { pendingAction = null },
                onPromptUnlock = ::promptUnlock,
                onAppLockChanged = { enabled ->
                    if (enabled) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingAction = intent.getStringExtra(EXTRA_QUICK_ACTION)
    }

    override fun onStop() {
        super.onStop()
        lastStopElapsed = SystemClock.elapsedRealtime()
        if (!isChangingConfigurations && AppLock.isEnabled(this) && AppLock.canAuthenticate(this)) {
            locked = true
        }
    }

    override fun onStart() {
        super.onStart()
        val elapsed = SystemClock.elapsedRealtime() - lastStopElapsed
        if (locked && lastStopElapsed > 0L && elapsed < LOCK_GRACE_MS && AppLock.isEnabled(this)) {
            locked = false
        }
    }

    private fun promptUnlock() {
        if (promptShowing) return
        promptShowing = true
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    promptShowing = false
                    locked = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    promptShowing = false
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock My Car Companion")
            .setSubtitle("Verify your identity to view your vehicle records")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    companion object {
        const val EXTRA_QUICK_ACTION = AppRoutes.EXTRA_QUICK_ACTION
        const val ACTION_ADD_FUEL = AppRoutes.ACTION_ADD_FUEL
        const val ACTION_ADD_EXPENSE = AppRoutes.ACTION_ADD_EXPENSE
        const val ACTION_OPEN_REMINDERS = AppRoutes.ACTION_OPEN_REMINDERS
        private const val LOCK_GRACE_MS = 30_000L
    }
}
