package com.carcoststats.app.data.backup

import java.time.LocalDate
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.ReminderItem

/** Thrown for any problem with a backup file that should be shown to the user as-is. */
open class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

class BackupPasswordRequiredException : BackupException("This backup is encrypted. Enter its passphrase to restore.")

enum class RestoreMode { REPLACE, MERGE }

/** One receipt file listed in a v3 backup (size + SHA-256 let the restore detect damage). */
data class ReceiptManifestEntry(val path: String, val size: Long, val sha256: String)

data class BackupMeta(
    val formatVersion: Int,
    val createdAt: String = "",
    val appVersion: String = "",
    /** Counts the writer recorded (v3+). Empty for v1/v2 files. */
    val declaredCounts: Map<String, Int> = emptyMap(),
    val receipts: List<ReceiptManifestEntry> = emptyList()
)

data class ParsedBackup(val payload: BackupPayload, val meta: BackupMeta)

/** A receipt file that was actually found (and measured) inside the backup zip. */
data class ExtractedReceipt(val size: Long, val sha256: String)

data class BackupValidation(val errors: List<String>, val warnings: List<String>) {
    val isValid: Boolean get() = errors.isEmpty()
}

data class VehiclePreview(
    val name: String,
    val registrationNumber: String,
    val fuelCount: Int,
    val expenseCount: Int,
    val reminderCount: Int,
    val maintenanceCount: Int = 0,
    val tripCount: Int = 0,
    val documentCount: Int = 0
)

data class BackupPreview(
    val formatVersion: Int,
    val createdAt: String,
    val appVersion: String,
    val vehicles: List<VehiclePreview>,
    val receiptCount: Int,
    val isLegacySingle: Boolean,
    val warnings: List<String>,
    /** Documents not tied to a vehicle, and how many locker files the backup carries. */
    val generalDocumentCount: Int = 0,
    val documentFileCount: Int = 0
)

data class RestoreResult(
    val vehicles: Int,
    val fuel: Int,
    val expenses: Int,
    val reminders: Int,
    val skippedDuplicates: Int,
    val maintenance: Int = 0,
    val trips: Int = 0,
    val documents: Int = 0
)

object BackupValidator {
    private const val RECEIPT_PREFIX = "receipts/"
    private const val DOCUMENT_PREFIX = "documents/"

    /** Locker files referenced by any document in the backup. */
    fun referencedDocumentFiles(payload: BackupPayload): Set<String> =
        (payload.vehicles.flatMap { it.documents } + payload.generalDocuments)
            .map { it.filePath }.filter { it.startsWith(DOCUMENT_PREFIX) }.toSet()

    /** Managed receipt paths referenced by any log in the backup. */
    fun referencedReceipts(payload: BackupPayload): Set<String> {
        val all = mutableSetOf<String>()
        payload.vehicles.forEach { v ->
            v.fuelLogs.forEach { all += it.receiptUri }
            v.expenseLogs.forEach { all += it.receiptUri }
        }
        return all.filter { it.startsWith(RECEIPT_PREFIX) }.toSet()
    }

    private fun badDate(date: String): Boolean =
        date.isBlank() || runCatching { LocalDate.parse(date) }.isFailure

    private fun bad(d: Double) = d.isNaN() || d.isInfinite()

