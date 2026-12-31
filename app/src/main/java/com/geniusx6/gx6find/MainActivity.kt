// Find GX6 by GeniusX6 (Adhip Pandey) — finder for Android (v1.7).
//
// Opens Apple's own iCloud page for your devices, full-screen, with
// the sign-in session saved on this phone so reopening goes straight to
// the map. The one honest limit Apple forces: Apple gives Android no
// Find My API and "Sign in with Apple" is identity-only, so no Android
// app can natively join the Apple ecosystem or Find My network. Apple's
// own page inside this app is the closest real thing — Apple handles the
// sign-in, this app never sees or stores your password, and Apple
// controls how long the saved session lasts. Home Assistant people,
// Google/Samsung finders and the nearby Bluetooth scan remain as
// optional extras, never required. v1.4 removes browser user-agent
// spoofing (honest WebView user-agent), adds the new GX6 family icon,
// renames the Me tab to Settings, and adds clearer independent-app
// wording. v1.5 hardens saved-session persistence (aggressive cookie
// flushing, popup sign-in windows, last-page restore) so sign-in
// sticks across close/reopen, reboot and updates. v1.6 is a
// professional UI redesign: one-time dismissible sign-in tip (never a
// half-screen banner), GX app bar with session chip, full-screen
// Apple page, polished tabs/cards, loading + offline states, and
// Android Autofill enabled on the WebView so the phone's own password
// manager (Samsung Pass / Google Password Manager) can offer to save
// and fill the Apple login — the app itself still never sees, stores
// or fills the password. v1.3 added an in-app updater that
// checks GitHub Releases in the background (throttled, never blocking
// the map) and can download + hand an update to Android's
// installer — one Install tap, as sideloaded apps cannot install
// silently.
// Copyright (c) 2026 GeniusX6 (Adhip Pandey) — free, unlimited.
package com.geniusx6.gx6find

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.bluetooth.BluetoothAdapter
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.autofill.AutofillManager
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebResourceError
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.max

class MainActivity : Activity() {

    private lateinit var store: Store
    private lateinit var ble: BleScanner
    private val io = Executors.newSingleThreadExecutor()
    // Separate thread for update checks/downloads so a slow download
    // never queues behind (or blocks) Home Assistant refreshes.
    private val updateIo = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    // v1.3 updater state
    private var updateBusy = false            // check or download running
    private var updateDialogShowing = false
    private var pendingUpdatePrompt: ReleaseInfo? = null // found while locked
    private var pendingInstallFile: File? = null          // downloaded, awaiting permission
    private var awaitingInstallPermission = false
    private var downloadCancelled = false
    private var updateStatusText = ""
    private var updateStatusView: TextView? = null
    private var updateCheckButton: Button? = null

    private var tab = 1 // launch into Devices tab (your Apple devices, Apple's page)
    // Persistent Apple WebView: created once, kept alive across tab
    // switches (detached, never destroyed) so the saved Apple session
    // and map state survive navigation.
    private var appleWeb: WebView? = null
    private var appleProgress: ProgressBar? = null
    private var appleUnlocked = false
    private var appleAuthInProgress = false
    private var appleBannerShown: Boolean? = null
    // v1.6 tip sheet: "Show next time" hides for this launch only.
    private var tipHiddenThisLaunch = false
    private var expiredStripHidden = false
    private var appleErrorView: View? = null
    private var appleStatusChip: TextView? = null
    private var overlayKind = ""

    private lateinit var root: FrameLayout
    private lateinit var contentHost: FrameLayout
    private var overlay: View? = null
    private var overlayCleanup: (() -> Unit)? = null

    private var haEntities: List<HaEntity> = emptyList()
    private var haStatus: String = ""
    private var haLoading = false
    private var haLastFetchMs = 0L

    private var myLocation: Location? = null
    private var pendingAfterPermission: (() -> Unit)? = null
    private var itemsListHost: LinearLayout? = null
    private var itemsStatusView: TextView? = null
    private var lastItemsRenderMs = 0L

