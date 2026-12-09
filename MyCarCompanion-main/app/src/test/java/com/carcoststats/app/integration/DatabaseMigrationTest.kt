package com.carcoststats.app.integration

import com.carcoststats.app.data.db.Schema
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/**
 * Runs the real v6 SQL against a real SQLite engine, starting from the exact v5 tables
 * (copied from the v5 onCreate) with user data in them.
 */
class DatabaseMigrationTest {
    private lateinit var conn: Connection

    private val v5Tables = listOf(
        """
CREATE TABLE car_profile (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                registration_number TEXT NOT NULL,
                purchase_date TEXT NOT NULL,
                ex_showroom_price REAL NOT NULL,
                registration_and_tax REAL NOT NULL,
                initial_insurance REAL NOT NULL,
                accessories_cost REAL NOT NULL,
                initial_odometer_km INTEGER NOT NULL,
                currency_symbol TEXT NOT NULL,
                down_payment REAL NOT NULL DEFAULT 0,
                loan_principal REAL NOT NULL DEFAULT 0,
                annual_interest_rate REAL NOT NULL DEFAULT 0,
                monthly_emi REAL NOT NULL DEFAULT 0,
                emi_months_total INTEGER NOT NULL DEFAULT 0,
                emi_months_paid INTEGER NOT NULL DEFAULT 0,
                estimated_resale_value REAL NOT NULL DEFAULT 0,
                insurance_provider TEXT NOT NULL DEFAULT '',
                insurance_term_value INTEGER NOT NULL DEFAULT 1,
                insurance_term_unit TEXT NOT NULL DEFAULT 'YEARS',
                insurance_last_date TEXT NOT NULL DEFAULT '',
                insurance_next_due_date TEXT NOT NULL DEFAULT '',
                insurance_premium REAL NOT NULL DEFAULT 0
            )
        """.trimIndent(),
        """
CREATE TABLE fuel_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                date TEXT NOT NULL,
                odometer_km INTEGER NOT NULL,
                liters REAL NOT NULL,
                total_cost REAL NOT NULL,
                is_full_tank INTEGER NOT NULL,
                station TEXT NOT NULL,
                notes TEXT NOT NULL,
                receipt_uri TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent(),
        """
CREATE TABLE expense_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                date TEXT NOT NULL,
                odometer_km INTEGER NOT NULL,
                category TEXT NOT NULL,
                title TEXT NOT NULL,
                cost REAL NOT NULL,
                vendor TEXT NOT NULL,
                notes TEXT NOT NULL,
                receipt_uri TEXT NOT NULL DEFAULT ''
            )
        """.trimIndent(),
        """
CREATE TABLE reminders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL DEFAULT 1,
                title TEXT NOT NULL,
                type TEXT NOT NULL,
                due_date TEXT NOT NULL,
                due_odometer_km INTEGER NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                repeat_every_km INTEGER NOT NULL DEFAULT 0,
                repeat_every_months INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent()
    )

    @Before fun setUp() {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st -> v5Tables.forEach { st.execute(it) } }
        conn.createStatement().use { st ->
            st.execute("""INSERT INTO car_profile (name, registration_number, purchase_date, ex_showroom_price, registration_and_tax,
                initial_insurance, accessories_cost, initial_odometer_km, currency_symbol) VALUES ('Creta','KL01AB1234','2024-01-01',1000000,100000,30000,0,100,'?')""")
            st.execute("INSERT INTO fuel_logs (vehicle_id,date,odometer_km,liters,total_cost,is_full_tank,station,notes) VALUES (1,'2026-01-01',1000,30,3000,1,'HP','')")
            st.execute("INSERT INTO expense_logs (vehicle_id,date,odometer_km,category,title,cost,vendor,notes) VALUES (1,'2026-01-02',1010,'SERVICE','Service',4500,'Dealer','')")
            st.execute("INSERT INTO reminders (vehicle_id,title,type,due_date) VALUES (1,'Insurance','INSURANCE','2027-01-01')")
        }
    }

    @After fun tearDown() { conn.close() }

    private fun runV6() = conn.createStatement().use { st -> Schema.v6Statements().forEach { st.execute(it) } }

    private fun count(sql: String): Int = conn.createStatement().use { st ->
        st.executeQuery(sql).use { rs -> rs.next(); rs.getInt(1) }
    }

    @Test fun existingDataSurvivesTheMigration() {
        runV6()
        assertEquals(1, count("SELECT COUNT(*) FROM car_profile"))
        assertEquals(1, count("SELECT COUNT(*) FROM fuel_logs"))
        assertEquals(1, count("SELECT COUNT(*) FROM expense_logs"))
        assertEquals(1, count("SELECT COUNT(*) FROM reminders"))
        assertEquals(4500, count("SELECT CAST(cost AS INTEGER) FROM expense_logs"))
    }

    @Test fun newTablesExistAndBuiltInCategoriesAreSeeded() {
        runV6()
        assertEquals(Schema.BUILT_IN_CATEGORIES.size, count("SELECT COUNT(*) FROM maintenance_category WHERE key <> ''"))
        assertEquals(1, count("SELECT COUNT(*) FROM maintenance_category WHERE key = 'OIL_CHANGE' AND default_interval_km = 10000"))
        assertEquals(0, count("SELECT COUNT(*) FROM maintenance_record"))
        assertEquals(0, count("SELECT COUNT(*) FROM maintenance_interval"))
    }

    @Test fun runningTheMigrationTwiceIsHarmless() {
        runV6()
        runV6()   // e.g. onCreate followed by a later onUpgrade
        assertEquals(Schema.BUILT_IN_CATEGORIES.size, count("SELECT COUNT(*) FROM maintenance_category"))
        assertEquals(1, count("SELECT COUNT(*) FROM expense_logs"))
    }

    @Test fun userDataInNewTablesIsNotTouchedByARerun() {
        runV6()
        conn.createStatement().use { st ->
            st.execute("INSERT INTO maintenance_category (key,name,default_interval_km,default_interval_months) VALUES ('','Wheel alignment',10000,0)")
            st.execute("INSERT INTO maintenance_record (vehicle_id,category_id,date,odometer_km) VALUES (1,1,'2026-02-01',1500)")
        }
        runV6()
        assertEquals(1, count("SELECT COUNT(*) FROM maintenance_record"))
        assertEquals(1, count("SELECT COUNT(*) FROM maintenance_category WHERE name = 'Wheel alignment'"))
    }

    @Test fun builtInKeysAreUniqueButCustomNamesMayRepeat() {
        runV6()
        conn.createStatement().use { st ->
            st.execute("INSERT INTO maintenance_category (key,name) VALUES ('','Custom A')")
            st.execute("INSERT INTO maintenance_category (key,name) VALUES ('','Custom A')")
        }
        assertEquals(2, count("SELECT COUNT(*) FROM maintenance_category WHERE name = 'Custom A'"))
        var rejected = false
        try {
            conn.createStatement().use { it.execute("INSERT INTO maintenance_category (key,name) VALUES ('OIL_CHANGE','Dup')") }
        } catch (e: java.sql.SQLException) { rejected = true }
        assertTrue(rejected)
    }

    @Test fun replaceWipeKeepsBuiltInsAndRemovesCustom() {
        runV6()
        conn.createStatement().use { st ->
            st.execute("INSERT INTO maintenance_category (key,name) VALUES ('','Custom')")
            st.execute("DELETE FROM maintenance_category WHERE key = ''")
        }
        assertEquals(Schema.BUILT_IN_CATEGORIES.size, count("SELECT COUNT(*) FROM maintenance_category"))
    }

    @Test fun intervalOverrideReplacesInPlace() {
        runV6()
        conn.createStatement().use { st ->
            st.execute("INSERT OR REPLACE INTO maintenance_interval VALUES (1,1,5000,6)")
            st.execute("INSERT OR REPLACE INTO maintenance_interval VALUES (1,1,7000,9)")
        }
        assertEquals(1, count("SELECT COUNT(*) FROM maintenance_interval"))
        assertEquals(7000, count("SELECT interval_km FROM maintenance_interval WHERE vehicle_id=1 AND category_id=1"))
    }
    @Test fun tripTablesExistAndStartEmpty() {
        runV6()
        assertEquals(0, count("SELECT COUNT(*) FROM trip"))
        assertEquals(0, count("SELECT COUNT(*) FROM trip_link"))
    }

    @Test fun anEntryCanBelongToOnlyOneTrip() {
        runV6()
        conn.createStatement().use { st ->
            st.execute("INSERT INTO trip (vehicle_id,name,start_date) VALUES (1,'A','2026-01-01')")
            st.execute("INSERT INTO trip (vehicle_id,name,start_date) VALUES (1,'B','2026-02-01')")
            st.execute("INSERT INTO trip_link VALUES ('EXPENSE',1,1)")
            // INSERT OR IGNORE keeps the first trip (merge restore); REPLACE moves the entry (user links it again)
            st.execute("INSERT OR IGNORE INTO trip_link VALUES ('EXPENSE',1,2)")
        }
        assertEquals(1, count("SELECT trip_id FROM trip_link WHERE item_type='EXPENSE' AND item_id=1"))
        conn.createStatement().use { it.execute("INSERT OR REPLACE INTO trip_link VALUES ('EXPENSE',1,2)") }
        assertEquals(2, count("SELECT trip_id FROM trip_link WHERE item_type='EXPENSE' AND item_id=1"))
        // same numeric id in the other table is a different entry
        conn.createStatement().use { it.execute("INSERT INTO trip_link VALUES ('FUEL',1,1)") }
        assertEquals(2, count("SELECT COUNT(*) FROM trip_link"))
    }

    @Test fun deletingATripLeavesItsEntriesInPlace() {
        runV6()
        conn.createStatement().use { st ->
            st.execute("INSERT INTO trip (vehicle_id,name,start_date) VALUES (1,'A','2026-01-01')")
            st.execute("INSERT INTO trip_link VALUES ('EXPENSE',1,1)")
            st.execute("DELETE FROM trip_link WHERE trip_id = 1")
            st.execute("DELETE FROM trip WHERE id = 1")
        }
        assertEquals(1, count("SELECT COUNT(*) FROM expense_logs"))
        assertEquals(0, count("SELECT COUNT(*) FROM trip_link"))
    }
    @Test fun documentTableExistsAndKeepsEverything() {
        runV6()
        conn.createStatement().use { st ->
            st.execute("INSERT INTO vehicle_document (vehicle_id,type,title,expiry_date,file_path) VALUES (0,'DRIVING_LICENCE','Licence','2030-01-01','documents/a.pdf')")
            st.execute("INSERT INTO vehicle_document (vehicle_id,type,title) VALUES (1,'REGISTRATION','RC')")
        }
        runV6()   // a re-run must not touch stored documents
        assertEquals(2, count("SELECT COUNT(*) FROM vehicle_document"))
        assertEquals(30, count("SELECT remind_days FROM vehicle_document WHERE title='RC'"))      // default window
        assertEquals(1, count("SELECT COUNT(*) FROM vehicle_document WHERE vehicle_id = 0"))     // general document
        assertEquals(1, count("SELECT COUNT(*) FROM car_profile"))
    }
    @Test fun depreciationSettingsAreOnePerVehicleAndStartEmpty() {
        runV6()
        assertEquals(0, count("SELECT COUNT(*) FROM depreciation_settings"))
        conn.createStatement().use { st ->
            st.execute("INSERT OR REPLACE INTO depreciation_settings (vehicle_id, annual_percent) VALUES (1, 12)")
            st.execute("INSERT OR REPLACE INTO depreciation_settings (vehicle_id, annual_percent) VALUES (1, 8)")
        }
        assertEquals(1, count("SELECT COUNT(*) FROM depreciation_settings"))
        assertEquals(8, count("SELECT CAST(annual_percent AS INTEGER) FROM depreciation_settings WHERE vehicle_id = 1"))
        assertEquals(15, count("SELECT CAST(first_year_percent AS INTEGER) FROM depreciation_settings WHERE vehicle_id = 1"))   // default kept
        runV6()   // a re-run leaves saved assumptions alone
        assertEquals(8, count("SELECT CAST(annual_percent AS INTEGER) FROM depreciation_settings WHERE vehicle_id = 1"))
    }

    private fun addColumnIfMissing(table: String, column: String, definition: String) {
        var exists = false
        conn.createStatement().use { st ->
            st.executeQuery("PRAGMA table_info($table)").use { rs ->
                while (rs.next()) {
                    if (rs.getString("name") == column) exists = true
                }
            }
            if (!exists) {
                st.execute("ALTER TABLE $table ADD COLUMN $column $definition")
            }
        }
    }

    @Test fun v7ThroughV9ColumnsCanBeAddedIdempotentlyWithoutDataLoss() {
        // Simulate an older v6 trip table before carpool columns existed
        conn.createStatement().use { st ->
            st.execute(
                "CREATE TABLE trip (id INTEGER PRIMARY KEY AUTOINCREMENT, vehicle_id INTEGER NOT NULL, " +
                    "name TEXT NOT NULL, start_date TEXT NOT NULL, end_date TEXT NOT NULL DEFAULT '', " +
                    "start_odometer_km INTEGER NOT NULL DEFAULT 0, end_odometer_km INTEGER NOT NULL DEFAULT 0, " +
                    "notes TEXT NOT NULL DEFAULT '')"
            )
            st.execute("INSERT INTO trip (vehicle_id,name,start_date) VALUES (1,'Coastal','2026-03-01')")
        }
        runV6()

        // Run v7-v9 column migrations twice to verify idempotency
        repeat(2) {
            addColumnIfMissing("expense_logs", "insurance_claim", "REAL NOT NULL DEFAULT 0")
            addColumnIfMissing("car_profile", "is_archived", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing("car_profile", "fuel_type", "TEXT NOT NULL DEFAULT 'PETROL'")
            addColumnIfMissing("trip", "carpool_income", "REAL NOT NULL DEFAULT 0")
            addColumnIfMissing("trip", "carpool_riders", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing("expense_logs", "catalogue_item_id", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing("expense_logs", "catalogue_main_category", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing("expense_logs", "catalogue_subcategory", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing("expense_logs", "accounting_class", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing("expense_logs", "transaction_purpose", "TEXT NOT NULL DEFAULT ''")
        }
        assertEquals(1, count("SELECT COUNT(*) FROM car_profile WHERE fuel_type = 'PETROL' AND is_archived = 0"))
        assertEquals(1, count("SELECT COUNT(*) FROM expense_logs WHERE insurance_claim = 0"))
        assertEquals(1, count("SELECT COUNT(*) FROM trip WHERE name = 'Coastal' AND carpool_income = 0 AND carpool_riders = 0"))
    }

    @Test fun v11ExpenseMigrationPreservesIdAndFields() {
        runV6()
        addColumnIfMissing("expense_logs", "insurance_claim", "REAL NOT NULL DEFAULT 0")
        addColumnIfMissing("expense_logs", "catalogue_item_id", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing("expense_logs", "catalogue_main_category", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing("expense_logs", "catalogue_subcategory", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing("expense_logs", "accounting_class", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing("expense_logs", "transaction_purpose", "TEXT NOT NULL DEFAULT ''")

        conn.createStatement().use { st ->
            st.execute(
                "UPDATE expense_logs SET catalogue_item_id='periodic_service', " +
                    "catalogue_main_category='Maintenance & Servicing', " +
                    "catalogue_subcategory='Preventive Maintenance & Periodic Service', " +
                    "accounting_class='RUNNING_COST' WHERE id = 1"
            )
        }
        assertEquals(1, count("SELECT COUNT(*) FROM expense_logs"))
        assertEquals(4500, count("SELECT CAST(cost AS INTEGER) FROM expense_logs WHERE id = 1"))
        assertEquals(1, count("SELECT COUNT(*) FROM expense_logs WHERE id = 1 AND catalogue_item_id = 'periodic_service'"))
    }

    @Test fun v17EvColumnsCanBeAddedIdempotentlyWithoutDataLoss() {
        runV6()
        repeat(2) {
            addColumnIfMissing("fuel_logs", "kwh_unit", "INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing("fuel_logs", "charger_type", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing("fuel_logs", "battery_start", "INTEGER NOT NULL DEFAULT -1")
            addColumnIfMissing("fuel_logs", "battery_end", "INTEGER NOT NULL DEFAULT -1")
        }
        assertEquals(1, count("SELECT COUNT(*) FROM fuel_logs WHERE kwh_unit = 0 AND charger_type = '' AND battery_start = -1 AND battery_end = -1"))
        conn.createStatement().use { st ->
            st.execute(
                "INSERT INTO fuel_logs (vehicle_id,date,odometer_km,liters,total_cost,is_full_tank,station,notes,kwh_unit,charger_type,battery_start,battery_end) " +
                    "VALUES (1,'2026-04-01',2000,42.5,680,1,'Home AC','',1,'HOME_AC',20,100)"
            )
        }
        assertEquals(1, count("SELECT COUNT(*) FROM fuel_logs WHERE kwh_unit = 1 AND charger_type = 'HOME_AC' AND battery_start = 20 AND battery_end = 100"))
    }
}