    /**
     * Checks a parsed backup against the receipt files that were found in the zip.
     * Errors block the restore; warnings are shown in the preview but do not.
     */
    fun validate(parsed: ParsedBackup, extracted: Map<String, ExtractedReceipt>): BackupValidation {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val payload = parsed.payload
        val meta = parsed.meta

        if (payload.vehicles.isEmpty()) errors += "The backup contains no vehicles."

        // Numbers that cannot be stored safely
        var badNumbers = 0
        var badDates = 0
        payload.vehicles.forEach { v ->
            if (bad(v.carProfile.exShowroomPrice) || bad(v.carProfile.loanPrincipal) || bad(v.carProfile.monthlyEmi)) badNumbers++
            v.fuelLogs.forEach {
                if (bad(it.liters) || bad(it.totalCost)) badNumbers++
                if (badDate(it.date)) badDates++
            }
            v.expenseLogs.forEach {
                if (bad(it.cost)) badNumbers++
                if (badDate(it.date)) badDates++
            }
        }
        if (badNumbers > 0) errors += "$badNumbers entries contain invalid numbers, so the backup looks damaged."
        if (badDates > 0) warnings += "$badDates fuel/expense entries have a missing or unreadable date."

        // v3: the recorded counts must match what was actually read
        if (meta.declaredCounts.isNotEmpty()) {
            val actual = mapOf(
                "vehicles" to payload.vehicles.size,
                "fuelLogs" to payload.vehicles.sumOf { it.fuelLogs.size },
                "expenseLogs" to payload.vehicles.sumOf { it.expenseLogs.size },
                "reminders" to payload.vehicles.sumOf { it.reminders.size },
                "maintenanceRecords" to payload.vehicles.sumOf { it.maintenanceRecords.size },
                "trips" to payload.vehicles.sumOf { it.trips.size },
                "documents" to payload.vehicles.sumOf { it.documents.size } + payload.generalDocuments.size,
                "receipts" to meta.receipts.size
            )
            meta.declaredCounts.forEach { (key, expected) ->
                val found = actual[key] ?: return@forEach
                if (found != expected) {
                    errors += "The backup is incomplete or damaged ($key: expected $expected, found $found)."
                }
            }
        }

        // Receipt files
        if (meta.formatVersion >= 3) {
            meta.receipts.forEach { entry ->
                val file = extracted[entry.path]
                val label = entry.path.removePrefix(RECEIPT_PREFIX)
                if (file == null) {
                    errors += "Receipt file $label is missing from the backup."
                } else if (file.size != entry.size || !file.sha256.equals(entry.sha256, ignoreCase = true)) {
                    errors += "Receipt file $label is damaged."
                }
            }
            val listed = meta.receipts.map { it.path }.toSet()
            val unlisted = (referencedReceipts(payload) + referencedDocumentFiles(payload)) - listed
            if (unlisted.isNotEmpty()) warnings += "${unlisted.size} file(s) used by entries or documents were not saved in this backup."
        } else {
            val missing = referencedReceipts(payload) - extracted.keys
            if (missing.isNotEmpty()) warnings += "${missing.size} receipt file(s) referenced by entries are not in this backup."
        }
        return BackupValidation(errors, warnings)
    }

    fun buildPreview(parsed: ParsedBackup, validation: BackupValidation): BackupPreview = BackupPreview(
        formatVersion = parsed.meta.formatVersion,
        createdAt = parsed.meta.createdAt,
        appVersion = parsed.meta.appVersion,
        vehicles = parsed.payload.vehicles.map {
            VehiclePreview(
                name = it.carProfile.name,
                registrationNumber = it.carProfile.registrationNumber,
                fuelCount = it.fuelLogs.size,
                expenseCount = it.expenseLogs.size,
                reminderCount = it.reminders.size,
                maintenanceCount = it.maintenanceRecords.size,
                tripCount = it.trips.size,
                documentCount = it.documents.size
            )
        },
        receiptCount = if (parsed.meta.formatVersion >= 3) parsed.meta.receipts.count { it.path.startsWith(RECEIPT_PREFIX) }
        else referencedReceipts(parsed.payload).size,
        isLegacySingle = parsed.payload.isLegacySingle,
        warnings = validation.warnings,
        generalDocumentCount = parsed.payload.generalDocuments.size,
        documentFileCount = parsed.meta.receipts.count { it.path.startsWith(DOCUMENT_PREFIX) }
    )
}

/** Natural keys used to avoid duplicates when merging a backup into existing data. */
object RestoreMerge {
    fun fuelKey(l: FuelLog) = "${l.date}|${l.odometerKm}|${l.liters}|${l.totalCost}"
    fun expenseKey(e: ExpenseLog) = "${e.date}|${e.odometerKm}|${e.category.name}|${e.title.trim().lowercase()}|${e.cost}"
    fun reminderKey(r: ReminderItem) = "${r.title.trim().lowercase()}|${r.type.name}|${r.dueDate}|${r.dueOdometerKm}"

    /** Items of [incoming] whose key is not in [existing] (also drops repeats inside [incoming]). */
    fun <T> newItems(existing: List<T>, incoming: List<T>, key: (T) -> String): List<T> {
        val seen = existing.map(key).toMutableSet()
        return incoming.filter { seen.add(key(it)) }
    }

    /** The existing vehicle that [incoming] describes: same registration, or same name when neither has one. */
    fun findMatchingVehicle(existing: List<CarProfile>, incoming: CarProfile): CarProfile? {
        fun norm(s: String) = s.filter { it.isLetterOrDigit() }.lowercase()
        val reg = norm(incoming.registrationNumber)
        if (reg.isNotEmpty()) return existing.firstOrNull { norm(it.registrationNumber) == reg }
        val name = incoming.name.trim().lowercase()
        return existing.firstOrNull {
            norm(it.registrationNumber).isEmpty() && it.name.trim().lowercase() == name
        }
    }
}
