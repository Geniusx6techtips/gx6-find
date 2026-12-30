// GX6 Find — SessionLogic JVM tests. Copyright (c) 2026 GeniusX6 (Adhip Pandey).
package com.geniusx6.gx6find

fun main() {
    var n = 0
    fun check(cond: Boolean, name: String) {
        n++; if (!cond) throw AssertionError("FAIL: $name")
    }
    // cookie marker detection (names only)
    check(SessionLogic.hasSessionCookie("webauth=abc; other=1"), "webauth")
    check(SessionLogic.hasSessionCookie("X=1; ds-web-session-token=zzz"), "ds-web-session")
    check(SessionLogic.hasSessionCookie("myacinfo=1"), "myacinfo")
    check(!SessionLogic.hasSessionCookie("sessionid=1; theme=dark"), "no marker")
    check(!SessionLogic.hasSessionCookie(null), "null cookie")
    check(!SessionLogic.hasSessionCookie(""), "blank cookie")
    check(!SessionLogic.hasSessionCookie("webauth"), "name without value still name match or not")
    // hosts
    check(SessionLogic.isAppleHost("https://www.icloud.com/find"), "icloud host")
    check(SessionLogic.isAppleHost("https://appleid.apple.com/auth"), "appleid host")
    check(!SessionLogic.isAppleHost("https://icloud.com.evil.example/find"), "lookalike host rejected")
    check(!SessionLogic.isAppleHost("https://example.com/find"), "non-apple host")
    // map / sign-in classification
    check(SessionLogic.isMapUrl("https://www.icloud.com/find"), "map url")
    check(SessionLogic.isMapUrl("https://www.icloud.com/find/"), "map url slash")
    check(!SessionLogic.isMapUrl("https://www.icloud.com/mail"), "mail not map")
    check(SessionLogic.isSignInUrl("https://appleid.apple.com/sign-in"), "sign-in url")
    check(SessionLogic.isSignInUrl("https://idmsa.apple.com/appleauth/auth/signin"), "idmsa url")
    check(!SessionLogic.isSignInUrl("https://www.icloud.com/find"), "map not sign-in")
    // restore URL safety
    check(SessionLogic.restoreUrl(null) == SessionLogic.FIND_URL, "restore null")
    check(SessionLogic.restoreUrl("https://www.icloud.com/find") == "https://www.icloud.com/find", "restore map")
    check(SessionLogic.restoreUrl("http://www.icloud.com/find") == SessionLogic.FIND_URL, "restore http rejected")
    check(SessionLogic.restoreUrl("https://evil.example/find") == SessionLogic.FIND_URL, "restore evil rejected")
    check(SessionLogic.restoreUrl("https://appleid.apple.com/sign-in") == SessionLogic.FIND_URL, "restore sign-in rejected")
    // status honesty
    check(SessionLogic.sessionStatus(false, 0, 1000) == "Not signed in yet", "status signed out")
    check(SessionLogic.sessionStatus(true, 0, 1000).contains("saved"), "status saved no load")
    check(SessionLogic.sessionStatus(true, 1000, 1000 + 5 * 60_000).contains("5 min ago"), "status last load")
    check(SessionLogic.agoText(30_000) == "just now", "ago just now")
    check(SessionLogic.agoText(2 * 3_600_000L) == "2 hr ago", "ago hours")
    // v1.6 tip sheet
    check(SessionLogic.shouldShowSignInTip(false,0,false,false), "tip first run")
    check(!SessionLogic.shouldShowSignInTip(true,0,false,false), "tip never when signed in")
    check(!SessionLogic.shouldShowSignInTip(false,5,false,false), "tip never after map load")
    check(!SessionLogic.shouldShowSignInTip(false,0,true,false), "tip Got it forever")
    check(!SessionLogic.shouldShowSignInTip(false,0,false,true), "tip show next time hides launch")
    println("SessionLogicTest: $n checks passed")
}
