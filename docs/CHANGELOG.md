# Changelog

## 1.9.5 (versionCode 20)

Same application ID. No database version change.

**Home**
- **Monthly budget moved into the hero card.** The separate budget card with its progress bar is gone. "This month" now reads *spent / budget* with the budget in faint text; tap it to set or change the budget. Without a budget it shows just the spend.
- **Hide amounts now covers all of Home**, not only the summary card: tiles, charts, insights and their TalkBack descriptions show dots while hidden. Exports, PDFs, notifications and the widget are never masked.

**Security**
- **Scheduled-backup passphrase is encrypted at rest** with an Android Keystore AES-256-GCM key (`PassphraseVault`, `AesGcmBox`). Existing plain-text passphrases are migrated automatically on first use. If the passphrase cannot be stored or read, nothing is written in plain text and no unencrypted backup is produced; the user is told to set it again.

**Fixes**
- Undo messages are localised (`UndoEvent` now carries string resources) and the bulk delete message uses plurals.
- **Bulk re-categorise can be undone** from the snackbar (it clears the catalogue item, so the original entries are restored).
- Remaining hardcoded English in the pre-trip button, cost catalogue and insurance-claim field moved to `strings.xml` (English + Hindi).
- Removed the unused "set a budget" nudge from the Home insights count; the insights toggle is hidden when it would be empty.

**Localisation**
- Translated the remaining 90 Hindi strings (`garage_*`, `costs_*`, `settings_*`). `StringResourceParityTest` now fails when any Hindi string that has English words in its source is left untranslated.
- Removed 8 strings left unused by the budget card removal.

**Trips**
- **Bulk "Link to trip" asks before moving.** If some selected expenses already belong to another trip, a confirmation explains that linking moves them (`countExpensesLinkedElsewhere`).

**Cleanup**
- Removed the unused `HeroBudgetLine` progress-bar composable.

**Tests**: `AesGcmBoxTest`, `AmountPrivacyTest`, `LinkedElsewhereTest`.

## 1.9.4 (versionCode 19)

Same application ID. No database version change.

**Housekeeping**
- Updated `README.md` for the 5-tab layout (`Home`, `Timeline`, `Fuel`, `Expenses`, `More`) and added Compose UI smoke tests for the sort menu and collapsible filters in `UiSmokeTest`.

**New features**
- **Bulk select on Expenses**: multi-select mode to delete (with undo), re-categorise, or link selected expenses to a trip.
- **Per-category monthly budgets**: set monthly targets per `ExpenseCategory` and see them in Settings (`computeCategoryBudgets`).
- **Separate reminder notification channels**: `service_reminders_urgent` (high importance) for overdue and today's items vs `service_reminders` for upcoming items.
- **Quick "hide amounts" toggle on Home**: eye icon on the Home summary card masks monetary totals (`maskAmount`).
- **Combined all-vehicles totals on Home**: when 2+ active vehicles exist, Home shows combined fuel, other costs, and total spend (`computeAllVehiclesTotals`).
- **Passphrase-protected scheduled backups**: optional AES-256 passphrase setting for `BackupWorker` auto-backups.
- New test: `Step8FeaturesTest`.

**Localisation clean-up**
- **Moved hardcoded English strings to `strings.xml`** (English + Hindi) across `PdfExporter.kt` (via a non-composable `PdfStringProvider`), `MaintenanceScreen.kt`, `VehicleScreen.kt`, `SettingsScreen.kt` / `SettingsSections.kt` and `AddEditExpenseDialog.kt`.
- **Completed Hindi `trips_*` translations** in `values-hi/strings.xml`.
- **Extended `StringResourceParityTest`** to enforce full English/Hindi key parity and verify all Hindi `trips_*` strings are translated.

**UX polish**
- **Undo snackbar on every swipe/delete path**: added `UndoEvent` support to `MaintenanceViewModel.deleteMaintenanceRecord`, `VehicleViewModel.deleteDocument` and `TripsViewModel.deleteTrip`, plus long-press Edit / Delete menus on `FuelLogCard` and `ExpenseLogCard`.
- **Richer empty states** (`EmptyStateView`): added icon + one-line explanation + primary action across Expenses, Fuel, Trips, Documents and Reminders.
- **Collapsible Settings sections**: split `SettingsScreen` into `SettingsSections.kt` (`General`, `Appearance`, `Depreciation defaults`, `Data & backup`, `Security`, `Android Auto`).
- **Last-used vehicle first**: `orderVehiclesLastUsedFirst()` puts the active and recently used vehicles at the top of the vehicle switcher.
- New test: `orderVehiclesLastUsedFirstPlacesActiveAndRecentFirst` in `ListSortTest`.

