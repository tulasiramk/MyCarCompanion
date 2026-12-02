# Changelog

## 1.7.1 (decluttered UX)

No schema change. Home is now short: identity, one spend card (with View stats), Needs attention (3 rows), ongoing trip, Recent activity (3 rows) and the More insights row. The Add Fuel / Add Expense text-button strip is removed (the + button covers it), as are the duplicate stat tiles, Cost Summary card and Fuel / Trip summary cards. Spending, Fuel and Ownership moved to a Stats screen (View stats). Fuel stats show 3 headline numbers and one switchable chart. Ownership collapses Loan, Sell-today and Insurance. Costs now has one search row with a filter button (type, period and category filters inside).

## 1.7.0 (versionCode 15)

Same application ID (`com.carcoststats.app`); database schema remains version 13 (non-destructive, 100% compatible with v1.6.x and all v1–v3 backups).

- **Adaptive layout system**: added `AdaptiveWidthClass` (`COMPACT`, `MEDIUM`, `EXPANDED`) and `AdaptiveTwoColumn` grids across Home, Fuel, Universal Add, and wide-screen layouts (up to 1160dp max content width on tablets).
- **Home – Vehicle Command Centre**: added Vehicle Identity Card, 7-action Quick Actions strip, centralized Cost Summary (`Running Cost`, `Net Ownership Cost`, `TCO`, and `/km` metrics), Fuel & Trip Summary cards, and unified Recent Activity feed. Aligned Home spend calculations with `reportableExpenses()` so FASTag wallet top-ups and recoveries are never double-counted.
- **Costs**: added Transaction Type filter chips (`All`, `Actual Expenses`, `Wallet Transfers`, `Income / Recoveries`) and explicit actual vs. transfer vs. income totals.
- **Fuel**: added Fuel cost/km and Distance KPIs in the Fuel dashboard header plus an integrated **Analytics** tab with `MonthlyFuelChart`, `FuelPriceChart`, `VehicleFuelComparison`, and `FuelInsightsCard`.
- **Care & Garage**: added 3-column KPI dashboards on Maintenance and Reminders, ownership status badges, and a chronological **Vehicle Timeline** in Garage.
- **Universal Add & Entry Components**: added **Scan Receipt** to `UniversalAddSheet`, adaptive 2-column grid on tablets, and reusable `EntryFormComponents` with duplicate-submit protection and 48dp accessible touch targets.

## 1.6.2 (versionCode 14)

Same application ID (`com.carcoststats.app`); database schema remains version 13. UX-focused update over v1.6.1; no database migration.

- **Adaptive navigation**: phones retain a five-destination bottom bar; layouts at 640dp and wider use a labelled navigation rail. The Add action moves into the rail on expanded layouts to avoid duplicate floating buttons.
- **Clearer Costs navigation**: the Costs destination now uses a receipt icon instead of the generic tools/build icon.
- **Adaptive premium palette**: refined navy/slate light surfaces with teal secondary and restrained gold accent; dark surfaces use deep navy with warm gold primary and teal secondary. Existing System / Light / Dark theme preference remains supported.
- **Data and feature preservation**: all existing specialist screens, entry forms, repositories, calculations, backup formats and database tables are retained.

## 1.6.1 (versionCode 13)

Same application ID (`com.carcoststats.app`); versionCode 13 / versionName 1.6.1. No database schema change (schema remains version 13). This is designed as a compatibility-preserving update over v1.6.0, subject to signing-key verification.

- **Universal Add**: the floating add action is available from every main tab and opens one searchable sheet for Fuel / Charge, Cost / Expense, Trip, Maintenance / Service, Reminder and Vehicle Document. Each choice routes to the existing specialist form; existing domain-specific storage is retained.
- **FASTag reporting correction**: FASTag wallet top-ups are kept in transaction history but excluded from expense totals and monthly / yearly expense trends. Actual toll deductions remain reportable and continue through the central cost calculator.
- **Cost entry usability**: wallet transfers remain visible in the Costs history, while the visible filtered expense total excludes those transfers to avoid presenting a wallet movement as a vehicle expense.
- **Regression tests**: added tests for FASTag wallet-transfer filtering and for preserving legacy expense entries without catalogue IDs.

