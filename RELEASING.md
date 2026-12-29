# GX6 Find — releasing a new version

Created by GeniusX6 (Adhip Pandey). Free and unlimited.

This is the exact, repeatable release process. The in-app updater
(v1.3+) reads GitHub Releases, so the tag and asset names below are
not decoration — get them exactly right or installed apps will not
see (or will not pick) the update.

**Signing key rule, first and always:** the release keystore lives
only in `release-keystore/` on the owner's machine (gitignored).
Never commit it, never upload it, never put it or its password in
GitHub Secrets, chat, issues or logs. Back the whole folder up in
two offline places (see `SIGNING.md`). If the key is lost, Android
refuses updates signed with a new key and every user must
uninstall/reinstall.

Replace `X.Y` with the new version (e.g. `1.4`) in every step.

## 1. Bump the version

Version name and code must match in both build files, and the code
must increase by 1 every release (Android refuses a lower/equal code
as an update):

- `build-apk.sh`: `VERSION_NAME="X.Y"` and `VERSION_CODE=<old + 1>`
- `app/build.gradle.kts`: `versionName = "X.Y"` and
  `versionCode = <old + 1>`
- `MainActivity.kt`: `FALLBACK_VERSION = "X.Y"` (only used if
  PackageManager fails, but keep it in step). The version shown in
  the Settings tab is read from the installed package, so there is no
  other in-app string to change.

## 2. Changelog

Add a `## X.Y — <date>` entry at the top of `CHANGELOG.md`, newest
first. Write the first lines as a plain summary for users: the
in-app update prompt shows a short summary of the GitHub release
notes (step 7), so keep those two consistent.

## 3. Build

```bash
./build-apk.sh
```

This produces the debug APK and, because the private release
keystore is present locally, the release-signed APK:

```
app/build/outputs/apk/release/gx6-find-vX.Y-release.apk
```

If it says "release keystore not present", stop — a debug-signed APK
must never be released; users could not update over it.

## 4. Verify the APK before it goes anywhere

Using `aapt2`/`apksigner` from the Android SDK build-tools (the same
ones `build-apk.sh` used):

```bash
aapt2 dump badging app/build/outputs/apk/release/gx6-find-vX.Y-release.apk | head -3
# package: name='com.geniusx6.gx6find' versionCode='<new code>' versionName='X.Y'
```

```bash
apksigner verify --verbose --print-certs \
  app/build/outputs/apk/release/gx6-find-vX.Y-release.apk
```

Check both:

- Verification succeeds (v2/v3 scheme true).
- The signer certificate SHA-256 digest is **identical** to the
  previous release APK and to the digest recorded in `SIGNING.md`.
  Same signer = Android accepts it as an update keeping user data.
  Different signer = stop, you signed with the wrong key.

## 5. Name the release asset and checksum it

The updater prefers an asset named exactly `GX6-Find-vX.Y.apk`:

```bash
cp app/build/outputs/apk/release/gx6-find-vX.Y-release.apk GX6-Find-vX.Y.apk
sha256sum GX6-Find-vX.Y.apk
```

Append that line to `SHA256SUMS.txt` (keep the previous lines; the
filename on the new line must be the asset name `GX6-Find-vX.Y.apk`
so users can verify the file they actually downloaded):

```bash
sha256sum GX6-Find-vX.Y.apk >> SHA256SUMS.txt
```

## 6. Push the source

Commit and push the source changes (version bump, changelog,
`SHA256SUMS.txt`, code, docs). Confirm `release-keystore/` is still
gitignored and nothing secret is in the commit:

```bash
git status
git check-ignore release-keystore/gx6-find-release.keystore
```

## 7. Create the GitHub release

Tag must be `vX.Y` (the updater parses the version from the tag),
title `GX6 Find X.Y`, and attach exactly these two files:
`GX6-Find-vX.Y.apk` and `SHA256SUMS.txt`. The release-notes body is
what users see summarised in the update prompt — start it with a
short plain-language summary, then detail.

With the GitHub CLI:

```bash
gh release create vX.Y GX6-Find-vX.Y.apk SHA256SUMS.txt \
  --title "GX6 Find X.Y" \
  --notes-file release-notes.md
```

(Or use the GitHub web UI: Releases → Draft a new release → tag
`vX.Y` → attach the same two files → Publish.) Never attach the
keystore or `keystore.properties`, and never add them to GitHub
Secrets — releases are built and signed locally, on purpose.

## 8. Verify what users and the updater will see

```bash
curl -s https://api.github.com/repos/Geniusx6techtips/gx6-find/releases/latest \
  | grep -E '"tag_name"|"name": "GX6-Find|"browser_download_url"'
```

- `tag_name` is `vX.Y`.
- The assets include `GX6-Find-vX.Y.apk` and `SHA256SUMS.txt` with
  `browser_download_url`s under `releases/download/vX.Y/`.

Then download the published asset the way a user would and verify
its checksum against the published sums:

```bash
curl -L -O https://github.com/Geniusx6techtips/gx6-find/releases/download/vX.Y/GX6-Find-vX.Y.apk
curl -L -O https://github.com/Geniusx6techtips/gx6-find/releases/download/vX.Y/SHA256SUMS.txt
sha256sum -c SHA256SUMS.txt --ignore-missing
# GX6-Find-vX.Y.apk: OK
```

Finally, on a phone with the previous version installed: Settings →
Updates → Check for updates should offer X.Y, download it, and
Android's installer should accept it as an update (saved Apple
session and settings kept). That one-tap Install prompt is expected
— sideloaded apps cannot install silently.

Done. The download page users are sent to is always:
https://github.com/Geniusx6techtips/gx6-find/releases/latest