**Needs-attention view & filtered CSV export**
- **Unified Needs-attention screen** (`NeedsAttentionScreen` / `MoreDestination.ATTENTION`): groups reminders, maintenance due, document expiries and insurance renewals under Overdue, Due soon and Upcoming, reachable from the More hub's "View all" action.
- **Filtered CSV export on Expenses & Fuel** (`FilteredCsvExport`): exports only the currently visible entries (respecting search, date range, category and sort order), reusing `CsvImport.csvField` escaping and formula-defusing.
- New tests: `FilteredCsvExportTest` and `groupAttentionBySeverityOrdersUrgencyAndOmitsEmpty` in `AttentionLogicTest`.

**Navigation & More hub**
- **Needs attention on More hub**: `MoreHubScreen` now shows `attentionItems()` at the top; tapping an item opens the matching screen.
- **Origin-aware Back navigation**: `NavigationState` and `NavigationActions` track the origin stack so Back returns to where you came from (Home, Fuel/Expenses/Timeline via the bell or Settings icon, or More hub).
- **Hub order & MRU speed-dial**: More hub items are ordered by use (Reminders & Maintenance, Documents, Trips, Garage, Value, Settings), and the Home/Timeline `+` speed-dial puts the most recently used action first.
- New test: `NavigationActionsTest`.

**Sorting & Filtering**
- **Sort menu on Expenses, Fuel and Timeline** (`SortOrder`, `CostSortOrder`, `FuelSortOrder`): sort by newest, oldest, highest cost or lowest cost, plus **By category** on Expenses and **Price per litre** (or kWh/kg) on Fuel. Month headers only appear when sorted by date, and stay ordered under both newest-first and oldest-first.
- **Collapsible filters & top-bar search**: search collapses into a top-bar icon and date/category chips collapse into a Filters toggle so the first list entry stays visible on small phones; filter and sort choices persist across tab switches in each screen's ViewModel.
- **Expenses category chips**: replaced the category dropdown with horizontal chips sorted by total spend descending, showing entry counts.
- New tests: `ListSortTest` and `timelineSortAndMonthGrouping` in `TimelineAndBillTest`.

**Fixes**
- **Reminders are now ordered by urgency** (`sortRemindersByUrgency`): overdue, today, tomorrow, this week, near-odometer, then the rest; earliest date first within a stage. Reminders with only an odometer target no longer jump to the top because their date is blank.
- **Fuel list is ordered by date** (newest first, odometer only breaks ties on the same day), so month groups stay in order even with backdated or imported entries. Mileage calculation is unchanged.
- New test: `ReminderSortTest`.

**Localisation**
- Trips screens, the pre-trip checklist, the Today / Yesterday / Other date chips, the date-range filter chips (All time, 30 days, ...), the depreciation table labels and the cost catalogue empty state now come from `strings.xml`, with Hindi translations. Count-based text uses `<plurals>`.
- **Fixed spacing bug in many strings.** Android trims unquoted leading and trailing spaces, so strings such as "Next reminder: ", " or ", " (today)" and " • ongoing" lost their spaces and ran into the text next to them. They are now quoted, in English and Hindi.
- New test: `StringResourceParityTest` (placeholders match between English and Hindi, no Hindi-only keys, no unquoted edge spaces).

## 1.9.3 (versionCode 18)

Same application ID. No database version change (only new indexes are added, idempotently).

