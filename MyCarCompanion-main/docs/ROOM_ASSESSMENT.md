# Room Migration Assessment (Deferred)

This document assesses the cost, risk, and benefit of migrating `CarCostDatabaseHelper` (raw `SQLiteOpenHelper` + internal DAOs under `data/db/dao/`) to Jetpack Room in a future release.

## Cost
- **Dependencies & Build**: Requires adding `androidx.room:room-runtime`, `room-ktx`, and KSP (`com.google.devtools.ksp`) annotation processing to `app/build.gradle.kts`, increasing build times and APK size slightly.
- **Entities & TypeConverters**: All 11 tables (`car_profile`, `fuel_logs`, `expense_logs`, `reminders`, `maintenance_category`, `maintenance_interval`, `maintenance_record`, `trip`, `trip_link`, `vehicle_document`, `depreciation_settings`) would need `@Entity` annotations (or Room-specific entity mappers so `data/model/` stays pure Kotlin) plus `TypeConverter`s for enums (`FuelType`, `ExpenseCategory`, `ReminderType`, etc.).
- **Migration Parity**: All historical migrations (`v1 -> v17`, including `convertLegacyScenarios` and idempotent `addColumnIfMissing` self-healing) must be rewritten as Room `Migration` objects or a `SupportSQLiteOpenHelper.Callback` hook.

## Risk
- **Existing User Database Compatibility**: The current app relies on `onOpen` self-healing (`addColumnIfMissing`) and `onDowngrade = migrate(db)` so databases from slightly older or newer builds never crash on open. Room's strict `RoomDatabase` schema hash validation (`RoomMasterTable` / `validateMigration`) will throw `IllegalStateException` and crash on startup if any column type, nullability, or default value differs even slightly from an existing device's `car_cost_stats.db`.
- **JVM Unit Testing**: `DatabaseMigrationTest` currently runs directly against `org.xerial:sqlite-jdbc` in-memory on the JVM with zero Android framework dependencies. Room `MigrationTestHelper` requires Robolectric or AndroidX instrumented tests.

## Benefit
- **Compile-Time SQL Verification**: Room verifies queries, column names, and return types at compile time instead of relying on runtime `Cursor.getColumnIndex(...)`.
- **Reactive `Flow` Queries**: Room DAOs can emit `Flow<List<T>>` directly when tables change, reducing manual `repository.refresh()` calls.
- **Less Boilerplate**: Eliminates manual `ContentValues` and `Cursor` mapping across the 7 DAOs.

## Recommendation
Keep the current `SQLiteOpenHelper` + domain DAO split (`data/db/dao/`) for now. The domain DAO split already isolates SQLite mapping from business logic and preserves zero-risk compatibility with existing user databases and fast JVM migration tests. Revisit Room only if the app adds complex multi-table reactive queries or full-text search.
