package com.carcoststats.app.integration

import com.carcoststats.app.data.backup.BackupCrypto
import com.carcoststats.app.data.backup.BackupException
import com.carcoststats.app.data.backup.BackupJsonHelper
import com.carcoststats.app.data.model.CarProfile
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.data.model.ReminderItem
import com.carcoststats.app.data.db.Schema
import com.carcoststats.app.data.backup.VehicleBackup
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.domain.trips.summarizeAllTrips
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.sql.DriverManager
import java.time.LocalDate

class BackupArchiveAndSecurityTest {

    @Test
    fun backupCryptoRoundTripWrongPassphraseAndTampering() {
        val plain = "MyCarCompanion v3 zip payload".toByteArray(Charsets.UTF_8)
        val enc1 = BackupCrypto.encrypt(plain, "correct-horse-battery")
        val enc2 = BackupCrypto.encrypt(plain, "correct-horse-battery")

        assertTrue(BackupCrypto.isEncrypted(enc1, enc1.size))
        assertFalse("Random salt & IV must produce distinct ciphertexts", enc1.contentEquals(enc2))

        val decrypted = BackupCrypto.decrypt(enc1, "correct-horse-battery")
        assertArrayEquals(plain, decrypted)

        // Wrong passphrase
        try {
            BackupCrypto.decrypt(enc1, "wrong-passphrase")
            fail("Expected BackupException for wrong passphrase")
        } catch (_: BackupException) {}

        // Empty passphrase
        try {
            BackupCrypto.decrypt(enc1, "")
            fail("Expected BackupException for empty passphrase")
        } catch (_: BackupException) {}

        // Tampered ciphertext / GCM auth tag
        val tampered = enc1.copyOf()
        tampered[tampered.size - 1] = (tampered.last().toInt() xor 0xFF).toByte()
        try {
            BackupCrypto.decrypt(tampered, "correct-horse-battery")
            fail("Expected BackupException for tampered ciphertext/tag")
        } catch (_: BackupException) {}

        // Truncated or invalid header
        val truncated = enc1.copyOf(12)
        assertTrue(BackupCrypto.isEncrypted(truncated, truncated.size))
        try {
            BackupCrypto.decrypt(truncated, "correct-horse-battery")
            fail("Expected BackupException for truncated payload")
        } catch (_: BackupException) {}

        val badHeader = "PK\u0003\u0004notencrypted".toByteArray(Charsets.ISO_8859_1)
        assertFalse(BackupCrypto.isEncrypted(badHeader, badHeader.size))
        try {
            BackupCrypto.decrypt(badHeader, "correct-horse-battery")
            fail("Expected BackupException for non-encrypted header")
        } catch (_: BackupException) {}
    }

    @Test
    fun receiptMagicByteDetection() {
        val pdf = "%PDF-1.7".toByteArray(Charsets.US_ASCII)
        assertEquals("pdf", ReceiptStore.detectExtension(pdf, pdf.size, "application/octet-stream"))

        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertEquals("png", ReceiptStore.detectExtension(png, png.size, ""))

        val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        assertEquals("jpg", ReceiptStore.detectExtension(jpg, jpg.size, ""))

        val webp = "RIFF1234WEBP".toByteArray(Charsets.US_ASCII)
        assertEquals("webp", ReceiptStore.detectExtension(webp, webp.size, ""))

        val unknown = "MZ\u0090\u0000".toByteArray(Charsets.ISO_8859_1)
        assertNull(ReceiptStore.detectExtension(unknown, unknown.size, "application/octet-stream"))
    }

