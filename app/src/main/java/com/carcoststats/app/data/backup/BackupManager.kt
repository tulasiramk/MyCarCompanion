package com.carcoststats.app.data.backup

import com.carcoststats.app.platform.security.PassphraseVault
import android.content.Context
import android.net.Uri
import com.carcoststats.app.platform.work.Scheduler
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipFile
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import com.carcoststats.app.data.db.CarCostDatabaseHelper
import com.carcoststats.app.data.documents.DocumentStore
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.data.trips.TripItemType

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
    /** Pre-1.9.5 builds kept the passphrase as plain text under this key; it is migrated and removed. */
    const val KEY_AUTO_PASSPHRASE = "auto_backup_passphrase"
    /** Passphrase sealed with an Android Keystore key (see PassphraseVault). */
    const val KEY_AUTO_PASSPHRASE_ENC = "auto_backup_passphrase_enc"

    /** True when a scheduled-backup passphrase is configured, even if it cannot be read right now. */
    fun hasAutoBackupPassphrase(context: Context): Boolean {
        val p = prefs(context)
        return !p.getString(KEY_AUTO_PASSPHRASE_ENC, null).isNullOrEmpty() ||
            !p.getString(KEY_AUTO_PASSPHRASE, null).isNullOrEmpty()
    }

    /**
     * The decrypted passphrase, or null if none is set or the Keystore key is gone. Callers that
     * need to tell those apart use [hasAutoBackupPassphrase]. Never falls back to plain text.
     */
    fun getAutoBackupPassphrase(context: Context): String? {
        migrateLegacyPassphrase(context)
        val sealed = prefs(context).getString(KEY_AUTO_PASSPHRASE_ENC, null)?.takeIf { it.isNotEmpty() } ?: return null
        return PassphraseVault.decrypt(sealed)
    }

    /** Returns false when the passphrase could not be stored securely; nothing is saved in that case. */
    fun setAutoBackupPassphrase(context: Context, passphrase: String?): Boolean {
        val clean = passphrase?.takeIf { it.isNotEmpty() }
        val edit = prefs(context).edit()
        if (clean == null) {
            edit.remove(KEY_AUTO_PASSPHRASE).remove(KEY_AUTO_PASSPHRASE_ENC).apply()
            PassphraseVault.deleteKey()
            return true
        }
        val sealed = PassphraseVault.encrypt(clean) ?: return false
        edit.putString(KEY_AUTO_PASSPHRASE_ENC, sealed).remove(KEY_AUTO_PASSPHRASE).apply()
        return true
    }

    private fun migrateLegacyPassphrase(context: Context) {
        val p = prefs(context)
        val legacy = p.getString(KEY_AUTO_PASSPHRASE, null)?.takeIf { it.isNotEmpty() } ?: return
        val sealed = PassphraseVault.encrypt(legacy) ?: return   // keep the old value rather than lose the setting
        p.edit().putString(KEY_AUTO_PASSPHRASE_ENC, sealed).remove(KEY_AUTO_PASSPHRASE).apply()
    }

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

    fun collect(db: CarCostDatabaseHelper, budgetPrefs: android.content.SharedPreferences? = null): List<VehicleBackup> {
        val categories = db.getMaintenanceCategories().associateBy { it.id }
        return db.getAllVehicles().map { v ->
            val expenses = db.getExpenseLogsForVehicle(v.id)
            val indexByExpenseId = expenses.withIndex().associate { it.value.id to it.index }
            val fuelLogs = db.getFuelLogsForVehicle(v.id)
            val indexByFuelId = fuelLogs.withIndex().associate { it.value.id to it.index }
            val links = db.getTripLinks(v.id)
            VehicleBackup(
                monthlyBudget = budgetPrefs?.getString("monthly_budget_${v.id}", null)?.toDoubleOrNull() ?: 0.0,
                carProfile = v,
                fuelLogs = fuelLogs,
                expenseLogs = expenses,
                reminders = db.getRemindersForVehicle(v.id),
                maintenanceRecords = db.getMaintenanceRecords(v.id).map { m ->
                    val cat = categories[m.categoryId]
                    MaintenanceBackup(
                        categoryKey = cat?.key.orEmpty(),
                        categoryName = cat?.name.orEmpty(),
                        date = m.date, odometerKm = m.odometerKm, notes = m.notes,
                        expenseIndex = indexByExpenseId[m.expenseId] ?: -1
                    )
                },
                maintenanceIntervals = db.getMaintenanceIntervals(v.id).mapNotNull { i ->
                    categories[i.categoryId]?.let {
                        IntervalBackup(it.key, it.name, i.intervalKm, i.intervalMonths)
                    }
                },
                documents = db.getDocuments(v.id).map { it.toBackup() },
                depreciation = db.getDepreciation(v.id),
                trips = db.getTrips(v.id).map { t ->
                    val mine = links.filter { it.tripId == t.id }
                    TripBackup(
                        name = t.name, startDate = t.startDate, endDate = t.endDate,
                        startOdometerKm = t.startOdometerKm, endOdometerKm = t.endOdometerKm, notes = t.notes,
                        carpoolIncome = t.carpoolIncome, carpoolRiders = t.carpoolRiders,
                        fromPlace = t.fromPlace, toPlace = t.toPlace,
                        fuelIndexes = mine.filter { it.type == TripItemType.FUEL }.mapNotNull { indexByFuelId[it.itemId] },
                        expenseIndexes = mine.filter { it.type == TripItemType.EXPENSE }.mapNotNull { indexByExpenseId[it.itemId] }
                    )
                }
            )
        }
    }

    private fun sha256Of(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun appVersionName(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty()

    /**
     * Every vehicle plus all attached receipts (format v3: data.json + receipts/, with a checksum manifest),
     * streamed into [target] so a large receipt collection is never held in memory.
     */
    fun buildZipFile(context: Context, target: File) {
        val db = CarCostDatabaseHelper(context.applicationContext)
        try {
            val vehicles = collect(db, prefs(context))
            // Receipt files that exist on disk, de-duplicated, with size + SHA-256 for validation on restore
            val files = linkedMapOf<String, File>()
            vehicles.forEach { v ->
                (v.fuelLogs.map { it.receiptUri } + v.expenseLogs.map { it.receiptUri }).forEach { path ->
                    val f = ReceiptStore.file(context, path)
                    if (f != null && f.exists() && f.isFile) files.putIfAbsent(path, f)
                }
            }
            val generalDocs = db.getDocuments(0L)
            (vehicles.flatMap { it.documents } + generalDocs.map { it.toBackup() }).forEach { d ->
                val f = DocumentStore.file(context, d.filePath)
                if (f != null && f.exists() && f.isFile) files.putIfAbsent(d.filePath, f)
            }
            val manifest = files.map { (path, f) -> ReceiptManifestEntry(path, f.length(), sha256Of(f)) }
            val json = BackupJsonHelper.vehiclesToJsonString(
                vehicles = vehicles,
                receipts = manifest,
                appVersion = appVersionName(context),
                customCategories = db.getMaintenanceCategories().filter { !it.isBuiltIn },
                generalDocuments = generalDocs.map { it.toBackup() }
            )
            ZipOutputStream(target.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("data.json"))
                zip.write(json.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                files.forEach { (path, f) ->
                    zip.putNextEntry(ZipEntry(path))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } finally {
            db.close()
        }
    }

    /** In-memory variant kept for small payloads and tests; prefer [buildZipFile] for real backups. */
    fun buildZip(context: Context): ByteArray {
        val tmp = File.createTempFile("backup_", ".zip", context.cacheDir)
        try {
            buildZipFile(context, tmp)
            return tmp.readBytes()
        } finally {
            tmp.delete()
        }
    }

    /**
     * Writes a backup to the user's chosen file. The archive is first built and checked in a temporary
     * file, so a failure while building never touches the existing backup, and nothing is held in memory.
     * A last-good copy is also kept in app storage, because a cloud file that is cut off mid-write
     * (phone dies, network drops) cannot otherwise be recovered.
     */
    fun writeToUri(context: Context, uri: Uri, passphrase: String? = null) {
        val tmp = File.createTempFile("backup_", ".zip", context.cacheDir)
        try {
            buildZipFile(context, tmp)
            // Sanity check before overwriting anything: the archive must open and contain data.json.
            ZipFile(tmp).use { z -> z.getEntry("data.json") ?: error("The backup archive was built without data.json") }
            keepLastGoodCopy(context, tmp)
            val resolver = context.contentResolver
            val out = resolver.openOutputStream(uri, "wt") ?: resolver.openOutputStream(uri)
                ?: error("Could not open the backup file for writing")
            out.use { stream ->
                if (!passphrase.isNullOrEmpty()) {
                    BackupCrypto.encryptFile(tmp, stream, passphrase)
                } else {
                    tmp.inputStream().use { it.copyTo(stream, 64 * 1024) }
                }
            }
        } finally {
            tmp.delete()
        }
    }

    private const val LAST_GOOD_FILE = "last_good_backup.zip"

    /** Plain local copy of the latest good archive; app-private storage, replaced atomically. */
    private fun keepLastGoodCopy(context: Context, built: File) {
        runCatching {
            val dest = File(context.filesDir, LAST_GOOD_FILE)
            val staging = File(context.filesDir, "$LAST_GOOD_FILE.tmp")
            built.copyTo(staging, overwrite = true)
            if (!staging.renameTo(dest)) {
                staging.copyTo(dest, overwrite = true)
                staging.delete()
            }
        }
    }

    // ---------------------------------------------------------------------------------
    // Restore: inspect -> (user confirms) -> apply. Nothing touches the database or the
    // receipts folder until the backup has been fully read and validated in a staging area.
    // ---------------------------------------------------------------------------------

    private const val MAX_BACKUP_BYTES = 1024L * 1024 * 1024   // 1 GB incoming file / total receipts
    private const val MAX_JSON_BYTES = 64L * 1024 * 1024
    private const val MAX_ENTRIES = 50_000
    private const val STAGING_DIR = "restore_staging"
    private const val SAFETY_DIR = "safety_backups"
    private const val SAFETY_KEEP = 3

    class StagedBackup(
        val parsed: ParsedBackup,
        val validation: BackupValidation,
        val preview: BackupPreview,
        internal val stagedReceipts: Map<String, File>
    ) {
        val stagedReceiptCount: Int get() = stagedReceipts.size
    }

    private fun stagingDir(context: Context) = File(context.cacheDir, STAGING_DIR)

    fun discard(context: Context) {
        runCatching { stagingDir(context).deleteRecursively() }
    }

    private fun copyLimited(input: InputStream, target: File, limit: Long) {
        var total = 0L
        target.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > limit) throw BackupException("The backup file is too large to restore.")
                out.write(buf, 0, n)
            }
        }
    }

    /**
     * Reads and validates a backup (zip, or legacy plain JSON) without changing any app data.
     * Receipt files are checked and parked in a temporary folder. Throws [BackupException].
     */
    fun inspect(context: Context, uri: Uri, passphrase: String? = null): StagedBackup {
        discard(context)
        val staging = stagingDir(context).apply { mkdirs() }
        val raw = File(staging, "incoming.bin")
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw BackupException("Could not open the backup file.")
            input.use { copyLimited(it, raw, MAX_BACKUP_BYTES) }

            val head = ByteArray(8)
            val headLen = raw.inputStream().use { it.read(head).coerceAtLeast(0) }
            if (BackupCrypto.isEncrypted(head, headLen)) {
                if (passphrase.isNullOrEmpty()) throw BackupPasswordRequiredException()
                val decryptedFile = File(staging, "decrypted.bin")
                try {
                    BackupCrypto.decryptFile(raw, decryptedFile, passphrase)
                    raw.delete()
                    if (!decryptedFile.renameTo(raw)) {
                        decryptedFile.copyTo(raw, overwrite = true)
                    }
                } finally {
                    decryptedFile.delete()
                }
            }
            val isZip = raw.inputStream().use { s ->
                val zHead = ByteArray(4)
                s.read(zHead) == 4 && zHead[0] == 'P'.code.toByte() && zHead[1] == 'K'.code.toByte()
            }
            if (!isZip) {
                if (raw.length() > MAX_JSON_BYTES) throw BackupException("The backup file is too large to restore.")
                val parsed = BackupJsonHelper.parseBackup(raw.readText(Charsets.UTF_8))
                val validation = BackupValidator.validate(parsed, emptyMap())
                return StagedBackup(parsed, validation, BackupValidator.buildPreview(parsed, validation), emptyMap())
            }

            val staged = linkedMapOf<String, File>()
            val extracted = linkedMapOf<String, ExtractedReceipt>()
            val parsed: ParsedBackup = ZipFile(raw).use { zip ->
                if (zip.size() > MAX_ENTRIES) throw BackupException("The backup file has too many entries.")
                val dataEntry = zip.getEntry("data.json")
                    ?: throw BackupException("This zip is not a My Car Companion backup (data.json is missing).")
                if (dataEntry.size > MAX_JSON_BYTES) throw BackupException("The backup data is too large to restore.")
                val json = zip.getInputStream(dataEntry).use { String(it.readBytes(), Charsets.UTF_8) }
                val parsedInside = BackupJsonHelper.parseBackup(json)

                var totalBytes = 0L
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val isDocument = entry.name.startsWith(DocumentStore.PREFIX)
                    if (!isDocument && !entry.name.startsWith(ReceiptStore.PREFIX)) continue
                    val prefix = if (isDocument) DocumentStore.PREFIX else ReceiptStore.PREFIX
                    // blocks "../" style names
                    val safe = (if (isDocument) DocumentStore.safeName(entry.name) else ReceiptStore.safeName(entry.name)) ?: continue
                    val target = File(staging, (if (isDocument) "doc_" else "rcpt_") + safe)
                    val md = MessageDigest.getInstance("SHA-256")
                    var size = 0L
                    zip.getInputStream(entry).use { src ->
                        target.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = src.read(buf)
                                if (n < 0) break
                                size += n
                                totalBytes += n
                                if (totalBytes > MAX_BACKUP_BYTES) throw BackupException("The backup is too large to restore.")
                                md.update(buf, 0, n)
                                out.write(buf, 0, n)
                            }
                        }
                    }
                    val path = prefix + safe
                    staged[path] = target
                    extracted[path] = ExtractedReceipt(size, md.digest().joinToString("") { "%02x".format(it) })
                }
                parsedInside
            }
            val validation = BackupValidator.validate(parsed, extracted)
            return StagedBackup(parsed, validation, BackupValidator.buildPreview(parsed, validation), staged)
        } catch (e: BackupException) {
            discard(context)
            throw e
        } catch (e: Exception) {
            discard(context)
            throw BackupException("The backup file could not be read (it may be damaged): ${e.message}", e)
        } finally {
            raw.delete()
        }
    }

    /** Safety copy of the current data, kept in app storage, made just before a replace-restore. */
    fun createSafetyBackup(context: Context): File? {
        val db = CarCostDatabaseHelper(context.applicationContext)
        val hasData = try { db.getAllVehicles().isNotEmpty() } finally { db.close() }
        if (!hasData) return null
        val dir = File(context.filesDir, SAFETY_DIR).apply { mkdirs() }
        val name = "pre_restore_" + java.time.LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".zip"
        val file = File(dir, name)
        try {
            buildZipFile(context, file)
        } catch (e: Exception) {
            file.delete()
            throw BackupException("Could not create a safety copy of your current data first: ${e.message}", e)
        }
        dir.listFiles { f -> f.name.startsWith("pre_restore_") }
            ?.sortedByDescending { it.name }
            ?.drop(SAFETY_KEEP)
            ?.forEach { it.delete() }
        return file
    }

    /**
     * Moves the validated receipt files into private storage. Existing files are never overwritten,
     * so a merge cannot damage receipts that are already attached to local entries.
     * Returns how many files could not be copied.
     */
    fun commitReceipts(context: Context, staged: StagedBackup): Int {
        val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
        val documentsDir = File(context.filesDir, "documents").apply { mkdirs() }
        var failed = 0
        staged.stagedReceipts.forEach { (path, file) ->
            val isDocument = path.startsWith(DocumentStore.PREFIX)
            val name = if (isDocument) DocumentStore.safeName(path) else ReceiptStore.safeName(path)
            if (name == null) { failed++; return@forEach }
            val target = File(if (isDocument) documentsDir else receiptsDir, name)
            if (target.exists()) return@forEach
            val ok = runCatching {
                if (!file.renameTo(target)) {
                    file.copyTo(target, overwrite = false)
                    file.delete()
                }
            }.isSuccess
            if (!ok) failed++
        }
        return failed
    }
}
