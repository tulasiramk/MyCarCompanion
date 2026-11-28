package com.carcoststats.app.data

import org.json.JSONArray
import org.json.JSONObject

data class VehicleBackup(
    val carProfile: CarProfile,
    val fuelLogs: List<FuelLog>,
    val expenseLogs: List<ExpenseLog>,
    val reminders: List<ReminderItem>
)

/**
 * [isLegacySingle] is true for backups written by older versions (one car, no "vehicles" array).
 */
data class BackupPayload(
    val vehicles: List<VehicleBackup>,
    val isLegacySingle: Boolean = false
)

object BackupJsonHelper {

    const val FORMAT_VERSION = 2

    fun vehiclesToJsonString(vehicles: List<VehicleBackup>): String {
        val arr = JSONArray()
        vehicles.forEach { arr.put(vehicleToJson(it)) }
        return JSONObject().apply {
            put("version", FORMAT_VERSION)
            put("vehicles", arr)
        }.toString(2)
    }

    private fun vehicleToJson(v: VehicleBackup): JSONObject {
        val p = v.carProfile
        val profileJson = JSONObject().apply {
            put("name", p.name)
            put("registrationNumber", p.registrationNumber)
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
            put("estimatedResaleValue", p.estimatedResaleValue)
            put("insuranceProvider", p.insuranceProvider)
            put("insuranceTermValue", p.insuranceTermValue)
            put("insuranceTermUnit", p.insuranceTermUnit.name)
            put("insuranceLastDate", p.insuranceLastDate)
            put("insuranceNextDueDate", p.insuranceNextDueDate)
            put("insurancePremium", p.insurancePremium)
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
            put("carProfile", profileJson)
            put("fuelLogs", fuelArr)
            put("expenseLogs", expArr)
            put("reminders", remArr)
        }
    }

    fun jsonStringToBackupPayload(jsonText: String): BackupPayload {
        val obj = JSONObject(jsonText)
        val vehiclesArr = obj.optJSONArray("vehicles")
        if (vehiclesArr != null && vehiclesArr.length() > 0) {
            val list = mutableListOf<VehicleBackup>()
            for (i in 0 until vehiclesArr.length()) list.add(parseVehicle(vehiclesArr.getJSONObject(i)))
            return BackupPayload(list, isLegacySingle = false)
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
            estimatedResaleValue = pObj.optDouble("estimatedResaleValue", 0.0),
            insuranceProvider = pObj.optString("insuranceProvider", ""),
            insuranceTermValue = pObj.optInt("insuranceTermValue", 1).coerceAtLeast(1),
            insuranceTermUnit = termUnit,
            insuranceLastDate = pObj.optString("insuranceLastDate", ""),
            insuranceNextDueDate = pObj.optString("insuranceNextDueDate", ""),
            insurancePremium = pObj.optDouble("insurancePremium", 0.0)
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
                    station = f.optString("station", ""),
                    notes = f.optString("notes", ""),
                    receiptUri = f.optString("receiptUri", "")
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
                    receiptUri = e.optString("receiptUri", "")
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
        return VehicleBackup(profile, fuels, expenses, reminders)
    }
}