## 1.6.0 (versionCode 12)

Same application ID and signing identity: installs over 1.5.2 and keeps your data. Database version 8 -> 9
(additive: two optional columns on trips).

- **Carpool earnings (optional)**: a trip can record what riders paid you and how many there were. The trip
  shows your net cost, net cost per km and how much of the trip carpooling covered; trip history and the PDF
  report include the totals. Trips without carpooling look and behave exactly as before. Backups carry the
  new fields (older backups restore fine).
- **Minimalist Home**: one calm hero card (spend, change vs previous period, a thin budget line, odometer,
  cost per day). Budget details, fuel insights and the setup checklist sit behind one "More insights" row.
  The period change is red when spending went up and green when it went down.
- **Cleaner look**: cards no longer have outlines; titles use a lighter weight; stat tiles are borderless.
- **Quick add**: the "+" button now opens a short sheet (Fuel, Expense, Trip) instead of fanning out.
- **Units**: choose how mileage is shown (km/L, L/100 km, mpg US or UK) and the digit grouping (Indian or
  international) in Settings > App Appearance. Stored data is unchanged; distances are still in km and fuel in litres.
- **Fuel**: best / worst mileage line, a next fill-up forecast (date and rough cost, from your recent
  fill-ups), and one-tap recent-station chips that also fill in the last price paid there.
- **Fuel type and electric cars**: each vehicle can be Petrol, Diesel, Hybrid, CNG or Electric (Garage > vehicle). Wording and units follow it: "Charge", kWh and km/kWh for electric; kg and km/kg for CNG. Existing vehicles stay Petrol. Backups carry the fuel type.
- **Widget with real data**: the home-screen widget now shows the top lines of your car summary (spend, next service, what needs attention) above Add fuel / Add expense, and refreshes when you leave the app and every 30 minutes. If the summary can't be read, the buttons still work. Remove and re-add the widget once if it keeps the old small size.
- **Tyres, battery and fines**: new reminder types Battery and Fine / Challan, plus one-tap quick starts (tyre rotation every 10,000 km, tyre pressure monthly, battery check every 6 months, pay a fine within 30 days). They repeat automatically once marked done.
- **Service cost benchmark**: an expense that is 15% or more above or below your usual for the same kind of job shows "30% above your usual Rs 2,000" (needs 3 earlier entries; only your own history is used).
- **Pre-trip checklist**: a quick tick-list when creating a trip (electric cars get battery and cable items instead of fuel and oil).
- **Swipe to delete**: swipe a fuel or expense row left; it asks for the usual confirmation, so a stray swipe never deletes anything.
- **Backups**: each vehicle's monthly budget is now saved in backups and restored onto the right vehicle.
- **Tests**: new tests for carpool maths, the fuel forecast, station helpers and unit conversion;
  the schema-version assertion is now 9.

## 1.5.2

Same application ID and signing identity: installs over 1.5.1 and keeps your data. No database changes.

- **Navigation**: tabs are now Home / Fuel / Costs / Care / Garage. The top bar shows the active vehicle (name and plate) with a gear icon for Settings; the vehicle switcher appears when you have more than one vehicle.
- **Home**: the car header, period picker and hero card are merged into one card with a "vs previous period" change. The three quick-add buttons are replaced by one speed-dial "+" button (Fuel, Expense, Trip). The third tile shows **True cost / km** (running cost plus depreciation) when a resale value is set.
- **Needs attention**: one list that combines reminders, service due, document expiries and the insurance renewal. Tapping a row opens the right screen. The Android Auto car screen's first row now shows the same count.
- **Settings screen**: appearance, backup and data, app lock, PDF/CSV export, archived vehicles and the danger zone moved out of Garage. Garage now starts with an at-a-glance summary of the vehicle.
- **Monthly budget**: optional per-vehicle budget with a progress bar, amount left and a rough month-end estimate (stored on the phone, not in backups).
- **Fuel insights**: notes when mileage or fuel price moves noticeably against your recent average.
- **Complete your garage**: a dismissible checklist for purchase cost, insurance date, first fill-up, documents, reminders/service and backup.
- **Trip mode**: the ongoing trip is shown on Home, with a switch to file new fuel and expense entries under it automatically.
- **Lists**: Fuel and Expenses are grouped by month with each month's total; empty screens have an "Add first..." button.
- **PDF report**: now also includes service history, document list (no document numbers) and the depreciation estimate.
- **Tests**: repaired `V151FeaturesTest` (it did not compile: missing constructor arguments, mangled string quotes, renamed date-range values, raw control characters), so `testDebugUnitTest` can run again.

