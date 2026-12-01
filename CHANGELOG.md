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

# Changelog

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
