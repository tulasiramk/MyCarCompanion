package com.carcoststats.app.data.backup

import com.carcoststats.app.data.backup.BackupException
import com.carcoststats.app.data.backup.BackupJsonHelper
import com.carcoststats.app.data.backup.BackupPayload
import com.carcoststats.app.data.backup.BackupValidator
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.domain.depreciation.DepreciationAssumptions
import com.carcoststats.app.domain.depreciation.DepreciationMethod
import com.carcoststats.app.data.backup.DocumentBackup
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.backup.ExtractedReceipt
import com.carcoststats.app.data.model.ChargerType
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelType
import com.carcoststats.app.data.backup.IntervalBackup
import com.carcoststats.app.data.backup.MaintenanceBackup
import com.carcoststats.app.data.maintenance.MaintenanceCategory
import com.carcoststats.app.data.backup.ReceiptManifestEntry
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.backup.TripBackup
import com.carcoststats.app.data.backup.RestoreMerge
import com.carcoststats.app.data.backup.VehicleBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import com.carcoststats.app.data.backup.BackupMeta
import com.carcoststats.app.data.backup.ParsedBackup

class BackupFormatTest {

    private fun fuel(date: String, odo: Int, receipt: String = "") =
        FuelLog(date = date, odometerKm = odo, liters = 30.0, totalCost = 3000.0, receiptUri = receipt)

    private fun expense(title: String, receipt: String = "") =
        ExpenseLog(date = "2026-05-01", odometerKm = 5000, category = ExpenseCategory.SERVICE, title = title, cost = 4500.0, receiptUri = receipt)

    private fun vehicle(name: String = "Creta", reg: String = "KL 01 AB 1234", receipt: String = "") = VehicleBackup(
        carProfile = CarProfile(name = name, registrationNumber = reg),
        fuelLogs = listOf(fuel("2026-05-02", 5100, receipt), fuel("2026-05-20", 5600)),
        expenseLogs = listOf(expense("Oil change")),
        reminders = listOf(ReminderItem(title = "Insurance", dueDate = "2027-01-01"))
    )

    // ---- format round trip ----

    @Test
    fun v3RoundTripKeepsDataCountsAndManifest() {
        val manifest = listOf(ReceiptManifestEntry("receipts/a.jpg", 10, "abc"))
        val json = BackupJsonHelper.vehiclesToJsonString(
            listOf(vehicle(receipt = "receipts/a.jpg")), manifest, "2026-11-29T10:00:00Z", "1.5.0"
        )
        val parsed = BackupJsonHelper.parseBackup(json)
        assertEquals(3, parsed.meta.formatVersion)
        assertEquals("1.5.0", parsed.meta.appVersion)
        assertEquals(2, parsed.payload.vehicles[0].fuelLogs.size)
        assertEquals(1, parsed.meta.receipts.size)
        assertEquals(2, parsed.meta.declaredCounts["fuelLogs"])
        assertFalse(parsed.payload.isLegacySingle)
    }

    @Test
    fun v2BackupStillReads() {
        val v2 = """{"version":2,"vehicles":[{"carProfile":{"name":"Old","registrationNumber":"X"},
            "fuelLogs":[{"date":"2025-01-01","odometerKm":100,"liters":10.0,"totalCost":1000.0}],
            "expenseLogs":[],"reminders":[]}]}"""
        val parsed = BackupJsonHelper.parseBackup(v2)
        assertEquals(2, parsed.meta.formatVersion)
        assertTrue(parsed.meta.declaredCounts.isEmpty())
        assertEquals("Old", parsed.payload.vehicles[0].carProfile.name)
        assertTrue(BackupValidator.validate(parsed, emptyMap()).isValid)
    }

    @Test
    fun legacySingleCarBackupStillReads() {
        val legacy = """{"carProfile":{"name":"First"},"fuelLogs":[],"expenseLogs":[],"reminders":[]}"""
        val parsed = BackupJsonHelper.parseBackup(legacy)
        assertTrue(parsed.payload.isLegacySingle)
        assertEquals("First", parsed.payload.vehicles[0].carProfile.name)
    }

    @Test
    fun newerFormatIsRejectedWithClearMessage() {
        try {
            BackupJsonHelper.parseBackup("""{"version":99,"vehicles":[]}""")
            fail("expected BackupException")
        } catch (e: BackupException) {
            assertTrue(e.message!!.contains("newer version"))
        }
    }