**Fixes**
- **Auto-backup now really runs after every change.** The debounced backup job was only queued when auto-backup was switched on; edits afterwards waited for the daily run. `AppEventBus.afterDataChange` now queues it.
- **CSV import rewritten** (`CsvImport`): one transaction (all or nothing, and much faster); invalid dates or numbers are skipped and counted instead of becoming 0; decimal commas and thousands separators are understood; quoted fields with line breaks are read correctly; export-only rows (SERVICE, DOCUMENT, TRIP) are ignored instead of becoming zero-cost expenses; rows that already exist (or repeat in the file) are skipped; the full-tank flag round-trips (new `FullTank` column, older files still import as full tanks). The result message lists what was skipped and why.
- **CSV export** no longer writes float noise or scientific notation, flattens line breaks in notes, and defuses spreadsheet formulas (`=`, `+`, `-`, `@`).
- **Spreadsheet paste** shares the same number parser, so "45,50" is 45.5 (it used to be read as 4550).
- **Repeating reminders**: marking a km-only reminder done when no odometer is known no longer leaves it with no date and no odometer target.
- **Two quick saves can no longer publish stale data**: refreshes are serialised (`Mutex`).
- **Orphan files**: receipt and locker files that no entry refers to are cleaned up by the 12-hourly worker (files younger than 3 days are always kept, which covers undo).

- **Cost/km now matches everywhere.** The Home fuel section showed two different figures (total fuel ÷ total odometer distance, and full-tank-span based). Both now use the span-based figure, with a short explanation under it. Total fuel spent still sums every fill-up.

- **No more "add your first vehicle" flash at launch.** The app showed the onboarding screen until the first database read finished. A new `isLoaded` state keeps an empty background on screen until the data is read, so existing users go straight to their dashboard.

**Android Auto**
- New troubleshooting switch in *Settings > Android Auto help*: **Allow any car host**. Some head units, Android Auto beta builds and test heads are signed differently from the built-in allow-list and get refused, so the app never shows. Off by default; debug builds always allow it. Reconnect the phone after changing it.
- The same card now shows whether Android Auto is detected (and its version) and has an **Open Android Auto** button; two more troubleshooting steps were added. A `<queries>` entry makes the detection work on Android 11+.
- The car screen's data collector is now guarded, so a database problem shows a message on the car display instead of closing the app. The car service also declares its own label and icon.

**New features**
- **"Fill-ups skipped" option on fuel entries.** Tick it when you forgot to log earlier fill-ups; mileage and cost/km are no longer measured across the gap (which used to give absurd figures such as 32 km/L). Stored in a new `missed_before` column (added automatically), included in backups and CSV (`MissedBefore` column).
- **Cost prompt after Mark done.** Marking a service reminder done from its notification now shows a follow-up notification; tapping it opens the add-expense form.
- **Data check card on Home.** Appears only when something looks wrong: unreadable or future dates, fill-ups with no odometer, odometer going backwards or jumping, zero quantities, and likely duplicates. Nothing is changed automatically.

**Backups and security**
- Backups are built into a temporary file and streamed (no more whole-archive byte arrays), checked, and only then written to your chosen file. A last-good copy stays in app storage.
- New backups use `MCCENC2` (PBKDF2 with 600,000 iterations). Older `MCCENC1` backups still open.
- Reminder notifications hide the vehicle name and title on the lock screen when App lock is on.
- New setting: **re-lock delay** (immediately / 30 s / 2 min / 5 min).

**Performance and storage**
- The schema self-heal runs once per process instead of on every database open, and the legacy-expense scan only runs on upgrade.
- Indexes on `fuel_logs` and `expense_logs` `(vehicle_id, date)` and on `reminders(vehicle_id)`.
- Phone photos attached as receipts are shrunk to 2200 px (JPEG) with their rotation baked in; attaching and photographing no longer block the screen.

**Other**
- Crash dialog, unlock prompt and receipt toasts moved to `strings.xml` (English and Hindi).
- New tests: `CsvImportTest`, streaming and legacy cases in `BackupCryptoTest`, km-only reminder repeat.

## 1.9.2 (versionCode 17)

Same application ID and signing identity. Database version 16 -> 17 (adds `kwh_unit`, `charger_type`, `battery_start`, `battery_end` to `fuel_logs`).

