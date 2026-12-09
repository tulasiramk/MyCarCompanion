package com.carcoststats.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.carcoststats.app.platform.app.CarApp
import com.carcoststats.app.platform.security.AppLock
import com.carcoststats.app.ui.navigation.AppNavigation
import com.carcoststats.app.ui.navigation.AppRoutes
import java.io.File

class MainActivity : FragmentActivity() {

    private var locked by mutableStateOf(false)
    private var pendingAction by mutableStateOf<String?>(null)
    private var lastStopElapsed = 0L
    private var promptShowing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        val lockEligible = AppLock.isEnabled(this) && AppLock.canAuthenticate(this)
        locked = if (savedInstanceState != null) {
            savedInstanceState.getBoolean(STATE_LOCKED, lockEligible) && lockEligible
        } else {
            lockEligible
        }
        lastStopElapsed = savedInstanceState?.getLong(STATE_LAST_STOP_ELAPSED, 0L) ?: 0L
        pendingAction = intent?.getStringExtra(EXTRA_QUICK_ACTION)

        setContent {
            var crashText by remember {
                mutableStateOf(
                    runCatching {
                        File(filesDir, CarApp.CRASH_FILE).takeIf { it.exists() }?.readText()
                    }.getOrNull()
                )
            }
            if (crashText != null) {
                val text = crashText!!
                val clipboard = LocalClipboardManager.current
                MaterialTheme {
                    AlertDialog(
                        onDismissRequest = {
                            runCatching { File(filesDir, CarApp.CRASH_FILE).delete() }
                            crashText = null
                        },
                        title = { Text(stringResource(R.string.crash_dialog_title)) },
                        text = {
                            Text(
                                text.take(3500),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        },
                        confirmButton = {
                            Button(onClick = { clipboard.setText(AnnotatedString(text)) }) {
                                Text(stringResource(R.string.crash_dialog_copy))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                runCatching { File(filesDir, CarApp.CRASH_FILE).delete() }
                                crashText = null
                            }) { Text(stringResource(R.string.crash_dialog_dismiss)) }
                        }
                    )
                }
            } else {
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
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_LOCKED, locked)
        outState.putLong(STATE_LAST_STOP_ELAPSED, lastStopElapsed)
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
        if (locked && lastStopElapsed > 0L && elapsed < AppLock.graceMs(this) && AppLock.isEnabled(this)) {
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
            .setTitle(getString(R.string.unlock_title))
            .setSubtitle(getString(R.string.unlock_subtitle))
            .setAllowedAuthenticators(AppLock.authenticators())
            .apply {
                // Below Android 11 the device PIN cannot be offered, so the prompt needs its own cancel button
                if (android.os.Build.VERSION.SDK_INT < 30) setNegativeButtonText(getString(R.string.unlock_cancel))
            }
            .build()
        prompt.authenticate(info)
    }

    companion object {
        private const val STATE_LOCKED = "app_locked"
        private const val STATE_LAST_STOP_ELAPSED = "last_stop_elapsed"
        const val EXTRA_QUICK_ACTION = AppRoutes.EXTRA_QUICK_ACTION
        const val ACTION_ADD_FUEL = AppRoutes.ACTION_ADD_FUEL
        const val ACTION_ADD_EXPENSE = AppRoutes.ACTION_ADD_EXPENSE
        const val ACTION_OPEN_REMINDERS = AppRoutes.ACTION_OPEN_REMINDERS
    }
}
