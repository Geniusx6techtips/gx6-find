# Changelog

## 1.7 — 30 Dec 2026

Find GX6 — new name, same app, session/settings stay.

- Renamed from GX6 Find to **Find GX6**, part of the Aura GX6
  family lineup (job first, GX6 signature). Same package, same
  signing key, same saved Apple session and settings — installs
  over v1.6 and nothing is lost.
- v1.6 professional redesign verified intact: one-time tip sheet
  (Got it / Show next time), full-screen Apple page, signed-in
  session chip, Samsung Pass / Google Password Manager autofill
  support with password-manager settings, and stay-signed-in
  session persistence. Password still never stored by the app.

## 1.6 — 30 Dec 2026

Professional redesign. The giant sign-in banner is gone.

- One-time tip sheet on first run only: short bullets, **Got it**
  (never shows again), **Show next time** (hides for that launch),
  and a close button. After a successful sign-in it never returns.
  Settings → Password manager has a "Show sign-in tips" toggle.
  The legal/disclaimer text lives in Settings → About, not on the
  sign-in screen. An expired session now shows a slim one-line
  strip you can dismiss, not a half-screen block.
- GX design system throughout: gx-black app bar with the red "6"
  chip, GX6 Find title, Signed in / Sign in needed session chip,
  icon buttons for reload and more, full-screen Apple page,
  polished bottom navigation with selected pill, stroked cards,
  consistent spacing/typography, light and dark themes,
  accessibility labels and 48dp touch targets. People, Items and
  Settings screens match; empty states and the lock screen too.
- Loading progress bar, plus an offline/load-error screen with
  Try again and Open in browser instead of a blank page.
- Password-manager support: Android Autofill is enabled on the
  WebView (activity context + importantForAutofill), so Samsung
  Pass / Google Password Manager can offer to save and fill your
  Apple login on Apple's page. Settings → Password manager explains
  the two saves (session in the app, password in your manager) and
  opens autofill settings. GX6 Find still never sees, stores or
  fills your password. Honest limit: autofill inside an app's web
  page is controlled by the phone and Apple's page, so the save
  offer may not appear every time — the saved session still works.
- Session persistence, updater, licences and honest browser
  identity unchanged from v1.5. Same package, same signing key —
  installs over v1.5 keeping your saved session and settings.

## 1.5 — 30 Dec 2026

Stay signed in. Sign in once on Apple's page and GX6 Find now works
harder to keep that session saved on this phone, so reopening goes
straight to your devices — across closing the app, restarting the
phone and installing app updates.

- Session cookies are flushed to disk on every sign-in redirect hop,
  page start/commit/finish, every 30 seconds while open, and on
  pause/stop — a sudden process kill no longer loses a fresh sign-in.
- Apple sign-in popup windows are handled in the same WebView, so
  the session lands in the same store instead of being dropped.
- Reopening returns to your last Apple page (validated Apple https
  URL only); Settings shows the saved-session status and when the
  map last loaded.
- First-run wording now says: if Apple asks "Trust this browser?"
  or "Stay signed in?", choose Trust / Yes.
- If Apple expires the session, the app says so plainly and Apple's
  sign-in page is right there; sign-out now asks first and clears
  everything, including saved-page bookkeeping.
- Your Apple password is still never seen, stored or autofilled —
  only Apple's session cookies/web storage, on this phone only,
  excluded from backups (allowBackup=false), protected by your
  phone lock. Apple controls session expiry and may still ask you
  to sign in or enter a code again sometimes.
- Same package, same signing key — installs over v1.4 keeping your
  saved session and settings.

## 1.4 — 29 Dec 2026

New icon + clearer independent-app wording, same app. GX6 Find gets
the new GX6 family icon and plain independent/unofficial wording
throughout; your settings, saved session and updates keep working as
before.

- Removed browser user-agent spoofing entirely. WebViews now present
  an honest, default WebView user-agent to every site. Honest status:
  whether Apple's iCloud page loads and signs in with that honest
  user-agent is not device-tested / iCloud-load-unverified for v1.4 —
  if Apple's page refuses inside the app, use the Browser button in
  the top bar. The spoof will not be re-added.
- Clearer independent-app wording: disclaimer at the top of the
  README, in these release notes, in Settings → About, and on the
  Apple first-run screen. In-app titles are referential now, e.g.
  "Your Apple devices (Apple's page)".
- New GX6 family icon (gx-black tile, green radar rings, red centre
  and "6" chip) in every density plus matching adaptive
  foreground/background.
- The Me tab is now the Settings tab (same place, same settings).
  Palette shifted to original GX6 values.
- Map screen now shows "© OpenStreetMap contributors, data under
  ODbL" with a link to the licence.
- `THIRD-PARTY-LICENSES.md` added (Kotlin standard library,
  Apache-2.0; OpenStreetMap data, ODbL) with an in-app
  Open-source licences entry in Settings → About. Wording fixed:
  GX6 Find has no third-party app libraries, but the Kotlin standard
  library is bundled in the APK and is now credited.
- Same package, same signing key as v1.3 — installs over v1.3 as a
  normal update, keeping your data.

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
