# GX6 Find

**Apple-first finder for Android — open it, see your Apple devices.**
Free and unlimited, like every GX6 app. No ads, no GX6 account, no
tracking, no analytics, zero third-party dependencies.

GX6 Find opens straight into Apple's own Find My, full-screen. Sign in
once with your Apple account on Apple's page; the session is saved on
this phone only, so reopening the app goes straight to your devices on
the map — no Home Assistant or anything else required. The saved
sign-in is protected by your phone lock (fingerprint, face or PIN;
toggle in the Me tab).

Created by **GeniusX6 (Adhip Pandey)**.

## The honest Apple limit

Apple gives Android no Find My API, and official "Sign in with Apple" is
identity-only — it cannot fetch your devices or locations. No Android
app — this one included — can truly join the Apple ecosystem or the Find
My network, natively show an iPhone or AirTag on its own map, or use
Precision Finding. Anyone claiming otherwise is faking it. Apple's own
iCloud Find My page inside this app, with your session saved, is the
closest real thing.

What GX6 Find does instead, all in one iPhone-style app:

- **Devices (opens on launch) → Apple Find My** is Apple's own Find My
  page (`icloud.com/find`) inside the app, full-screen, with Reload and
  open-in-browser in the top bar. You sign in on Apple's page — GX6 Find
  never sees or stores your password — and the session is saved on this
  phone only, so reopening goes straight to the map: Play Sound, Lost
  Mode, Erase, the real thing. Apple controls the session and may ask
  you to sign in or enter a code again sometimes; if that code goes to
  the lost iPhone, tap **Find Devices** at the bottom of Apple's screen.
  The Me tab shows whether a session is saved, protects it with your
  phone lock, and signs out (clearing cookies/storage) in one tap.
  Note: AirTags do not appear on iCloud.com at all (Apple's rule).
- **People / Devices → More → your Home Assistant** is an optional extra,
  never required: connect your HA server once (Me tab) and every
  `person.*` and `device_tracker.*` shows with live/stale status,
  distance, battery and last-seen time.
- **People → shared links**: paste a Google Maps location-sharing link
  from family (works iPhone → Android) and tap their name to see them.
- **Devices → Google Find Hub / Samsung Find** one tap away (browser,
  because Google blocks sign-in inside apps).
- **Items → nearby scan**: hears AirTags, Tiles, SmartTags and AirPods
  cases over Bluetooth when they are physically near this phone, with a
  signal-strength finder screen (and optional vibration) to walk you to
  the item. Far-away items cannot be located from Android — see above.
- **This phone**: model, battery, GPS location, map, share-my-location.

## Download & install

Get the latest version from GitHub Releases:

**https://github.com/Geniusx6techtips/gx6-find/releases/latest**

1. Download `GX6-Find-vX.Y.apk` (the newest version) on your Android
   phone. Optionally check it against `SHA256SUMS.txt` from the same
   release — the SHA-256 of the file you downloaded must match.
2. Tap the downloaded file. Android will ask you to allow installs
   from your browser/files app once ("Install unknown apps") — allow
   it, then tap **Install**. GX6 Find is not on Google Play (yet), so
   this one-time OK is normal for a sideloaded app. Play Protect may
   also show an "unknown app" warning; release signing alone does not
   remove it. Only install if the checksum matches.
3. Open GX6 Find and sign in once on Apple's page. The session is
   saved on your phone only, protected by your phone lock, so next
   time it opens straight to your devices. Remember the honest Apple
   limit above: this is Apple's own Find My page inside the app —
   Apple gives Android no Find My API, so no Android app can natively
   show an iPhone or AirTag on its own map or join the Find My
   network.

Android 8.0 or newer. Free and unlimited, no ads, no account.

## Updates

From v1.3, GX6 Find updates itself from GitHub Releases:

- In the background it checks for a newer version at most once every
  6 hours, after the Apple map is already up — it never blocks or
  covers the map, and stays silent unless an update is found. Tapping
  **Later** on an update prompt stops that version prompting again.
- Any time, **Me → Updates → Check for updates** checks straight away
  and shows your current version and the result.
- When an update is found you see the new version and a short summary
  of the release notes. **Download & install** downloads the APK
  inside the app (with progress), then Android asks you to tap
  **Install** once. That one tap is an Android rule: sideloaded apps
  cannot install silently, and that's a good thing.
- The first time, Android may also ask you to allow GX6 Find to
  install apps ("Allow from this source"). Allow it once and the
  install continues where it left off; you can turn it off again any
  time in Android Settings. Updates keep your saved Apple session,
  Home Assistant setup and saved people — no need to uninstall.
- No internet, GitHub rate-limiting, or a release with no APK
  attached: background checks stay silent, and a manual check tells
  you plainly what happened.

## Privacy

- Apple sign-in happens on Apple's own page; your password is never seen
  or stored by this app. Only Apple's session cookies are saved, on this
  phone only, behind your phone lock by default. One tap in Me signs out
  and clears them.
- The Home Assistant token is encrypted with the Android Keystore and
  only sent to your own server over HTTPS.
- Location is read only when you tap for it and is never sent anywhere
  by this app.
- Bluetooth scanning is declared `neverForLocation`.

## Build

Needs JDK 17, the Kotlin compiler and Android SDK platform/build-tools
34. No Gradle or Android Studio required:

```bash
./build-apk.sh
# app/build/outputs/apk/debug/app-debug.apk
# app/build/outputs/apk/release/gx6-find-v1.3-release.apk  (if the
# private release keystore is present — see SIGNING.md)
```

Android 8.0+ (minSdk 26). Native Kotlin, programmatic iOS-style UI,
light + dark mode. Map tiles © OpenStreetMap contributors.

## Licence

MIT — see `LICENSE`. "Find My", "AirTag", "iPhone" and "AirPods" are
Apple trademarks; GX6 Find is an independent app, not affiliated with
or endorsed by Apple.
