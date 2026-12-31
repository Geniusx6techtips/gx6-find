# Find GX6

> Find GX6 by GeniusX6 (Adhip Pandey) is an independent, unofficial app. It is not affiliated with, endorsed by, or sponsored by Apple, Google, Samsung, or the Home Assistant project. All product and company names are trademarks of their respective owners and are used only to describe compatibility.

**Find GX6 — a free finder for Android, by GeniusX6 (Adhip Pandey).**
Free and unlimited, like every GX6 app. No ads, no GX6 account, no
tracking, no analytics, and no third-party app libraries (the Kotlin
standard library bundled in the APK is credited in
`THIRD-PARTY-LICENSES.md`).

Find GX6 helps you find people, devices and nearby items from one
Android app: your Apple devices through Apple's own web page (see the
honest limit below), Home Assistant people and device trackers,
shared location links, Google/Samsung finder shortcuts, a nearby
Bluetooth item scan, and this phone's own location.

Created by **GeniusX6 (Adhip Pandey)**.

## Your Apple devices (Apple's page)

Apple gives Android no Find My API, and official "Sign in with Apple"
is identity-only — it cannot fetch your devices or locations. No
Android app — this one included — can truly join the Apple ecosystem
or the Find My network, natively show an iPhone or AirTag on its own
map, or use Precision Finding. Anyone claiming otherwise is faking it.

