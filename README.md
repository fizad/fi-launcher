# FI Launcher

An ultra-lightweight, zero-bloat, offline-only AOSP-style Android Home Launcher designed for minimal RAM, CPU, and battery usage.

> **Built with Gemini**

## Philosophy & Highlights

- **Zero Telemetry & Offline-Only:** No `INTERNET` permission, no analytics, no crash reporting, no ads, and no cloud backups (`android:allowBackup="false"`).
- **Minimal Footprint:** Built with pure Kotlin, standard Android SDK Views, `RecyclerView`, ViewBinding, and Kotlin Coroutines—no Jetpack Compose, Hilt, or networking libraries.
- **Stock Android Aesthetic:** Uses your existing system wallpaper (`windowShowWallpaper = true`) and automatically adapts to system Light and Dark themes.

## Features

- **Home Screen:**
  - Built-in `TextClock` for time and date over your wallpaper.
  - Unlimited pinned apps arranged in a clean, scrollable **4-column** bottom-up grid anchored above the search bar and persisted locally in `SharedPreferences`.
  - Bottom search bar and All Apps button (plus swipe-up gesture anywhere on the home screen).
- **App Drawer:**
  - Alphabetical **4-column** grid of all launchable installed apps loaded asynchronously on `Dispatchers.IO` via `PackageManager` with Android 11+ `<queries>`.
  - Real-time local search with prefix-first matching.
  - Memory-bounded `LruCache` for app icons, automatically cleared on memory trim.
- **Stock Context Menu (Long-Press):**
  - **Pin to Home / Unpin from Home**
  - **App Info** (opens Android system app settings)
  - **Uninstall** (for user-installed apps)
- **Live Package Updates:** Listens for `PACKAGE_ADDED`, `PACKAGE_REMOVED`, `PACKAGE_CHANGED`, and `PACKAGE_REPLACED` events without background polling.

## Performance Optimizations

- **Zero Redundant `PackageManager` Reloads:** Uses a dirty-flag lifecycle check driven by `PackageChangeReceiver` so returning to the Home screen never re-queries or re-sorts installed apps unless a package actually changed.
- **Pre-Rasterized Icon `LruCache`:** Rasterizes app icons once off the main thread (`Dispatchers.IO`) at exact `56dp` pixel dimensions, calls `Bitmap.prepareToDraw()`, and caps cache RAM to 1/16th of heap (4–16 MB), evicting all bitmaps when `onTrimMemory()` signals UI hidden or low memory.
- **Zero-Allocation Scrolling & Search:** `AppGridAdapter` uses stable IDs, `DiffUtil`, disabled item animators, and binds click/long-click listeners once per `ViewHolder`; `drawerRecyclerView` keeps a 24-item view cache; `AppFilter` filters pre-built drawer slots directly; and `PinnedAppsStore` caches pinned keys in memory to avoid repeated string parsing.
- **Lightweight Rendering & Minimal APK:** Drawer transitions use temporary hardware layers (`.withLayer()`), item labels disable extra font padding (`includeFontPadding="false"`), unused template libraries are stripped, and release builds enable R8 code and resource shrinking.

## Download

Download the latest APK (`fi-launcer-1.0.0.apk`) from the **Releases** tab.

## Minimum Requirements

### Device (Running the APK)
- **Android Version:** Android 7.0 (Nougat, API 24) or higher (Target SDK 36)
- **Permissions:** `REQUEST_DELETE_PACKAGES` only (to trigger the system app uninstall prompt); no internet, storage, location, or background permissions
- **Network:** None required (100% offline)

### Building from Source
- **JDK:** Java 17 or newer (CI uses JDK 21)
- **Android SDK:** Compile SDK 36 (`36.1`)
- **Gradle:** Included wrapper (Gradle 9.3.1 / AGP 9.1.1)

## Build Locally

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease
```

## Tech Stack

- **Language:** Kotlin
- **UI:** Android Views, ViewBinding, `RecyclerView` (`ListAdapter` + `DiffUtil`)
- **Concurrency:** Kotlin Coroutines (`Dispatchers.IO`)
- **Min SDK:** 24 (Android 7.0) · **Target SDK:** 36
