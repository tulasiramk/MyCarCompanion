package com.carcoststats.app.data

import java.time.LocalDate

/** The Home "Needs attention" list for the active vehicle. */
fun CarCostDataState.attentionItems(today: LocalDate = LocalDate.now()): List<AttentionItem> =
    buildAttentionItems(
        reminders = reminders,
        categories = maintenanceCategories,
        intervals = maintenanceIntervals,
        records = maintenanceRecords,
        documents = documents,
        insuranceNextDueDate = carProfile.insuranceNextDueDate,
        currentOdoKm = odometerKm,
        kmPerDay = kmPerDay,
        today = today
    )
