# My Car Companion — Android & Android Auto App

An offline-first Android app (Kotlin + Jetpack Compose) that tracks what your car really costs, with **Android Auto** support and automatic backup to a file you choose (for example on Google Drive).

## Screens
- **Home**: spend for a chosen period (with change vs the previous period), fuel / service / cost-per-km tiles, combined all-vehicles totals, a **Needs attention** list, monthly budget shown as spent / budget in the hero card, quick hide-amounts toggle, fuel insights, the ongoing trip and charts. A speed-dial "+" adds fuel, an expense or a trip (most recently used first).
- **Timeline**: unified chronological feed across fuel, costs, maintenance, document expiries and trips, with sort menu, collapsible filters, and expandable multi-item bills.
- **Fuel**: fill-ups and EV charging with live price per litre/kWh, tank-to-tank mileage (km/L, L/100 km, mpg or km/kWh), best/worst mileage, next fill-up forecast, sort menu, collapsible filters, filtered CSV export, receipts and OCR.
- **Expenses**: expenses (service, spares, insurance, tolls, fines, food, accommodation...) with spend-sorted category chips, sort menu, collapsible filters, bulk select (delete, re-categorise, link to trip), and filtered CSV export.
- **More**: hub with a **Needs attention** section at the top and shortcuts to **Reminders and Maintenance**, **Documents**, **Trips**, **Garage**, **Value** (depreciation), and **Settings** (also reachable from the top-bar bell and gear icons).
- **Android Auto**: a glanceable summary (odometer, what needs attention, next service, documents, fuel economy, total cost). Information only, and document numbers are never shown.

See [docs/CHANGELOG.md](docs/CHANGELOG.md) for what changed in each version.

## Build via GitHub Actions
1. Push the contents of this folder (the one that contains `app/` and `build.gradle.kts`) to your GitHub repository on `main` or `master`.
2. Download **`MyCarCompanion-debug-apk`** from the **Actions** tab and install `app-debug.apk` on your Android phone.

---

## Backup
Pick the backup file once in *Settings > Auto-backup, CSV Import & Data > Choose Backup File* and choose **Drive > My Drive** in the picker. After every change a background job rewrites it (it waits for internet if you are offline). Backups include all vehicles and attached receipts. The monthly budget and the trip-mode switch are phone settings and are not part of backups.

### Signing key
Signing credentials are read only from the environment / GitHub secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`); no keystore is bundled with the source. Without them a debug build is signed with Android's default debug key, and a **release** build fails with a clear message. Use the same key for every build you install, because Android refuses to update an app signed with a different key (export a backup, then reinstall, if you must change it).

### Auto-backup privacy
Auto-backup files are unencrypted by default, or you can set an optional AES-256 passphrase in *Settings > Auto-backup, CSV Import & Data > Encrypt scheduled backups*. The passphrase itself is kept encrypted on the phone with an Android Keystore key, so keep a note of it: you need it to restore on another device.
