package com.carcoststats.app.data.backup

import org.json.JSONArray
import org.json.JSONObject
import com.carcoststats.app.data.documents.DocumentType
import com.carcoststats.app.data.documents.VehicleDocument
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.model.InsuranceTermUnit
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.model.ReminderType
import com.carcoststats.app.data.model.ValuationBasis
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.domain.depreciation.DEFAULT_AVERAGE_ADJUST
import com.carcoststats.app.domain.depreciation.DEFAULT_CONSERVATIVE_ADJUST
import com.carcoststats.app.domain.depreciation.DEFAULT_OPTIMISTIC_ADJUST
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationFrequency
import com.carcoststats.app.domain.depreciation.DepreciationMethod
import com.carcoststats.app.domain.depreciation.DepreciationProfile
import com.carcoststats.app.domain.depreciation.PartialYearTreatment
import com.carcoststats.app.domain.depreciation.legacyHaircutsToAdjustments

/** A service record in a backup; the category is named (not numbered) so it survives a restore. */
data class MaintenanceBackup(
    val categoryKey: String,
    val categoryName: String,
    val date: String,
    val odometerKm: Int,
    val notes: String,
    /** Position of the linked expense in the vehicle's expense list, or -1. */
    val expenseIndex: Int = -1
)

data class IntervalBackup(
    val categoryKey: String,
    val categoryName: String,
    val intervalKm: Int,
    val intervalMonths: Int
)

/** A trip in a backup; its entries are referenced by position in the vehicle's fuel / expense lists. */
data class TripBackup(
    val name: String,
    val startDate: String,
    val endDate: String,
    val startOdometerKm: Int,
    val endOdometerKm: Int,
    val notes: String,
    val fuelIndexes: List<Int> = emptyList(),
    val expenseIndexes: List<Int> = emptyList(),
    val carpoolIncome: Double = 0.0,
    val carpoolRiders: Int = 0,
    val fromPlace: String = "",
    val toPlace: String = ""
)

data class DocumentBackup(
    val type: String,
    val title: String,
    val number: String,
    val issueDate: String,
    val expiryDate: String,
    val remindDaysBefore: Int,
    val notes: String,
    /** "documents/<file>" entry in the zip, or empty. */
    val filePath: String,
    val fileName: String
)

fun VehicleDocument.toBackup() = DocumentBackup(
    type.name, title, number, issueDate, expiryDate, remindDaysBefore, notes, filePath, fileName
)

fun DocumentBackup.toDocument(vehicleId: Long) = VehicleDocument(
    vehicleId = vehicleId,
    type = runCatching { DocumentType.valueOf(type) }.getOrDefault(DocumentType.OTHER),
    title = title.ifBlank { "Document" },
    number = number, issueDate = issueDate, expiryDate = expiryDate,
    remindDaysBefore = remindDaysBefore, notes = notes, filePath = filePath, fileName = fileName
)

data class VehicleBackup(
    val carProfile: CarProfile,
    val fuelLogs: List<FuelLog>,
    val expenseLogs: List<ExpenseLog>,
    val reminders: List<ReminderItem>,
    val maintenanceRecords: List<MaintenanceBackup> = emptyList(),
    val maintenanceIntervals: List<IntervalBackup> = emptyList(),
    val trips: List<TripBackup> = emptyList(),
    val documents: List<DocumentBackup> = emptyList(),
    /** Depreciation assumptions the user customised; null if they use the defaults. */
    val depreciation: DepreciationAssumptions? = null,
    /** Optional monthly spending budget for this vehicle (0 = none); lives in app settings, carried here for backups. */
    val monthlyBudget: Double = 0.0
)

/**
 * [isLegacySingle] is true for backups written by older versions (one car, no "vehicles" array).
 */
data class BackupPayload(
    val vehicles: List<VehicleBackup>,
    val isLegacySingle: Boolean = false,
    /** Categories the user created (built-in ones are identified by key and re-created by the app). */
    val customCategories: List<MaintenanceCategory> = emptyList(),
    /** Documents not tied to one vehicle (e.g. driving licence). */
    val generalDocuments: List<DocumentBackup> = emptyList()
)