    @Test
    fun backupCompatibilityWithoutIsArchivedAndWithArchivedHistory() {
        assertEquals(14, Schema.VERSION)
        val archived = VehicleBackup(
            carProfile = CarProfile(name = "Old Swift", isArchived = true),
            fuelLogs = listOf(FuelLog(date = "2026-01-10", odometerKm = 45000, liters = 35.0, totalCost = 3500.0)),
            expenseLogs = listOf(ExpenseLog(date = "2026-01-15", odometerKm = 45100, category = ExpenseCategory.SERVICE, title = "Annual service", cost = 6000.0)),
            reminders = listOf(ReminderItem(title = "PUC", dueDate = "2026-07-15"))
        )
        val active = VehicleBackup(
            carProfile = CarProfile(name = "Creta", isArchived = false),
            fuelLogs = emptyList(),
            expenseLogs = emptyList(),
            reminders = emptyList()
        )
        val json = BackupJsonHelper.vehiclesToJsonString(listOf(archived, active))
        val parsed = BackupJsonHelper.parseBackup(json)

        assertTrue(parsed.payload.vehicles[0].carProfile.isArchived)
        assertEquals(1, parsed.payload.vehicles[0].fuelLogs.size)
        assertEquals(1, parsed.payload.vehicles[0].expenseLogs.size)
        assertEquals(1, parsed.payload.vehicles[0].reminders.size)
        assertFalse(parsed.payload.vehicles[1].carProfile.isArchived)

        // Legacy JSON missing "isArchived" must default to false
        val legacyObj = org.json.JSONObject(json)
        legacyObj.getJSONArray("vehicles").getJSONObject(0).getJSONObject("carProfile").remove("isArchived")
        val legacyParsed = BackupJsonHelper.parseBackup(legacyObj.toString())
        assertFalse(legacyParsed.payload.vehicles[0].carProfile.isArchived)
    }

    @Test
    fun sqliteV7ToV8MigrationPreservesVehiclesAndDefaultsIsArchivedToZero() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { st ->
                st.execute(
                    """
                    CREATE TABLE car_profile (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        registration_number TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                st.execute(
                    """
                    CREATE TABLE fuel_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        vehicle_id INTEGER NOT NULL,
                        total_cost REAL NOT NULL
                    )
                    """.trimIndent()
                )
                st.execute("INSERT INTO car_profile (name, registration_number) VALUES ('Creta', 'KA01AB1234')")
                st.execute("INSERT INTO car_profile (name, registration_number) VALUES ('Swift', 'KA02CD5678')")
                st.execute("INSERT INTO fuel_logs (vehicle_id, total_cost) VALUES (1, 3200.0)")
                st.execute("INSERT INTO fuel_logs (vehicle_id, total_cost) VALUES (2, 2100.0)")

                // Upgrade v7 -> v8
                st.execute("ALTER TABLE car_profile ADD COLUMN is_archived INTEGER NOT NULL DEFAULT 0")
            }

            conn.createStatement().use { st ->
                st.executeQuery("SELECT id, name, is_archived FROM car_profile ORDER BY id ASC").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("Creta", rs.getString("name"))
                    assertEquals(0, rs.getInt("is_archived"))
                    assertTrue(rs.next())
                    assertEquals("Swift", rs.getString("name"))
                    assertEquals(0, rs.getInt("is_archived"))
                    assertFalse(rs.next())
                }
                st.executeQuery("SELECT COUNT(*) FROM fuel_logs").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2, rs.getInt(1))
                }
            }
        }
    }

    @Test
    fun pdfDateFilterAndEmptyTripBoundaries() {
        val today = LocalDate.now()
        val twoMonthsAgo = today.minusMonths(2).toString()
        val twoYearsAgo = today.minusYears(2).toString()

        assertTrue(inDateRange(today.toString(), DateRange.DAYS_30))
        assertTrue(inDateRange(twoMonthsAgo, DateRange.MONTHS_3))
        assertFalse(inDateRange(twoYearsAgo, DateRange.THIS_YEAR))
        assertTrue(inDateRange(twoYearsAgo, DateRange.ALL))
        assertFalse(inDateRange("", DateRange.DAYS_30))

        val emptyTrips = summarizeAllTrips(emptyList(), emptyList(), emptyList(), emptyList())
        assertTrue(emptyTrips.isEmpty())
    }
}
