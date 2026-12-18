# CallLedger

An Android app built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **Room** for reading your device's system call log, customizing CSV exports, and saving them locally on your phone.

## Features

- **System Call Log Sync**: Reads incoming, outgoing, and missed calls directly from Android's `CallLog.Calls` provider using the `READ_CALL_LOG` runtime permission.
- **Search, Filter & Multi-Select**: Filter call history by keyword (name, number, notes), call direction (`Incoming`, `Outgoing`, `Missed`), and date range (`Today`, `7 Days`, `30 Days`, `All Time`), or select specific rows to export.
- **CSV Export Studio**:
  - Choose export scope (`All`, `Filtered`, or `Selected`).
  - Toggle individual CSV columns (`contact_name`, `phone_number`, `call_type`, `date`, `time`, `iso_timestamp`, `duration_seconds`, `duration_formatted`, `notes`, `source`).
  - Pick delimiter (`Comma ,`, `Semicolon ;`, or `Tab \t`), header row, and UTF-8 BOM for Microsoft Excel compatibility.
  - Live monospace CSV preview before saving.
- **Local-First Saving**:
  - **Save to Device Folder** via Android's Storage Access Framework (`CreateDocument`) into Downloads, Documents, or any local folder.
  - **Local CSV Vault** inside the app to inspect, share, save copies, or delete previous exports.
- **Manual Logging, Quick Dial & CSV Import**: Log calls manually, launch the system dialer with an in-app call timer, or import existing CSV call files.

## Privacy & Permissions

- **`android.permission.READ_CALL_LOG`**: Requested at runtime solely to read your device's call log for display and CSV export.
- **100% Local**: No backend servers, cloud sync, ads, or analytics. All data and exported CSV files remain on your device.

## Getting the APK

### Option 1: Download from GitHub Actions
This repository includes a GitHub Actions workflow (`.github/workflows/build-apk.yml`) that automatically builds a debug APK on every push (or via **Run workflow**):

1. Open the **Actions** tab in GitHub and select the latest **Build Android APK** run.
2. Download the **CallLedger-debug-apk** artifact.
3. Extract the downloaded archive and open `app-debug.apk` on your Android phone to install.

### Option 2: Build Locally
Requires **JDK 21** and the **Android SDK**:

```bash
./gradlew :app:assembleDebug
```

The APK will be generated at:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Android 13+ Sideloading Note
When installing an APK outside an app store on Android 13 or newer, Android marks `READ_CALL_LOG` as a restricted setting. If the Call Logs permission toggle appears disabled:
1. Open **Settings → Apps → CallLedger**.
2. Tap the **⋮** menu in the top-right corner and select **Allow restricted settings**.
3. Return to CallLedger and grant **Call Logs** access.

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3 + Navigation Compose
- **Local Storage**: Room (SQLite) + Storage Access Framework + `FileProvider`
- **Tests**: JUnit unit tests for RFC 4180 CSV formatting and parsing (`./gradlew :app:testDebugUnitTest`)
