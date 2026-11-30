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
