# Changelog

## 1.3 — 29 Dec 2026

In-app updater. GX6 Find now keeps itself up to date from GitHub
Releases — no more hunting for the newest APK by hand.

- Background check on launch, at most once every 6 hours, after the
  Apple map is already up. It never delays or covers the map and
  stays silent unless a newer version is found; tapping "Later" stops
  that version prompting again.
- Me → Updates shows your current version and a "Check for updates"
  button that checks straight away and reports the result, including
  plain-language errors (no internet, GitHub rate-limiting).
- An update prompt shows the new version and a short summary of the
  release notes. "Download & install" downloads the APK inside the
  app with progress, checks the download size, then hands it to
  Android's installer. Android asks you to tap Install once —
  sideloaded apps can't install silently, and that's a good thing.
  The first time, Android may ask you to allow GX6 Find to install
  apps; allow it once and the install continues where it left off.
- Version comparison is numeric (1.10 is newer than 1.9) and the
  updater picks the `GX6-Find-vX.Y.apk` release asset.
- Everything from v1.2 unchanged: opens straight into Apple Find My
  with the saved session and phone-lock protection, Home Assistant
  people live/stale, shared links, nearby Bluetooth item scan. The
  honest Apple limit is unchanged too — Apple gives Android no Find
  My API, so Apple's own page inside the app remains the closest
  real thing.

## 1.2 — 29 Dec 2026

Apple-first. Opens straight into Apple Find My — Home Assistant is now
an optional extra, never required and not the headline.

- Launch goes directly to Apple's own iCloud Find My, full-screen, no
  extra tap. People / Devices / Items / Me tabs remain; the old Devices
  extras (Home Assistant devices, Google/Samsung finders, this phone)
  live behind "More" in the top bar.
- Saved Apple session: cookies + DOM storage persist on this phone
  (flushed on page finish and when the app pauses), and the Apple page
  is kept alive across tab switches, so reopening goes straight to the
  map. Reload and open-in-browser fallback in the top bar.
- Honest limit, in-app and here: Apple gives Android no Find My API and
  "Sign in with Apple" is identity-only, so a truly native Apple
  tracker on Android is impossible. Apple controls the saved session
  and may ask for sign-in or a code again sometimes; if a code goes to
  the lost iPhone, Apple's "Find Devices" path is the workaround.
  GX6 Find never sees or stores your Apple password.
- First-run / signed-out explanation on the Apple screen; Me shows
  "Apple session saved on this phone" vs "Not signed in yet" (from
  cookies — Apple may still expire it server-side) with one-tap
  sign-out that clears cookies and storage.
- The saved session is protected by your phone lock (fingerprint, face
  or PIN) by default, with a Me-tab toggle to turn it off. If no phone
  lock is set, the app warns instead of locking you out.
- All v1.1 features kept: Home Assistant people live/stale, shared
  links, nearby Bluetooth item scan, this-phone card.

## 1.0 — 28 Dec 2026

First release.

- People / Devices / Items / Me tabs, iPhone-style, light + dark.
- Apple Find My (iCloud) inside the app, with browser fallback and
  one-tap sign-out; honest in-app explanation of Apple's limits.
- Native Home Assistant people + device trackers: distance, battery,
  last seen, OpenStreetMap view, directions. Token Keystore-encrypted.
- Saved Google Maps location-sharing links for people.
- Google Find Hub and Samsung Find shortcuts.
- Nearby Bluetooth item scan (AirTag / Find My item, Tile, SmartTag,
  AirPods) with signal-strength finder screen + vibration guide.
- This phone: model, battery, GPS, share location.
- Zero dependencies, no ads, no tracking. Release-signed.

## 1.1 — 28 Dec 2026

- People/Devices now stay live: Home Assistant is re-checked every
  15 seconds while the tab is open, scroll position is kept, and a
  "Refresh now" button + last-checked line were added.
- Every person/device row now says ● Live / ● Recent /
  ● Stale — phone not reporting, so a phone that stopped sending
  location to HA is obvious instead of looking live.
