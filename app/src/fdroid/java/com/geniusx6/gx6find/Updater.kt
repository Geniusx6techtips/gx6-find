// Find GX6 — F-Droid flavour updater stub.
// The F-Droid build contains NO self-updater: updates come from
// F-Droid itself. This stub keeps the same API as the GitHub
// flavour's Updater so shared code compiles unchanged, but every
// entry point is a no-op that can never check for, download or
// install an APK. (INTERNET stays in this flavour only because the
// core Apple-device page, Home Assistant and maps need it — see
// README.) The fdroid manifest also removes
// REQUEST_INSTALL_PACKAGES and the update-APK provider.
// Copyright (c) 2026 GeniusX6 (Adhip Pandey) — free, unlimited.
package com.geniusx6.gx6find

import java.io.File

sealed class UpdateCheck {
    data class Ok(val release: ReleaseInfo) : UpdateCheck()
    data class Err(val message: String, val rateLimited: Boolean = false) : UpdateCheck()
}

object Updater {
    const val LATEST_API = ""
    const val RELEASES_PAGE = ""

    fun checkLatest(currentVersion: String): UpdateCheck =
        UpdateCheck.Err("Updates come from F-Droid.")

    fun downloadApk(
        asset: ReleaseAsset,
        dest: File,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ): File? = null
}
