package com.carcoststats.app.data.documents

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class DocumentType(val label: String, val generalByDefault: Boolean = false) {
    REGISTRATION("Registration Certificate"),
    INSURANCE("Insurance"),
    PUC("Pollution Under Control"),
    DRIVING_LICENCE("Driving licence", generalByDefault = true),
    SERVICE_INVOICE("Service invoice"),
    OTHER("Other document")
}

/**
 * A document kept in the locker. [filePath] is "documents/<file>" in the app's private storage, or
 * empty when only the details (number, expiry) are recorded. [vehicleId] 0 means it is not tied to
 * one vehicle (for example a driving licence).
 */
data class VehicleDocument(
    val id: Long = 0L,
    val vehicleId: Long = 0L,
    val type: DocumentType = DocumentType.OTHER,
    val title: String,
    val number: String = "",
    val issueDate: String = "",
    val expiryDate: String = "",
    val remindDaysBefore: Int = 30,
    val notes: String = "",
    val filePath: String = "",
    val fileName: String = ""
) {
    val isGeneral: Boolean get() = vehicleId == 0L
    val hasFile: Boolean get() = filePath.isNotBlank()
}

enum class DocStatus { NO_EXPIRY, VALID, EXPIRING_SOON, EXPIRED }

data class DocumentStatus(val status: DocStatus, val daysLeft: Long?)

fun documentStatus(doc: VehicleDocument, today: LocalDate = LocalDate.now()): DocumentStatus {
    val expiry = doc.expiryDate.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: return DocumentStatus(DocStatus.NO_EXPIRY, null)
    val days = ChronoUnit.DAYS.between(today, expiry)
    val status = when {
        days < 0 -> DocStatus.EXPIRED
        days <= doc.remindDaysBefore.coerceAtLeast(0) -> DocStatus.EXPIRING_SOON
        else -> DocStatus.VALID
    }
    return DocumentStatus(status, days)
}

/** Most urgent first: expired, then expiring soon (soonest first), then valid, then documents without an expiry. */
fun sortDocumentsByUrgency(docs: List<VehicleDocument>, today: LocalDate = LocalDate.now()): List<VehicleDocument> =
    docs.sortedWith(
        compareBy<VehicleDocument> { documentStatus(it, today).status.let { st ->
            when (st) { DocStatus.EXPIRED -> 0; DocStatus.EXPIRING_SOON -> 1; DocStatus.VALID -> 2; DocStatus.NO_EXPIRY -> 3 }
        } }
            .thenBy { it.expiryDate.ifBlank { "9999-12-31" } }
            .thenBy { it.type.ordinal }
            .thenBy { it.title.lowercase() }
    )

/** Number of documents that are expired or inside their renewal window. */
fun documentsNeedingAttention(docs: List<VehicleDocument>, today: LocalDate = LocalDate.now()): Int =
    docs.count { documentStatus(it, today).status.let { s -> s == DocStatus.EXPIRED || s == DocStatus.EXPIRING_SOON } }

/** Identity used to avoid duplicates when merging a backup. */
fun documentKey(d: VehicleDocument): String =
    "${d.type.name}|${d.title.trim().lowercase()}|${d.number.trim().lowercase()}|${d.expiryDate}"

/** File name inside a managed folder, or null if [path] lacks the prefix or could escape the folder. */
fun safeManagedName(path: String, prefix: String): String? {
    if (!path.startsWith(prefix)) return null
    val name = path.removePrefix(prefix)
    if (name.isEmpty() || name.contains('/') || name.contains('\\') || name.contains("..")) return null
    return name
}
