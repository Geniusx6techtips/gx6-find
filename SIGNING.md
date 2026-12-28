# GX6 Find — signing

Created by GeniusX6 (Adhip Pandey). Free and unlimited. Each GX6 app
has its **own** keystore and alias — never reuse another app's key.

`./build-apk.sh` always builds a debug-signed APK, and also a
release-signed APK when the owner's private keystore is present at:

```
release-keystore/gx6-find-release.keystore
release-keystore/keystore.properties
```

That folder is gitignored — **never commit the keystore or its
password**, and never paste either into chat, issues or logs.

**Backup rule:** copy the whole `release-keystore/` folder to two
offline places. If this key is lost, Android refuses updates signed
with a new key; users must uninstall/reinstall. Guard it like a
password.

Sideloaded APKs can still show a Play Protect "unknown app" warning
until distributed through Google Play or F-Droid — release signing
alone does not remove it. Install anyway only if the SHA-256 of the
APK matches the published checksum.

## Release certificate (v1.0, 2026-12-28)

SHA-256: `0B:8C:6F:F3:50:8E:77:F9:1C:EE:F3:BA:48:AA:DA:36:95:89:EA:C1:2E:55:D2:D4:AF:82:EF:46:5A:67:28:8D`