    @Test
    fun garbageIsRejected() {
        try {
            BackupJsonHelper.parseBackup("not json at all")
            fail("expected BackupException")
        } catch (e: BackupException) {
            assertNotNull(e.message)
        }
        try {
            BackupJsonHelper.parseBackup("""{"hello":"world"}""")
            fail("expected BackupException")
        } catch (e: BackupException) {
            assertNotNull(e.message)
        }
    }

    // ---- validation ----

    private fun v3(vararg receipts: ReceiptManifestEntry, vehicles: List<VehicleBackup> = listOf(vehicle())) =
        BackupJsonHelper.parseBackup(
            BackupJsonHelper.vehiclesToJsonString(vehicles, receipts.toList(), "2026-11-29T10:00:00Z", "1.5.0")
        )

    @Test
    fun intactV3BackupValidates() {
        val entry = ReceiptManifestEntry("receipts/a.jpg", 10, "abc")
        val parsed = v3(entry, vehicles = listOf(vehicle(receipt = "receipts/a.jpg")))
        val result = BackupValidator.validate(parsed, mapOf("receipts/a.jpg" to ExtractedReceipt(10, "ABC")))
        assertTrue(result.errors.toString(), result.isValid)
    }

    @Test
    fun missingReceiptInV3IsAnError() {
        val parsed = v3(ReceiptManifestEntry("receipts/a.jpg", 10, "abc"))
        val result = BackupValidator.validate(parsed, emptyMap())
        assertFalse(result.isValid)
        assertTrue(result.errors.single().contains("missing"))
    }

    @Test
    fun damagedReceiptInV3IsAnError() {
        val parsed = v3(ReceiptManifestEntry("receipts/a.jpg", 10, "abc"))
        val wrongHash = BackupValidator.validate(parsed, mapOf("receipts/a.jpg" to ExtractedReceipt(10, "zzz")))
        val wrongSize = BackupValidator.validate(parsed, mapOf("receipts/a.jpg" to ExtractedReceipt(9, "abc")))
        assertFalse(wrongHash.isValid)
        assertFalse(wrongSize.isValid)
    }

    @Test
    fun tamperedCountsAreAnError() {
        val json = BackupJsonHelper.vehiclesToJsonString(listOf(vehicle()))
            .replace("\"fuelLogs\": 2", "\"fuelLogs\": 5")
        val result = BackupValidator.validate(BackupJsonHelper.parseBackup(json), emptyMap())
        assertFalse(result.isValid)
    }

    @Test
    fun v2WithMissingReceiptsOnlyWarns() {
        val v2 = BackupJsonHelper.parseBackup(
            """{"version":2,"vehicles":[{"carProfile":{"name":"A"},"fuelLogs":[
                {"date":"2025-01-01","odometerKm":1,"liters":1.0,"totalCost":1.0,"receiptUri":"receipts/gone.jpg"}],
                "expenseLogs":[],"reminders":[]}]}"""
        )
        val result = BackupValidator.validate(v2, emptyMap())
        assertTrue(result.isValid)
        assertEquals(1, result.warnings.size)
    }

    @Test
    fun invalidNumbersAreAnError() {
        val bad = BackupPayload(
            listOf(VehicleBackup(CarProfile(), listOf(FuelLog(date = "2026-01-01", odometerKm = 1, liters = Double.NaN, totalCost = 1.0)), emptyList(), emptyList()))
        )
        val parsed = com.carcoststats.app.data.backup.ParsedBackup(bad, com.carcoststats.app.data.backup.BackupMeta(2))
        assertFalse(BackupValidator.validate(parsed, emptyMap()).isValid)
    }

    @Test
    fun emptyBackupIsAnError() {
        val parsed = com.carcoststats.app.data.backup.ParsedBackup(BackupPayload(emptyList()), com.carcoststats.app.data.backup.BackupMeta(3))
        assertFalse(BackupValidator.validate(parsed, emptyMap()).isValid)
    }

    @Test
    fun previewSummarisesVehicles() {
        val parsed = v3()
        val preview = BackupValidator.buildPreview(parsed, BackupValidator.validate(parsed, emptyMap()))
        assertEquals(1, preview.vehicles.size)
        assertEquals(2, preview.vehicles[0].fuelCount)
        assertEquals(1, preview.vehicles[0].reminderCount)
    }

    // ---- duplicate avoidance (merge) ----

    @Test
    fun mergeSkipsEntriesAlreadyPresentAndRepeatsInsideBackup() {
        val existing = listOf(fuel("2026-05-02", 5100))
        val incoming = listOf(fuel("2026-05-02", 5100), fuel("2026-05-20", 5600), fuel("2026-05-20", 5600))
        val added = RestoreMerge.newItems(existing, incoming, RestoreMerge::fuelKey)
        assertEquals(1, added.size)
        assertEquals(5600, added[0].odometerKm)
    }

