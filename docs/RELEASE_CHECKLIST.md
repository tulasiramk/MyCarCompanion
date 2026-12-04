# Release checklist (v1.9.x)

## What CI verifies
- Kotlin compiles, unit tests pass (`gradle :app:testDebugUnitTest`), a debug APK is built.
- When the signing secrets exist, a signed **release** APK is built too (R8 shrinking is on, see `app/proguard-rules.pro`).

## NOT verified by CI (check on a phone)
- Compose screens, the Android Auto screen, WorkManager and notifications, receipt OCR on real receipts.
- The release (minified) APK: open every screen once, add a fuel entry, scan a receipt, take and restore a backup.

## Before the first push
1. `git status`: `app/mycar-signing.keystore` must NOT be tracked.
2. Repository secrets (for signed builds): KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD.

## On a phone (install OVER the current version, do not uninstall)
- [ ] App opens; vehicles, fuel, expenses, reminders are all still there.
- [ ] Settings, theme and date format preserved.
- [ ] Garage > Vehicle details shows the new **Make** field; the logo appears next to the car name on Home.
- [ ] Make a backup, restore it with Merge and with Replace; the Make survives.
- [ ] Switch the phone to dark mode and open Garage > Make: every bundled logo is visible (Audi, Nissan, Citroen, Renault, VW, Kia, Volvo especially).
- [ ] Biometric / device-PIN unlock works (and "Cancel" shows on Android 10 and older).

## Android Auto
- [ ] Android Auto > Developer settings > Unknown sources is ON; the app is ticked in Customize launcher.
- [ ] The car screen title shows "Car name - odometer" with the maker logo on the first row.
- [ ] Saving a fuel entry on the phone updates the car screen without pressing Refresh.
