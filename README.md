# My Car Companion — Android & Android Auto App

A complete, offline-first Android application (Kotlin + Jetpack Compose) with **Android Auto** support and **Zero-API Android Backup**.

## Features
- **First-Launch Vehicle Onboarding**: Starts with adding your first vehicle or restoring an existing backup.
- **Organized Folders**: Vehicle Details, Purchase Cost, reworked Loan & EMI (reducing-balance interest added to Total Expenses), Annual/Biannual Insurance Renewal, and Backup/CSV Import & Export.
- **Fuel, Cost/L & Economy**: Log fill-ups with live Price/L auto-calculation, tank-to-tank mileage (`km/L`), and fuel cost per km.
- **Service, Maintenance, Spares, Accessories, Repairs & Insurance**: Categorized expense logs with receipt attachments and monthly cost reports.
- **Android Auto Support**: View your active car's odometer, total expenses, fuel economy, fuel price/L, insurance due date, and upcoming reminders on your car display (`CarCompanionCarAppService`).
- **Zero-API Android Backup**: Automatic Android OS cloud backup (`backup_rules.xml` & `data_extraction_rules.xml`) plus manual JSON/CSV import & export via Android's file picker.

## Build via GitHub Actions
1. Unzip `MyCarCompanion_Android.zip` and push `CarCostStats/` to your GitHub repository on `main` or `master`.
2. Download **`MyCarCompanion-debug-apk`** from the **Actions** tab and install `app-debug.apk` on your Android phone.

---

## What's new in 1.3.0

- **Background Google Drive backup** - after every change a background job (WorkManager) rewrites your backup file. Pick the file once in *Car & Backup > Choose Backup File* and choose **Drive > My Drive** in the picker. Offline? It waits for internet and retries. Backups now include **all vehicles and attached receipts** (zip). Old `.json` backups can still be restored.
- **Reminder notifications** - 7 days, 1 day and on the due date (and weekly while overdue), plus when an odometer target is within 500 km.
- **Reminders**: edit, *Mark done* (optionally logs the cost as an expense), and repeat every N months / N km.
- **Receipts** - attach a photo or PDF (or take a picture); stored privately and included in backups.
- **Charts** - monthly spend, km/L trend, category donut, yearly summary, cost per km after depreciation and a sell-now estimate.
- **Quick add** - long-press the app icon (Add fuel / Add expense / Reminders) or add the *Quick add* home-screen widget.
- **Search & filters** on fuel and service logs (text + date range); new **Toll / Parking / Fines** categories.
- **Fuel sanity checks** (odometer going backwards, odd price/L, impossible km/L, future dates) and an "avg of N fills" note for partial fills.
- **PDF report** export, **app lock** (fingerprint / screen lock), **undo** after deletes, unit tests for the loan and mileage maths.
- Android Auto screen no longer blocks while loading.

### Signing key (optional hardening)
The build still falls back to the bundled `mycar-signing.keystore`, so updates keep installing over the old version.
If the repository is **public**, move the key out of it: add the GitHub secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (the workflow already reads them). Note that using a *new* key changes the app signature, so the phone needs a one-time uninstall (export a backup first).
