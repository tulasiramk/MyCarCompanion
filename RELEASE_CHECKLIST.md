# v1.5.0 release checklist

## What has been verified (in a sandbox, not on a device)
- The data layer, view model and reminder notifier compile with Kotlin 2.0.20 (against Android SDK stubs).
- 164+ unit tests pass, including the v5 -> v6 SQL migration run on a real SQLite engine with user data
  present, and parsing of a backup produced by the original 1.4.1 code (v2 and legacy single-car formats).
- A v3 backup is still readable by the 1.4.1 parser (extra keys ignored).
- Every call to a project composable/function uses parameter names that exist.

## NOT verified (needs the GitHub Actions run and a phone)
- Compose screens and MainActivity, the Android Auto service, WorkManager/notification behaviour.
- Gradle build, signed debug/release APK, signed AAB, and the keystore fingerprint check.
- ML Kit text recognition on real receipts.

## Before the first push
1. `git status`: make sure `app/mycar-signing.keystore` is NOT tracked. If it ever was committed:
   `git rm --cached app/mycar-signing.keystore`, and consider the old hard-coded passwords exposed
   (they were removed from the build file, but remain in history).
2. Confirm the four repository secrets exist: KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD.

## After CI finishes
1. All three artifacts present: debug APK, release APK, release AAB.
2. The "Restore and verify signing keystore" step passed (fingerprint matches EB:52:F4:...:75:A1).
3. Verify the APK signature locally:
   `apksigner verify --print-certs app-release.apk` -> SHA-256 must match the fingerprint above.

## On a phone (install OVER your current 1.4.1, do not uninstall)
- [ ] App opens; vehicles, fuel, expenses, reminders all still there.
- [ ] Settings/theme/date format preserved.
- [ ] Make a backup (v3), then restore it with Merge and with Replace (Replace keeps a safety copy).
- [ ] Restore an OLD v1.4.1 backup file: preview appears, restore succeeds.
- [ ] Log a service; its cost appears in Expenses.
- [ ] Create a trip, link entries, check cost per km.
- [ ] Add a document with an expiry date inside its reminder window; confirm the notification.
- [ ] Scan 3-5 real receipts (fuel, toll, restaurant); check the suggestions; confirm nothing saves without Save.
- [ ] Android Auto (if used): enable developer mode -> Unknown sources; check the summary screen.

## Release
Do not publish a public release until the above passes and you approve.
