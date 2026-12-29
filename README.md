<div align="center">

# AE Launcher

**A clean, fast, 100% open-source Android home screen with a punch-hole-aware Dynamic Island, frosted UI, universal search, and zero bloat.**

[![Android CI](https://github.com/pk3218353-pixel/AE-Launcher/actions/workflows/android.yml/badge.svg)](https://github.com/pk3218353-pixel/AE-Launcher/actions/workflows/android.yml)
![API](https://img.shields.io/badge/Android-API%2021%E2%80%9334-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)
![Release APK](https://img.shields.io/badge/R8%20Release-1.81%20MB-00B0FF)

**[⬇️ Download Signed Release APK (`v1.0.0` · 1.81 MB)](https://github.com/pk3218353-pixel/AE-Launcher/raw/main/releases/AE-Launcher-v1.0.0.apk)**

Built directly on **AOSP Launcher3** (`oreo-mr1-release`, Apache 2.0) and modernized to **`compileSdk 34` / `targetSdk 34`** — zero third-party launcher forks, ads, analytics, or proprietary libraries.

</div>

---

## Screenshots

### Home Screen & Dynamic Island
<table>
  <tr>
    <td align="center"><img src="screenshots/home-screen.png" width="220" alt="Home screen"/><br/><sub><b>Home Screen</b><br/>Compact Island, Date Glance & bottom Google bar</sub></td>
    <td align="center"><img src="screenshots/island-expanded.png" width="220" alt="Expanded Dynamic Island"/><br/><sub><b>Expanded Island</b><br/>Charging ETA, media controls & 5 quick toggles</sub></td>
    <td align="center"><img src="screenshots/island-ticker.png" width="220" alt="Notification ticker below cutout"/><br/><sub><b>Punch-Hole-Safe Ticker</b><br/>2-row notification pill clears camera cutout</sub></td>
  </tr>
</table>

### Live Island Calibrator & Pill Styles
<table>
  <tr>
    <td align="center"><img src="screenshots/island-calibrator.png" width="220" alt="Live Island Calibrator"/><br/><sub><b>Live Calibrator</b><br/>Position, size, toggles & opt-in auto-hide</sub></td>
    <td align="center"><img src="screenshots/island-glass.png" width="220" alt="Glass pill style"/><br/><sub><b>Glass Style</b><br/>Theme-aware frosted translucent pill</sub></td>
    <td align="center"><img src="screenshots/island-outline.png" width="220" alt="Outline pill style"/><br/><sub><b>Outline Style</b><br/>Live border color (charging / media / low)</sub></td>
  </tr>
</table>

### App Drawer, Universal Search & Settings
<table>
  <tr>
    <td align="center"><img src="screenshots/app-drawer.png" width="220" alt="App drawer"/><br/><sub><b>App Drawer</b><br/>Most Used row, A–Z headers & frosted blur</sub></td>
    <td align="center"><img src="screenshots/universal-search.png" width="220" alt="Universal drawer search"/><br/><sub><b>Universal Search</b><br/>Offline math/units & Web, Play, YouTube chips</sub></td>
    <td align="center"><img src="screenshots/settings.png" width="220" alt="Home settings"/><br/><sub><b>Home Settings</b><br/>AMOLED Black, Glass Icons, Glance & Blur</sub></td>
  </tr>
</table>

---

## Key Features

### Dynamic Island
- **3 Pill Styles:** `Black` (default), `Glass` (theme-aware dark/light frosted), and `Outline` (dynamic border reflecting charging, low battery ≤ 20%, or active media).
- **Punch-Hole-Safe Notification Ticker:** Incoming notifications expand into a **2-row pill** that keeps the center camera cutout completely clear and shows the full message directly below. Tap to open, swipe up to dismiss, or auto-collapse after 4.5s.
- **Quick Notification Peek:** Shows up to 2 recent non-grouped notification snippets with app icons inside the expanded pill.
- **Live Call & Timer/Stopwatch Pills:** Real-time elapsed/countdown display with tap-to-open.
- **Rich Media Card:** Album art thumbnail, thin playback progress bar, transport controls (`⏮` / `▶` / `⏭`), and tap-to-jump to the active media app.
- **5 Expanded Quick Toggles:** Flashlight, 3-state Ringer (`Normal` / `Vibrate` / `Silent`), DND, Lock Screen, and Settings.
- **Contextual Header:** Live charging ETA (`BatteryManager.computeChargeTimeRemaining()`), next alarm label, and Bluetooth audio output indicator (no BT runtime permissions required).
- **Live Island Calibrator:** Adjust vertical margin, horizontal offset, width, height, visible indicators, pill style, and **opt-in Auto-hide when idle** (default `OFF`; shrinks to cutout-only when idle and hides in landscape).

### Home Screen & Personalization
- **Theme Modes:** Follow System, Light, Dark, and AMOLED Black.
- **Glass & Monochrome Icons:** Optional translucent glass icon backplates (`Frosted`, `Crystal`, `Tinted`) and theme-matched monochrome tinting.
- **Drawer & Folder Blur:** Hardware-accelerated `RenderEffect` blur on Android 12+ (single cached GPU step for smooth pull-up performance; graceful no-op on older versions).
- **Bottom Google Search Bar:** Native Google Search QSB widget docked cleanly at the bottom.
- **Custom Grid Sizes:** Configure desktop/drawer columns & rows, dock icon count, A–Z headers, and auto-focus drawer search.
- **Per-App Customization:** Long-press any app → **Edit** to rename the label, quick-hide from the drawer, or lock behind biometrics / device PIN (`android.hardware.biometrics.BiometricPrompt`).

### Smart Widgets & Universal Search
- **Movable Date Glance Widget:** Resizable native `AppWidget` displaying localized date, optional free **Open-Meteo** weather (no API key, 30 min cache), optional **next Calendar event**, alarm/battery context, and split tap zones (date → Calendar, context → Clock).
- **Universal Drawer Search:** Offline arithmetic evaluator (`25*4`, `(12+8)/2`), offline unit conversions (`km/mi`, `m/ft`, `cm/in`, `kg/lb`, `c/f`, `l/gal`, `gb/mb`), optional local contacts search, and **Web / Play Store / YouTube** fallback chips.

### Privacy, Gestures & Android 14 Stability
- **Privacy & Gestures:** Hidden apps manager, optional lock for hidden apps, home layout lock, swipe down anywhere on empty home for notifications, and double-tap empty home to lock (optional `AccessibilityService`).
- **Backup & Restore:** Export/import AE settings and home shortcuts to a local JSON file via Storage Access Framework (no broad storage permissions).
- **Notification Badge Counts:** Optional unread counts (`1`, `2`, `99+`) instead of plain dots.
- **Android 14 Hardening:** `BAL_BLOCK` fix for configurable widgets (`ACTION_APPWIDGET_CONFIGURE`), `RECEIVER_EXPORTED`/`NOT_EXPORTED` receiver compliance, safe drag previews, and hardened widget placement.

---

## Building from Source

Requires **JDK 17**, **Android SDK (API 34)**, and **Gradle 8.9** (see [`.github/workflows/android.yml`](.github/workflows/android.yml)).

```bash
# Debug APK (applicationId: com.aelauncher.app.debug)
gradle assembleAospDebug

# Shrunk & resource-optimized R8 Release APK (~1.81 MB)
gradle assembleAospRelease
```

### Optional Release Signing
Set these environment variables to produce a signed release APK automatically:
- `AE_KEYSTORE_PATH`
- `AE_KEYSTORE_PASSWORD`
- `AE_KEY_ALIAS`
- `AE_KEY_PASSWORD`

---

## Optional Permissions
Every sensitive permission is strictly opt-in and only requested when you enable its matching toggle in **Home settings**:
- **Notification Access** — Dynamic Island notifications, ticker, live call/timer pills, media controls, and badge counts.
- **Location (`ACCESS_COARSE_LOCATION`)** — Optional free Open-Meteo weather in Date Glance.
- **Calendar (`READ_CALENDAR`)** — Optional next event in Date Glance.
- **Contacts (`READ_CONTACTS`)** — Optional contact matching in drawer search.
- **Accessibility Service** — Optional double-tap empty home screen to lock (does not read screen content).

---

## Open Source & License

AE Launcher is built directly on [AOSP Launcher3](https://android.googlesource.com/platform/packages/apps/Launcher3) under the **Apache License 2.0**.  
All custom AE Launcher components under [`src/com/aelauncher/app/`](src/com/aelauncher/app) rely exclusively on standard Android SDK and AndroidX APIs—no third-party launcher forks, proprietary SDKs, ads, or telemetry.