    @Test
    fun vehicleMatchesByRegistrationIgnoringFormatting() {
        val existing = listOf(CarProfile(id = 7, name = "Creta", registrationNumber = "KL-01 AB 1234"))
        val match = RestoreMerge.findMatchingVehicle(existing, CarProfile(name = "My car", registrationNumber = "kl01ab1234"))
        assertEquals(7L, match?.id)
    }

    @Test
    fun vehicleWithoutRegistrationMatchesByName() {
        val existing = listOf(CarProfile(id = 3, name = "Swift", registrationNumber = ""))
        assertEquals(3L, RestoreMerge.findMatchingVehicle(existing, CarProfile(name = " swift ", registrationNumber = ""))?.id)
        assertNull(RestoreMerge.findMatchingVehicle(existing, CarProfile(name = "Other", registrationNumber = "")))
    }

    @Test
    fun differentRegistrationIsADifferentVehicle() {
        val existing = listOf(CarProfile(id = 1, name = "Creta", registrationNumber = "KL01AB1234"))
        assertNull(RestoreMerge.findMatchingVehicle(existing, CarProfile(name = "Creta", registrationNumber = "KL07CD9999")))
    }
    // ---- maintenance data in backups ----

    private fun vehicleWithMaintenance() = vehicle().copy(
        maintenanceRecords = listOf(
            MaintenanceBackup("OIL_CHANGE", "Oil change", "2026-05-01", 5000, "synthetic", expenseIndex = 0),
            MaintenanceBackup("", "Wheel alignment", "2026-06-01", 6000, "", expenseIndex = -1)
        ),
        maintenanceIntervals = listOf(IntervalBackup("OIL_CHANGE", "Oil change", 7500, 6))
    )

    @Test
    fun maintenanceDataRoundTripsThroughV3() {
        val custom = listOf(MaintenanceCategory(name = "Wheel alignment", defaultIntervalKm = 10000, defaultIntervalMonths = 0))
        val json = BackupJsonHelper.vehiclesToJsonString(
            listOf(vehicleWithMaintenance()), emptyList(), "2026-11-29T10:00:00Z", "1.5.0", custom
        )
        val parsed = BackupJsonHelper.parseBackup(json)
        val v = parsed.payload.vehicles[0]
        assertEquals(2, v.maintenanceRecords.size)
        assertEquals("OIL_CHANGE", v.maintenanceRecords[0].categoryKey)
        assertEquals(0, v.maintenanceRecords[0].expenseIndex)
        assertEquals(-1, v.maintenanceRecords[1].expenseIndex)
        assertEquals(7500, v.maintenanceIntervals[0].intervalKm)
        assertEquals(listOf("Wheel alignment"), parsed.payload.customCategories.map { it.name })
        assertEquals(2, parsed.meta.declaredCounts["maintenanceRecords"])
        assertTrue(BackupValidator.validate(parsed, emptyMap()).isValid)
    }

    @Test
    fun backupsWithoutMaintenanceStillRestoreCleanly() {
        val parsed = BackupJsonHelper.parseBackup(
            """{"version":2,"vehicles":[{"carProfile":{"name":"Old"},"fuelLogs":[],"expenseLogs":[],"reminders":[]}]}"""
        )
        assertTrue(parsed.payload.vehicles[0].maintenanceRecords.isEmpty())
        assertTrue(parsed.payload.customCategories.isEmpty())
    }

    @Test
    fun tamperedMaintenanceCountIsAnError() {
        val json = BackupJsonHelper.vehiclesToJsonString(listOf(vehicleWithMaintenance()))
            .replace("\"maintenanceRecords\": 2", "\"maintenanceRecords\": 9")
        assertFalse(BackupValidator.validate(BackupJsonHelper.parseBackup(json), emptyMap()).isValid)
    }

    @Test
    fun previewShowsServiceRecordCount() {
        val parsed = BackupJsonHelper.parseBackup(BackupJsonHelper.vehiclesToJsonString(listOf(vehicleWithMaintenance())))
        val preview = BackupValidator.buildPreview(parsed, BackupValidator.validate(parsed, emptyMap()))
        assertEquals(2, preview.vehicles[0].maintenanceCount)
    }
    // ---- trips in backups ----

    private fun vehicleWithTrip() = vehicle().copy(
        trips = listOf(
            TripBackup("Goa", "2026-10-01", "2026-10-05", 10000, 10800, "beach", fuelIndexes = listOf(0, 1), expenseIndexes = listOf(0))
        )
    )

