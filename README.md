# AE Launcher

A clean Android home screen launcher (`com.aelauncher.app`) built strictly on official **AOSP Launcher3 (`oreo-mr1-release`)** plus AE Launcher's own features — with **zero** code from Rootless Pixel Launcher, ALauncher, Firebase, or third-party billing SDKs.

## Features

- **Theme**: Follows Android Light/Dark mode automatically, with Light, Dark, and AMOLED Black options in Settings.
- **Dynamic Island**: Floating cutout pill with battery/charging status, live media controls, notification count, quick controls (torch, wireless settings, ringer, launcher settings), and a live calibrator.
- **App Drawer**: Compact grid with Most Used on top, A–Z grouping with aligned dividers, configurable columns/rows, and fast scroll.
- **Glass Icons**: Optional translucent glass backplates (`Frosted`, `Crystal`, `Tinted`) with cached shaders.
- **Privacy & Grid**: Hide apps (with optional device lock protection), configurable desktop/dock/drawer grid sizes, notification dots, shortcuts, and icon shape override.

## Build

```bash
gradle assembleAospDebug
```

Requires JDK 17 and Android SDK 34.

## Credits & License

Built on **AOSP Launcher3** (`oreo-mr1-release`, Apache License 2.0) — The Android Open Source Project.
See [NOTICE](NOTICE) and [MODULE_LICENSE_APACHE2](MODULE_LICENSE_APACHE2).
