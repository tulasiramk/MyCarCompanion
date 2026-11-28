package com.carcoststats.app.data

import android.content.Context
import android.net.Uri
import com.carcoststats.app.work.Scheduler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Builds/reads the backup file (a zip: data.json + receipts/) and drives background auto-backup.
 * The backup target is a file the user picked once in the system file picker (e.g. in Google Drive);
 * a WorkManager job rewrites it after every change, retrying until the network/Drive is available.
 */
object BackupManager {
    const val PREFS = "app_settings_prefs"
    const val KEY_ENABLED = "auto_backup_enabled"
    const val KEY_URI = "auto_backup_uri_v2"
    const val KEY_LAST_SUCCESS = "auto_backup_last_success"
    const val KEY_LAST_ERROR = "auto_backup_last_error"
    const val KEY_DIRTY_SEQ = "auto_backup_dirty_seq"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isAutoBackupReady(context: Context): Boolean {
        val p = prefs(context)
        return p.getBoolean(KEY_ENABLED, false) && !p.getString(KEY_URI, null).isNullOrEmpty()
    }

    /** Call after every data change: queues a (debounced) background backup. */
    fun onDataChanged(context: Context) {
        if (!isAutoBackupReady(context)) return
        val p = prefs(context)
        p.edit().putLong(KEY_DIRTY_SEQ, p.getLong(KEY_DIRTY_SEQ, 0L) + 1L).apply()
        Scheduler.enqueueBackup(context, 8L)
    }

    fun collect(db: CarCostDatabaseHelper): List<VehicleBackup> =
        db.getAllVehicles().map { v ->
            VehicleBackup(
                carProfile = v,
                fuelLogs = db.getFuelLogsForVehicle(v.id),
                expenseLogs = db.getExpenseLogsForVehicle(v.id),
                reminders = db.getRemindersForVehicle(v.id)
            )
        }

    /** Every vehicle plus all attached receipts, read straight from the database. */
    fun buildZip(context: Context): ByteArray {
        val db = CarCostDatabaseHelper(context.applicationContext)
        try {
            val vehicles = collect(db)
            val json = BackupJsonHelper.vehiclesToJsonString(vehicles)
            val bos = ByteArrayOutputStream()
            ZipOutputStream(bos).use { zip ->
                zip.putNextEntry(ZipEntry("data.json"))
                zip.write(json.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                val added = mutableSetOf<String>()
                vehicles.forEach { v ->
                    val paths = v.fuelLogs.map { it.receiptUri } + v.expenseLogs.map { it.receiptUri }
                    paths.forEach { path ->
                        val f = ReceiptStore.file(context, path)
                        if (f != null && f.exists() && added.add(path)) {
                            zip.putNextEntry(ZipEntry(path))
                            f.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            }
            return bos.toByteArray()
        } finally {
            db.close()
        }
    }

    fun writeToUri(context: Context, uri: Uri) {
        val bytes = buildZip(context)
        val resolver = context.contentResolver
        val out = resolver.openOutputStream(uri, "wt") ?: resolver.openOutputStream(uri)
            ?: error("Could not open the backup file for writing")
        out.use { it.write(bytes) }
    }

    /** Reads a backup (zip or legacy JSON). Receipt files in a zip are restored to private storage. */
    fun readPayload(context: Context, uri: Uri): BackupPayload {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read backup file")
        val isZip = bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (!isZip) return BackupJsonHelper.jsonStringToBackupPayload(String(bytes, Charsets.UTF_8))

        var json: String? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    if (entry.name == "data.json") {
                        json = String(zip.readBytes(), Charsets.UTF_8)
                    } else if (entry.name.startsWith(ReceiptStore.PREFIX)) {
                        ReceiptStore.saveFromStream(context, entry.name, zip)
                    }
                }
                entry = zip.nextEntry
            }
        }
        return BackupJsonHelper.jsonStringToBackupPayload(json ?: error("Backup file has no data.json"))
    }
}