- **Electric and plug-in hybrid support**: added `Plug-in Hybrid` alongside `Electric`, switching tabs, Home tiles, chart titles, Android Auto summary, PDF export, and CSV import/export between "Fuel" and "Charge" with `kWh` units.
- **Charging log**: EV and plug-in hybrid vehicles log `kWh` added, live price per `kWh`, charger type (`Home AC`, `Public AC`, `DC fast`), optional station, optional battery % before/after, notes, and receipt.
- **EV efficiency & sanity checks**: added charge-to-charge efficiency (`km/kWh`, `kWh/100 km`, and cost/km using full-charge flags or matching battery %) and updated `FuelSanity` thresholds for `kWh` ranges. Backups remain backward- and forward-compatible.
- **Home screen widget upgrade**: added a resizable larger widget layout showing the car name with maker logo, last odometer reading, this month's spend vs budget (progress bar), and next service or reminder due; refreshes on data/budget/lock changes via `AppWidgetManager` and every 6 hours via `WorkManager`, and hides amounts when App lock is enabled.
- **UI smoke tests**: added `androidx.compose.ui:ui-test-junit4` instrumented smoke tests in `app/src/androidTest/` (onboarding vehicle creation, add fuel, add expense, restore backup, Make picker logo update) and a CI step to compile them.
- **Architecture refactor & manual DI**: split `CarCostDatabaseHelper` into domain DAOs (`data/db/dao/`) and `CarCostRepository` into domain stores (`data/db/store/`) while keeping all public signatures intact; added `AppContainer` and `AppViewModelFactory` in `CarApp` so ViewModels receive dependencies via constructor injection.
- **Accessibility pass**: enforced 48dp minimum touch targets on icon buttons, added `contentDescription` on meaningful icons/badges, replaced colour-only trend dots with directional arrows (`▲`/`▼`), grouped card text with `semantics(mergeDescendants = true)` for TalkBack, and added dark-surface border contrast handling for dark brand-colour initials badges.
- **Localisation & Hindi translation**: moved user-facing strings across `ui/` and `platform/` into `res/values/strings.xml` (with `<plurals>` for count-based messages) and added `res/values-hi/strings.xml` as the first translation, keeping currency and number formatting driven by `DisplayUnits`.
- **Smarter reminders**: added "Snooze 1 day", "Snooze 1 week", and "Mark done" notification actions (creating a service record at the current odometer for service reminders), plus age- and fuel-type-aware suggested service intervals (clearly labelled "Suggested" and overridable).
- **Inline validation**: add/edit forms now show live, non-blocking supporting-text warnings for lower or unusually high odometer jumps (based on average km/day), future dates, unusual price per L/kWh, and duplicate entries.
- **Fast history entry**: added a "Paste from spreadsheet" dialog (in the Fuel/Charge overflow menu and first-vehicle onboarding) that auto-detects tab/comma/semicolon delimiters and date formats, previews per-row errors, flags suspicious entries via `FuelSanity`, and imports valid rows.
- **Better charts**: added tap/drag inspection with tooltip readout on bar and line charts, year-on-year comparison toggles (`Compare YoY` / `YoY`), pure chart-prep helpers with unit tests, and TalkBack summary descriptions on all Home and Fuel/Charge charts.


## 1.9.1 (versionCode 16)

Same application ID and signing identity. Database version 15 -> 16 (adds the optional `make` column).

- **Maker logo**: the car symbol is replaced by the manufacturer's logo in the Home switcher, the top-bar
  switcher and the vehicle dropdown, and on the Android Auto screen. A **Make** picker in Garage and first-vehicle
  setup lets you choose it (or leave "Auto-detect" to read it from the name, e.g. "Swift" or "Hyundai Creta").
  Makes without a bundled logo get a coloured initials badge. Included in backups.
- **Dark-mode logos**: logos with black or very dark artwork (Audi, Nissan, Citroen, Renault, Volkswagen, Kia, Volvo, ...) are drawn on a light round chip in dark theme and on the Android Auto screen, so they stay visible. Coloured logos are unchanged; the initials badge picks white or dark lettering for contrast.
- **Odometer beside the car name** in all vehicle switchers and in the Android Auto title.
- **Android Auto**: errors are shown on the car screen instead of closing the app; uses the same database
  connection as the phone app; follows changes made on the phone live; "Refresh" shows the last update time.
  New "Android Auto help" card in Settings.
- **App lock**: the unlock check and the prompt now use the same authenticator rules.
- **Backups**: document-locker files are now included in Android's automatic cloud backup.
- **Release builds**: R8 shrinking enabled, `proguard-rules.pro` added, CI builds a signed release APK when secrets exist.


## 1.9.0 (versionCode 15)

Same application ID and signing identity: installs over 1.8.x and keeps your data. Database version 14 -> 15
(adds the new scenario and EMI columns; existing values are converted once).

