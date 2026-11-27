# My Car Companion — Android & Android Auto App

A complete, offline-first Android application (Kotlin + Jetpack Compose) with **Android Auto** support and **Zero-API Android Backup**.

## Features
- **Purchasing, Loan/EMI & Depreciation**: Ex-showroom, registration & tax, initial insurance, accessories, down payment, monthly EMI tracking, and estimated resale/depreciation.
- **Fuel, Cost/L & Economy**: Log fill-ups with live Price/L auto-calculation, tank-to-tank mileage (`km/L`), and fuel cost per km.
- **Service, Maintenance, Spares, Accessories, Repairs & Insurance**: Categorized expense logs with receipt attachments and monthly cost reports.
- **Annual / Biannual Insurance & Service Reminders**: Due-date and odometer threshold tracking with Overdue / Due Soon badges.
- **Multi-Vehicle Switching**: Track multiple cars or bikes.
- **Android Auto Support**: View your active car's odometer, total cost of ownership, running cost/km, fuel economy, insurance due date, and upcoming reminders directly on your car's Android Auto display (`CarCompanionCarAppService`).
- **Zero-API Android Backup**:
  - Automatic Android OS cloud backup (`android:allowBackup="true"` with `backup_rules.xml` and `data_extraction_rules.xml`).
  - Manual **Save Backup / Restore File** via Android's native file picker (save directly to Google Drive or Downloads—no Google Cloud API keys needed).

## Build via GitHub Actions
1. Unzip `MyCarCompanion_Android.zip` and push `CarCostStats/` to a GitHub repository on `main` or `master`.
2. Download **`MyCarCompanion-debug-apk`** from the **Actions** tab and install `app-debug.apk` on your Android phone.
