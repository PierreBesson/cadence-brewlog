<p align="center">
  <img src="docs/cadence-logo.png" width="140" alt="Cadence logo" />
</p>

# Cadence (Android)

A Material 3 Android app for tracking espresso and filter coffee dial-ins, inspired by [Home Cafe by Charlie](https://homecafebycharlie.com/) and **Substance Café**.

## Features
- **2-Step Brew Workflow (Extraction → Evaluation):** Pull espresso (2-stage bloom/extract timer, customizable shot profiles) or brew filter (customizable multi-pour V60 schedule & timer), then evaluate taste, sensory scores, notes (with speech-to-text & Hot/Warm/Cool quick tags), and TDS → EY%.
- **Hands-Free Brew Timer:** Automatic screen wake lock while brewing, plus toggleable haptic, synthesized chime, and localized voice stage alerts (3-2-1 countdown & stage cues).
- **Interactive Taste Diagnosis & Closed-Loop Dial-In:** Mode-specific Substance Café prescriptions and 1-tap next-brew parameter reminders (`💡 Last time`) saved per bean and brew mode.
- **Past Brews (List & Timeline):** Trilingual search (`EN` / `FR` / `ZH`), bean/method filters, overall sensory score & diagnosis badges, `vs prev:` dial-in deltas, foldable days in Timeline view, and 1-tap recipe repeat.
- **Beans & Gear Shelf:** Prefilled with multilingual **Substance Café** boutique coffees alongside custom beans, equipment & water chemistry, and a customizable Filter Pour Schedule editor.
- **Barista Guide & Settings:** Taste adjustment compass, 1–5 sensory rubric, Substance Espresso & Filter methods, plus **English / Français / 中文** language switcher and built-in **GitHub Releases auto-updater**.
- **Optional Google Sheets Sync & Local Backup (JSON / CSV):** Offline-first two-way sync to a formatted Dashboard workbook using `drive.file` scope (auto-discovers your existing spreadsheet on a new phone and restores 100% of brews, beans, bag weights, shot graphs, equipment, shot profiles, pour schedule & settings), plus full local JSON backup/restore and Excel-compatible CSV export/import.

## Tech Stack
- Kotlin, Jetpack Compose, Material 3, Room (SQLite)
- WorkManager, Google Play Services Identity (`AuthorizationClient`), OkHttp, `kotlinx.serialization`
- AGP `8.5.2`, `compileSdk 35`, `minSdk 26`

## Google Sheets Sync Setup (for Device Builds)
Cadence uses `AuthorizationClient` with `https://www.googleapis.com/auth/drive.file` (no client secrets in the APK):
1. Enable **Google Sheets API** and **Google Drive API** in [Google Cloud Console](https://console.cloud.google.com/) (Drive API enables automatic discovery of your existing workbook when signing in on a new phone).
2. Configure OAuth Consent Screen with `.../auth/drive.file` and add your account as a test user.
3. Create an **Android OAuth 2.0 Client ID** for package `com.brewlog.app` with your keystore SHA-1 (`keytool -list -v -keystore app/debug.keystore -alias androiddebugkey -storepass android`).

## Updating Substance Roasted Coffees (Multilingual)
Refresh `app/src/main/assets/substance_coffees.json` from [substancecafe.com/boutique](https://www.substancecafe.com/boutique/) while preserving existing FR/ZH translations and flagging new lots:
```bash
python3 scripts/update_substance_coffees.py
python3 scripts/update_substance_coffees.py --check-translations
```

## Building
```bash
./gradlew testDebugUnitTest assembleDebug
```
APK output: `app/build/outputs/apk/debug/app-debug.apk`.
Prebuilt APKs are published on [GitHub Releases](https://github.com/PierreBesson/cadence-brewlog/releases) and can be updated directly from inside Cadence.
