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
