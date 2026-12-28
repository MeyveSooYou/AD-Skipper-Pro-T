<div align="center">
  <h1>Ad Skipper Pro</h1>
  <p><strong>Smart, lightweight, and privacy-focused Android auto ad-skipper built with Kotlin.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-00E676?style=for-the-badge&logo=android&logoColor=white" alt="Platform" />
    <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/ML%20Kit-On--Device%20OCR-4285F4?style=for-the-badge&logo=google&logoColor=white" alt="ML Kit" />
    <img src="https://img.shields.io/badge/License-MIT-blue?style=for-the-badge" alt="License" />
  </p>

  <!-- Upload your preview screenshot to docs/preview.png in your repo -->
  <img src="docs/preview.png" alt="Ad Skipper Pro UI Preview" width="720" />
</div>

---

## Features

- **Hybrid Ad Detection Engine:** Combines Android `AccessibilityNodeInfo` scanning with on-device **Google ML Kit Text Recognition** (for custom/game-engine rendered ads).
- **Adjustable Scan Interval:** Configure how often the scanner runs (1–10 seconds) directly from Settings to balance responsiveness and battery usage.
- **App Whitelist & Auto-Return:** Choose specific target apps. If an ad unexpectedly redirects you to Google Play Store, a browser, or another app within 15 seconds, Ad Skipper Pro automatically presses back and relaunches your target app.
- **Multi-Language Support:** Automatically adapts to **English** (default) or **Turkish** based on your device language.
- **Privacy First:** Zero `INTERNET` permission required. All OCR processing happens locally on your device RAM and is immediately recycled.

---

## Build APK Automatically (GitHub Actions)

No local Android Studio setup required:

1. Upload this repository to GitHub (including `.github/workflows/build.yml`).
2. Open the **Actions** tab and wait for **Build Android APK** to finish.
3. Download the `ad-skipper-pro` artifact from the bottom of the workflow summary.
4. Extract the ZIP and install `app-debug.apk` on your Android device.

---

## Android 13 / 14+ Restricted Settings Note

When installing via sideloaded APK, Android may initially disable the Accessibility toggle. To enable it:

1. Go to **Settings > Apps > Ad Skipper Pro**.
2. Tap the **3-dot menu (⋮)** in the top-right corner.
3. Select **Allow restricted settings**.
4. Return to **Ad Skipper Pro**, tap the power button, and enable the service.

---

## Project Structure

```text
app/src/main/
├── java/com/example/autoadskipper/
│   ├── MainActivity.kt         # Power button dashboard & skipped ads counter
│   ├── SettingsActivity.kt     # Scan interval slider & whitelist selector
│   ├── AdSkipperService.kt     # Hybrid accessibility + OCR engine & auto-return
│   ├── ImageAdDetector.kt      # On-device ML Kit text detection
│   └── AppPreferences.kt       # Local SharedPreferences storage
└── res/
    ├── drawable/               # Custom logo, power ring, card shapes
    ├── layout/                 # Dark emerald Material layouts
    ├── values/strings.xml      # English (Default)
    └── values-tr/strings.xml   # Turkish (Auto-detected)
```
