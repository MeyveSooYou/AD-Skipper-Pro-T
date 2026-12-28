<div align="center">
  <h1>Ad Skipper Pro</h1>
  <p><strong>Smart, lightweight, and privacy-focused Android auto ad-skipper built with Kotlin.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-00E676?style=for-the-badge&logo=android&logoColor=white" alt="Platform" />
    <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/ML%20Kit-On--Device%20OCR-4285F4?style=for-the-badge&logo=google&logoColor=white" alt="ML Kit" />
    <img src="https://img.shields.io/badge/Version-1.3.2-00E676?style=for-the-badge" alt="Version" />
  </p>

  <img src="docs/preview.png" alt="Ad Skipper Pro UI Preview" width="720" />
</div>

---

## Features

- **Dark & Light Theme Support:** Switch seamlessly between Dark (obsidian & emerald green), Light (crisp white & emerald), and System Default modes — synced with the ongoing notification accent color.
- **Hybrid Ad Detection Engine:** Combines Android `AccessibilityNodeInfo` scanning, **Fixed-Region Image Matching** (no OpenCV bloat), and on-device **Google ML Kit Text Recognition**.
- **Separate Image Check Interval (1–10s):** Control how frequently the saved region image is checked independently from general Node/OCR scanning.
- **Adjustable Similarity Threshold (50%–99%):** Fine-tune the exact pixel match percentage required before triggering a tap on your saved region.
- **Minimal Live Timer Notification & Stop Button:** Displays a clean, ongoing notification with an active scanning timer (`MM:SS`) and a one-tap **Stop** action button whenever you enter a whitelisted app.
- **Auto & Manual Language Switcher:** Automatically adapts to **English** (default) or **Turkish** based on your device language, or lets you switch manually from Settings.
- **App Whitelist & Auto-Return:** Choose specific target apps. If an ad redirects you to Google Play Store, a browser, or another app within 15 seconds, Ad Skipper Pro automatically presses back and relaunches your target app.
- **Privacy First:** Zero `INTERNET` permission required. All image processing happens locally on your device.