    // Palette (original GX6 neutrals and accents)
    private val dark get() =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    // GX design system: gx-black, red "6" chip, green accent.
    private val gxBlack get() = Color.parseColor("#0B0E14")
    private val bg get() = if (dark) gxBlack else Color.parseColor("#F4F6F9")
    private val cardBg get() = if (dark) Color.parseColor("#161C26") else Color.WHITE
    private val textMain get() = if (dark) Color.WHITE else Color.parseColor("#11141A")
    private val textSub get() = if (dark) Color.parseColor("#9AA4B2") else Color.parseColor("#66707E")
    private val divider get() = if (dark) Color.parseColor("#262E3B") else Color.parseColor("#E3E8EF")
    private val green get() = Color.parseColor("#22C55E")
    private val blue get() = Color.parseColor("#1473E6")
    private val red get() = Color.parseColor("#E8262D")
    private val orange get() = Color.parseColor("#E8890C")
    private val purple get() = Color.parseColor("#8B5CF6")

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private var savedWebState: Bundle? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedWebState = savedInstanceState?.getBundle("apple_web")
        if (savedInstanceState != null) {
            // Recreation (not a cold launch): return to the tab in use.
            tab = savedInstanceState.getInt("tab", 1)
            appleUnlocked = savedInstanceState.getBoolean("apple_unlocked", false)
        }
        store = Store(this)
        ble = BleScanner(this)
        window.statusBarColor = gxBlack
        window.navigationBarColor = cardBg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            if (dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        root = FrameLayout(this).apply { setBackgroundColor(bg) }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentHost = FrameLayout(this)
        column.addView(contentHost, LinearLayout.LayoutParams(-1, 0, 1f))
        column.addView(tabBar())
        root.addView(column, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        if (hasLocationPermission()) fetchMyLocation(renderAfter = false)
        render()
        // Home Assistant is an optional extra in v1.2 — never required,
        // and never allowed to delay or replace the Apple map.
        if (tab == 0 && store.haUrl.isNotBlank() && store.haToken.isNotBlank()) refreshHa()
        // v1.3 updater: check GitHub Releases in the background, a
        // moment after the Apple map is up. Throttled to once per
        // 6 hours, silent unless a newer version is found, and never
        // blocks or covers the map on launch.
        main.postDelayed({ backgroundUpdateCheck() }, 2_500)
    }

    private val autoRefresh = object : Runnable {
        override fun run() {
            // People/Devices stay live while you watch them: re-check HA
            // every 15 seconds. (HA can only show what the phones send —
            // a stale phone stays stale, and its row says so.)
            if (haConfigured() && tab == 0 && overlay == null) refreshHa()
            main.postDelayed(this, 15_000)
        }
    }

    // v1.5: flush the saved Apple session to disk regularly while the
    // app is open, so a sudden process kill cannot lose a fresh
    // sign-in. Cookies only — never the password.
    private val sessionFlush = object : Runnable {
        override fun run() {
            flushSession()
            main.postDelayed(this, 30_000)
        }
    }

    private fun flushSession() {
        try { CookieManager.getInstance().flush() } catch (e: Exception) { }
    }

    override fun onResume() {
        super.onResume()
        main.removeCallbacks(autoRefresh)
        main.postDelayed(autoRefresh, 15_000)
        main.removeCallbacks(sessionFlush)
        main.postDelayed(sessionFlush, 30_000)
        // Back from Android Settings after allowing installs: finish
        // the update we already downloaded, no re-download needed.
        if (awaitingInstallPermission) {
            awaitingInstallPermission = false
            val file = pendingInstallFile
            if (file != null && canInstallPackages()) {
                pendingInstallFile = null
                main.postDelayed({ launchInstaller(file) }, 400)
            } else if (file != null) {
                setUpdateStatus(
                    "Update downloaded, but Android still needs your OK to let " +
                        "Find GX6 install it. Tap “Check for updates” and try again " +
                        "when you're ready."
                )
                toast("Install not allowed yet, so the update was not installed.")
            }
        } else if (pendingUpdatePrompt != null && !appleLockRequired()) {
            val release = pendingUpdatePrompt
            pendingUpdatePrompt = null
            if (release != null) main.postDelayed({ showUpdatePrompt(release) }, 600)
        }
    }

    override fun onPause() {
        main.removeCallbacks(autoRefresh)
        main.removeCallbacks(sessionFlush)
        // Persist the Apple session cookies + last page to disk so a
        // process kill or reboot does not lose the saved sign-in.
        flushSession()
        appleWeb?.url?.let { if (SessionLogic.isAppleHost(it)) store.lastAppleUrl = it }
        super.onPause()
    }

    override fun onStop() {
        flushSession()
        super.onStop()
        // Re-lock the saved Apple session when the app leaves the
        // foreground — but not while the unlock prompt itself (or a
        // browser fallback we just opened) is in front.
        if (!appleAuthInProgress) appleUnlocked = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
        outState.putBoolean("apple_unlocked", appleUnlocked)
        appleWeb?.let { web ->
            val b = Bundle()
            try { web.saveState(b); outState.putBundle("apple_web", b) } catch (e: Exception) { }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 77) {
            appleAuthInProgress = false
            if (resultCode == Activity.RESULT_OK) {
                appleUnlocked = true
                if (tab == 1) render()
                // An update found while locked prompts only now.
                val release = pendingUpdatePrompt
                pendingUpdatePrompt = null
                if (release != null) main.postDelayed({ showUpdatePrompt(release) }, 600)
            } else {
                toast("Not unlocked. Your Apple devices page stays locked until you unlock it.")
            }
        }
    }

    override fun onDestroy() {
        ble.stop()
        flushSession()
        appleWeb?.let { web ->
            (web.parent as? ViewGroup)?.removeView(web)
            web.stopLoading(); web.destroy()
        }
        appleWeb = null
        overlayCleanup?.invoke()
        downloadCancelled = true
        io.shutdownNow()
        updateIo.shutdownNow()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val web = appleWeb
        when {
            overlay != null -> closeOverlay()
            tab == 1 && appleUnlocked && web != null && web.canGoBack() -> web.goBack()
            else -> super.onBackPressed()
        }
    }

    // ---------- small UI helpers ----------

    private fun rounded(color: Int, radiusDp: Int = 16): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radiusDp).toFloat()
        }

    private fun stroked(color: Int, radiusDp: Int = 20): GradientDrawable =
        GradientDrawable().apply {
            setColor(color); cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), divider)
        }

    /** Red "6" brand chip. */
    private fun sixChip(sizeDp: Int = 34): TextView = TextView(this).apply {
        text = "6"; gravity = Gravity.CENTER
        setTextColor(Color.WHITE); textSize = (sizeDp * 0.55f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        background = rounded(red, 10)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        contentDescription = "Find GX6"
    }

    private fun iconButton(iconRes: Int, desc: String, tint: Int, onClick: () -> Unit): ImageView =
        ImageView(this).apply {
            setImageResource(iconRes); setColorFilter(tint)
            contentDescription = desc
            isClickable = true; isFocusable = true
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            setOnClickListener { onClick() }
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setLineSpacing(0f, 1.15f)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = stroked(cardBg)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(16), dp(6), dp(16), dp(6))
        }
    }

    private fun sectionTitle(text: String): TextView = label(text.uppercase(), 12f, textSub, true).apply {
        letterSpacing = 0.06f
        setPadding(dp(32), dp(18), dp(16), dp(2))
    }

    private fun pageTitle(title: String, subtitle: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(4))
            addView(label(title, 28f, textMain, true))
            addView(label(subtitle, 14f, textSub).apply { setPadding(0, dp(2), 0, 0) })
        }

    private fun iconCircle(iconRes: Int, bgColor: Int, sizeDp: Int = 40): FrameLayout {
        val host = FrameLayout(this).apply {
            background = rounded(bgColor, sizeDp / 2)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }
        host.addView(ImageView(this).apply {
            setImageResource(iconRes); setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
        })
        return host
    }

    private fun row(
        iconRes: Int, iconColor: Int, title: String, subtitle: String,
        onClick: (() -> Unit)? = null, onLongClick: (() -> Unit)? = null
    ): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            minimumHeight = dp(56)
            if (onClick != null) { isClickable = true; setOnClickListener { onClick() } }
            if (onLongClick != null) setOnLongClickListener { onLongClick(); true }
        }
        r.addView(iconCircle(iconRes, iconColor))
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        texts.addView(label(title, 16f, textMain, true))
        if (subtitle.isNotBlank()) texts.addView(label(subtitle, 13f, textSub))
        r.addView(texts)
        if (onClick != null) r.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron); setColorFilter(textSub)
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
        })
        return r
    }

    private fun dividerLine(): View = View(this).apply {
        setBackgroundColor(divider)
        layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply {
            setMargins(dp(52), dp(2), 0, dp(2))
        }
    }

    private fun primaryButton(text: String, color: Int = green, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text; textSize = 16f; isAllCaps = false
            setTextColor(Color.WHITE)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = rounded(color, 14)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply {
                setMargins(0, dp(10), 0, dp(2))
            }
            setOnClickListener { onClick() }
        }

    private fun secondaryButton(text: String, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text; textSize = 15f; isAllCaps = false
            setTextColor(blue)
            background = rounded(if (dark) Color.parseColor("#2A303B") else Color.parseColor("#E2E8F0"), 14)
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(-1, dp(50)).apply {
                setMargins(0, dp(8), 0, dp(2))
            }
            setOnClickListener { onClick() }
        }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    // ---------- tab bar + rendering ----------

    private fun tabBar(): LinearLayout {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(View(this).apply {
            setBackgroundColor(divider)
            layoutParams = LinearLayout.LayoutParams(-1, dp(1))
        })
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(cardBg)
            setPadding(dp(8), dp(6), dp(8), dp(10))
        }
        outer.addView(bar)
        val tabs = listOf(
            Triple(R.drawable.ic_people, "People", 0),
            Triple(R.drawable.ic_devices, "Devices", 1),
            Triple(R.drawable.ic_items, "Items", 2),
            Triple(R.drawable.ic_me, "Settings", 3)
        )
        for ((icon, name, index) in tabs) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, dp(56), 1f)
                    .apply { setMargins(dp(4), 0, dp(4), 0) }
                setPadding(0, dp(6), 0, dp(4))
                isClickable = true; isFocusable = true
                contentDescription = name
                setOnClickListener {
                    if (tab != index) {
                        tab = index
                        if (index != 2) ble.stop()
                        rebuildChrome()
                        render()
                        if (index == 0 && haConfigured() &&
                            System.currentTimeMillis() - haLastFetchMs > 20_000
                        ) refreshHa()
                    }
                }
            }
            cell.tag = "tab_$index"
            cell.addView(ImageView(this).apply {
                setImageResource(icon)
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            })
            cell.addView(label(name, 11f, textSub, true).apply {
                setPadding(0, dp(2), 0, 0)
            })
            bar.addView(cell)
        }
        outer.tag = "tabbar"
        return outer
    }

    private fun rebuildChrome() {
        val column = root.getChildAt(0) as LinearLayout
        column.removeViewAt(1)
        column.addView(tabBar())
        paintTabs()
    }

    private fun paintTabs() {
        val column = root.getChildAt(0) as LinearLayout
        val outer = column.getChildAt(1) as LinearLayout
        val bar = outer.getChildAt(1) as LinearLayout
        for (i in 0 until bar.childCount) {
            val cell = bar.getChildAt(i) as LinearLayout
            val selected = i == tab
            cell.background = if (selected)
                rounded(if (dark) Color.parseColor("#12351F") else Color.parseColor("#DCF5E4"), 16)
                else null
            (cell.getChildAt(0) as ImageView).setColorFilter(if (selected) green else textSub)
            (cell.getChildAt(1) as TextView).setTextColor(if (selected) green else textSub)
        }
    }

    private var lastRenderedTab = -1

    private fun render() {
        paintTabs()
        if (tab == 1) {
            // Your Apple devices (Apple's page), full-screen. The WebView itself is kept
            // alive across tab switches — only its container is rebuilt.
            lastRenderedTab = tab
            contentHost.removeAllViews()
            contentHost.addView(buildApplePage(), FrameLayout.LayoutParams(-1, -1))
            return
        }
        val oldScrollY = if (tab == lastRenderedTab)
            (contentHost.getChildAt(0) as? ScrollView)?.scrollY ?: 0 else 0
        lastRenderedTab = tab
        val scroll = ScrollView(this).apply { setBackgroundColor(bg); isFillViewport = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }
        when (tab) {
            0 -> buildPeople(page)
            2 -> buildItems(page)
            else -> buildSettings(page)
        }
        scroll.addView(page)
        contentHost.removeAllViews()
        contentHost.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        if (oldScrollY > 0) scroll.post { scroll.scrollTo(0, oldScrollY) }
    }

    // ---------- Your Apple devices (Apple's page) ----------

    private fun appleSessionSaved(): Boolean {
        // Detect a saved Apple session from cookie names only (values
        // never read). A saved session may still be expired
        // server-side, so never claim a guaranteed live login.
        val cm = CookieManager.getInstance()
        val urls = listOf(
            "https://www.icloud.com", "https://www.icloud.com/find",
            "https://icloud.com", "https://appleid.apple.com"
        )
        return urls.any { u ->
            SessionLogic.hasSessionCookie(
                try { cm.getCookie(u) } catch (e: Exception) { null })
        }
    }

    private fun phoneHasSecureLock(): Boolean = try {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        km?.isDeviceSecure == true
    } catch (e: Exception) { false }

    private fun appleLockRequired(): Boolean =
        store.appleLockEnabled && phoneHasSecureLock() && !appleUnlocked

    private fun unlockApple() {
        try {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            // Framework device-credential prompt (API 21+): fingerprint,
            // face or PIN, whatever the phone offers. No dependencies.
            val intent = km?.createConfirmDeviceCredentialIntent(
                "Unlock your Apple devices page",
                "Your saved Apple sign-in is protected by your phone lock."
            )
            if (intent == null) {
                // No credential prompt available — never lock the owner out.
                appleUnlocked = true; render(); return
            }
            appleAuthInProgress = true
            @Suppress("DEPRECATION")
            startActivityForResult(intent, 77)
        } catch (e: Exception) {
            appleAuthInProgress = false
            appleUnlocked = true; render()
        }
    }

    private fun appleWebView(): WebView {
        appleWeb?.let { return it }
        val web = makeWebView()
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            layoutParams = LinearLayout.LayoutParams(-1, dp(3))
            visibility = View.GONE
        }
        appleProgress = progress
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }

            // Apple's sign-in can open a popup window; without this it
            // is silently dropped and sign-in never completes/saves.
            // Load popup navigations in the same WebView so the
            // session cookies land in the same store.
            override fun onCreateWindow(
                view: WebView, isDialog: Boolean, isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport
                    ?: return false
                transport.webView = view
                resultMsg.sendToTarget()
                return true
            }
        }
        // Keep the base client's external-link handling, add cookie
        // flushing + banner refresh when a page finishes (e.g. sign-in).
        val base = web.webViewClient
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                base?.shouldOverrideUrlLoading(view, request) ?: false

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                flushSession()
                if (appleErrorView != null) { appleErrorView = null }
            }

            override fun onReceivedError(
                view: WebView, request: WebResourceRequest, error: WebResourceError
            ) {
                super.onReceivedError(view, request, error)
                if (request.isForMainFrame) showAppleError(view)
            }

            override fun onPageCommitVisible(view: WebView, url: String?) {
                super.onPageCommitVisible(view, url)
                flushSession()
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                // Sign-in redirects set cookies mid-chain; flush each hop.
                flushSession()
                if (url != null && SessionLogic.isAppleHost(url) &&
                    !SessionLogic.isSignInUrl(url)) store.lastAppleUrl = url
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                flushSession()
                if (SessionLogic.isMapUrl(url) && appleSessionSaved()) {
                    store.lastMapLoadMs = System.currentTimeMillis()
                    if (url != null) store.lastAppleUrl = url
                }
                val saved = appleSessionSaved()
                if (tab == 1 && overlay == null && appleBannerShown != null &&
                    appleBannerShown == saved && appleUnlockedOrNoLock()
                ) {
                    // Signed-out banner no longer matches reality — rebuild
                    // the container around the same live WebView.
                    render()
                }
            }
        }
        appleWeb = web
        val restored = savedWebState?.let { state ->
            try { web.restoreState(state) != null } catch (e: Exception) { false }
        } ?: false
        savedWebState = null
        if (!restored) web.loadUrl(SessionLogic.restoreUrl(store.lastAppleUrl))
        return web
    }

    private fun appleUnlockedOrNoLock(): Boolean = !appleLockRequired()

    private fun sessionChip(saved: Boolean): TextView = TextView(this).apply {
        text = if (saved) "●  Signed in" else "○  Sign in needed"
        textSize = 12f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextColor(if (saved) green else Color.parseColor("#F5B544"))
        background = rounded(Color.parseColor("#1B222E"), 999)
        setPadding(dp(10), dp(5), dp(10), dp(5))
        contentDescription = if (saved) "Apple session saved" else "Apple sign-in needed"
    }

    private fun buildApplePage(): View {
        if (appleLockRequired()) return buildAppleLockPage()
        val web = appleWebView()
        val saved = appleSessionSaved()
        appleBannerShown = !saved
        if (saved) store.signInTipDismissed = true // signed in: tip never again

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        // GX app bar: red 6 chip, title, session chip, icon actions.
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(gxBlack)
            setPadding(dp(16), dp(10), dp(4), dp(10))
        }
        bar.addView(sixChip())
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        titles.addView(label("Find GX6", 19f, Color.WHITE, true).apply { maxLines = 1 })
        val chip = sessionChip(saved)
        appleStatusChip = chip
        chip.layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
            setMargins(0, dp(3), 0, 0)
        }
        titles.addView(chip)
        bar.addView(titles)
        bar.addView(iconButton(R.drawable.ic_refresh, "Reload Apple's page",
            Color.WHITE) { web.reload() })
        bar.addView(iconButton(R.drawable.ic_more, "More finders and options",
            Color.WHITE) { appleMoreMenu(web) })
        column.addView(bar)
        appleProgress?.let { prog ->
            (prog.parent as? ViewGroup)?.removeView(prog)
            prog.progressTintList = android.content.res.ColorStateList.valueOf(green)
            column.addView(prog)
        }
        if (!saved && store.lastMapLoadMs > 0 && !expiredStripHidden) {
            // Slim one-line strip, not a banner: session expired.
            val strip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(if (dark) Color.parseColor("#33270E")
                    else Color.parseColor("#FFF3D6"))
                setPadding(dp(16), dp(4), dp(4), dp(4))
            }
            strip.addView(label(
                "Apple asked you to sign in again — sign in below and choose Trust / Yes.",
                13f, textMain).apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            strip.addView(iconButton(R.drawable.ic_close, "Dismiss", textSub) {
                expiredStripHidden = true; render()
            })
            column.addView(strip)
        }
        if (store.appleLockEnabled && !phoneHasSecureLock()) {
            column.addView(label(
                "⚠ No phone lock is set, so your saved Apple sign-in is not protected. " +
                    "Set a fingerprint, face or PIN lock in Android Settings.",
                13f, orange).apply { setPadding(dp(20), dp(8), dp(20), dp(4)) })
        }
        // Full-screen Apple page; tip sheet + error card float over it.
        val host = FrameLayout(this)
        (web.parent as? ViewGroup)?.removeView(web)
        host.addView(web, FrameLayout.LayoutParams(-1, -1))
        appleErrorView?.let { err ->
            (err.parent as? ViewGroup)?.removeView(err)
            host.addView(err, FrameLayout.LayoutParams(-1, -1))
        }
        if (SessionLogic.shouldShowSignInTip(saved, store.lastMapLoadMs,
                store.signInTipDismissed, tipHiddenThisLaunch)) {
            host.addView(signInTipSheet(),
                FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
                    setMargins(dp(16), 0, dp(16), dp(16))
                })
        }
        column.addView(host, LinearLayout.LayoutParams(-1, 0, 1f))
        return column
    }

    /** One-time sign-in tip: short sheet, Got it / Show next time / X. */
    private fun signInTipSheet(): LinearLayout {
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = stroked(cardBg, 24)
            setPadding(dp(20), dp(16), dp(20), dp(16))
            elevation = dp(8).toFloat()
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(sixChip(30))
        head.addView(label("Sign in once — stay signed in", 17f, textMain, true).apply {
            setPadding(dp(10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        head.addView(iconButton(R.drawable.ic_close, "Dismiss tip", textSub) {
            store.signInTipDismissed = true; render()
        })
        sheet.addView(head)
        sheet.addView(label(
            "• Sign in on Apple's page — the session is saved on this phone only.\n" +
                "• If Apple asks “Trust this browser?”, choose Trust / Yes.\n" +
                "• Your phone may offer to save the login in Samsung Pass or " +
                "Google Password Manager — Find GX6 never sees your password.",
            14f, textSub).apply { setPadding(0, dp(10), 0, 0) })
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(12), 0, 0)
        }
        actions.addView(Button(this).apply {
            text = "Show next time"; textSize = 15f; isAllCaps = false
            setTextColor(textSub); background = null; stateListAnimator = null
            minimumHeight = dp(48)
            setOnClickListener { tipHiddenThisLaunch = true; render() }
        })
        actions.addView(Button(this).apply {
            text = "Got it"; textSize = 15f; isAllCaps = false
            setTextColor(Color.WHITE)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = rounded(green, 999); stateListAnimator = null
            minimumHeight = dp(48)
            setPadding(dp(28), 0, dp(28), 0)
            layoutParams = LinearLayout.LayoutParams(-2, dp(48)).apply {
                setMargins(dp(8), 0, 0, 0)
            }
            setOnClickListener { store.signInTipDismissed = true; render() }
        })
        sheet.addView(actions)
        return sheet
    }

    private fun appleMoreMenu(web: WebView) {
        AlertDialog.Builder(this)
            .setTitle("Find GX6")
            .setItems(arrayOf(
                "Open in browser",
                "Other finders (Home Assistant, Google, Samsung)",
                "Password manager settings",
                "About & licences"
            )) { _, which ->
                when (which) {
                    0 -> openExternal(web.url ?: "https://www.icloud.com/find")
                    1 -> openDevicesExtras()
                    2 -> openAutofillSettings()
                    else -> { tab = 3; rebuildChrome(); render() }
                }
            }
            .show()
    }

    /** Offline / load-error card over the WebView, with retry. */
    private fun showAppleError(web: WebView) {
        if (appleErrorView != null) return
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(bg)
            setPadding(dp(28), dp(48), dp(28), dp(28))
        }
        card.addView(iconCircle(R.drawable.ic_radar, red, 72))
        card.addView(label("Couldn't load Apple's page", 22f, textMain, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(20), 0, 0)
        })
        card.addView(label(
            "Check your internet connection, then try again. " +
                "Your saved Apple sign-in is still on this phone.",
            15f, textSub).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(12))
        })
        card.addView(primaryButton("Try again") {
            appleErrorView = null; render(); web.reload()
        })
        card.addView(secondaryButton("Open in browser") {
            openExternal(web.url ?: "https://www.icloud.com/find")
        })
        appleErrorView = card
        if (tab == 1 && overlay == null) render()
    }

    /**
     * Open the phone's autofill / password-manager settings so the
     * user can pick Samsung Pass or Google Password Manager. The app
     * never reads or stores the Apple password itself.
     */
    private fun openAutofillSettings() {
        val attempts = listOf(
            Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE,
                Uri.parse("package:$packageName")),
            Intent("android.settings.AUTOFILL_SETTINGS"),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in attempts) {
            try { startActivity(intent); return } catch (e: Exception) { }
        }
        toast("Open Settings → General management → Passwords, passkeys and autofill.")
    }

    private fun autofillServiceEnabled(): Boolean = try {
        val am = getSystemService(AutofillManager::class.java)
        am?.hasEnabledAutofillServices() == true
    } catch (e: Exception) { false }

    private fun buildAppleLockPage(): View {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(bg)
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }
        column.addView(iconCircle(R.drawable.ic_lock, green, 72))
        column.addView(label("Your Apple devices are locked", 24f, textMain, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(20), 0, 0)
        })
        column.addView(label(
            "Your Apple sign-in is saved on this phone, protected by your " +
                "phone lock. Unlock to see your devices. You can turn this " +
                "lock off in the Settings tab.",
            15f, textSub).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(12)) })
        column.addView(primaryButton("Unlock") { unlockApple() })
        // Ask straight away on launch, like a banking app would.
        column.post { if (tab == 1 && appleLockRequired() && !appleAuthInProgress) unlockApple() }
        return column
    }

    private fun confirmSignOutApple() {
        AlertDialog.Builder(this)
            .setTitle("Sign out of Apple in this app?")
            .setMessage(
                "The saved Apple session will be cleared from this phone. " +
                    "Next time you will sign in again on Apple's page. " +
                    "Your Apple account itself is not changed.")
            .setPositiveButton("Sign out") { _, _ -> signOutApple(); render() }
            .setNegativeButton("Stay signed in", null)
            .show()
    }

    private fun signOutApple() {
        store.clearSessionBookkeeping()
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        } catch (e: Exception) { }
        try { WebStorage.getInstance().deleteAllData() } catch (e: Exception) { }
        appleWeb?.let { web ->
            web.stopLoading()
            web.clearCache(true)
            web.clearHistory()
            web.clearFormData()
            web.loadUrl("https://www.icloud.com/find")
        }
        appleBannerShown = null
        appleErrorView = null
        expiredStripHidden = false
        toast("Signed out of Apple in Find GX6. The saved session was cleared from this phone.")
    }

    // ---------- shared entity rows ----------

    private fun haConfigured() = store.haUrl.isNotBlank() && store.haToken.isNotBlank()

    private fun haLiveFooter(): String = when {
        haLoading -> "Refreshing from Home Assistant…"
        haLastFetchMs > 0 ->
            "Checked Home Assistant ${timeAgo(haLastFetchMs)} • auto-refreshes every 15 seconds while this tab is open"
        else -> "Auto-refreshes every 15 seconds while this tab is open"
    }

    private fun entitySubtitle(e: HaEntity): String {
        val parts = mutableListOf<String>()
        val ageMin = if (e.updatedMs > 0)
            (System.currentTimeMillis() - e.updatedMs) / 60_000 else Long.MAX_VALUE
        parts.add(when {
            ageMin <= 10 -> "● Live"
            ageMin <= 60 -> "● Recent"
            else -> "● Stale — phone not reporting"
        })
        when (e.state) {
            "home" -> parts.add("Home")
            "not_home" -> parts.add("Away")
            "unknown", "unavailable", "" -> parts.add("No location yet")
            else -> parts.add(e.state.replace('_', ' ').replaceFirstChar { it.uppercase() })
        }
        if (e.lat != null && e.lng != null && myLocation != null) {
            val out = FloatArray(1)
            Location.distanceBetween(myLocation!!.latitude, myLocation!!.longitude, e.lat, e.lng, out)
            parts.add(distanceText(out[0]))
        }
        e.battery?.let { parts.add("Battery $it%") }
        parts.add(timeAgo(e.updatedMs))
        return parts.joinToString("  •  ")
    }

    private fun entityRow(e: HaEntity): LinearLayout = row(
        if (e.isPerson) R.drawable.ic_people else R.drawable.ic_devices,
        if (e.isPerson) purple else blue,
        e.name, entitySubtitle(e),
        onClick = {
            if (e.lat != null && e.lng != null) openMap(e.name, e.lat, e.lng, entitySubtitle(e))
            else toast("${e.name} has no GPS location in Home Assistant yet. Open the HA app on that phone and turn on location.")
        }
    )

    private fun haStatusCard(page: LinearLayout, emptyText: String) {
        val c = card()
        when {
            !haConfigured() -> {
                c.addView(label("Optional extra: Home Assistant", 16f, textMain, true))
                c.addView(label(
                    "Not needed for your Apple devices page. If you also run Home Assistant, " +
                        "connect it once (Settings tab) and every person and phone that " +
                        "reports to it shows here too.",
                    14f, textSub).apply { setPadding(0, dp(4), 0, 0) })
                c.addView(primaryButton("Set up Home Assistant") { tab = 3; rebuildChrome(); render() })
            }
            haLoading && haEntities.isEmpty() -> {
                c.addView(label("Checking your Home Assistant…", 15f, textSub))
            }
            haStatus.isNotBlank() -> {
                c.addView(label(haStatus, 14f, red))
                c.addView(secondaryButton("Try again") { refreshHa() })
            }
            else -> c.addView(label(emptyText, 14f, textSub))
        }
        page.addView(c)
    }

    // ---------- People ----------

    private fun buildPeople(page: LinearLayout) {
        page.addView(pageTitle("People", "Family and friends who share their location with you"))
        val persons = haEntities.filter { it.isPerson }
        page.addView(sectionTitle("From your Home Assistant"))
        if (persons.isNotEmpty()) {
            val c = card()
            persons.forEachIndexed { i, e ->
                if (i > 0) c.addView(dividerLine())
                c.addView(entityRow(e))
            }
            c.addView(label(haLiveFooter(), 12f, textSub).apply { setPadding(0, dp(8), 0, 0) })
            c.addView(secondaryButton("Refresh now") { refreshHa() })
            page.addView(c)
        } else {
            haStatusCard(page, "No people in Home Assistant yet. Add a person there and link their phone, and they will appear here.")
        }

        page.addView(sectionTitle("Shared links"))
        val saved = store.people()
        val c2 = card()
        if (saved.isEmpty()) {
            c2.addView(label(
                "Someone on iPhone can share with you from the Google Maps app " +
                    "(profile picture → Location sharing → share until they turn it off). " +
                    "Paste that link here once and tap their name any time to see them. " +
                    "Long-press a name to remove it.",
                14f, textSub))
        } else {
            saved.forEachIndexed { i, p ->
                if (i > 0) c2.addView(dividerLine())
                c2.addView(row(R.drawable.ic_pin, orange, p.name, "Tap to see where they are",
                    onClick = { openExternal(p.link) },
                    onLongClick = {
                        AlertDialog.Builder(this)
                            .setTitle("Remove ${p.name}?")
                            .setMessage("Their shared link will be deleted from this phone.")
                            .setPositiveButton("Remove") { _, _ -> store.removePerson(p.name); render() }
                            .setNegativeButton("Keep", null)
                            .show()
                    }))
            }
        }
        c2.addView(primaryButton("Add a person by link") { addPersonDialog() })
        page.addView(c2)
    }

    private fun addPersonDialog() {
        val nameField = EditText(this).apply { hint = "Name (e.g. Alex)"; setSingleLine() }
        val linkField = EditText(this).apply {
            hint = "Paste their Google Maps sharing link"
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(nameField); addView(linkField)
        }
        AlertDialog.Builder(this)
            .setTitle("Add a person")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val name = nameField.text.toString().trim()
                var link = linkField.text.toString().trim()
                if (name.isBlank() || link.isBlank()) { toast("Add a name and the link."); return@setPositiveButton }
                if (!link.startsWith("http")) link = "https://$link"
                store.addPerson(SavedPerson(name, link))
                render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------- Devices ----------

    private fun openDevicesExtras() {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg); isFillViewport = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }
        buildDevicesExtras(page)
        scroll.addView(page)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        column.addView(overlayBar("Other finders", emptyList()))
        column.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        showOverlay(column)
        overlayKind = "devices-extras"
    }

    // Everything that used to be the Devices tab, kept as optional extras
    // behind "More" — your Apple devices page is the Devices tab now.
    private fun buildDevicesExtras(page: LinearLayout) {
        page.addView(pageTitle("Other finders", "Optional extras — your Apple devices page is the Devices tab"))

        page.addView(sectionTitle("From your Home Assistant (optional)"))
        val devices = haEntities.filter { !it.isPerson }
        if (devices.isNotEmpty()) {
            val c = card()
            devices.forEachIndexed { i, e ->
                if (i > 0) c.addView(dividerLine())
                c.addView(entityRow(e))
            }
            c.addView(label(haLiveFooter(), 12f, textSub).apply { setPadding(0, dp(8), 0, 0) })
            c.addView(secondaryButton("Refresh now") { refreshHa() })
            page.addView(c)
        } else {
            haStatusCard(page, "No device trackers in Home Assistant yet. The HA app on an iPhone or Android creates one automatically once location is on.")
        }

        page.addView(sectionTitle("Android finders"))
        val c2 = card()
        c2.addView(row(R.drawable.ic_devices, blue, "Google Find Hub",
            "Android phones, tablets, watches and trackers — opens in your browser, Google blocks sign-in inside apps",
            onClick = { openExternal("https://www.google.com/android/find") }))
        c2.addView(dividerLine())
        c2.addView(row(R.drawable.ic_devices, purple, "Samsung Find",
            "Galaxy phones, watches and SmartTags — opens in your browser",
            onClick = { openExternal("https://smartthingsfind.samsung.com") }))
        page.addView(c2)

        page.addView(sectionTitle("This phone"))
        page.addView(thisPhoneCard())
    }

    private fun thisPhoneCard(): LinearLayout {
        val c = card()
        val model = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        val loc = myLocation
        val sub = buildString {
            append("Android ${Build.VERSION.RELEASE}  •  Battery ${batteryPercent()}%")
            if (loc != null) {
                append("\n")
                append(String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude))
                if (loc.hasAccuracy()) append("  •  ±${loc.accuracy.toInt()} m")
                append("  •  ${timeAgo(loc.time)}")
            } else {
                append("\nLocation not read yet")
            }
        }
        c.addView(row(R.drawable.ic_devices, green, model, sub))
        if (loc == null) {
            c.addView(primaryButton("Show my location") {
                withLocationPermission { fetchMyLocation(renderAfter = true) }
            })
        } else {
            c.addView(primaryButton("Show on map") {
                openMap(model, loc.latitude, loc.longitude, sub.replace("\n", "  •  "))
            })
            c.addView(secondaryButton("Share my location") {
                val link = "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
                startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Here I am: $link")
                    }, "Share my location"))
            })
            c.addView(secondaryButton("Refresh location") {
                withLocationPermission { fetchMyLocation(renderAfter = true) }
            })
        }
        return c
    }

    private fun batteryPercent(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return if (level >= 0 && scale > 0) level * 100 / scale else 0
    }

    // ---------- Items (nearby Bluetooth) ----------

    private fun buildItems(page: LinearLayout) {
        page.addView(pageTitle("Items", "AirTags and trackers near this phone"))
        val c = card()
        c.addView(label(
            "Walk around with this open. When an AirTag, Tile, SmartTag or AirPods case " +
                "is near you, it appears here and the signal gets stronger as you get " +
                "closer — tap it for the finder screen.",
            14f, textSub))
        val status = label(
            if (ble.scanning) "Scanning… keep this screen open" else "Not scanning",
            13f, if (ble.scanning) green else textSub, true
        ).apply { setPadding(0, dp(10), 0, 0) }
        itemsStatusView = status
        c.addView(status)
        c.addView(primaryButton(if (ble.scanning) "Stop scanning" else "Scan nearby items") {
            if (ble.scanning) { ble.stop(); render() } else startBleScan()
        })
        val showAllRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        showAllRow.addView(label("Show every Bluetooth device", 14f, textMain).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        showAllRow.addView(Switch(this).apply {
            isChecked = store.showAllBluetooth
            setOnCheckedChangeListener { _, checked ->
                store.showAllBluetooth = checked
                renderItemsList()
            }
        })
        c.addView(showAllRow)
        page.addView(c)

        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        itemsListHost = host
        page.addView(host)
        renderItemsList()

        val honest = card()
        honest.addView(label("The honest limit", 16f, textMain, true))
        honest.addView(label(
            "An AirTag far away only reports to Apple devices, and AirTags do not even " +
                "show on iCloud.com — so no Android app can show a far-away AirTag on a map " +
                "or make it play a sound. That needs an iPhone, iPad or Mac. Near this " +
                "phone, though, the scan above hears it directly and guides you to it.",
            14f, textSub).apply { setPadding(0, dp(4), 0, 0) })
        page.addView(honest)
    }

    private fun renderItemsList() {
        val host = itemsListHost ?: return
        host.removeAllViews()
        val now = System.currentTimeMillis()
        val visible = ble.items.values
            .filter { now - it.lastSeenMs < 30_000 }
            .filter { store.showAllBluetooth || it.trackerLike || it.name != it.kind }
            .sortedByDescending { it.rssi }
        if (visible.isEmpty()) {
            val c = card()
            c.addView(row(R.drawable.ic_radar, textSub,
                if (ble.scanning) "Listening…" else "Nothing scanned yet", ""))
            c.addView(label(
                if (ble.scanning)
                    "Nothing heard yet. Get closer to the item — Bluetooth reaches roughly 10–30 m indoors, less through walls."
                else "Tap “Scan nearby items” and walk around.",
                14f, textSub))
            host.addView(c)
            return
        }
        host.addView(sectionTitle("Heard nearby (${visible.size})"))
        val c = card()
        visible.forEachIndexed { i, item ->
            if (i > 0) c.addView(dividerLine())
            val metres = item.approxMetres()
            val dist = if (metres < 1) "under 1 m" else String.format(Locale.getDefault(), "about %.0f m", metres)
            c.addView(row(
                R.drawable.ic_items,
                if (item.trackerLike) green else textSub,
                item.name,
                "${item.kind}  •  ${item.proximityLabel()}  •  $dist  •  ${item.rssi} dBm",
                onClick = { openProximity(item.address) }
            ))
        }
        host.addView(c)
    }

    private fun startBleScan() {
        if (!ble.bluetoothOn()) {
            toast("Bluetooth is off — turn it on, then scan again.")
            try { startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } catch (e: Exception) { }
            return
        }
        val needed = if (Build.VERSION.SDK_INT >= 31)
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = needed.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            pendingAfterPermission = { startBleScan() }
            requestPermissions(missing.toTypedArray(), 42)
            return
        }
        val ok = ble.start {
            main.post {
                val now = System.currentTimeMillis()
                if (overlay == null && tab == 2 && now - lastItemsRenderMs > 900) {
                    lastItemsRenderMs = now
                    renderItemsList()
                }
            }
        }
        if (!ok) toast("Could not start the Bluetooth scan on this phone.")
        render()
    }

    // ---------- Settings ----------

    private fun buildSettings(page: LinearLayout) {
        page.addView(pageTitle("Settings", "Your Apple sign-in, your phone, your privacy"))

        page.addView(sectionTitle("Your Apple devices (Apple's page)"))
        val appleCard = card()
        val saved = appleSessionSaved()
        appleCard.addView(label(
            (if (saved) "● " else "○ ") + SessionLogic.sessionStatus(
                saved, store.lastMapLoadMs, System.currentTimeMillis()),
            16f, if (saved) green else textMain, true))
        appleCard.addView(label(
            if (saved)
                "Opening Find GX6 should go straight to your devices. Apple " +
                    "controls the session and may still ask you to sign in or " +
                    "enter a code again sometimes — that is Apple's rule, not " +
                    "the app forgetting you. If a code goes to the lost iPhone, " +
                    "tap “Find Devices” at the bottom of Apple's screen."
            else
                "Open the Devices tab and sign in once on Apple's page. The " +
                    "session is saved on this phone only; Find GX6 never sees " +
                    "or stores your Apple password.",
            14f, textSub).apply { setPadding(0, dp(4), 0, 0) })
        if (!phoneHasSecureLock()) {
            appleCard.addView(label(
                "⚠ No phone lock is set, so the saved Apple sign-in cannot be " +
                    "protected. Set a fingerprint, face or PIN lock in Android " +
                    "Settings, then it will be protected automatically.",
                13f, orange).apply { setPadding(0, dp(8), 0, 0) })
        }
        val lockRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        lockRow.addView(label(
            "Protect with phone lock\nFingerprint, face or PIN before showing your Apple devices page",
            14f, textMain).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        lockRow.addView(Switch(this).apply {
            isChecked = store.appleLockEnabled
            setOnCheckedChangeListener { _, checked ->
                store.appleLockEnabled = checked
                if (!checked) appleUnlocked = true
                toast(if (checked) "Phone lock protection on."
                      else "Phone lock protection off. Anyone with this phone can open your Apple devices page.")
            }
        })
        appleCard.addView(lockRow)
        if (saved) {
            appleCard.addView(secondaryButton("Sign out of Apple in this app") {
                confirmSignOutApple()
            })
        }
        page.addView(appleCard)

        page.addView(sectionTitle("Password manager"))
        val pm = card()
        pm.addView(row(R.drawable.ic_key, green, "Save the login in your phone",
            if (autofillServiceEnabled())
                "Autofill is on — Samsung Pass / Google Password Manager can offer to save and fill your Apple login on Apple's page"
            else
                "Autofill looks off — turn it on so Samsung Pass / Google Password Manager can save your Apple login"))
        pm.addView(label(
            "Two separate saves: the Apple session is saved inside Find GX6 " +
                "(that's what keeps you signed in), and your password can be " +
                "saved by your phone's password manager when it offers. " +
                "Find GX6 never sees, stores or fills your password.\n\n" +
                "On Samsung: Settings → General management → Passwords, " +
                "passkeys and autofill → Preferred service → Samsung Pass " +
                "or Google. Honest limit: autofill inside apps' web pages " +
                "is controlled by the phone and Apple’s page, so the offer " +
                "may not appear every time — the saved session still works.",
            14f, textSub).apply { setPadding(0, dp(6), 0, 0) })
        pm.addView(primaryButton("Open autofill settings") { openAutofillSettings() })
        val tipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, 0)
            minimumHeight = dp(48)
        }
        tipRow.addView(label(
            "Show sign-in tips\nThe short tip sheet on the Devices tab",
            14f, textMain).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        tipRow.addView(Switch(this).apply {
            isChecked = !store.signInTipDismissed
            contentDescription = "Show sign-in tips"
            setOnCheckedChangeListener { _, checked ->
                store.signInTipDismissed = !checked
                if (checked) tipHiddenThisLaunch = false
            }
        })
        pm.addView(tipRow)
        page.addView(pm)

        page.addView(sectionTitle("Home Assistant (optional extra)"))
        val c = card()
        c.addView(label(
            "One-time setup. In Home Assistant open your profile (bottom left) → " +
                "Security → Long-lived access tokens → Create token, name it Find GX6, " +
                "and paste it here. It is encrypted on this phone and only ever sent " +
                "to your own server.",
            14f, textSub))
        val urlField = EditText(this).apply {
            hint = "https://ha.example.com"
            setText(store.haUrl)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setTextColor(textMain); setHintTextColor(textSub)
        }
        val tokenField = EditText(this).apply {
            hint = if (store.haToken.isNotBlank()) "Token saved — paste a new one to replace it"
                   else "Paste long-lived access token"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(textMain); setHintTextColor(textSub)
        }
        c.addView(urlField.apply { setPadding(0, dp(14), 0, dp(6)) })
        c.addView(tokenField.apply { setPadding(0, dp(6), 0, dp(6)) })
        if (haStatus.isNotBlank()) c.addView(label(haStatus, 13f, red).apply { setPadding(0, dp(6), 0, 0) })
        c.addView(primaryButton("Save and test connection") {
            val url = urlField.text.toString().trim().trimEnd('/')
            val token = tokenField.text.toString().trim()
            when {
                url.isBlank() -> toast("Add your Home Assistant address.")
                !url.startsWith("https://") ->
                    toast("Use the https:// address of your Home Assistant, so the token travels encrypted.")
                token.isBlank() && store.haToken.isBlank() -> toast("Paste the token from Home Assistant.")
                else -> {
                    store.haUrl = url
                    if (token.isNotBlank()) store.haToken = token
                    haStatus = ""
                    refreshHa { ok ->
                        toast(if (ok) "Connected. Your people and devices are in the tabs."
                              else "Saved, but the test failed — see the message above.")
                        render()
                    }
                    render()
                }
            }
        })
        if (haConfigured()) {
            c.addView(secondaryButton("Disconnect Home Assistant") {
                store.haUrl = ""; store.haToken = ""
                haEntities = emptyList(); haStatus = ""
                render()
            })
        }
        page.addView(c)

        page.addView(sectionTitle("This phone"))
        page.addView(thisPhoneCard())

        page.addView(sectionTitle("Updates"))
        val updates = card()
        updates.addView(label("Find GX6 ${currentVersion()}", 16f, textMain, true))
        updates.addView(label(
            if (!BuildConfig.SELF_UPDATE_ENABLED)
                "This is the F-Droid build — updates come from F-Droid, " +
                    "so there is no in-app updater here."
            else "Find GX6 checks GitHub for a newer version in the background " +
                "(at most once every 6 hours) and only speaks up when one is " +
                "found. Updates download inside the app; Android then asks " +
                "you to tap Install once — sideloaded apps can't install " +
                "silently, and that's a good thing.",
            14f, textSub).apply { setPadding(0, dp(4), 0, 0) })
        val status = label(updateStatusText, 14f, textMain).apply {
            setPadding(0, dp(10), 0, 0)
            visibility = if (updateStatusText.isBlank()) View.GONE else View.VISIBLE
        }
        updateStatusView = status
        updates.addView(status)
        val checkButton = primaryButton("Check for updates") { manualUpdateCheck() }
        checkButton.isEnabled = !updateBusy
        updateCheckButton = checkButton
        updates.addView(checkButton)
        updates.addView(secondaryButton("What's new") {
            AlertDialog.Builder(this)
                .setTitle("What's new")
                .setMessage(
                    "1.7 — Find GX6: new name, same app. Your saved Apple " +
                        "session and settings stay exactly as they are.\n\n" +
                        "1.6 — Professional redesign. One-time tip sheet " +
                        "(Got it / Show next time) instead of the giant " +
                        "banner, full-screen Apple page, GX app bar with " +
                        "signed-in chip, polished tabs and cards, offline " +
                        "retry screen, and Android Autofill enabled so " +
                        "Samsung Pass / Google Password Manager can save " +
                        "your Apple login. Password still never stored " +
                        "by the app.\n\n" +
                        "1.5 — Stay signed in. Your Apple sign-in now sticks " +
                        "across closing the app, restarting the phone and " +
                        "app updates: session saved harder, sign-in popups " +
                        "handled, reopening returns to your devices. " +
                        "Password still never stored; Apple may still " +
                        "re-ask sometimes.\n\n" +
                        "1.4 — New GX6 family icon, clearer independent-app " +
                        "wording, honest browser identity.\n\n" +
                        "1.3 — In-app updates with changelog.")
                .setPositiveButton("OK", null)
                .show()
        })
        page.addView(updates)

        page.addView(sectionTitle("Privacy"))
        val p = card()
        p.addView(label(
            "• Apple sign-in happens on Apple's own page. Find GX6 never sees or stores " +
                "your Apple password; only Apple's session cookies are saved, on this " +
                "phone only, and sign-out below clears them. If your phone offers to " +
                "save the password in Samsung Pass / Google Password Manager, that " +
                "save is between you, Apple and your password manager.\n" +
                "• Your Home Assistant token is encrypted with the Android Keystore.\n" +
                "• Location is read only when you tap for it, and never sent anywhere " +
                "by this app.\n" +
                "• The Bluetooth scan never works out where you are (neverForLocation).",
            14f, textSub))
        p.addView(secondaryButton("Sign out of Apple in this app") {
            confirmSignOutApple()
        })
        page.addView(p)

        page.addView(sectionTitle("About"))
        val about = card()
        about.addView(label("Find GX6 ${currentVersion()}", 16f, textMain, true))
        about.addView(label(
            "Free and unlimited, like every GX6 app.\nCreated by GeniusX6 (Adhip Pandey).\n\n" +
                "Find GX6 by GeniusX6 (Adhip Pandey) is an independent, unofficial app. It is not affiliated with, endorsed by, or sponsored by Apple, Google, Samsung, or the Home Assistant project. All product and company names are trademarks of their respective owners and are used only to describe compatibility. Apple, Find My, iPhone, AirTag, AirPods and FaceTime are trademarks of Apple Inc., registered in the U.S. and other countries and regions. iCloud is a service mark of Apple Inc. Android is a trademark of Google LLC. Samsung, Galaxy and SmartTag are trademarks of Samsung Electronics. Home Assistant is a trademark of the Open Home Foundation / its respective owners.",
            14f, textSub).apply { setPadding(0, dp(4), 0, 0) })
        about.addView(secondaryButton("Open-source licences") {
            AlertDialog.Builder(this)
                .setTitle("Open-source licences")
                .setMessage(
                    "Kotlin standard library — Apache License 2.0. " +
                        "Copyright JetBrains s.r.o. and Kotlin contributors. " +
                        "Full text: https://www.apache.org/licenses/LICENSE-2.0\n\n" +
                        "Map data © OpenStreetMap contributors, available under " +
                        "the Open Database License (ODbL): " +
                        "https://www.openstreetmap.org/copyright\n\n" +
                        "Find GX6 itself is MIT licensed — see LICENSE and " +
                        "THIRD-PARTY-LICENSES.md in the source repository."
                )
                .setPositiveButton("OK", null)
                .show()
        })
        page.addView(about)
    }

    // ---------- in-app updater (v1.3) ----------

    private fun currentVersion(): String = try {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0).versionName
            ?.takeIf { it.isNotBlank() } ?: FALLBACK_VERSION
    } catch (e: Exception) {
        FALLBACK_VERSION
    }

    private fun setUpdateStatus(text: String) {
        updateStatusText = text
        updateStatusView?.apply {
            this.text = text
            visibility = if (text.isBlank()) View.GONE else View.VISIBLE
        }
    }

    // Background check on launch: throttled to once per 6 hours,
    // completely silent unless a newer version is found. Never delays
    // or covers the Apple map — it starts after the UI is up and the
    // prompt only appears if there is genuinely an update.
    private fun backgroundUpdateCheck() {
        if (!BuildConfig.SELF_UPDATE_ENABLED) return // F-Droid build: no self-updater
        if (updateBusy || updateDialogShowing) return
        val now = System.currentTimeMillis()
        if (now - store.lastUpdateCheckMs < UPDATE_CHECK_INTERVAL_MS) return
        updateBusy = true
        updateIo.execute {
            val result = Updater.checkLatest(currentVersion())
            main.post {
                updateBusy = false
                if (isFinishing || isDestroyed) return@post
                when (result) {
                    is UpdateCheck.Ok -> {
                        store.lastUpdateCheckMs = System.currentTimeMillis()
                        val release = result.release
                        if (UpdateLogic.isNewer(release.version, currentVersion()) &&
                            release.apk != null &&
                            release.version != store.dismissedUpdateVersion
                        ) {
                            // Don't fight the phone-lock prompt: hold the
                            // update prompt until the Apple devices page is unlocked.
                            if (appleLockRequired()) pendingUpdatePrompt = release
                            else showUpdatePrompt(release)
                        }
                    }
                    is UpdateCheck.Err -> {
                        // Silent in the background. Rate-limiting still
                        // stamps the throttle so we back off properly.
                        if (result.rateLimited) {
                            store.lastUpdateCheckMs = System.currentTimeMillis()
                        }
                    }
                }
            }
        }
    }

    // Manual check from the Settings tab: bypasses the 6-hour throttle and
    // the "Later" dismissal, and always reports a result.
    private fun manualUpdateCheck() {
        if (!BuildConfig.SELF_UPDATE_ENABLED) { setUpdateStatus("Updates come from F-Droid."); return }
        if (updateBusy) return
        updateBusy = true
        updateCheckButton?.isEnabled = false
        setUpdateStatus("Checking for updates…")
        updateIo.execute {
            val result = Updater.checkLatest(currentVersion())
            main.post {
                updateBusy = false
                updateCheckButton?.isEnabled = true
                if (isFinishing || isDestroyed) return@post
                when (result) {
                    is UpdateCheck.Ok -> {
                        store.lastUpdateCheckMs = System.currentTimeMillis()
                        val release = result.release
                        when {
                            !UpdateLogic.isNewer(release.version, currentVersion()) ->
                                setUpdateStatus(
                                    "You're up to date — Find GX6 ${currentVersion()} " +
                                        "is the latest version."
                                )
                            release.apk == null -> setUpdateStatus(
                                "Find GX6 ${release.version} is out, but no APK was " +
                                    "attached to the release yet. Try again later, or " +
                                    "download it from GitHub Releases."
                            )
                            else -> {
                                setUpdateStatus(
                                    "Update available: Find GX6 ${release.version} " +
                                        "(you have ${currentVersion()})."
                                )
                                showUpdatePrompt(release)
                            }
                        }
                    }
                    is UpdateCheck.Err -> {
                        if (result.rateLimited) {
                            store.lastUpdateCheckMs = System.currentTimeMillis()
                        }
                        setUpdateStatus(result.message)
                    }
                }
            }
        }
    }

    private fun showUpdatePrompt(release: ReleaseInfo) {
        if (isFinishing || isDestroyed || updateDialogShowing || updateBusy) return
        val notes = UpdateLogic.notesSummary(release.notes)
        val message = buildString {
            append("You have Find GX6 ${currentVersion()}. ")
            append("Version ${release.version} is available.")
            if (notes.isNotBlank()) append("\n\n").append(notes)
            append(
                "\n\nThe update downloads inside the app, then Android asks " +
                    "you to tap Install once — sideloaded apps can't install " +
                    "silently."
            )
        }
        updateDialogShowing = true
        AlertDialog.Builder(this)
            .setTitle("Update available — Find GX6 ${release.version}")
            .setMessage(message)
            .setPositiveButton("Download & install") { _, _ -> downloadAndInstall(release) }
            .setNegativeButton("Later") { _, _ ->
                store.dismissedUpdateVersion = release.version
                setUpdateStatus(
                    "Find GX6 ${release.version} is available whenever you're " +
                        "ready — tap “Check for updates” to get it."
                )
            }
            .setOnDismissListener { updateDialogShowing = false }
            .show()
    }

    private fun downloadAndInstall(release: ReleaseInfo) {
        val asset = release.apk ?: return
        if (updateBusy) return
        updateBusy = true
        downloadCancelled = false
        updateCheckButton?.isEnabled = false

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(-1, dp(8))
        }
        val pctLabel = label("Starting download…", 14f, textSub).apply {
            setPadding(0, dp(10), 0, 0)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(4))
            addView(bar)
            addView(pctLabel)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Downloading Find GX6 ${release.version}")
            .setView(box)
            .setCancelable(false)
            .setNegativeButton("Cancel") { _, _ -> downloadCancelled = true }
            .create()
        dialog.show()
        setUpdateStatus("Downloading Find GX6 ${release.version}…")

        // Basename only, whatever the release asset is called.
        val safeName = asset.name.substringAfterLast('/').substringAfterLast('\\')
            .ifBlank { "GX6-Find-v${release.version}.apk" }
        val dest = File(File(cacheDir, "updates"), safeName)
        updateIo.execute {
            val file = Updater.downloadApk(
                asset, dest,
                isCancelled = { downloadCancelled },
                onProgress = { pct ->
                    main.post {
                        if (pct < 0) {
                            bar.isIndeterminate = true
                            pctLabel.text = "Downloading…"
                        } else {
                            bar.isIndeterminate = false
                            bar.progress = pct
                            pctLabel.text = "Downloading… $pct%"
                        }
                    }
                }
            )
            main.post {
                try { dialog.dismiss() } catch (e: Exception) { }
                updateBusy = false
                updateCheckButton?.isEnabled = true
                if (isFinishing || isDestroyed) return@post
                when {
                    downloadCancelled -> setUpdateStatus(
                        "Download cancelled. You're still on Find GX6 " +
                            "${currentVersion()} — tap “Check for updates” any " +
                            "time to try again."
                    )
                    file == null -> {
                        setUpdateStatus(
                            "The update download didn't finish. Check your " +
                                "internet connection and tap “Check for updates” " +
                                "to try again."
                        )
                        toast("Update download failed. Nothing was installed.")
                    }
                    canInstallPackages() -> {
                        setUpdateStatus(
                            "Downloaded Find GX6 ${release.version}. Android's " +
                                "installer is open — tap Install to finish updating."
                        )
                        launchInstaller(file)
                    }
                    else -> {
                        // Downloaded already, so after the user allows
                        // installs in Settings we resume straight to the
                        // installer — no second download.
                        pendingInstallFile = file
                        setUpdateStatus(
                            "Downloaded Find GX6 ${release.version}. Android " +
                                "needs your OK before Find GX6 can install it."
                        )
                        showInstallPermissionDialog(release)
                    }
                }
            }
        }
    }

    private fun canInstallPackages(): Boolean =
        if (Build.VERSION.SDK_INT >= 26) packageManager.canRequestPackageInstalls()
        else true

    private fun showInstallPermissionDialog(release: ReleaseInfo) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle("One Android OK needed")
            .setMessage(
                "Find GX6 ${release.version} is downloaded and ready. Android " +
                    "doesn't let apps installed outside Google Play update " +
                    "themselves until you allow it once:\n\n" +
                    "On the next screen, turn on “Allow from this source” for " +
                    "Find GX6, then come back — the install will continue " +
                    "where it left off. You can turn it off again any time in " +
                    "Android Settings."
            )
            .setPositiveButton("Open Settings") { _, _ ->
                awaitingInstallPermission = true
                try {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")
                        )
                    )
                } catch (e: Exception) {
                    awaitingInstallPermission = false
                    setUpdateStatus(
                        "Couldn't open Android Settings from here. Open " +
                            "Settings → Apps → Find GX6 → Install unknown apps, " +
                            "allow it, then tap “Check for updates” again."
                    )
                }
            }
            .setNegativeButton("Not now") { _, _ ->
                setUpdateStatus(
                    "Find GX6 ${release.version} is downloaded but not " +
                        "installed. Tap “Check for updates” when you're ready."
                )
            }
            .show()
    }

    private fun launchInstaller(file: File) {
        try {
            val uri = ApkProvider.uriFor(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                // Belt and braces for installers that read the grant
                // from ClipData instead of the intent flag.
                clipData = ClipData.newRawUri("Find GX6 update", uri)
            }
            startActivity(intent)
        } catch (e: Exception) {
            setUpdateStatus(
                "Couldn't open Android's installer. You can download the " +
                    "update yourself from GitHub Releases instead."
            )
            toast("Couldn't open Android's installer.")
        }
    }

    private companion object {
        // Keep in step with versionName in build-apk.sh and
        // app/build.gradle.kts (only used if PackageManager fails).
        const val FALLBACK_VERSION = "1.7"
        const val UPDATE_CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000 // 6 hours
    }

    // ---------- overlays (web, map, proximity) ----------

    private fun showOverlay(view: View, cleanup: (() -> Unit)? = null) {
        closeOverlay()
        overlayKind = ""
        overlay = view
        overlayCleanup = cleanup
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
    }

    private fun closeOverlay() {
        overlayCleanup?.invoke()
        overlayCleanup = null
        overlayKind = ""

        overlay?.let { root.removeView(it) }
        overlay = null
    }

    private fun overlayBar(title: String, actions: List<Pair<String, () -> Unit>>): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(gxBlack)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        bar.addView(iconButton(R.drawable.ic_back, "Back", Color.WHITE) { closeOverlay() })
        bar.addView(label(title, 17f, Color.WHITE, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            maxLines = 1
        })
        for ((name, action) in actions) {
            bar.addView(Button(this).apply {
                text = name; textSize = 14f; isAllCaps = false
                setTextColor(Color.WHITE); background = null; stateListAnimator = null
                minimumHeight = dp(48)
                setOnClickListener { action() }
            })
        }
        return bar
    }

    private fun makeWebView(): WebView {
        // Activity context (not application) is required for Android
        // Autofill to attach to WebView content.
        val web = WebView(this)
        // v1.6: let the phone's password manager (Samsung Pass /
        // Google Password Manager) offer to save + fill logins on
        // Apple's page. The app never sees, stores or fills the
        // password — the system autofill service talks to the page.
        web.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
        web.isFocusable = true
        web.isFocusableInTouchMode = true
        web.contentDescription = "Apple's devices page"
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            // Honest user-agent: keep the default WebView user-agent.
            // Find GX6 does not spoof a browser identity; sites see
            // exactly what this is. (v1.4 — spoofing removed.)
            cacheMode = WebSettings.LOAD_DEFAULT
            // v1.5 session persistence: popup sign-in windows, no
            // mixed content, safe browsing on. Storage/cookies stay
            // in the app's private data directory (allowBackup=false
            // keeps the session out of cloud/device backups).
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            if (Build.VERSION.SDK_INT >= 26) safeBrowsingEnabled = true
        }
        // Persistent saved session: first- and third-party cookies plus
        // DOM storage, flushed to disk on page finish and onPause.
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        flushSession()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.startsWith("http://") || url.startsWith("https://")) return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); true
                } catch (e: Exception) { true }
            }
        }
        return web
    }

    private fun openWeb(title: String, url: String) {
        val web = makeWebView()
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            layoutParams = LinearLayout.LayoutParams(-1, dp(3))
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        column.addView(overlayBar(title, listOf(
            "Reload" to { web.reload() },
            "Browser" to { openExternal(web.url ?: url) }
        )))
        column.addView(progress)
        column.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        showOverlay(column) { web.stopLoading(); web.destroy() }
        web.loadUrl(url)
    }

    private fun openMap(name: String, lat: Double, lng: Double, subtitle: String) {
        val delta = 0.01
        val bbox = "${lng - delta},${lat - delta / 1.6},${lng + delta},${lat + delta / 1.6}"
        val mapUrl = "https://www.openstreetmap.org/export/embed.html" +
            "?bbox=$bbox&layer=mapnik&marker=$lat,$lng"
        val web = makeWebView()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        column.addView(overlayBar(name, listOf(
            "Directions" to {
                openExternal("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
            }
        )))
        column.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        val info = card().apply {
            (layoutParams as LinearLayout.LayoutParams).setMargins(dp(16), dp(10), dp(16), dp(16))
        }
        info.addView(label(name, 18f, textMain, true))
        info.addView(label(subtitle, 14f, textSub).apply { setPadding(0, dp(2), 0, 0) })
        info.addView(label(
            String.format(Locale.US, "%.5f, %.5f", lat, lng),
            12f, textSub).apply { setPadding(0, dp(6), 0, 0) })
        info.addView(label(
            "© OpenStreetMap contributors, data under ODbL — tap for licence",
            12f, blue).apply {
            setPadding(0, dp(4), 0, 0)
            isClickable = true
            setOnClickListener { openExternal("https://www.openstreetmap.org/copyright") }
        })
        info.addView(primaryButton("Directions") {
            openExternal("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
        })
        info.addView(secondaryButton("Copy coordinates") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("coordinates", "$lat,$lng"))
            toast("Coordinates copied.")
        })
        column.addView(info)
        showOverlay(column) { web.stopLoading(); web.destroy() }
        web.loadUrl(mapUrl)
    }

    private fun openProximity(address: String) {
        if (!ble.scanning) startBleScan()
        val item = ble.items[address]
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        column.addView(overlayBar(item?.name ?: "Item", emptyList()))
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
        }
        val circle = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(dp(190), dp(190))
        }
        val status = label("", 22f, textMain, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(22), 0, 0)
        }
        val detail = label("", 15f, textSub).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0)
        }
        var vibrateOn = false
        val vibrateButton = secondaryButton("Vibrate as I get closer: off") { }
        vibrateButton.setOnClickListener {
            vibrateOn = !vibrateOn
            vibrateButton.text = "Vibrate as I get closer: ${if (vibrateOn) "on" else "off"}"
        }
        body.addView(circle)
        body.addView(status)
        body.addView(detail)
        body.addView(label(
            "Signal strength only — walls, pockets and metal lie. " +
                "Move slowly and watch the number: closer to zero is closer to the item.",
            13f, textSub).apply { gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(8)) })
        body.addView(vibrateButton)
        column.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))

        var alive = true
        val tick = object : Runnable {
            override fun run() {
                if (!alive) return
                val current = ble.items[address]
                if (current == null || System.currentTimeMillis() - current.lastSeenMs > 15_000) {
                    circle.background = rounded(textSub, 95)
                    circle.text = "—"
                    status.text = "Signal lost"
                    detail.text = "Walk back the way you came until it is heard again."
                } else {
                    val rssi = current.rssi
                    val colour = when {
                        rssi >= -55 -> green
                        rssi >= -68 -> Color.parseColor("#38BDF8")
                        rssi >= -82 -> orange
                        else -> red
                    }
                    circle.background = rounded(colour, 95)
                    circle.text = "$rssi"
                    status.text = current.proximityLabel()
                    val metres = current.approxMetres()
                    detail.text = (if (metres < 1) "Under 1 m away" else
                        String.format(Locale.getDefault(), "About %.0f m away", metres)) +
                        "  •  ${current.kind}"
                    if (vibrateOn) {
                        val strength = max(20, minOf(220, (rssi + 95) * 5))
                        vibrate(strength.toLong())
                    }
                }
                main.postDelayed(this, if (vibrateOn) 650 else 900)
            }
        }
        showOverlay(column) { alive = false; main.removeCallbacks(tick) }
        main.post(tick)
    }

    private fun vibrate(ms: Long) {
        try {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION") v.vibrate(ms)
            }
        } catch (e: Exception) { }
    }

    private fun openExternal(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            toast("No browser found to open that link.")
        }
    }

    // ---------- Home Assistant refresh ----------

    private fun refreshHa(done: ((Boolean) -> Unit)? = null) {
        if (!haConfigured() || haLoading) { done?.invoke(false); return }
        haLoading = true
        val url = store.haUrl
        val token = store.haToken
        io.execute {
            val result = Ha.fetch(url, token)
            main.post {
                haLoading = false
                haLastFetchMs = System.currentTimeMillis()
                when (result) {
                    is HaResult.Ok -> { haEntities = result.entities; haStatus = "" }
                    is HaResult.Err -> haStatus = result.message
                }
                when {
                    overlayKind == "devices-extras" -> openDevicesExtras()
                    overlay == null && tab == 0 -> render()
                }
                done?.invoke(result is HaResult.Ok)
            }
        }
    }

    // ---------- this phone's location + permissions ----------

    private fun hasLocationPermission(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun withLocationPermission(action: () -> Unit) {
        if (hasLocationPermission()) { action(); return }
        pendingAfterPermission = action
        requestPermissions(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ), 42
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val action = pendingAfterPermission
        pendingAfterPermission = null
        if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
            action?.invoke()
        } else {
            toast("Permission not given, so that part cannot work. You can allow it later in Android Settings → Apps → Find GX6.")
            render()
        }
    }

    private fun fetchMyLocation(renderAfter: Boolean) {
        if (!hasLocationPermission()) return
        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            try {
                val loc = lm.getLastKnownLocation(p) ?: continue
                if (best == null || loc.time > best!!.time) best = loc
            } catch (e: Exception) { }
        }
        if (best != null) {
            myLocation = best
            if (renderAfter && overlay == null) render()
        }
        // Freshen it in the background.
        try {
            val provider = when {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (provider != null) {
                if (Build.VERSION.SDK_INT >= 30) {
                    lm.getCurrentLocation(provider, null, mainExecutor) { loc ->
                        if (loc != null) {
                            myLocation = loc
                            if (overlay == null && (tab == 0 || tab == 3)) render()
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, { loc ->
                        myLocation = loc
                        if (overlay == null && (tab == 0 || tab == 3)) render()
                    }, Looper.getMainLooper())
                }
            } else if (best == null) {
                toast("Location is turned off on this phone. Turn it on in quick settings, then try again.")
            }
        } catch (e: Exception) { }
    }
}