- **Resale scenarios are now -5% / 0% / +5%**: Conservative, Average and Optimistic are signed adjustments to the
  estimated value (range -50% to +50%, ascending order enforced). Average (0%) is the single figure behind
  "sell today", net ownership cost and the vehicle's resale estimate. The defaults can be changed for every vehicle in
  Settings > Depreciation defaults, and per vehicle in Value & Depreciation. Old settings still on the previous
  15 / 10 / 5 haircuts become -5 / 0 / +5; customised ones are converted (a 12% haircut becomes -12%), in the
  database and in old backups.
- **One currency for the whole app**, chosen in Settings > General. The currency pickers in Garage > Vehicle details
  and in first-vehicle setup are gone. Existing installs take the currency of their first active vehicle.
- **Settings and Garage split by use**: Garage holds what differs per car (details, purchase cost, loan and EMI,
  insurance, archive and restore vehicles); Settings holds the app-wide options (General, Appearance, Depreciation
  defaults, Backup and data, App lock). Menu entries are now "Garage" and "Settings".
- **Auto-count EMIs**: in Loan & EMI switch on "Auto-count EMIs paid" and set the first EMI due date. EMIs paid are
  counted from the calendar (an EMI counts on its due date, a 31st falls on the last day of shorter months, capped at
  the tenure). Remaining balance, interest paid and the dashboard follow the automatic count; the next due date is
  shown. With the switch off the manual figure works as before.

## 1.8.0 (versionCode 14)

Same application ID and signing identity: installs over 1.7.0 and keeps your data. No database change.

- **Timeline replaces the Care tab**: every log in one list, newest first and grouped by month: fuel fill-ups,
  costs, service records and trips, with a rail and a coloured dot per kind. Filter by kind, search, and pick a date
  range. A service that has its own cost shows once (as the service, carrying the cost), so nothing is counted twice.
  Tapping a row opens it where it can be edited. The + button on Home and Timeline now adds fuel or a cost
  in place instead of switching tabs.
- **Care moved to the bell** beside Settings, with a badge for how many things need attention. It opens with a back
  arrow to wherever you came from.
- **Vehicle name at the top right** with a drop-down: switch vehicles, or choose "Manage vehicles". It is shown even
  with a single vehicle. The screen title now sits on the left.
- **Quick add for costs**: order is now What for, Amount, Odometer. Several items can share one bill ("Add another
  item to this bill"): each is saved as its own cost with its own category, sharing the date, odometer, vendor,
  photo and trip. A bill photo can be attached (camera or gallery, with the optional scan to fill vendor, date and
  amount). Insurance shows a due date, one year from the start unless you change it.
- **Cost cards**: the receipt now shows as an attachment symbol under the three-dot menu and is no longer in the menu.
- **Home stats order** is now Fuel, Spending, Ownership.

## 1.7.0 (versionCode 13)

Same application ID and signing identity: installs over 1.6.0 and keeps your data. Database version 13 -> 14
(additive: two optional text columns on trips).

- **Smart Add for costs**: one short sheet (amount, what for, date, trip) replaces the old "browse three levels
  of catalogue first" route. Type a few letters to search the catalogue, or tap a chip: your favourites and recent
  items, plus Toll, Parking, Service, Oil change, Puncture, Insurance, Challan, PUC, Food, Stay. The category and
  classification are filled in for you. "More details" opens the full form with everything carried over;
  "Browse all categories" still opens the full catalogue. Home's + button now opens it in place instead of
  switching tabs.
- **Trip chip on every add form**: costs and fuel fill-ups can be filed under a trip as they are added (the
  automatic trip is pre-selected). Costs added from inside a trip now get full catalogue classification, which the
  old trip dialog skipped.
- **Trip routes (optional)**: From / To on a trip, with one-tap suggestions from earlier trips; the route shows on
  trip cards and details, and "Your routes" shows the average cost and cost per km for routes you have driven twice
  or more. Included in backups (older backups restore fine).
- **Costs list**: the ten numbered category chips became one "Category" menu that lists only groups that have
  entries; entries are tap-to-edit with a small overflow menu (swipe-to-delete is unchanged). Meals and stays no
  longer show up under "Needs review"; they have their own "Food & stay" group.
- **Fixes**: the "Fastag recharge" quick title is gone (a recharge is a wallet top-up, not a cost, and counting it
  double-counts tolls); editing an older insurance entry no longer shows the vehicle's current due date.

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