## 1.5.1

- **Navigation & Layout**: Unified Scaffold FAB handling in `MainActivity`, preserved sub-tab selection (`rememberSaveable`), removed the duplicate vehicle switcher in `Garage`, and updated stale `"Car & Backup"` / `"All Maintenance"` labels.
- **Receipts & OCR**: Added magic-byte format detection and a 25 MB size cap for receipt imports, `2200px` OCR scaling with OOM fallback, and direct **Receipt** viewing buttons on Fuel and Expense cards.
- **Dashboard & Charts**: Added `+ Fuel`, `+ Expense`, and `+ Trip` quick actions, clickable `Coming up` reminders and backup warnings, short month/year labels with gridlines on charts, and `StatTile` overflow protection.
- **Forms & Garage**: Upgraded Fuel, Expense, and Reminder forms to keyboard-aware `ModalBottomSheet`s, added immediate save toasts, separated `Clear All Logs` into a **Danger Zone**, and added non-destructive **Vehicle Archiving** (DB v8).
- **Backup & Reports**: Added optional AES-256-GCM passphrase encryption for backups (backwards-compatible with v1–v3) and date-range filtered PDF reports with category/monthly charts and trip summaries.

## 1.5.0 (versionCode 9)

Application ID `com.carcoststats.app` and the signing identity are unchanged, so this installs over 1.4.1
and keeps your data.

### Added
- **Maintenance**: service history, per-vehicle intervals (by km and/or months), custom categories,
  next-service prediction, overdue/upcoming notifications. A service cost is filed as a normal expense.
- **Trips**: group fuel and expense entries (toll, parking, food, accommodation, other) into trips; cost per
  km and per day, breakdown, comparison between trips and yearly history. New expense categories: Food,
  Accommodation.
- **Fuel analytics**: cost per km, average monthly spend, monthly spend chart, price-per-litre trend,
  vehicle-vs-vehicle comparison; fill-ups without an odometer reading are left out of mileage instead of
  producing nonsense.
- **Document locker**: RC, insurance, PUC, driving licence, invoices and other documents (PDF/image) in
  private app storage, with expiry tracking and renewal notifications.
- **Receipt scanning**: on-device text recognition suggests name, date, total (and litres for fuel). Nothing
  is saved until you confirm.
- **Depreciation calculator**: estimated value, resale estimate, net ownership cost, value chart, editable
  assumptions. Estimates only, not a market valuation.
- **Backup format v3**: checksums, record counts, preview before restore, validation, replace-or-merge,
  safety copy before replacing, atomic (transactional) restore. v1/v2 backups still restore.
- **UI**: vehicle switcher in the top bar, width-capped layouts for tablets, "Coming up" dashboard card.
- **Android Auto**: summary screen limited to the car's row limit; real host allowlist.

### Changed
- "Clear All Logs" now asks for confirmation.
- Signing credentials are read only from environment variables; release builds fail if they are missing.
- Database schema version 5 -> 6 (additive: new tables only, no existing table or row is modified).

### Known limitations
- Android Auto: this app does not fit any category Google supports for Android Auto, so it cannot be
  distributed to Android Auto through Google Play. Sideloaded, it works with "Unknown sources" enabled in
  Android Auto's developer settings.
- Receipt text recognition reads Latin script only (English). PDFs are not read.
- Document files are kept out of Google cloud backup (included in phone-to-phone transfer and in the app's
  own backup).