    @Test
    fun tripRouteRoundTripsAndOldBackupsDefaultToBlank() {
        val withRoute = vehicle().copy(
            trips = listOf(TripBackup("Goa", "2026-10-01", "2026-10-05", 10000, 10800, "", fromPlace = "Pune", toPlace = "Goa"))
        )
        val parsed = BackupJsonHelper.parseBackup(BackupJsonHelper.vehiclesToJsonString(listOf(withRoute)))
        val t = parsed.payload.vehicles[0].trips.single()
        assertEquals("Pune", t.fromPlace)
        assertEquals("Goa", t.toPlace)
        val legacy = BackupJsonHelper.parseBackup(BackupJsonHelper.vehiclesToJsonString(listOf(vehicleWithTrip())))
        assertEquals("", legacy.payload.vehicles[0].trips.single().fromPlace)
    }

    @Test
    fun tripsRoundTripThroughV3() {
        val parsed = BackupJsonHelper.parseBackup(BackupJsonHelper.vehiclesToJsonString(listOf(vehicleWithTrip())))
        val t = parsed.payload.vehicles[0].trips.single()
        assertEquals("Goa", t.name)
        assertEquals(10800, t.endOdometerKm)
        assertEquals(listOf(0, 1), t.fuelIndexes)
        assertEquals(listOf(0), t.expenseIndexes)
        assertEquals(1, parsed.meta.declaredCounts["trips"])
        assertTrue(BackupValidator.validate(parsed, emptyMap()).isValid)
    }

    @Test
    fun tamperedTripCountIsAnError() {
        val json = BackupJsonHelper.vehiclesToJsonString(listOf(vehicleWithTrip())).replace("\"trips\": 1", "\"trips\": 4")
        assertFalse(BackupValidator.validate(BackupJsonHelper.parseBackup(json), emptyMap()).isValid)
    }

    @Test
    fun olderBackupsHaveNoTrips() {
        val parsed = BackupJsonHelper.parseBackup(
            """{"version":2,"vehicles":[{"carProfile":{"name":"Old"},"fuelLogs":[],"expenseLogs":[],"reminders":[]}]}"""
        )
        assertTrue(parsed.payload.vehicles[0].trips.isEmpty())
    }
    // ---- documents in backups ----

    private fun docBackup(file: String = "documents/a.pdf") =
        DocumentBackup("REGISTRATION", "RC", "KL01", "2020-01-01", "2035-01-01", 45, "", file, "rc.pdf")

    private fun withDocuments() = BackupJsonHelper.parseBackup(
        BackupJsonHelper.vehiclesToJsonString(
            listOf(vehicle().copy(documents = listOf(docBackup()))),
            listOf(ReceiptManifestEntry("documents/a.pdf", 10, "abc")),
            "2026-11-29T10:00:00Z", "1.5.0", emptyList(),
            listOf(DocumentBackup("DRIVING_LICENCE", "Licence", "DL1", "", "2030-01-01", 30, "", "", ""))
        )
    )

    @Test
    fun documentsRoundTripIncludingGeneralOnes() {
        val parsed = withDocuments()
        assertEquals("RC", parsed.payload.vehicles[0].documents.single().title)
        assertEquals(45, parsed.payload.vehicles[0].documents.single().remindDaysBefore)
        assertEquals("Licence", parsed.payload.generalDocuments.single().title)
        assertEquals(2, parsed.meta.declaredCounts["documents"])
    }

    @Test
    fun lockerFileIsCheckedLikeAReceipt() {
        val parsed = withDocuments()
        assertTrue(BackupValidator.validate(parsed, mapOf("documents/a.pdf" to ExtractedReceipt(10, "ABC"))).isValid)
        assertFalse(BackupValidator.validate(parsed, emptyMap()).isValid)                                       // missing
        assertFalse(BackupValidator.validate(parsed, mapOf("documents/a.pdf" to ExtractedReceipt(10, "zzz"))).isValid)   // damaged
    }

    @Test
    fun previewSeparatesReceiptsFromLockerFiles() {
        val parsed = withDocuments()
        val preview = BackupValidator.buildPreview(parsed, BackupValidator.validate(parsed, mapOf("documents/a.pdf" to ExtractedReceipt(10, "abc"))))
        assertEquals(0, preview.receiptCount)
        assertEquals(1, preview.documentFileCount)
        assertEquals(1, preview.generalDocumentCount)
        assertEquals(1, preview.vehicles[0].documentCount)
    }

