package com.carcoststats.app.domain.costs

import com.carcoststats.app.ui.common.formatKm
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import com.carcoststats.app.data.documents.DocStatus
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.documents.documentStatus
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.maintenance.MaintenanceInterval
import com.carcoststats.app.data.maintenance.MaintenanceRecord
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.ReminderType
import com.carcoststats.app.data.reminders.ReminderStage
import com.carcoststats.app.data.reminders.reminderStage
import com.carcoststats.app.domain.maintenance.buildMaintenanceStatuses

/** Where an attention item comes from, so tapping it can open the right screen. */
enum class AttentionKind { REMINDER, MAINTENANCE, DOCUMENT, INSURANCE }

enum class AttentionSeverity { OVERDUE, DUE_SOON, UPCOMING }

/**
 * One line of the Home "Needs attention" card. Reminders, service due dates, document expiries
 * and the insurance renewal are all folded into the same list so nothing has to be hunted for
 * across several screens.
 */
data class AttentionItem(
    val kind: AttentionKind,
    val severity: AttentionSeverity,
    val title: String,
    val detail: String,
    /** Days until it is due (negative once overdue); null when only an odometer target applies. */
    val daysLeft: Long?
)

private fun severityFor(stage: ReminderStage): AttentionSeverity? = when (stage) {
    ReminderStage.OVERDUE -> AttentionSeverity.OVERDUE
    ReminderStage.TODAY, ReminderStage.TOMORROW -> AttentionSeverity.DUE_SOON
    ReminderStage.WEEK, ReminderStage.ODO_SOON -> AttentionSeverity.UPCOMING
    ReminderStage.NONE -> null
}

private fun daysBetween(today: LocalDate, isoDate: String): Long? =
    if (isoDate.isBlank()) null
    else runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(isoDate)) }.getOrNull()

private fun dueWording(days: Long): String = when {
    days < 0 -> "${-days} day${if (days == -1L) "" else "s"} overdue"
    days == 0L -> "Due today"
    days == 1L -> "Due tomorrow"
    else -> "Due in $days days"
}

private fun odoWording(targetKm: Int, currentKm: Int): String? {
    if (targetKm <= 0 || currentKm <= 0) return null
    val left = targetKm - currentKm
    return if (left >= 0) "${formatKm(left)} to go" else "${formatKm(-left)} over"
}

private fun joinDetail(vararg parts: String?): String = parts.filterNotNull().filter { it.isNotBlank() }.joinToString(" \u2022 ")

/**
 * Everything that needs the owner's attention soon, most urgent first: overdue and expired
 * items, then things due within days, then things coming up. Items that are fine are left out.
 */
fun buildAttentionItems(
    reminders: List<ReminderItem>,
    categories: List<MaintenanceCategory>,
    intervals: List<MaintenanceInterval>,
    records: List<MaintenanceRecord>,
    documents: List<VehicleDocument>,
    insuranceNextDueDate: String,
    currentOdoKm: Int,
    kmPerDay: Double?,
    today: LocalDate = LocalDate.now()
): List<AttentionItem> {
    val items = mutableListOf<AttentionItem>()

    // An insurance reminder or document dated near the profile's renewal date already covers it.
    val profileDue = runCatching { LocalDate.parse(insuranceNextDueDate) }.getOrNull()
    fun nearProfileDue(isoDate: String): Boolean {
        val d = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return false
        return profileDue != null && Math.abs(ChronoUnit.DAYS.between(profileDue, d)) <= 30
    }
    val insuranceCovered =
        reminders.any { it.type == ReminderType.INSURANCE && nearProfileDue(it.dueDate) } ||
            documents.any { it.type == DocumentType.INSURANCE && nearProfileDue(it.expiryDate) }

    reminders.forEach { r ->
        val stage = reminderStage(r.dueDate, r.dueOdometerKm, currentOdoKm, today)
        val severity = severityFor(stage) ?: return@forEach
        val days = daysBetween(today, r.dueDate)
        items += AttentionItem(
            kind = AttentionKind.REMINDER,
            severity = severity,
            title = r.title,
            detail = joinDetail(days?.let { dueWording(it) }, odoWording(r.dueOdometerKm, currentOdoKm)),
            daysLeft = days
        )
    }

    buildMaintenanceStatuses(categories, intervals, records, currentOdoKm, kmPerDay, today)
        .filter { it.isTracked && it.hasSchedule }
        .forEach { st ->
            val severity = severityFor(st.stage) ?: return@forEach
            val days = daysBetween(today, st.dueDate)
            items += AttentionItem(
                kind = AttentionKind.MAINTENANCE,
                severity = severity,
                title = "Service: ${st.category.name}",
                detail = joinDetail(days?.let { dueWording(it) }, odoWording(st.dueOdometerKm, currentOdoKm)),
                daysLeft = days
            )
        }

    documents.forEach { d ->
        val status = documentStatus(d, today)
        val days = status.daysLeft ?: return@forEach
        val severity = when (status.status) {
            DocStatus.EXPIRED -> AttentionSeverity.OVERDUE
            DocStatus.EXPIRING_SOON -> if (days <= 7) AttentionSeverity.DUE_SOON else AttentionSeverity.UPCOMING
            else -> return@forEach
        }
        items += AttentionItem(
            kind = AttentionKind.DOCUMENT,
            severity = severity,
            title = d.title,
            detail = when {
                days < 0 -> "Expired ${-days} day${if (days == -1L) "" else "s"} ago"
                days == 0L -> "Expires today"
                else -> "Expires in $days days"
            },
            daysLeft = days
        )
    }

    // The profile's insurance renewal date, unless a reminder or document already covers insurance.
    if (!insuranceCovered) {
        val days = daysBetween(today, insuranceNextDueDate)
        if (days != null && days <= 30) {
            items += AttentionItem(
                kind = AttentionKind.INSURANCE,
                severity = when {
                    days < 0 -> AttentionSeverity.OVERDUE
                    days <= 7 -> AttentionSeverity.DUE_SOON
                    else -> AttentionSeverity.UPCOMING
                },
                title = "Insurance renewal",
                detail = dueWording(days),
                daysLeft = days
            )
        }
    }

    return items.sortedWith(
        compareBy<AttentionItem> { it.severity.ordinal }
            .thenBy { it.daysLeft ?: Long.MAX_VALUE }
            .thenBy { it.title.lowercase() }
    )
}

/** Groups attention items by severity in urgency order (Overdue, Due soon, Upcoming), omitting empty groups. */
fun groupAttentionBySeverity(items: List<AttentionItem>): List<Pair<AttentionSeverity, List<AttentionItem>>> =
    listOf(AttentionSeverity.OVERDUE, AttentionSeverity.DUE_SOON, AttentionSeverity.UPCOMING)
        .mapNotNull { sev ->
            val group = items.filter { it.severity == sev }
            if (group.isEmpty()) null else sev to group
        }
