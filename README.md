# My Car Companion — Android & Android Auto App

An offline-first Android app (Kotlin + Jetpack Compose) that tracks what your car really costs, with **Android Auto** support and automatic backup to a file you choose (for example on Google Drive).

## Screens
- **Home**: spend for a chosen period (with change vs the previous period), fuel / service / cost-per-km tiles, a **Needs attention** list, monthly budget, fuel insights, the ongoing trip and charts. A speed-dial "+" adds fuel, an expense or a trip.
- **Fuel**: fill-ups with live price per litre, tank-to-tank mileage (km/L, L/100 km or mpg), best/worst mileage, a next fill-up forecast, recent-station chips, sanity checks, receipts and OCR, grouped by month.
- **Costs**: expenses (service, spares, insurance, tolls, fines, food, accommodation...) and **Trips** with cost per km and per day, plus optional carpool earnings and net cost.
- **Care**: reminders (date and/or odometer, repeating) and maintenance history with next-service prediction.
- **Garage**: vehicle details, purchase cost, loan and EMI (with optional auto-count of EMIs paid from the due date), insurance renewal, and archive / restore of vehicles. Several vehicles are supported; archive one without losing its history.
- **Settings** (gear icon): currency and units, theme, depreciation defaults (resale scenarios -5% / 0% / +5%), backup and restore (optionally AES-256 encrypted), auto-backup, CSV import/export, PDF report, app lock.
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
Auto-backup files are **not encrypted** (the app cannot ask for a passphrase in the background); they contain your logs, receipts and locker documents. Keep the target in a private folder, or use *Settings > Backup* for passphrase-protected manual backups.