object BackupJsonHelper {

    const val FORMAT_VERSION = 3

    /**
     * Format v3 = v2 plus metadata: creation time, app version, record counts and a receipt manifest
     * (path, size, SHA-256). Older apps ignore the extra keys; this app reads v1, v2 and v3.
     */
    fun vehiclesToJsonString(
        vehicles: List<VehicleBackup>,
        receipts: List<ReceiptManifestEntry> = emptyList(),
        createdAt: String = java.time.Instant.now().toString(),
        appVersion: String = "",
        customCategories: List<MaintenanceCategory> = emptyList(),
        generalDocuments: List<DocumentBackup> = emptyList()
    ): String {
        val arr = JSONArray()
        vehicles.forEach { arr.put(vehicleToJson(it)) }
        val counts = JSONObject().apply {
            put("vehicles", vehicles.size)
            put("fuelLogs", vehicles.sumOf { it.fuelLogs.size })
            put("expenseLogs", vehicles.sumOf { it.expenseLogs.size })
            put("reminders", vehicles.sumOf { it.reminders.size })
            put("maintenanceRecords", vehicles.sumOf { it.maintenanceRecords.size })
            put("trips", vehicles.sumOf { it.trips.size })
            put("documents", vehicles.sumOf { it.documents.size } + generalDocuments.size)
            put("receipts", receipts.size)
        }
        val manifest = JSONArray()
        receipts.forEach {
            manifest.put(JSONObject().apply {
                put("path", it.path)
                put("size", it.size)
                put("sha256", it.sha256)
            })
        }
        return JSONObject().apply {
            put("version", FORMAT_VERSION)
            put("createdAt", createdAt)
            put("appVersion", appVersion)
            put("counts", counts)
            put("receipts", manifest)
            put("vehicles", arr)
            put("generalDocuments", documentsToJson(generalDocuments))
            put("maintenanceCategories", JSONArray().also { a ->
                customCategories.forEach {
                    a.put(JSONObject().apply {
                        put("name", it.name)
                        put("defaultIntervalKm", it.defaultIntervalKm)
                        put("defaultIntervalMonths", it.defaultIntervalMonths)
                    })
                }
            })
        }.toString(2)
    }

    private fun documentsToJson(docs: List<DocumentBackup>): JSONArray = JSONArray().also { a ->
        docs.forEach { d ->
            a.put(JSONObject().apply {
                put("type", d.type)
                put("title", d.title)
                put("number", d.number)
                put("issueDate", d.issueDate)
                put("expiryDate", d.expiryDate)
                put("remindDaysBefore", d.remindDaysBefore)
                put("notes", d.notes)
                put("filePath", d.filePath)
                put("fileName", d.fileName)
            })
        }
    }