What Find GX6 does instead: the Devices tab opens Apple's own iCloud
page for your devices (`icloud.com/find`) inside the app, full-screen,
full-screen under a GX app bar (session chip, reload, more). A short
one-time tip sheet explains sign-in on first run — **Got it** dismisses
it forever. You sign in on Apple's page — Find GX6 never sees or
stores your password — and the
session is saved on this phone only, protected by your phone lock
(fingerprint, face or PIN; toggle in the Settings tab), so reopening
goes straight to your devices. Apple controls the session and may ask
you to sign in or enter a code again sometimes; if that code goes to
the lost iPhone, tap **Find Devices** at the bottom of Apple's
screen. The Settings tab shows whether a session is saved and signs
out (clearing cookies/storage) in one tap. Note: AirTags do not
appear on iCloud.com at all (Apple's rule).

**Honest status of v1.4:** this version removed browser user-agent
spoofing — the app now presents an honest WebView user-agent to every
site, including Apple's page and OpenStreetMap. Whether Apple's page
loads and signs in happily with that honest user-agent is
**not device-tested / iCloud-load-unverified** for v1.4 yet. If
Apple's page refuses inside the app, tap **Browser** in the top bar
to open the same page in your normal browser. The spoof will not be
re-added.

## Everything else in Find GX6

- **People / Devices → More → your Home Assistant** is an optional
  extra, never required: connect your HA server once (Settings tab)
  and every `person.*` and `device_tracker.*` shows with live/stale
  status, distance, battery and last-seen time.
- **People → shared links**: paste a Google Maps location-sharing
  link from family (works iPhone → Android) and tap their name to see
  them.
- **Devices → Google Find Hub / Samsung Find** one tap away (browser,
  because Google blocks sign-in inside apps).
- **Items → nearby scan**: hears AirTags, Tiles, SmartTags and AirPods
  cases over Bluetooth when they are physically near this phone, with
  a signal-strength finder screen (and optional vibration) to walk
  you to the item. Far-away items cannot be located from Android —
  see above.
- **This phone**: model, battery, GPS location, map, share-my-location.
  Map data © OpenStreetMap contributors, data under ODbL
  (https://www.openstreetmap.org/copyright).

## Download & install

Get the latest version from GitHub Releases:

**https://github.com/Geniusx6techtips/gx6-find/releases/latest**

1. Download `Find-GX6-vX.Y.apk` (the newest version) on your Android
   phone. Optionally check it against `SHA256SUMS.txt` from the same
   release — the SHA-256 of the file you downloaded must match.
2. Tap the downloaded file. Android will ask you to allow installs
   from your browser/files app once ("Install unknown apps") — allow
   it, then tap **Install**. Find GX6 is not on Google Play, so this
   one-time OK is normal for a sideloaded app. Play Protect may also
   show an "unknown app" warning; release signing alone does not
   remove it. Only install if the checksum matches.
3. Open Find GX6 and sign in once on Apple's page. If Apple asks
   "Trust this browser?" or "Stay signed in?", choose Trust / Yes —
   the session is saved on this phone only (never your password;
   Android Autofill is enabled so Samsung Pass / Google Password
   Manager can offer to save the login — see Settings → Password
   manager),
   so reopening goes straight to your devices, across restarts and
   updates. Apple controls the session and may re-ask sometimes.
   Remember the honest limit above — use the **Browser** button if
   Apple's page will not load inside the app.

Android 8.0 or newer. Free and unlimited, no ads, no account.

## Updates

From v1.3, Find GX6 updates itself from GitHub Releases:

- In the background it checks for a newer version at most once every
  6 hours, after the map is already up — it never blocks or covers
  the map, and stays silent unless an update is found. Tapping
  **Later** on an update prompt stops that version prompting again.
- Any time, **Settings → Updates → Check for updates** checks straight
  away and shows your current version and the result.
- When an update is found you see the new version and a short summary
  of the release notes. **Download & install** downloads the APK
  inside the app (with progress), then Android asks you to tap
  **Install** once. That one tap is an Android rule: sideloaded apps
  cannot install silently, and that's a good thing.
- The first time, Android may also ask you to allow Find GX6 to
  install apps ("Allow from this source"). Allow it once and the
  install continues where it left off; you can turn it off again any
  time in Android Settings. Updates keep your saved session, Home
  Assistant setup and saved people — no need to uninstall.
- No internet, GitHub rate-limiting, or a release with no APK
  attached: background checks stay silent, and a manual check tells
  you plainly what happened.

## Privacy

- Apple sign-in happens on Apple's own page; your password is never
  seen or stored by this app. Only Apple's session cookies are saved,
  on this phone only, behind your phone lock by default. One tap in
  Settings signs out and clears them.
- The Home Assistant token is encrypted with the Android Keystore and
  only sent to your own server over HTTPS.
- Location is read only when you tap for it and is never sent anywhere
  by this app.
- Bluetooth scanning is declared `neverForLocation`.
- WebViews use an honest, default WebView user-agent — no browser
  spoofing.

## Build

Needs JDK 17, the Kotlin compiler and Android SDK platform/build-tools
34. No Gradle or Android Studio required:

```bash
./build-apk.sh
# app/build/outputs/apk/debug/app-debug.apk
# app/build/outputs/apk/release/gx6-find-v1.4-release.apk  (if the
# private release keystore is present — see SIGNING.md)
```

Android 8.0+ (minSdk 26). Native Kotlin, programmatic GX6 UI, light +
dark mode. Map data © OpenStreetMap contributors, data under ODbL.

## F-Droid flavour

The `fdroid` Gradle flavour compiles the self-updater out
(`src/fdroid` stubs contain no update network code) and removes
`REQUEST_INSTALL_PACKAGES` and the update-APK provider in its
manifest overlay — updates come from F-Droid. `INTERNET` is kept in
both flavours because the core function opens Apple's own iCloud
device page (plus optional Home Assistant and maps); that dependency
on Apple's non-free service is a NonFreeNet anti-feature, declared
honestly in the F-Droid metadata. Build with
`./gradlew assembleFdroidRelease` (Gradle wrapper pinned with
`distributionSha256Sum`).

## Licence and trademarks

Find GX6 is licensed under the **MIT licence** — see `LICENSE`.
Copyright (c) 2026 GeniusX6 (Adhip Pandey). Third-party components
bundled in the APK are credited in `THIRD-PARTY-LICENSES.md`.

**Name protection is separate from code licence.** MIT grants rights
to the *code*, not to the *name*. "Find GX6" and the GeniusX6 name
identify this project and its official releases; forks and commercial
redistributions must not present themselves as Find GX6 or imply
endorsement by GeniusX6 (Adhip Pandey).

Find GX6 by GeniusX6 (Adhip Pandey) is an independent, unofficial app. It is not affiliated with, endorsed by, or sponsored by Apple, Google, Samsung, or the Home Assistant project. All product and company names are trademarks of their respective owners and are used only to describe compatibility.

Apple, Find My, iPhone, AirTag, AirPods and FaceTime are trademarks of Apple Inc., registered in the U.S. and other countries and regions. iCloud is a service mark of Apple Inc. Android is a trademark of Google LLC. Samsung, Galaxy and SmartTag are trademarks of Samsung Electronics. Home Assistant is a trademark of the Open Home Foundation / its respective owners.
