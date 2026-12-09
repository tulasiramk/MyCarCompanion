package com.carcoststats.app.ui.settings

import com.carcoststats.app.R
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.backup.BackupPasswordRequiredException
import com.carcoststats.app.data.backup.BackupPreview
import com.carcoststats.app.data.backup.RestoreMode
import com.carcoststats.app.data.db.CarCostRepository
import com.carcoststats.app.data.model.AppColorScheme
import com.carcoststats.app.data.model.AppTextSize
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.platform.report.PdfExporter
import com.carcoststats.app.data.documents.DocumentStore
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.platform.work.Scheduler
import com.carcoststats.app.platform.security.AppLock
import com.carcoststats.app.platform.widget.QuickAddWidgetProvider
import com.carcoststats.app.ui.common.AppEventBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingRestore(
    val preview: BackupPreview,
    val hasExistingData: Boolean,
    internal val staged: BackupManager.StagedBackup
)

class SettingsViewModel(
    application: Application,
    private val repository: CarCostRepository
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = application.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _colorScheme = MutableStateFlow(loadColorScheme())
    val colorScheme: StateFlow<AppColorScheme> = _colorScheme.asStateFlow()

    private val _textSize = MutableStateFlow(loadTextSize())
    val textSize: StateFlow<AppTextSize> = _textSize.asStateFlow()

    private val _autoBackupEnabled = MutableStateFlow(prefs.getBoolean(BackupManager.KEY_ENABLED, false))
    val autoBackupEnabled: StateFlow<Boolean> = _autoBackupEnabled.asStateFlow()

    private val _autoBackupUri = MutableStateFlow(prefs.getString(BackupManager.KEY_URI, null))
    val autoBackupUri: StateFlow<String?> = _autoBackupUri.asStateFlow()

    private val _autoBackupPassphraseSet = MutableStateFlow(BackupManager.hasAutoBackupPassphrase(appContext))
    val autoBackupPassphraseSet: StateFlow<Boolean> = _autoBackupPassphraseSet.asStateFlow()

    fun setAutoBackupPassphrase(passphrase: String?) {
        val saved = BackupManager.setAutoBackupPassphrase(appContext, passphrase)
        if (!saved) _backupStatus.value = appContext.getString(R.string.settings_auto_encrypt_failed)
        _autoBackupPassphraseSet.value = BackupManager.hasAutoBackupPassphrase(appContext)
        if (_autoBackupEnabled.value && _autoBackupUri.value != null) {
            BackupManager.onDataChanged(appContext)
        }
    }

    private val _lastBackupMs = MutableStateFlow(prefs.getLong(BackupManager.KEY_LAST_SUCCESS, 0L))
    val lastBackupMs: StateFlow<Long> = _lastBackupMs.asStateFlow()

    private val _lastBackupError = MutableStateFlow(prefs.getString(BackupManager.KEY_LAST_ERROR, null))
    val lastBackupError: StateFlow<String?> = _lastBackupError.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(AppLock.KEY_ENABLED, false))
    val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
        when (key) {
            BackupManager.KEY_LAST_SUCCESS -> _lastBackupMs.value = p.getLong(BackupManager.KEY_LAST_SUCCESS, 0L)
            BackupManager.KEY_LAST_ERROR -> _lastBackupError.value = p.getString(BackupManager.KEY_LAST_ERROR, null)
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onCleared()
    }

    private fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        return runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.SYSTEM)
    }

    private fun loadColorScheme(): AppColorScheme {
        val raw = prefs.getString("color_scheme", AppColorScheme.SLATE_BLUE.name) ?: AppColorScheme.SLATE_BLUE.name
        return runCatching { AppColorScheme.valueOf(raw) }.getOrDefault(AppColorScheme.SLATE_BLUE)
    }

    private fun loadTextSize(): AppTextSize {
        val raw = prefs.getString("text_size", AppTextSize.STANDARD.name) ?: AppTextSize.STANDARD.name
        return runCatching { AppTextSize.valueOf(raw) }.getOrDefault(AppTextSize.STANDARD)
    }


    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
        _themeMode.value = mode
    }

    fun setColorScheme(scheme: AppColorScheme) {
        prefs.edit().putString("color_scheme", scheme.name).apply()
        _colorScheme.value = scheme
    }

    fun setEconomyUnit(unit: com.carcoststats.app.data.model.EconomyUnit) {
        prefs.edit().putString("economy_unit", unit.name).apply()
        com.carcoststats.app.data.model.DisplayUnits.economy = unit
    }

    fun setCurrency(symbol: String) {
        viewModelScope.launch { repository.setCurrency(symbol); AppEventBus.afterDataChange(appContext) }
    }

    fun setNumberStyle(style: com.carcoststats.app.data.model.NumberStyle) {
        prefs.edit().putString("number_style", style.name).apply()
        com.carcoststats.app.data.model.DisplayUnits.numberStyle = style
    }

    fun setTextSize(size: AppTextSize) {
        prefs.edit().putString("text_size", size.name).apply()
        _textSize.value = size
    }


    fun setAppLockEnabled(enabled: Boolean) {
        if (enabled && !AppLock.canAuthenticate(appContext)) {
            _backupStatus.value = "Set up a screen lock or fingerprint in your phone's settings first."
            return
        }
        prefs.edit().putBoolean(AppLock.KEY_ENABLED, enabled).apply()
        _appLockEnabled.value = enabled
        runCatching { QuickAddWidgetProvider.refresh(appContext) }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(BackupManager.KEY_ENABLED, enabled).apply()
        _autoBackupEnabled.value = enabled
        Scheduler.refreshBackupPeriodic(appContext)
        if (enabled) BackupManager.onDataChanged(appContext)
    }

    fun registerAutoBackupUri(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit()
            .putString(BackupManager.KEY_URI, uri.toString())
            .putBoolean(BackupManager.KEY_ENABLED, true)
            .remove(BackupManager.KEY_LAST_ERROR)
            .apply()
        _autoBackupUri.value = uri.toString()
        _autoBackupEnabled.value = true
        _lastBackupError.value = null
        Scheduler.refreshBackupPeriodic(appContext)
        BackupManager.onDataChanged(appContext)
        _backupStatus.value = "Auto-backup is on. Changes are saved to that file in the background."
    }

    /** Makes [uri] the auto-backup target if the app holds write access to it. Returns false otherwise. */
    private fun linkRestoredFile(uri: Uri): Boolean {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val writable = appContext.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isWritePermission }
        if (!writable) return false
        prefs.edit()
            .putString(BackupManager.KEY_URI, uri.toString())
            .putBoolean(BackupManager.KEY_ENABLED, true)
            .remove(BackupManager.KEY_LAST_ERROR)
            .apply()
        _autoBackupUri.value = uri.toString()
        _autoBackupEnabled.value = true
        _lastBackupError.value = null
        Scheduler.refreshBackupPeriodic(appContext)
        return true
    }

    private val _passwordPromptUri = MutableStateFlow<Pair<Uri, Boolean>?>(null)
    val passwordPromptUri: StateFlow<Pair<Uri, Boolean>?> = _passwordPromptUri.asStateFlow()

    fun dismissPasswordPrompt() {
        _passwordPromptUri.value = null
        _backupStatus.value = "Restore cancelled. Your data was not changed."
    }

    fun submitRestorePassphrase(passphrase: String) {
        val (uri, link) = _passwordPromptUri.value ?: return
        _passwordPromptUri.value = null
        startRestore(uri, linkAsAutoBackup = link, passphrase = passphrase)
    }

    fun exportBackupToUri(uri: Uri, passphrase: String? = null) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { BackupManager.writeToUri(appContext, uri, passphrase) }
            }.onSuccess {
                _backupStatus.value = if (passphrase.isNullOrEmpty()) {
                    "Backup saved (all vehicles and receipts)."
                } else {
                    "Encrypted backup saved (all vehicles, receipts, and documents)."
                }
            }.onFailure { err ->
                _backupStatus.value = "Backup failed: ${err.message}"
            }
        }
    }

    private val _pendingRestore = MutableStateFlow<PendingRestore?>(null)
    /** A backup that has been read and validated and is waiting for the user's confirmation. */
    val pendingRestore: StateFlow<PendingRestore?> = _pendingRestore.asStateFlow()

    /**
     * Step 1 of a restore: read and validate the file without changing any data, then expose a
     * preview. Nothing is overwritten until [confirmRestore] is called.
     */
    fun restoreBackupFromUri(uri: Uri) = startRestore(uri, linkAsAutoBackup = false)

    /**
     * First-start flow: the user picked an existing backup file (e.g. on Google Drive). After the restore
     * is confirmed and applied, that same file becomes the auto-backup target.
     */
    fun restoreAndLinkBackup(uri: Uri) = startRestore(uri, linkAsAutoBackup = true)

    /** File to link as the auto-backup target once its restore has succeeded. */
    private var linkAfterRestore: Uri? = null

    private fun startRestore(uri: Uri, linkAsAutoBackup: Boolean, passphrase: String? = null) {
        linkAfterRestore = if (linkAsAutoBackup) uri else null
        viewModelScope.launch {
            _backupStatus.value = "Checking backup file..."
            runCatching { withContext(Dispatchers.IO) { BackupManager.inspect(appContext, uri, passphrase) } }
                .onSuccess { staged ->
                    if (!staged.validation.isValid) {
                        withContext(Dispatchers.IO) { BackupManager.discard(appContext) }
                        linkAfterRestore = null
                        _backupStatus.value = "Restore cancelled. This backup is damaged and was not used: " +
                            staged.validation.errors.take(3).joinToString(" ")
                    } else {
                        _backupStatus.value = null
                        _pendingRestore.value = PendingRestore(
                            preview = staged.preview,
                            hasExistingData = repository.state.value.hasVehicles,
                            staged = staged
                        )
                    }
                }
                .onFailure { err ->
                    linkAfterRestore = null
                    if (err is BackupPasswordRequiredException) {
                        _backupStatus.value = null
                        _passwordPromptUri.value = uri to linkAsAutoBackup
                    } else {
                        _backupStatus.value = "Restore failed: ${err.message}. Your data was not changed."
                    }
                }
        }
    }

    fun cancelRestore() {
        _pendingRestore.value = null
        linkAfterRestore = null
        viewModelScope.launch { withContext(Dispatchers.IO) { BackupManager.discard(appContext) } }
        _backupStatus.value = "Restore cancelled. Your data was not changed."
    }

    /** Step 2: apply the validated backup (after a safety copy when replacing existing data). */
    fun confirmRestore(mode: RestoreMode) {
        val pending = _pendingRestore.value ?: return
        _pendingRestore.value = null
        val linkUri = linkAfterRestore
        linkAfterRestore = null
        viewModelScope.launch {
            _backupStatus.value = "Restoring..."
            val outcome = runCatching {
                if (mode == RestoreMode.REPLACE && pending.hasExistingData) {
                    withContext(Dispatchers.IO) { BackupManager.createSafetyBackup(appContext) }
                }
                val restored = repository.restoreBackup(pending.staged.parsed.payload, mode)
                AppEventBus.notifyRestoreCompleted()
                restored
            }
            outcome.onSuccess { res ->
                val failedReceipts = runCatching {
                    withContext(Dispatchers.IO) { BackupManager.commitReceipts(appContext, pending.staged) }
                }.getOrDefault(pending.staged.stagedReceiptCount)
                withContext(Dispatchers.IO) { BackupManager.discard(appContext) }
                // Locker and receipt files that no record refers to any more are removed (privacy: no stray copies)
                runCatching { DocumentStore.purgeUnreferenced(appContext, repository.allDocumentPaths()) }
                runCatching { ReceiptStore.purgeUnreferenced(appContext, repository.allReceiptPaths()) }
                _backupStatus.value = buildString {
                    if (mode == RestoreMode.MERGE) {
                        append("Merged: added ${res.vehicles} vehicle(s), ${res.fuel} fuel, ${res.expenses} expense, ${res.reminders} reminder, ${res.maintenance} service, ${res.trips} trip and ${res.documents} document entries")
                        if (res.skippedDuplicates > 0) append(" (${res.skippedDuplicates} duplicates skipped)")
                    } else {
                        append("Restored ${res.vehicles} vehicle(s): ${res.fuel} fuel, ${res.expenses} expense, ${res.reminders} reminder, ${res.maintenance} service, ${res.trips} trip and ${res.documents} document entries")
                    }
                    val files = pending.staged.stagedReceiptCount
                    append(" and ${files - failedReceipts} attached file(s).")
                    if (failedReceipts > 0) append(" $failedReceipts file(s) could not be copied.")
                }
                // The file the user restored from keeps being updated automatically from now on
                val linked = linkUri != null && linkRestoredFile(linkUri)
                if (linkUri != null) {
                    _backupStatus.value = _backupStatus.value + if (linked) {
                        " Auto-backup is now on and keeps saving to that same file."
                    } else {
                        " That file can't be written to, so auto-backup is off. Choose a backup file in Settings (gear icon) to turn it on."
                    }
                }
                AppEventBus.afterDataChange(appContext)
            }.onFailure { err ->
                withContext(Dispatchers.IO) { BackupManager.discard(appContext) }
                _backupStatus.value = "Restore failed: ${err.message}. Your existing data was not changed."
            }
        }
    }

    fun importCsvFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val csvText = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Could not read CSV file")
                }
                repository.importCsv(csvText)
            }.onSuccess { r ->
                _backupStatus.value = buildString {
                    append("Imported ${r.fuel.size} fuel and ${r.expenses.size} expense logs from CSV.")
                    if (r.skippedDuplicates > 0) append(" ${r.skippedDuplicates} already existed and were skipped.")
                    if (r.skippedInvalid > 0) append(" ${r.skippedInvalid} rows were skipped (invalid date or number).")
                    if (r.ignoredRows > 0) append(" ${r.ignoredRows} service/document/trip rows are export-only and were ignored.")
                }
                AppEventBus.afterDataChange(appContext)
            }.onFailure { err ->
                _backupStatus.value = "CSV import failed: ${err.message}"
            }
        }
    }

    fun exportPdfReport(range: DateRange = DateRange.ALL, onDone: (Uri?) -> Unit) {
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                runCatching { PdfExporter.export(appContext, repository.state.value, range, repository.readCostOptions(repository.state.value.activeVehicleId)) }.getOrNull()
            }
            onDone(uri)
        }
    }


    fun getCsvExportText(): String = repository.buildCsvSummary()
}
