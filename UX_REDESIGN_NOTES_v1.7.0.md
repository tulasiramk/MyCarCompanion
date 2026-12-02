# My Car Companion UX Redesign & Architecture — v1.7.0

## 1. Preservation & Compatibility Baseline
- **Application ID**: `com.carcoststats.app` (unchanged)
- **Version**: `versionCode = 15`, `versionName = "1.7.0"`
- **Database Schema**: `Schema.VERSION = 13` (unchanged — zero destructive migrations; all existing tables, indexes, and records remain intact)
- **Backups & Security**: Full compatibility with Backup Format v1–v3, AES-256-GCM encrypted backups, `AppLock` biometric authentication, ML Kit receipt OCR, Android Auto (`CarCompanionCarAppService`), and `QuickAddWidgetProvider`.
- **Signing Identity**: Preserved environment-variable signing (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`); no private keys or passwords bundled.

## 2. Dependency Map (Phase 0 Audit)
- **Entry / Shell**: `MainActivity.kt` -> `CarCostViewModel` (`AndroidViewModel`) -> `CarCostRepository` -> `CarCostDatabaseHelper`
- **Central Accounting**: `VehicleCostCalculator` + `TransactionPolicy` + `CostCatalogue` + `Depreciation`
- **Screens**:
  - Home (`DashboardScreen.kt` + `HomeCards.kt`)
  - Costs (`ExpensesScreen.kt` + `CostCataloguePicker.kt` + `TripsScreen.kt`)
  - Fuel (`FuelScreen.kt` + `FuelCharts.kt`)
  - Care (`MaintenanceScreen.kt` + `RemindersScreen.kt`)
  - Garage (`VehicleScreen.kt` + `DocumentsScreen.kt` + `DepreciationScreen.kt`)
  - Universal Add (`UniversalAddSheet.kt` + `EntryFormComponents.kt`)
  - Settings (`SettingsScreen.kt`)

## 3. Accounting Consistency Verification
- Fixed `DashboardScreen.kt` (`periodExpenses`, `previousTotal`, `spentMonth`) to use `reportableExpenses()` and exclude `isIncomeOrRecovery()`, matching `CarCostRepository`, `ExpensesScreen`, and `VehicleCostCalculator`.
- FASTag wallet top-ups (`TransactionType.WALLET_TRANSFER`) remain visible in Costs history and under the new **Wallet Transfers** filter chip, while excluded from expense totals.
- Carpooling and recovery income remain recorded as income/recovery and offset `Net Ownership Cost` in `VehicleCostCalculator` without altering `TCO`.

## 4. Adaptive & Screen Redesign Highlights
- **AdaptiveLayout (`ui/theme/AdaptiveLayout.kt`)**: `AdaptiveWidthClass` (`COMPACT < 600dp`, `MEDIUM 600..839dp`, `EXPANDED >= 840dp`), `LocalAdaptiveWidthClass`, and `AdaptiveTwoColumn` responsive grids.
- **Design System (`ui/theme/Components.kt`)**: Standardized `AppSpacing`, `SectionHeader`, `StatusBadge`, `MetricTile`, and `EmptyStateCard`.
- **Home**: Vehicle Identity Card, 7-action Quick Actions strip, Cost Summary (`Running Cost`, `Net Ownership Cost`, `TCO` + `/km`), Fuel & Trip Summary cards, and unified Recent Activity feed.
- **Costs**: Transaction Type filter chips (`All`, `Actual Expenses`, `Wallet Transfers`, `Income / Recoveries`) and itemized totals.
- **Fuel**: Fuel/km & Distance KPIs + integrated **Analytics** tab (`MonthlyFuelChart`, `FuelPriceChart`, `VehicleFuelComparison`, `FuelInsightsCard`).
- **Care & Garage**: 3-column KPI dashboards on Maintenance and Reminders, ownership status badge, and chronological **Vehicle Timeline**.
- **Universal Add**: Added **Scan Receipt** entry point, 2-column tablet grid, and `EntryFormComponents.kt` with duplicate-submit protection.