    @Test
    fun documentsInOlderBackupsDefaultToNone() {
        val parsed = BackupJsonHelper.parseBackup(
            """{"version":2,"vehicles":[{"carProfile":{"name":"Old"},"fuelLogs":[],"expenseLogs":[],"reminders":[]}]}"""
        )
        assertTrue(parsed.payload.vehicles[0].documents.isEmpty())
        assertTrue(parsed.payload.generalDocuments.isEmpty())
    }
    // ---- depreciation assumptions in backups ----

    @Test
    fun customDepreciationAssumptionsRoundTrip() {
        val custom = DepreciationAssumptions(
            DepreciationMethod.STRAIGHT_LINE, 18.0, 12.5, 15.0, expectedKmPerYear = 9000, extraKmPenaltyPercentPer10k = 1.5,
            conservativeAdjustPercent = -8.0, averageAdjustPercent = 2.0, optimisticAdjustPercent = 9.0
        )
        val parsed = BackupJsonHelper.parseBackup(BackupJsonHelper.vehiclesToJsonString(listOf(vehicle().copy(depreciation = custom))))
        assertEquals(custom, parsed.payload.vehicles[0].depreciation)
    }

    @Test
    fun vehiclesWithoutCustomAssumptionsStayWithoutThem() {
        val parsed = BackupJsonHelper.parseBackup(BackupJsonHelper.vehiclesToJsonString(listOf(vehicle())))
        assertEquals(null, parsed.payload.vehicles[0].depreciation)
    }

    @Test
    fun absurdAssumptionsInAFileAreClampedOnRead() {
        val json = BackupJsonHelper.vehiclesToJsonString(listOf(vehicle().copy(depreciation = DepreciationAssumptions())))
            .replace("\"firstYearDropPercent\": 15", "\"firstYearDropPercent\": 5000")
        assertEquals(90.0, BackupJsonHelper.parseBackup(json).payload.vehicles[0].depreciation!!.firstYearDropPercent, 0.0)
    }

    @Test
    fun evChargingFieldsRoundTripAndOldBackupsDefaultCleanly() {
        val evVehicle = VehicleBackup(
            carProfile = CarProfile(name = "Nexon EV", fuelType = FuelType.EV),
            fuelLogs = listOf(
                FuelLog(
                    date = "2026-05-10",
                    odometerKm = 1200,
                    liters = 35.0,
                    totalCost = 560.0,
                    isFullTank = true,
                    station = "Tata Power",
                    notes = "Fast charge",
                    isKwh = true,
                    chargerType = ChargerType.DC_FAST.name,
                    batteryStartPercent = 20,
                    batteryEndPercent = 80
                )
            ),
            expenseLogs = emptyList(),
            reminders = emptyList()
        )
        val phevVehicle = VehicleBackup(
            carProfile = CarProfile(name = "Outlander PHEV", fuelType = FuelType.PHEV),
            fuelLogs = emptyList(),
            expenseLogs = emptyList(),
            reminders = emptyList()
        )
        val json = BackupJsonHelper.vehiclesToJsonString(listOf(evVehicle, phevVehicle))
        val parsed = BackupJsonHelper.parseBackup(json)
        assertEquals(FuelType.EV, parsed.payload.vehicles[0].carProfile.fuelType)
        assertEquals(FuelType.PHEV, parsed.payload.vehicles[1].carProfile.fuelType)
        val restoredLog = parsed.payload.vehicles[0].fuelLogs.single()
        assertTrue(restoredLog.isKwh)
        assertEquals(ChargerType.DC_FAST.name, restoredLog.chargerType)
        assertEquals(20, restoredLog.batteryStartPercent)
        assertEquals(80, restoredLog.batteryEndPercent)

        // Old backup without EV fields or with legacy "ELECTRIC" name still restores cleanly
        val oldJson = """{"version":2,"vehicles":[{"carProfile":{"name":"Legacy EV","fuelType":"ELECTRIC"},
            "fuelLogs":[{"date":"2025-01-01","odometerKm":100,"liters":20.0,"totalCost":300.0}],
            "expenseLogs":[],"reminders":[]}]}"""
        val oldParsed = BackupJsonHelper.parseBackup(oldJson)
        assertEquals(FuelType.EV, oldParsed.payload.vehicles[0].carProfile.fuelType)
        val oldLog = oldParsed.payload.vehicles[0].fuelLogs.single()
        assertFalse(oldLog.isKwh)
        assertEquals("", oldLog.chargerType)
        assertNull(oldLog.batteryStartPercent)
        assertNull(oldLog.batteryEndPercent)
    }
}
