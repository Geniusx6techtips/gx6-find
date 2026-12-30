// GX6 Find — saved Apple session logic (pure, JVM-testable).
//
// The app saves Apple's SESSION only (cookies + web storage set by
// Apple's own page). It never sees, stores or autofills the Apple
// password, and never intercepts login fields.
// Copyright (c) 2026 GeniusX6 (Adhip Pandey) — free, unlimited.
package com.geniusx6.gx6find

object SessionLogic {

    const val FIND_URL = "https://www.icloud.com/find"

    // Cookie names Apple sets for a signed-in web session. Matching is
    // by name only — cookie values are never read, logged or stored
    // by this app; Android's CookieManager owns them.
    private val sessionMarkers = listOf(
        "webauth", "ds-web-session", "session-token", "aasp", "myacinfo"
    )

    /** True if a Cookie header contains an Apple session cookie name. */
    fun hasSessionCookie(cookieHeader: String?): Boolean {
        if (cookieHeader.isNullOrBlank()) return false
        for (part in cookieHeader.split(";")) {
            if (!part.contains("=")) continue
            val name = part.substringBefore("=").trim().lowercase()
            if (name.isNotEmpty() && sessionMarkers.any { name.contains(it) }) return true
        }
        return false
    }

    private fun hostOf(url: String?): String {
        if (url.isNullOrBlank()) return ""
        val afterScheme = url.substringAfter("://", "")
        return afterScheme.substringBefore("/").substringBefore(":")
            .substringBefore("?").lowercase()
    }

    fun isAppleHost(url: String?): Boolean {
        val host = hostOf(url)
        return host == "icloud.com" || host.endsWith(".icloud.com") ||
            host == "apple.com" || host.endsWith(".apple.com")
    }

    /** Apple's device map page (signed-in destination). */
    fun isMapUrl(url: String?): Boolean {
        if (url.isNullOrBlank() || !isAppleHost(url)) return false
        val path = url.substringAfter(hostOf(url), "").substringBefore("?")
        return path.startsWith("/find")
    }

    /** Apple sign-in / verification pages (session missing or expired). */
    fun isSignInUrl(url: String?): Boolean {
        if (url.isNullOrBlank() || !isAppleHost(url)) return false
        val u = url.lowercase()
        return u.contains("appleid.") || u.contains("idmsa") ||
            u.contains("/signin") || u.contains("sign-in") ||
            u.contains("/auth") || u.contains("two-factor") ||
            u.contains("verification")
    }

    /**
     * URL to reopen on launch: the last Apple page only if it is a
     * safe https Apple URL, otherwise the device map. Never restores
     * a sign-in URL (Apple redirects there itself if needed) and
     * never a non-Apple URL.
     */
    fun restoreUrl(lastUrl: String?): String {
        if (lastUrl.isNullOrBlank()) return FIND_URL
        if (!lastUrl.startsWith("https://")) return FIND_URL
        if (!isAppleHost(lastUrl)) return FIND_URL
        if (isSignInUrl(lastUrl)) return FIND_URL
        return lastUrl
    }

    /**
     * Honest session state for Settings. A saved cookie means a
     * session was saved on this phone; Apple may still have expired
     * it server-side, so this never claims a guaranteed live login.
     */
    fun sessionStatus(saved: Boolean, lastMapLoadMs: Long, nowMs: Long): String = when {
        !saved -> "Not signed in yet"
        lastMapLoadMs <= 0L -> "Apple session saved on this phone"
        else -> "Apple session saved on this phone • map last loaded " +
            agoText(nowMs - lastMapLoadMs)
    }

    /**
     * v1.6 one-time tip sheet: first run only. Never after a saved
     * session / successful map load, never after "Got it", and
     * "Show next time" hides it for that launch only.
     */
    fun shouldShowSignInTip(
        sessionSaved: Boolean, lastMapLoadMs: Long,
        dismissedForever: Boolean, hiddenThisLaunch: Boolean
    ): Boolean = !sessionSaved && lastMapLoadMs <= 0L &&
        !dismissedForever && !hiddenThisLaunch

    fun agoText(ageMs: Long): String = when {
        ageMs < 60_000L -> "just now"
        ageMs < 3_600_000L -> "${ageMs / 60_000L} min ago"
        ageMs < 86_400_000L -> "${ageMs / 3_600_000L} hr ago"
        else -> "${ageMs / 86_400_000L} days ago"
    }
}
