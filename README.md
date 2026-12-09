# MirrorStore

**A Material You storefront for your APKMirror bookmarks, with a built-in Android installer.**

[Download preview APK](https://github.com/aswew2432/MirrorStore/releases/download/v1.0.0-preview/MirrorStore-1.0.0-preview.apk) · [Release notes](https://github.com/aswew2432/MirrorStore/releases/tag/v1.0.0-preview) · [Live mockup](https://aswew2432.github.io/MirrorStore/) · [Build from source](#build-from-source)

[![Android build](https://github.com/aswew2432/MirrorStore/actions/workflows/android.yml/badge.svg?branch=arena%2F181d4415-mirrorstore)](https://github.com/aswew2432/MirrorStore/actions/workflows/android.yml?query=branch%3Aarena%2F181d4415-mirrorstore)

## Install the preview

1. Download **`MirrorStore-1.0.0-preview.apk`** from the [GitHub release](https://github.com/aswew2432/MirrorStore/releases/tag/v1.0.0-preview).
2. On **Android 8 or later**, open the APK and follow Android's prompts. Alternatively, install it over USB: `adb install -r MirrorStore-1.0.0-preview.apk`.
3. Open MirrorStore, choose an app, and browse APKMirror as you normally would. Saved packages appear under **Library → Downloads** for review before installation.

This is an installable **debug-signed preview** (`com.mirrorstore.debug`), not a production-signed build. A future APK signed with another key will not update it in place. To check the download, compare its SHA-256 to `SHA256SUMS.txt` in the release assets.

## Screenshots and mockup

**Native app** — captured on Android 16 in a [successful GitHub Actions run](https://github.com/aswew2432/MirrorStore/actions/runs/48338281238). Click any image for the full-size PNG.

<p align="center">
  <a href="docs/assets/screenshots/app-home.png"><img src="docs/assets/screenshots/app-home.png" width="170" alt="Apps storefront"></a>
  <a href="docs/assets/screenshots/app-detail.png"><img src="docs/assets/screenshots/app-detail.png" width="170" alt="Firefox app detail"></a>
  <a href="docs/assets/screenshots/app-downloads.png"><img src="docs/assets/screenshots/app-downloads.png" width="170" alt="Downloads library"></a>
  <a href="docs/assets/screenshots/app-settings.png"><img src="docs/assets/screenshots/app-settings.png" width="170" alt="Settings"></a>
</p>

**Browser mockup** — switch screens or try dark mode on the [GitHub Pages site](https://aswew2432.github.io/MirrorStore/). It does not download or install anything.

[![MirrorStore interactive storefront mockup](docs/assets/mirrorstore-mockup.png)](https://aswew2432.github.io/MirrorStore/)

## What MirrorStore does

- **Organize your own catalog.** Add a bookmark using its APKMirror URL and package name, save favorites and notes, and import or export JSON. An optional remote JSON catalog loads only when requested.
- **Browse the actual website.** Search and browse in the WebView or an external browser. MirrorStore does not scrape, prefetch, block ads, or automate APKMirror.
- **Review what you install.** Save downloads or pick a package with Android's file picker. Review storage, SDK, ABI, and signing compatibility before confirming installation in Android. Supports single APKs and compatible, unencrypted `.apkm`, `.xapk`, and loose split sets. OBB data and silent installs are not supported.
- **Make it yours.** Material 3, dynamic colors on Android 12+, light/dark/AMOLED themes, tablet layout, and English and Spanish strings.

See the [user guide](docs/USER_GUIDE.md) for the catalog JSON format, file-picker fallback, and installer limits.

**Not affiliated with APKMirror or Google Play.** MirrorStore has no analytics. Sites you visit may use their own ads and cookies.

## Build from source

Install **JDK 17** and the **Android 16 SDK (API 36)** in Android Studio, or run `sdkmanager 'platforms;android-36' 'build-tools;35.0.0'` and accept the SDK licenses. Set `ANDROID_HOME` or `sdk.dir` in `local.properties`. The checked-in wrapper uses Gradle 8.13; dependency resolution requires Gradle distributions, Google Maven, Maven Central, and the Gradle Plugin Portal.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Use `gradlew.bat` on Windows. `./gradlew :app:assembleRelease` builds an unsigned, R8-minified APK (`com.mirrorstore`); sign it with your own keystore before distributing it. Don't commit the keystore or credentials.

[GitHub Actions](https://github.com/aswew2432/MirrorStore/actions/workflows/android.yml?query=branch%3Aarena%2F181d4415-mirrorstore) runs both builds, unit tests and lint, and attaches a debug APK and real emulator screenshots. To reproduce the screenshots on a dedicated English-language emulator:

```sh
tools/capture-screenshots.sh app/build/outputs/apk/debug/app-debug.apk ./device-screenshots
```

The Kotlin project uses Compose, Hilt, Room, DataStore, OkHttp, and Coil. See the [device test checklist](docs/USER_GUIDE.md#device-test-checklist) for manual verification.

## Android 8–16 compatibility

| Android | How MirrorStore handles it |
| --- | --- |
| 8 / 8.1 (26–27) | Per-app unknown-source settings, notification channels, legacy signature checks, app-private downloads, and optional Downloads scanning. |
| 9 (28) | Uses `SigningInfo` for current certificate comparison and rotation history; declares foreground-service permission. |
| 10 (29) | Scoped storage: app-private downloads or optional publishing to `Download/MirrorStore` with `MediaStore`. |
| 11 (30) | Limited package visibility, no `QUERY_ALL_PACKAGES`. Use the file picker or a granted subfolder; Android restricts the Downloads root. |
| 12 / 12L (31–32) | Material You colors, tablet navigation rail, explicit PendingIntent mutability, and user-confirmed install sessions. |
| 13 (33) | Optional notification permission, system per-app languages, and package-source metadata for downloaded files. |
| 14 (34) | Declares the `dataSync` foreground-service type and permission. Preflights the target-SDK floor of 23 for new installs. |
| 15 (35) | Uses an explicit mutable install callback, handles the `dataSync` timeout and edge-to-edge, and preflights the target-SDK floor of 24. |
| 16 (36) | Compiles and targets API 36. Predictive back uses WebView history first. Android confirmation is opened from a visible tap or notification. |