    private fun parseDocuments(arr: JSONArray?): List<DocumentBackup> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DocumentBackup>()
        for (i in 0 until arr.length()) {
            val d = arr.optJSONObject(i) ?: continue
            list += DocumentBackup(
                type = d.optString("type", "OTHER"),
                title = d.optString("title", ""),
                number = d.optString("number", ""),
                issueDate = d.optString("issueDate", ""),
                expiryDate = d.optString("expiryDate", ""),
                remindDaysBefore = d.optInt("remindDaysBefore", 30),
                notes = d.optString("notes", ""),
                filePath = d.optString("filePath", ""),
                fileName = d.optString("fileName", "")
            )
        }
        return list
    }

    private fun vehicleToJson(v: VehicleBackup): JSONObject {
        val p = v.carProfile
        val profileJson = JSONObject().apply {
            put("name", p.name)
            put("registrationNumber", p.registrationNumber)
            put("make", p.make)
            put("purchaseDate", p.purchaseDate)
            put("exShowroomPrice", p.exShowroomPrice)
            put("registrationAndTax", p.registrationAndTax)
            put("initialInsurance", p.initialInsurance)
            put("accessoriesCost", p.accessoriesCost)
            put("initialOdometerKm", p.initialOdometerKm)
            put("currencySymbol", p.currencySymbol)
            put("downPayment", p.downPayment)
            put("loanPrincipal", p.loanPrincipal)
            put("annualInterestRate", p.annualInterestRate)
            put("monthlyEmi", p.monthlyEmi)
            put("emiMonthsTotal", p.emiMonthsTotal)
            put("emiMonthsPaid", p.emiMonthsPaid)
            if (p.emiAutoTrack) put("emiAutoTrack", true)
            if (p.emiFirstDate.isNotBlank()) put("emiFirstDate", p.emiFirstDate)
            put("estimatedResaleValue", p.estimatedResaleValue)
            put("insuranceProvider", p.insuranceProvider)
            put("insuranceTermValue", p.insuranceTermValue)
            put("insuranceTermUnit", p.insuranceTermUnit.name)
            put("insuranceLastDate", p.insuranceLastDate)
            put("insuranceNextDueDate", p.insuranceNextDueDate)
            put("insurancePremium", p.insurancePremium)
            if (p.isArchived) put("isArchived", true)
            if (p.fuelType != FuelType.PETROL) put("fuelType", p.fuelType.name)
            if (p.manufacturingYear > 0) put("manufacturingYear", p.manufacturingYear)
            if (p.manufacturingMonth > 0) put("manufacturingMonth", p.manufacturingMonth)
            if (p.registrationDate.isNotBlank()) put("registrationDate", p.registrationDate)
            if (p.isUsedPurchase) put("isUsedPurchase", true)
            if (p.previousOwnersCount > 0) put("previousOwnersCount", p.previousOwnersCount)
            if (p.originalPurchaseDate.isNotBlank()) put("originalPurchaseDate", p.originalPurchaseDate)
            if (p.originalPurchasePrice > 0.0) put("originalPurchasePrice", p.originalPurchasePrice)
            if (p.valuationBasis != ValuationBasis.AUTO) put("valuationBasis", p.valuationBasis.name)
        }

        val fuelArr = JSONArray()
        v.fuelLogs.forEach { l ->
            fuelArr.put(JSONObject().apply {
                put("id", l.id)
                put("date", l.date)
                put("odometerKm", l.odometerKm)
                put("liters", l.liters)
                put("pricePerLiter", l.pricePerLiter)
                put("totalCost", l.totalCost)
                put("isFullTank", l.isFullTank)
                put("station", l.station)
                put("notes", l.notes)
                put("receiptUri", l.receiptUri)
                if (l.isKwh) put("isKwh", true)
                if (l.chargerType.isNotBlank()) put("chargerType", l.chargerType)
                l.batteryStartPercent?.let { put("batteryStartPercent", it) }
                l.batteryEndPercent?.let { put("batteryEndPercent", it) }
                if (l.missedBefore) put("missedBefore", true)
            })
        }

        val expArr = JSONArray()
        v.expenseLogs.forEach { e ->
            expArr.put(JSONObject().apply {
                put("id", e.id)
                put("date", e.date)
                put("odometerKm", e.odometerKm)
                put("category", e.category.name)
                put("title", e.title)
                put("cost", e.cost)
                put("vendor", e.vendor)
                put("notes", e.notes)
                put("receiptUri", e.receiptUri)
                put("insuranceClaim", e.insuranceClaim)
                if (e.catalogueItemId.isNotBlank()) put("catalogueItemId", e.catalogueItemId)
                if (e.catalogueMainCategory.isNotBlank()) put("catalogueMainCategory", e.catalogueMainCategory)
                if (e.catalogueSubcategory.isNotBlank()) put("catalogueSubcategory", e.catalogueSubcategory)
                if (e.accountingClass.isNotBlank()) put("accountingClass", e.accountingClass)
                if (e.transactionPurpose.isNotBlank()) put("transactionPurpose", e.transactionPurpose)
                if (e.billId.isNotBlank()) put("billId", e.billId)
            })
        }

        val remArr = JSONArray()
        v.reminders.forEach { r ->
            remArr.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("type", r.type.name)
                put("dueDate", r.dueDate)
                put("dueOdometerKm", r.dueOdometerKm)
                put("notes", r.notes)
                put("repeatEveryKm", r.repeatEveryKm)
                put("repeatEveryMonths", r.repeatEveryMonths)
            })
        }

        return JSONObject().apply {
            if (v.monthlyBudget > 0) put("monthlyBudget", v.monthlyBudget)
            put("carProfile", profileJson)
            put("fuelLogs", fuelArr)
            put("expenseLogs", expArr)
            put("reminders", remArr)
            put("maintenanceRecords", JSONArray().also { a ->
                v.maintenanceRecords.forEach { m ->
                    a.put(JSONObject().apply {
                        put("categoryKey", m.categoryKey)
                        put("categoryName", m.categoryName)
                        put("date", m.date)
                        put("odometerKm", m.odometerKm)
                        put("notes", m.notes)
                        put("expenseIndex", m.expenseIndex)
                    })
                }
            })
            put("documents", documentsToJson(v.documents))
            v.depreciation?.let { d ->
                put("depreciation", JSONObject().apply {
                    put("method", d.method.name)
                    put("firstYearDropPercent", d.firstYearDropPercent)
                    put("annualRatePercent", d.annualRatePercent)
                    put("floorPercent", d.floorPercent)
                    put("expectedKmPerYear", d.expectedKmPerYear)
                    put("extraKmPenaltyPercentPer10k", d.extraKmPenaltyPercentPer10k)
                    if (d.profile != DepreciationProfile.STANDARD_15_YEAR) put("profile", d.profile.name)
                    if (d.annualRates.size == 15) put("annualRates", org.json.JSONArray(d.annualRates))
                    if (d.postYear15RatePercent != 2.0) put("postYear15RatePercent", d.postYear15RatePercent)
                    if (d.minResidualValue > 0.0) put("minResidualValue", d.minResidualValue)
                    if (d.maxDepreciationPercent != 100.0) put("maxDepreciationPercent", d.maxDepreciationPercent)
                    if (d.annualCapPercent != 90.0) put("annualCapPercent", d.annualCapPercent)
                    if (d.startDateOverride.isNotBlank()) put("startDateOverride", d.startDateOverride)
                    if (d.frequency != DepreciationFrequency.DAILY) put("frequency", d.frequency.name)
                    if (d.partialYearTreatment != PartialYearTreatment.PRORATED_EXACT) put("partialYearTreatment", d.partialYearTreatment.name)
                    if (d.hasVehicleOverride) put("hasVehicleOverride", true)
                    if (d.conservativeAdjustPercent != DEFAULT_CONSERVATIVE_ADJUST) put("conservativeAdjustPercent", d.conservativeAdjustPercent)
                    if (d.averageAdjustPercent != DEFAULT_AVERAGE_ADJUST) put("averageAdjustPercent", d.averageAdjustPercent)
                    if (d.optimisticAdjustPercent != DEFAULT_OPTIMISTIC_ADJUST) put("optimisticAdjustPercent", d.optimisticAdjustPercent)
                })
            }
            put("trips", JSONArray().also { a ->
                v.trips.forEach { t ->
                    a.put(JSONObject().apply {
                        put("name", t.name)
                        put("startDate", t.startDate)
                        put("endDate", t.endDate)
                        put("startOdometerKm", t.startOdometerKm)
                        put("endOdometerKm", t.endOdometerKm)
                        put("notes", t.notes)
                        put("carpoolIncome", t.carpoolIncome)
                        put("carpoolRiders", t.carpoolRiders)
                        put("fromPlace", t.fromPlace)
                        put("toPlace", t.toPlace)
                        put("fuelIndexes", JSONArray(t.fuelIndexes))
                        put("expenseIndexes", JSONArray(t.expenseIndexes))
                    })
                }
            })
            put("maintenanceIntervals", JSONArray().also { a ->
                v.maintenanceIntervals.forEach { i ->
                    a.put(JSONObject().apply {
                        put("categoryKey", i.categoryKey)
                        put("categoryName", i.categoryName)
                        put("intervalKm", i.intervalKm)
                        put("intervalMonths", i.intervalMonths)
                    })
                }
            })
        }
    }

    /** Reads any supported format (legacy single car, v2, v3). Throws [BackupException] with a user-readable message. */
    fun parseBackup(jsonText: String): ParsedBackup {
        val obj = try {
            JSONObject(jsonText)
        } catch (e: org.json.JSONException) {
            throw BackupException("This file is not a valid My Car Companion backup.", e)
        }
        val version = obj.optInt("version", 1)
        if (version > FORMAT_VERSION) {
            throw BackupException(
                "This backup was made by a newer version of the app (format v$version). " +
                    "Update My Car Companion and try again."
            )
        }
        val payload = try {
            parsePayload(obj)
        } catch (e: org.json.JSONException) {
            throw BackupException("The backup is damaged or incomplete.", e)
        }

        val declared = mutableMapOf<String, Int>()
        obj.optJSONObject("counts")?.let { c ->
            c.keys().forEach { k -> if (c.has(k)) declared[k] = c.optInt(k, -1) }
        }
        val manifest = mutableListOf<ReceiptManifestEntry>()
        if (version >= 3) {
            val arr = obj.optJSONArray("receipts")
            if (arr != null) for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                manifest += ReceiptManifestEntry(
                    path = e.optString("path", ""),
                    size = e.optLong("size", -1L),
                    sha256 = e.optString("sha256", "")
                )
            }
        }
        return ParsedBackup(
            payload,
            BackupMeta(
                formatVersion = version,
                createdAt = obj.optString("createdAt", ""),
                appVersion = obj.optString("appVersion", ""),
                declaredCounts = if (version >= 3) declared else emptyMap(),
                receipts = manifest
            )
        )
    }

    fun jsonStringToBackupPayload(jsonText: String): BackupPayload = parseBackup(jsonText).payload

    private fun parsePayload(obj: JSONObject): BackupPayload {
        val vehiclesArr = obj.optJSONArray("vehicles")
        if (vehiclesArr != null && vehiclesArr.length() > 0) {
            val list = mutableListOf<VehicleBackup>()
            for (i in 0 until vehiclesArr.length()) list.add(parseVehicle(vehiclesArr.getJSONObject(i)))
            val custom = mutableListOf<MaintenanceCategory>()
            obj.optJSONArray("maintenanceCategories")?.let { a ->
                for (i in 0 until a.length()) {
                    val c = a.optJSONObject(i) ?: continue
                    val name = c.optString("name", "").trim()
                    if (name.isNotEmpty()) custom += MaintenanceCategory(
                        name = name,
                        defaultIntervalKm = c.optInt("defaultIntervalKm", 0),
                        defaultIntervalMonths = c.optInt("defaultIntervalMonths", 0)
                    )
                }
            }
            return BackupPayload(list, isLegacySingle = false, customCategories = custom, generalDocuments = parseDocuments(obj.optJSONArray("generalDocuments")))
        }
        // Older single-car format: carProfile / fuelLogs / expenseLogs / reminders at the top level
        return BackupPayload(listOf(parseVehicle(obj)), isLegacySingle = true)
    }

    private fun parseVehicle(obj: JSONObject): VehicleBackup {
        val pObj = obj.getJSONObject("carProfile")
        val termUnit = runCatching { InsuranceTermUnit.valueOf(pObj.optString("insuranceTermUnit", "YEARS")) }
            .getOrDefault(InsuranceTermUnit.YEARS)
        val profile = CarProfile(
            id = 1L,
            name = pObj.optString("name", "My Car"),
            registrationNumber = pObj.optString("registrationNumber", ""),
            make = pObj.optString("make", ""),
            purchaseDate = pObj.optString("purchaseDate", "2025-01-15"),
            exShowroomPrice = pObj.optDouble("exShowroomPrice", 0.0),
            registrationAndTax = pObj.optDouble("registrationAndTax", 0.0),
            initialInsurance = pObj.optDouble("initialInsurance", 0.0),
            accessoriesCost = pObj.optDouble("accessoriesCost", 0.0),
            initialOdometerKm = pObj.optInt("initialOdometerKm", 0),
            currencySymbol = pObj.optString("currencySymbol", "₹"),
            downPayment = pObj.optDouble("downPayment", 0.0),
            loanPrincipal = pObj.optDouble("loanPrincipal", 0.0),
            annualInterestRate = pObj.optDouble("annualInterestRate", 0.0),
            monthlyEmi = pObj.optDouble("monthlyEmi", 0.0),
            emiMonthsTotal = pObj.optInt("emiMonthsTotal", 0),
            emiMonthsPaid = pObj.optInt("emiMonthsPaid", 0),
            emiAutoTrack = pObj.optBoolean("emiAutoTrack", false),
            emiFirstDate = pObj.optString("emiFirstDate", ""),
            estimatedResaleValue = pObj.optDouble("estimatedResaleValue", 0.0),
            insuranceProvider = pObj.optString("insuranceProvider", ""),
            insuranceTermValue = pObj.optInt("insuranceTermValue", 1).coerceAtLeast(1),
            insuranceTermUnit = termUnit,
            insuranceLastDate = pObj.optString("insuranceLastDate", ""),
            insuranceNextDueDate = pObj.optString("insuranceNextDueDate", ""),
            insurancePremium = pObj.optDouble("insurancePremium", 0.0),
            isArchived = pObj.optBoolean("isArchived", false),
            fuelType = FuelType.fromName(pObj.optString("fuelType", "PETROL")),
            manufacturingYear = pObj.optInt("manufacturingYear", 0),
            manufacturingMonth = pObj.optInt("manufacturingMonth", 0),
            registrationDate = pObj.optString("registrationDate", ""),
            isUsedPurchase = pObj.optBoolean("isUsedPurchase", false),
            previousOwnersCount = pObj.optInt("previousOwnersCount", 0),
            originalPurchaseDate = pObj.optString("originalPurchaseDate", ""),
            originalPurchasePrice = pObj.optDouble("originalPurchasePrice", 0.0),
            valuationBasis = runCatching { ValuationBasis.valueOf(pObj.optString("valuationBasis", "AUTO")) }.getOrDefault(ValuationBasis.AUTO)
        )

        val fuels = mutableListOf<FuelLog>()
        val fuelArr = obj.optJSONArray("fuelLogs") ?: JSONArray()
        for (i in 0 until fuelArr.length()) {
            val f = fuelArr.getJSONObject(i)
            fuels.add(
                FuelLog(
                    date = f.optString("date", ""),
                    odometerKm = f.optInt("odometerKm", 0),
                    liters = f.optDouble("liters", 0.0),
                    totalCost = f.optDouble("totalCost", 0.0),
                    isFullTank = f.optBoolean("isFullTank", true),
                    missedBefore = f.optBoolean("missedBefore", false),
                    station = f.optString("station", ""),
                    notes = f.optString("notes", ""),
                    receiptUri = f.optString("receiptUri", ""),
                    isKwh = f.optBoolean("isKwh", false),
                    chargerType = f.optString("chargerType", ""),
                    batteryStartPercent = if (f.has("batteryStartPercent") && !f.isNull("batteryStartPercent")) {
                        f.optInt("batteryStartPercent", -1).takeIf { it in 0..100 }
                    } else null,
                    batteryEndPercent = if (f.has("batteryEndPercent") && !f.isNull("batteryEndPercent")) {
                        f.optInt("batteryEndPercent", -1).takeIf { it in 0..100 }
                    } else null
                )
            )
        }

        val expenses = mutableListOf<ExpenseLog>()
        val expArr = obj.optJSONArray("expenseLogs") ?: JSONArray()
        for (i in 0 until expArr.length()) {
            val e = expArr.getJSONObject(i)
            val cat = runCatching { ExpenseCategory.valueOf(e.optString("category", "OTHER")) }
                .getOrDefault(ExpenseCategory.OTHER)
            expenses.add(
                ExpenseLog(
                    date = e.optString("date", ""),
                    odometerKm = e.optInt("odometerKm", 0),
                    category = cat,
                    title = e.optString("title", ""),
                    cost = e.optDouble("cost", 0.0),
                    vendor = e.optString("vendor", ""),
                    notes = e.optString("notes", ""),
                    receiptUri = e.optString("receiptUri", ""),
                    insuranceClaim = e.optDouble("insuranceClaim", 0.0).let { if (it.isNaN()) 0.0 else it },
                    catalogueItemId = e.optString("catalogueItemId", ""),
                    catalogueMainCategory = e.optString("catalogueMainCategory", ""),
                    catalogueSubcategory = e.optString("catalogueSubcategory", ""),
                    accountingClass = e.optString("accountingClass", ""),
                    transactionPurpose = e.optString("transactionPurpose", ""),
                    billId = e.optString("billId", "")
                )
            )
        }

        val reminders = mutableListOf<ReminderItem>()
        val remArr = obj.optJSONArray("reminders") ?: JSONArray()
        for (i in 0 until remArr.length()) {
            val r = remArr.getJSONObject(i)
            val rType = runCatching { ReminderType.valueOf(r.optString("type", "OTHER")) }
                .getOrDefault(ReminderType.OTHER)
            reminders.add(
                ReminderItem(
                    title = r.optString("title", ""),
                    type = rType,
                    dueDate = r.optString("dueDate", ""),
                    dueOdometerKm = r.optInt("dueOdometerKm", 0),
                    notes = r.optString("notes", ""),
                    repeatEveryKm = r.optInt("repeatEveryKm", 0),
                    repeatEveryMonths = r.optInt("repeatEveryMonths", 0)
                )
            )
        }
        val maintenance = mutableListOf<MaintenanceBackup>()
        obj.optJSONArray("maintenanceRecords")?.let { a ->
            for (i in 0 until a.length()) {
                val m = a.optJSONObject(i) ?: continue
                maintenance += MaintenanceBackup(
                    categoryKey = m.optString("categoryKey", ""),
                    categoryName = m.optString("categoryName", ""),
                    date = m.optString("date", ""),
                    odometerKm = m.optInt("odometerKm", 0),
                    notes = m.optString("notes", ""),
                    expenseIndex = m.optInt("expenseIndex", -1)
                )
            }
        }
        val intervals = mutableListOf<IntervalBackup>()
        obj.optJSONArray("maintenanceIntervals")?.let { a ->
            for (i in 0 until a.length()) {
                val m = a.optJSONObject(i) ?: continue
                intervals += IntervalBackup(
                    categoryKey = m.optString("categoryKey", ""),
                    categoryName = m.optString("categoryName", ""),
                    intervalKm = m.optInt("intervalKm", 0),
                    intervalMonths = m.optInt("intervalMonths", 0)
                )
            }
        }
        val trips = mutableListOf<TripBackup>()
        obj.optJSONArray("trips")?.let { a ->
            fun ints(arr: JSONArray?): List<Int> =
                if (arr == null) emptyList() else (0 until arr.length()).map { arr.optInt(it, -1) }
            for (i in 0 until a.length()) {
                val t = a.optJSONObject(i) ?: continue
                trips += TripBackup(
                    name = t.optString("name", "Trip"),
                    startDate = t.optString("startDate", ""),
                    endDate = t.optString("endDate", ""),
                    startOdometerKm = t.optInt("startOdometerKm", 0),
                    endOdometerKm = t.optInt("endOdometerKm", 0),
                    notes = t.optString("notes", ""),
                    fuelIndexes = ints(t.optJSONArray("fuelIndexes")),
                    expenseIndexes = ints(t.optJSONArray("expenseIndexes")),
                    carpoolIncome = t.optDouble("carpoolIncome", 0.0),
                    carpoolRiders = t.optInt("carpoolRiders", 0),
                    fromPlace = t.optString("fromPlace", ""),
                    toPlace = t.optString("toPlace", "")
                )
            }
        }
        val depreciation = obj.optJSONObject("depreciation")?.let { d ->
            // Backups from before v1.9 stored haircuts (and always wrote resaleHaircutPercent): convert them.
            val scenarios = if (d.has("resaleHaircutPercent")) {
                legacyHaircutsToAdjustments(
                    resaleHaircut = d.optDouble("resaleHaircutPercent", 10.0),
                    conservativeHaircut = d.optDouble("conservativeHaircutPercent", 15.0),
                    averageHaircut = d.optDouble("averageHaircutPercent", 10.0),
                    optimisticHaircut = d.optDouble("optimisticHaircutPercent", 5.0)
                )
            } else {
                Triple(
                    d.optDouble("conservativeAdjustPercent", DEFAULT_CONSERVATIVE_ADJUST),
                    d.optDouble("averageAdjustPercent", DEFAULT_AVERAGE_ADJUST),
                    d.optDouble("optimisticAdjustPercent", DEFAULT_OPTIMISTIC_ADJUST)
                )
            }
            DepreciationAssumptions(
                method = runCatching { DepreciationMethod.valueOf(d.optString("method", "")) }.getOrDefault(DepreciationMethod.DECLINING_BALANCE),
                firstYearDropPercent = d.optDouble("firstYearDropPercent", 15.0),
                annualRatePercent = d.optDouble("annualRatePercent", 10.0),
                floorPercent = d.optDouble("floorPercent", 10.0),
                expectedKmPerYear = d.optInt("expectedKmPerYear", 12000),
                extraKmPenaltyPercentPer10k = d.optDouble("extraKmPenaltyPercentPer10k", 0.0),
                profile = runCatching { DepreciationProfile.valueOf(d.optString("profile", "")) }.getOrDefault(DepreciationProfile.STANDARD_15_YEAR),
                annualRates = d.optJSONArray("annualRates")?.let { arr ->
                    (0 until arr.length()).map { idx -> arr.optDouble(idx, 0.0) }.takeIf { it.size == 15 }
                } ?: emptyList(),
                postYear15RatePercent = d.optDouble("postYear15RatePercent", 2.0),
                minResidualValue = d.optDouble("minResidualValue", 0.0),
                maxDepreciationPercent = d.optDouble("maxDepreciationPercent", 100.0),
                annualCapPercent = d.optDouble("annualCapPercent", 90.0),
                startDateOverride = d.optString("startDateOverride", ""),
                frequency = runCatching { DepreciationFrequency.valueOf(d.optString("frequency", "")) }.getOrDefault(DepreciationFrequency.DAILY),
                partialYearTreatment = runCatching { PartialYearTreatment.valueOf(d.optString("partialYearTreatment", "")) }.getOrDefault(PartialYearTreatment.PRORATED_EXACT),
                hasVehicleOverride = d.optBoolean("hasVehicleOverride", false),
                conservativeAdjustPercent = scenarios.first,
                averageAdjustPercent = scenarios.second,
                optimisticAdjustPercent = scenarios.third
            ).sanitized()
        }
        return VehicleBackup(profile, fuels, expenses, reminders, maintenance, intervals, trips, parseDocuments(obj.optJSONArray("documents")), depreciation, monthlyBudget = obj.optDouble("monthlyBudget", 0.0))
    }
}
