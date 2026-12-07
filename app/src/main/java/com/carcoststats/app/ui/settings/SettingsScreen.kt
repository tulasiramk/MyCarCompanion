package com.carcoststats.app.ui.settings

import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

import com.carcoststats.app.ui.vehicle.components.*

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.carcoststats.app.data.model.AppColorScheme
import com.carcoststats.app.data.model.AppTextSize
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.ui.theme.swatchColorFor
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.ui.common.ScenarioAdjustFields
import com.carcoststats.app.ui.common.formatSignedPercent
import com.carcoststats.app.ui.common.parseScenarioAdjustments

/**
 * App-wide settings: currency and units, appearance, depreciation defaults, backup and data, app lock.
 * Opened from the gear icon in the top bar. Anything that differs per car (details, loan, insurance,
 * archiving) lives in Garage.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    profile: CarProfile,
    themeMode: AppThemeMode,
    colorScheme: AppColorScheme,
    textSize: AppTextSize,
    autoBackupEnabled: Boolean,
    autoBackupUri: String?,
    backupStatus: String?,
    lastBackupMs: Long,
    lastBackupError: String?,
    appLockEnabled: Boolean,
    onSetAppLockEnabled: (Boolean) -> Unit,
    onExportPdf: (DateRange, (Uri?) -> Unit) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetColorScheme: (AppColorScheme) -> Unit,
    onSetTextSize: (AppTextSize) -> Unit,
    onSetCurrency: (String) -> Unit,
    onSetEconomyUnit: (com.carcoststats.app.data.model.EconomyUnit) -> Unit,
    onSetNumberStyle: (com.carcoststats.app.data.model.NumberStyle) -> Unit,
    globalDepreciation: com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings = com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings(),
    onSaveGlobalDepreciation: (com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings) -> Unit = {},
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onRegisterAutoBackupUri: (Uri) -> Unit,
    onExportBackupUri: (Uri, String?) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onImportCsvUri: (Uri) -> Unit,
    onGetCsvExport: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPdfRangeDialog by remember { mutableStateOf(false) }
    var showEncryptPrompt by remember { mutableStateOf(false) }
    var expandAutoHelp by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf<String?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportBackupUri(uri, backupPassphrase)
        }
        backupPassphrase = null
    }

    val selectAutoBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let(onRegisterAutoBackupUri) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onRestoreBackupUri) }

    val openCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportCsvUri) }


    var expandGeneralFolder by remember { mutableStateOf(true) }
    var expandAppearanceFolder by remember { mutableStateOf(false) }
    var expandBackupFolder by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // General: app-wide currency and units (applies to every vehicle)
        item {
            FolderCard(
                title = stringResource(R.string.settings_general),
                subtitle = "${com.carcoststats.app.data.model.DisplayUnits.currency} \u2022 ${com.carcoststats.app.data.model.DisplayUnits.economy.label} \u2022 ${com.carcoststats.app.data.model.DisplayUnits.numberStyle.label} numbers",
                expanded = expandGeneralFolder,
                onToggle = { expandGeneralFolder = !expandGeneralFolder }
            ) {
                Text(stringResource(R.string.settings_currency_all_vehicles), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.carcoststats.app.data.model.CURRENCY_OPTIONS.forEach { sym ->
                        FilterChip(
                            selected = com.carcoststats.app.data.model.DisplayUnits.currency == sym,
                            onClick = { onSetCurrency(sym) },
                            label = { Text(sym) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_mileage_shown_as), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.carcoststats.app.data.model.EconomyUnit.entries.forEach { unit ->
                        FilterChip(
                            selected = com.carcoststats.app.data.model.DisplayUnits.economy == unit,
                            onClick = { onSetEconomyUnit(unit) },
                            label = { Text(unit.label) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_number_grouping), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.carcoststats.app.data.model.NumberStyle.entries.forEach { style ->
                        FilterChip(
                            selected = com.carcoststats.app.data.model.DisplayUnits.numberStyle == style,
                            onClick = { onSetNumberStyle(style) },
                            label = { Text("${style.label} (${style.example})") }
                        )
                    }
                }
            }
        }

        // App Appearance
        item {
            FolderCard(
                title = stringResource(R.string.settings_app_appearance),
                subtitle = "${themeMode.label} • ${colorScheme.label} • ${textSize.label}",
                expanded = expandAppearanceFolder,
                onToggle = { expandAppearanceFolder = !expandAppearanceFolder }
            ) {
                Text(stringResource(R.string.settings_app_theme), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_colour_scheme), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppColorScheme.entries.filter { it != AppColorScheme.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }.forEach { scheme ->
                        FilterChip(
                            selected = colorScheme == scheme,
                            onClick = { onSetColorScheme(scheme) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatchColorFor(scheme))
                                )
                            },
                            label = { Text(scheme.label) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_text_size), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextSize.entries.forEach { sizeOption ->
                        FilterChip(
                            selected = textSize == sizeOption,
                            onClick = { onSetTextSize(sizeOption) },
                            label = { Text(sizeOption.label) }
                        )
                    }
                }
            }
        }


        // Depreciation defaults (global; each vehicle can override them in More → Value & Depreciation)
        item {
            var expandDep by remember { mutableStateOf(false) }
            var confirmRestoreProfile by remember { mutableStateOf<com.carcoststats.app.domain.depreciation.DepreciationProfile?>(null) }
            fun fmtNum(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
            var scCons by remember(globalDepreciation.conservativeAdjustPercent) { mutableStateOf(fmtNum(globalDepreciation.conservativeAdjustPercent)) }
            var scAvg by remember(globalDepreciation.averageAdjustPercent) { mutableStateOf(fmtNum(globalDepreciation.averageAdjustPercent)) }
            var scOpt by remember(globalDepreciation.optimisticAdjustPercent) { mutableStateOf(fmtNum(globalDepreciation.optimisticAdjustPercent)) }
            var scError by remember { mutableStateOf<String?>(null) }
            FolderCard(
                title = stringResource(R.string.settings_depreciation_defaults),
                subtitle = "${globalDepreciation.defaultProfile.label.substringBefore(" –").substringBefore(" Schedule")} \u2022 Resale ${formatSignedPercent(globalDepreciation.conservativeAdjustPercent)} / ${formatSignedPercent(globalDepreciation.averageAdjustPercent)} / ${formatSignedPercent(globalDepreciation.optimisticAdjustPercent)}",
                expanded = expandDep,
                onToggle = { expandDep = !expandDep }
            ) {
                Text(stringResource(R.string.settings_global_default_profile), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                com.carcoststats.app.domain.depreciation.DepreciationProfile.entries.forEach { prof ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            onSaveGlobalDepreciation(globalDepreciation.copy(defaultProfile = prof))
                        }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.RadioButton(
                            selected = globalDepreciation.defaultProfile == prof,
                            onClick = { onSaveGlobalDepreciation(globalDepreciation.copy(defaultProfile = prof)) }
                        )
                        Text(prof.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(stringResource(R.string.settings_default_for_new_vehicles), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.carcoststats.app.domain.depreciation.DepreciationProfile.entries.forEach { prof ->
                        FilterChip(
                            selected = globalDepreciation.newVehicleProfile == prof,
                            onClick = { onSaveGlobalDepreciation(globalDepreciation.copy(newVehicleProfile = prof)) },
                            label = { Text(prof.label.substringBefore(" –").substringBefore(" Schedule")) }
                        )
                    }
                }
                Text(stringResource(R.string.settings_default_for_used_vehicles), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.carcoststats.app.domain.depreciation.DepreciationProfile.entries.forEach { prof ->
                        FilterChip(
                            selected = globalDepreciation.usedVehicleProfile == prof,
                            onClick = { onSaveGlobalDepreciation(globalDepreciation.copy(usedVehicleProfile = prof)) },
                            label = { Text(prof.label.substringBefore(" –").substringBefore(" Schedule")) }
                        )
                    }
                }
                Text(stringResource(R.string.garage_resale_scenarios_vs_estimated_value), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                ScenarioAdjustFields(
                    conservative = scCons, average = scAvg, optimistic = scOpt,
                    onConservative = { scCons = it; scError = null },
                    onAverage = { scAvg = it; scError = null },
                    onOptimistic = { scOpt = it; scError = null }
                )
                scError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val parsed = parseScenarioAdjustments(scCons, scAvg, scOpt)
                            val v = parsed.values
                            if (v == null) {
                                scError = parsed.error
                            } else {
                                scError = null
                                onSaveGlobalDepreciation(
                                    globalDepreciation.copy(
                                        conservativeAdjustPercent = v.first,
                                        averageAdjustPercent = v.second,
                                        optimisticAdjustPercent = v.third
                                    )
                                )
                                Toast.makeText(context, "Resale scenarios saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_save_scenarios)) }
                    OutlinedButton(
                        onClick = {
                            scError = null
                            onSaveGlobalDepreciation(
                                globalDepreciation.copy(
                                    conservativeAdjustPercent = com.carcoststats.app.domain.depreciation.DEFAULT_CONSERVATIVE_ADJUST,
                                    averageAdjustPercent = com.carcoststats.app.domain.depreciation.DEFAULT_AVERAGE_ADJUST,
                                    optimisticAdjustPercent = com.carcoststats.app.domain.depreciation.DEFAULT_OPTIMISTIC_ADJUST
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_reset_5_0_5)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { confirmRestoreProfile = com.carcoststats.app.domain.depreciation.DepreciationProfile.STANDARD_15_YEAR },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.garage_restore_standard)) }
                    OutlinedButton(
                        onClick = { confirmRestoreProfile = com.carcoststats.app.domain.depreciation.DepreciationProfile.MARKET_BASED },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.garage_restore_market)) }
                }
                Text(
                    "Vehicle-specific overrides in More → Value & Depreciation always take precedence over global defaults.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            confirmRestoreProfile?.let { target ->
                AlertDialog(
                    onDismissRequest = { confirmRestoreProfile = null },
                    title = { Text(stringResource(R.string.settings_restore_global_schedule)) },
                    text = { Text("Reset global depreciation rates to ${target.label}? Recorded vehicle prices and expenses will not change.") },
                    confirmButton = {
                        Button(onClick = {
                            val rates = if (target == com.carcoststats.app.domain.depreciation.DepreciationProfile.MARKET_BASED) {
                                com.carcoststats.app.domain.depreciation.MARKET_BASED_15_YEAR_RATES
                            } else {
                                com.carcoststats.app.domain.depreciation.STANDARD_15_YEAR_RATES
                            }
                            onSaveGlobalDepreciation(
                                globalDepreciation.copy(
                                    defaultProfile = target,
                                    newVehicleProfile = target,
                                    usedVehicleProfile = target,
                                    customRates = rates
                                )
                            )
                            confirmRestoreProfile = null
                        }) { Text(stringResource(R.string.settings_restore_btn)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmRestoreProfile = null }) { Text("Cancel") }
                    }
                )
            }
        }

        // Folder 6: Auto-Backup, CSV Import & Data
        item {
            FolderCard(
                title = stringResource(R.string.settings_auto_backup_csv_import_data),
                subtitle = if (autoBackupEnabled && autoBackupUri != null) "Auto-backup ON" else "Android OS Backup + JSON/CSV",
                expanded = expandBackupFolder,
                onToggle = { expandBackupFolder = !expandBackupFolder }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_auto_backup_on_every_change), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (autoBackupUri != null) "Linked to backup file" else "Pick a file to enable auto-overwrite",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoBackupEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && autoBackupUri == null) {
                                selectAutoBackupLauncher.launch("my_car_companion_autobackup.zip")
                            } else {
                                onSetAutoBackupEnabled(enabled)
                            }
                        }
                    )
                }
                OutlinedButton(
                    onClick = { selectAutoBackupLauncher.launch("my_car_companion_autobackup.zip") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (autoBackupUri == null) "Choose Backup File (pick Google Drive)" else "Change Backup File") }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showEncryptPrompt = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_save_backup)) }
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_restore_backup)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { openCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_import_csv)) }
                    OutlinedButton(
                        onClick = {
                            val csv = onGetCsvExport()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "${profile.name} Cost Stats CSV")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Car Cost CSV"))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.settings_export_csv)) }
                }
                Text(
                    "Tip: in the file picker choose Drive > My Drive. Every change is then uploaded in the background (waits for internet if offline). Backups include all vehicles and receipts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (autoBackupEnabled && autoBackupUri != null) {
                    val lastText = if (lastBackupMs > 0L) {
                        "Last auto-backup: " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(lastBackupMs))
                    } else "No auto-backup completed yet."
                    Text(lastText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    lastBackupError?.let {
                        Text(
                            "Last attempt failed: $it (will retry automatically)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                backupStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedButton(
                    onClick = { showPdfRangeDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.settings_export_pdf_report)) }
            }
        }

        // Help: getting the app to appear on Android Auto
        item {
            FolderCard(
                title = stringResource(R.string.settings_android_auto_help),
                subtitle = stringResource(R.string.settings_app_not_showing_on_the_car_screen),
                expanded = expandAutoHelp,
                onToggle = { expandAutoHelp = !expandAutoHelp }
            ) {
                val steps = listOf(
                    "1. On your phone open Settings > Connected devices > Android Auto (or the Android Auto app).",
                    "2. Scroll to Version and tap it 10 times, then accept the developer-mode prompt.",
                    "3. Tap the three dots > Developer settings and switch on Unknown sources. This is needed because the app is not installed from Google Play.",
                    "4. Go back to Android Auto > Customize launcher and make sure My Car Companion is ticked.",
                    "5. Unplug and reconnect the phone to the car, or force-stop Android Auto and open it again.",
                    "6. Still missing? In Android Auto's Customize launcher untick and re-tick My Car Companion, update Android Auto from Google Play, and make sure the phone was connected after this app was installed.",
                    "7. If it still does not appear, switch on \"Allow any car host\" below, then reconnect.",
                    "8. Note on recent Android Auto versions (12–17+): real car head units block sideloaded APKs even with Unknown sources on. Use a Google Play Internal Testing build, or install locally via adb install -i \"com.android.vending\" -r app.apk.",
                    "The car screen is read-only and shows your odometer, what needs attention, next service, documents, fuel economy and costs. Tap the top row to view all attention items, or use Refresh if it looks out of date."
                )
                steps.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }

                val autoVersion = remember { com.carcoststats.app.platform.auto.AutoCompat.androidAutoVersion(context) }
                Text(
                    if (autoVersion != null) stringResource(R.string.auto_status_found, autoVersion)
                    else stringResource(R.string.auto_status_not_found),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                var allowAllHosts by remember { mutableStateOf(com.carcoststats.app.platform.auto.AutoCompat.allowAllHosts(context)) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.auto_allow_any_host), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.auto_allow_any_host_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = allowAllHosts,
                        onCheckedChange = {
                            allowAllHosts = it
                            com.carcoststats.app.platform.auto.AutoCompat.setAllowAllHosts(context, it)
                        }
                    )
                }
                OutlinedButton(
                    onClick = {
                        val pkg = com.carcoststats.app.platform.auto.AutoCompat.ANDROID_AUTO_PACKAGE
                        val pm = context.packageManager
                        val candidates = listOfNotNull(
                            pm.getLaunchIntentForPackage(pkg),
                            android.content.Intent("com.google.android.projection.gearhead.SETTINGS").setPackage(pkg)
                                .takeIf { it.resolveActivity(pm) != null },
                            if (autoVersion != null) {
                                android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.fromParts("package", pkg, null)
                                )
                            } else null,
                            android.content.Intent(android.provider.Settings.ACTION_SETTINGS)
                        )
                        candidates.firstOrNull()?.let { intent ->
                            runCatching { context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.auto_open_android_auto)) }
            }
        }

        // Security: App Lock as its own top-level card outside Backup & Export
        item {
            FlatCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_app_lock), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Ask for fingerprint / screen lock when opening the app",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = appLockEnabled, onCheckedChange = onSetAppLockEnabled)
                }
                if (appLockEnabled) {
                    var graceMs by remember { mutableStateOf(com.carcoststats.app.platform.security.AppLock.graceMs(context)) }
                    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        Text(stringResource(R.string.lock_grace_title), style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                0L to R.string.lock_grace_none,
                                30_000L to R.string.lock_grace_30s,
                                120_000L to R.string.lock_grace_2m,
                                300_000L to R.string.lock_grace_5m
                            ).forEach { (ms, label) ->
                                FilterChip(
                                    selected = graceMs == ms,
                                    onClick = {
                                        graceMs = ms
                                        com.carcoststats.app.platform.security.AppLock.setGraceMs(context, ms)
                                    },
                                    label = { Text(stringResource(label)) }
                                )
                            }
                        }
                    }
                }
            }
        }

    }

    if (showPdfRangeDialog) {
        var selectedRange by remember { mutableStateOf(DateRange.ALL) }
        AlertDialog(
            onDismissRequest = { showPdfRangeDialog = false },
            title = { Text(stringResource(R.string.settings_export_pdf_report)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.settings_choose_the_period_to_include), style = MaterialTheme.typography.bodySmall)
                    DateRange.entries.forEach { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedRange = r }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedRange == r, onClick = { selectedRange = r })
                            Text(r.label, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showPdfRangeDialog = false
                    onExportPdf(selectedRange) { uri ->
                        if (uri == null) {
                            Toast.makeText(context, "Could not create the PDF", Toast.LENGTH_SHORT).show()
                        } else {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "Share cost report"))
                        }
                    }
                }) { Text(stringResource(R.string.settings_export)) }
            },
            dismissButton = {
                TextButton(onClick = { showPdfRangeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEncryptPrompt) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEncryptPrompt = false },
            title = { Text(stringResource(R.string.settings_save_backup)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Optional: enter a passphrase to encrypt this backup with AES-256. Leave blank for a standard ZIP.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text(stringResource(R.string.settings_passphrase_optional)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    backupPassphrase = pass.takeIf { it.isNotEmpty() }
                    showEncryptPrompt = false
                    val ext = if (backupPassphrase != null) "mccbackup" else "zip"
                    createBackupLauncher.launch("my_car_companion_backup.$ext")
                }) { Text(if (pass.isNotEmpty()) "Save Encrypted" else "Save ZIP") }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptPrompt = false }) { Text("Cancel") }
            }
        )
    }

}
