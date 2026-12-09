# MirrorStore

**Your apps. Your mirror.** A Material 3 storefront and user-confirmed APK installer for Android 8–16.

[![Android build](https://github.com/aswew2432/MirrorStore/actions/workflows/android.yml/badge.svg?branch=arena%2F181d4415-mirrorstore)](https://github.com/aswew2432/MirrorStore/actions/workflows/android.yml?query=branch%3Aarena%2F181d4415-mirrorstore)

[GitHub Actions builds](https://github.com/aswew2432/MirrorStore/actions/workflows/android.yml?query=branch%3Aarena%2F181d4415-mirrorstore) · [Project page setup](#project-page-and-mockup) · [Android compatibility](#android-816-behavior)

![MirrorStore project site showing the interactive Android storefront mockup](docs/assets/mirrorstore-mockup.png)

*Design mockup. It does not download files or install apps and is not a device screenshot.*

MirrorStore is a native Android storefront for a catalog you control. Catalog entries are bookmarks, not a copy of APKMirror's listings. Explore apps and games, save favorites and notes, browse APKMirror, and review downloaded APKs before handing them to Android's installer.

**Not affiliated with APKMirror or Google Play.** MirrorStore does not scrape, prefetch, or parse APKMirror pages. Searches open `https://www.apkmirror.com/?s=…` in the browser. In-app pages show **Powered by APKMirror** and **Open in browser**. WebView renders the site and its ads with no request interception, injected styles/scripts, or automated clicks. The normal HTTPS, Safe Browsing, and TLS protections remain enabled. MirrorStore contains no analytics; sites you visit may have their own cookies, ads, and privacy policies.

## Native Android screenshots

Captured from the actual debug build on an **Android 16 emulator** in [GitHub Actions run 48338281238](https://github.com/aswew2432/MirrorStore/actions/runs/48338281238). Select an image for the full-size PNG.

<p align="center">
  <a href="docs/assets/screenshots/app-home.png"><img src="docs/assets/screenshots/app-home.png" width="180" alt="Apps storefront"></a>
  <a href="docs/assets/screenshots/app-detail.png"><img src="docs/assets/screenshots/app-detail.png" width="180" alt="Firefox app detail"></a>
  <a href="docs/assets/screenshots/app-downloads.png"><img src="docs/assets/screenshots/app-downloads.png" width="180" alt="Downloads library"></a>
  <a href="docs/assets/screenshots/app-settings.png"><img src="docs/assets/screenshots/app-settings.png" width="180" alt="Settings"></a>
</p>

## Get the APK

1. Open the [Android workflow runs](https://github.com/aswew2432/MirrorStore/actions/workflows/android.yml?query=branch%3Aarena%2F181d4415-mirrorstore) and select a completed run.
2. Under **Artifacts**, download `mirrorstore-debug` for the APK and `mirrorstore-screenshots` for real PNG captures of the home, detail, Downloads, and Settings screens. Sign in to GitHub if prompted. The screenshots come from the **Android 16 emulator**, not the web mockup.
3. Unzip the APK artifact and run `adb install -r app-debug.apk`, or open the APK on your Android device and approve the system prompts.

The Android workflow runs on app changes and pull requests, checks unit tests and lint, and verifies the minified release build. For screenshots on your own dedicated English-language emulator, run `tools/capture-screenshots.sh app/build/outputs/apk/debug/app-debug.apk ./device-screenshots`. The script opens local app screens only.

## Project page and mockup

The project site is in [`docs/`](docs/). The browser mockup lets you switch between Store, Detail, Downloads, and Settings and try the dark theme without an Android device. The sample APK and install flow in that mockup do not represent a download or installation.

To publish the site with **GitHub Pages**, open [Settings → Pages](https://github.com/aswew2432/MirrorStore/settings/pages), choose **Deploy from a branch**, select **`arena/181d4415-mirrorstore`** and **`/docs`**, then **Save**. The public URL will be `https://aswew2432.github.io/MirrorStore/`. To preview locally:

```sh
python3 -m http.server 4173 --directory docs
```

Open `http://localhost:4173`. The site has no build step, external fonts, or analytics.

## Build and run locally

Use JDK 17 and Android Studio with the **Android 16 SDK (API 36)**. The checked-in Gradle Wrapper uses Gradle 8.13. On a command line, install the SDK with Android Studio's SDK Manager or `sdkmanager 'platforms;android-36' 'build-tools;35.0.0'`, accept the SDK licenses, and set `ANDROID_HOME` (or `sdk.dir` in `local.properties`). Dependency resolution requires access to Gradle distributions, Google Maven, Maven Central, and the Gradle Plugin Portal.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `gradlew.bat`. The debug application ID is `com.mirrorstore.debug`; the release ID is `com.mirrorstore`. `./gradlew :app:assembleRelease` builds an unsigned, R8-minified release; sign it with your own keystore before installing or distributing it. CI is configured to run both builds, unit tests, and lint, and to upload the debug APK.

## Add or import a catalog

- In **Apps** or **Games**, tap **Add to catalog**. Paste an HTTPS APKMirror page URL and enter the app name and package name. Adding a link does not visit it. Change the entry from its detail page. Icons are loaded from visible installed apps or drawn as initials (never downloaded from APKMirror).
- In **Settings → Catalog**, import or export version 1 JSON through Android's document picker. Import merges by exact package name and replaces that entry's editable metadata. Favorites and installation history are not exported. The bundled starter list is in [`app/src/main/assets/catalog.json`](app/src/main/assets/catalog.json).
- To publish a catalog, host the same JSON at your own HTTPS URL. Set that URL in Settings and tap **Load remote catalog now**. MirrorStore reads the file only on that explicit tap, does not follow redirects, and does not accept an APKMirror host as a feed. Remote updates preserve existing personal notes. Imports are validated before any rows are changed (500 entries total and 1 MiB per JSON source).

```json
{
  "version": 1,
  "entries": [
    {
      "name": "Firefox",
      "packageName": "org.mozilla.firefox",
      "apkmirrorUrl": "https://www.apkmirror.com/apk/mozilla/firefox/",
      "category": "Tools",
      "featured": true,
      "notes": ""
    }
  ]
}
```

`category`, `featured`, and `notes` are optional. `Games` places an entry in the Games tab. Resetting the catalog replaces entries and their notes with the starter list; it leaves the download queue and install history alone.

## Download and install

1. Open an entry or a search result and click through the real site yourself. A supported HTTPS file offered by WebView's `DownloadListener` gets a **Save this package?** prompt. Only confirming this prompt starts a transfer. OkHttp transfers that file in a `dataSync` foreground service; redirect targets must stay on APKMirror-owned hosts. When a link, site challenge, or transfer cannot be handled, use **Open in browser** and download there instead.
2. Watch progress in **Library → Downloads**. For an external file, choose **Pick downloaded APK**. For a loose split set, multi-select the base and its splits together. To detect files automatically, link an accessible folder; the library refreshes the list on return. On Android 8–9 you can also grant optional read permission to scan the top level of Downloads. On Android 11+, the system picker won't grant the Downloads root; pick the file or link a subfolder instead. Detection never installs a file or modifies the original.
3. Review the app, package, file count, size, minimum SDK, and pre-install signature result. Allow **Install unknown apps** for MirrorStore in Android Settings if requested. Choose **Install**, then **Continue in Android installer**, and approve or cancel in the system UI. If you leave the app, an optional notification can reopen the Android confirmation. If confirmation is lost, cancel the pending session in the Library and start another review.
4. The OS result appears in the review screen and **Library → History**. Settings can remove MirrorStore's copy after success or after an Android-reported failure. The original file picked from another app is not removed.

Supported inputs: a single APK, a matching loose APK split set, or an unencrypted `.apkm`/`.xapk` ZIP containing APKs. If a bundle also contains OBB game data, the review warns that only the APKs will be installed. MirrorStore does not write OBB data into other apps' directories. Archives are bounded (128 APKs and 2 GiB of APK payload). Known ABI-specific config splits are selected together for the device ABI or a supported preference. Supply the required feature/config splits for that release; Android makes the final determination about the complete set, signatures, version, and compatibility. Signature comparison only uses packages Android lets MirrorStore see. Turning off the preview check does **not** disable Android's signature verification. Standard user-confirmed installation is the only method in this build; the optional Shizuku and root modes are not implemented.

## Android 8–16 behavior

| Android | How MirrorStore handles it |
| --- | --- |
| 8 / 8.1 (26–27) | Minimum supported version. Per-app unknown-source settings and notification channels. Legacy signature query, app-private downloads, optional Downloads scanning with read permission. |
| 9 (28) | Uses `SigningInfo` for current certificate comparison and rotation history. Declares foreground-service permission. |
| 10 (29) | Uses scoped storage: app-private storage or optional `MediaStore.Downloads` publishing to `Download/MirrorStore`. External files use the document picker or a granted folder. |
| 11 (30) | Uses limited package visibility (launcher apps and a narrow explicit query), not `QUERY_ALL_PACKAGES`. SAF cannot grant the Downloads root; use a subfolder or a file picker. |
| 12 / 12L (31–32) | Material You dynamic colors, a tablet navigation rail, explicit PendingIntent mutability, and `USER_ACTION_REQUIRED` install sessions. Downloads start from a visible user action, not from the background. |
| 13 (33) | `POST_NOTIFICATIONS` is optional; progress and confirmation still appear in the app. Uses system per-app languages and marks installs as downloaded files. |
| 14 (34) | Foreground service declares `dataSync` and its specific permission. New installs below Android's target-SDK floor (23) are preflighted. |
| 15 (35) | Uses an explicit mutable PackageInstaller status callback. Handles the `dataSync` timeout by stopping transfers. Respects edge-to-edge and the higher target floor (24). |
| 16 (36) | Target and compile SDK are 36. NavHost uses predictive back; the WebView handles its own history before leaving the screen. Confirmation is opened from a visible tap or notification, not by launching an activity directly from the result receiver. |

## Code and checks

`ui` contains Material 3 screens and Hilt ViewModels; `data` contains Room, DataStore, and catalog repositories; `domain` defines storefront models. `web` owns URL policy, `download` owns transfers and file picking, and `installer` owns bounded APK/manifest inspection, split selection, and the PackageInstaller result journal. English and Spanish resources are included. All user data is stored locally unless a catalog is explicitly exported or a transfer is saved to shared Downloads.

Unit tests cover manifest parsing, archive handling, ABI/SDK/split compatibility, signing comparison, URL and filename validation, and Store ViewModel state and retry. For on-device validation:

- On API 26 and API 36, open a bookmark and a non-ASCII search query. Confirm navigation, site content, attribution and external browsing.
- Save an APK, open the Downloads queue, and check progress with notifications allowed and denied. Also exercise the browser → SAF fallback, a linked folder, and loose multi-select.
- Use a test APK signed with a key you control. Test declining unknown-source access, canceling Android confirmation, a successful install, a same-signer update, and a different-signer update. Confirm the correct history result and file retention behavior.
- Try a known compatible split set and an incompatible ABI/minimum SDK file. Check TalkBack, larger text, landscape/tablet navigation, dark/AMOLED colors and language changes.
