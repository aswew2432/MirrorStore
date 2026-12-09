# MirrorStore user guide

[Back to the README](../README.md) · [Get the APK](https://github.com/aswew2432/MirrorStore/releases) · [Try the browser mockup](https://aswew2432.github.io/MirrorStore/)

## Create or share a catalog

- In **Apps** or **Games**, tap **Add to catalog**. Paste an HTTPS APKMirror page URL and enter the app name and package. Adding a bookmark does not visit the page. Edit the bookmark or its notes from the app detail screen. Icons are drawn from installed apps Android lets MirrorStore see, with initials as a fallback.
- In **Settings → Catalog**, import or export version 1 JSON through the Android document picker. Imports merge by exact package name and replace the entry's editable metadata. Favorites and installation history are not exported. The [starter catalog](../app/src/main/assets/catalog.json) is included in the app.
- To publish a catalog, host the same JSON at your own HTTPS URL and set it in Settings. MirrorStore contacts that source only when you tap **Load remote catalog now**. It does not follow redirects, accepts no APKMirror host as a feed, and preserves your existing personal notes during remote updates.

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

`category`, `featured`, and `notes` are optional. `Games` places an entry in the Games tab. Imports are validated before rows are changed (500 entries total, 1 MiB per JSON source). Resetting restores the starter entries and their notes but leaves the download queue and history alone.

## Download and install a package

1. Open an entry or search result and click through the actual website. In-app pages show **Powered by APKMirror** and **Open in browser**. WebView does not intercept resources, add scripts or styles, or change ads, and retains HTTPS, TLS, and Safe Browsing protections.
2. Tap the site's download link. When WebView offers a supported HTTPS package, **Save this package?** starts the transfer after your confirmation. Progress appears under **Library → Downloads**. If a site challenge or transfer cannot be handled, use **Open in browser** and download there.
3. For an external file, tap **Pick downloaded APK** in the Downloads library. For a loose split set, multi-select the base APK and its splits. To detect packages automatically, link an accessible folder; the library refreshes it on return. On Android 8–9 you can grant optional read permission to scan Downloads. On Android 11+, use a subfolder or the file picker instead of selecting the Downloads root.
4. Review the package name, size, minimum SDK, and signature comparison. If prompted, allow **Install unknown apps** for MirrorStore in Android settings. Tap **Install**, then **Continue in Android installer**, and approve or cancel the system prompt. With notifications enabled, you can reopen a pending confirmation from a notification. If the confirmation is lost, cancel the pending session in the Library and start a new review.
5. Check **Library → History** for the result. Settings control keeping or deleting MirrorStore's copy. The original file picked from another app is never removed.

### Compatibility and limits

MirrorStore accepts one APK, a matching loose split set, or an unencrypted `.apkm`/`.xapk` ZIP with APKs. The archive limit is 128 APKs and 2 GiB of APK payload. Known ABI-specific splits are selected together for the device or a supported preference. The app warns about OBB data but does not write it into other apps' directories. Android checks split completeness, compatibility, version, and signatures. Disabling MirrorStore's signature preview does not disable Android's verification. Only standard user-confirmed installation is supported.

## Project page

The [live project page](https://aswew2432.github.io/MirrorStore/) is served from `/docs` on `arena/181d4415-mirrorstore` with GitHub Pages. To test it locally, run `python3 -m http.server 4173 --directory docs` and visit `http://localhost:4173`. The browser mockup uses local sample data and cannot read or install APKs.

## Device test checklist

- On API 26 and API 36, open a bookmark and a non-ASCII search query. Check navigation, attribution, site content, and external browsing.
- Start a package transfer and check progress with notifications allowed and denied. Exercise the browser fallback, document picker, a linked folder, and loose split selection.
- Use a test APK signed with your own key. Check declining unknown-source access, canceling Android confirmation, a successful install, an update with the same signer, and a different-signer conflict. Confirm history and file retention.
- Try a compatible split set and a package with an unsupported ABI or minimum SDK. Check TalkBack, larger text, landscape, the tablet navigation rail, dark/AMOLED colors, and language changes.
