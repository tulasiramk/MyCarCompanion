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

## 1.9.3 checks (on a phone)
- [ ] Turn auto-backup on, add a fuel entry, wait about 10 seconds: the backup file's modified time changes.
- [ ] Take an encrypted manual backup and restore it; also restore an old 1.9.2 encrypted backup.
- [ ] Export CSV, delete nothing, import it back into the same car: everything is reported as "already existed".
- [ ] Import a CSV with decimal commas and one bad date: the message names the skipped row count.
- [ ] Attach a camera photo as a receipt: it saves quickly and shows upright; the file is well under 1 MB-2 MB.
- [ ] With App lock on: a reminder notification shows only "Reminder" on the lock screen; the re-lock delay chips work.
- [ ] Mark a km-only repeating reminder done from the notification: it gets the next odometer target.
- [ ] Launch with existing data: no "add your first vehicle" screen flashes.
- [ ] Add two fill-ups with a big gap, tick "Fill-ups skipped" on the second: no absurd mileage for that stretch.
- [ ] Mark a service reminder done from its notification: the "Service marked done" prompt appears and opens the expense form.
- [ ] Add a duplicate fill-up: the "Data check" card appears on Home and lists it.
- [ ] Android Auto (or the Desktop Head Unit): app listed in Customize launcher; opens and shows the summary. If not listed, try Settings > Android Auto help > Allow any car host, then reconnect. Check `adb logcat | grep -i -E "carapp|gearhead|HostValidator"` for the refusal reason.
