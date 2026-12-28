// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.net.Uri
import android.os.Bundle
import android.print.PrintManager
import android.print.PrintAttributes
import android.content.res.Configuration
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.util.Base64
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.google.zxing.integration.android.IntentIntegrator
import com.ilyapslabs.nexoweb.engine.api.*
import com.ilyapslabs.nexoweb.nexo.PageSaver
import com.ilyapslabs.nexoweb.nexo.PageScripts
import com.ilyapslabs.nexoweb.nexo.Speaker
import com.ilyapslabs.nexoweb.nexo.UserAgents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * NexoWeb MainActivity v5 — Integrated Browser Shell & Engine Coordinator.
 *
 * - Default Search Engine: Google (switchable live from the top bar & Settings)
 * - Live Search Suggestions (real provider autocomplete + history + bookmarks)
 * - Keep-Alive Tab Preservation (duration, visit count, always, per-tab/per-site/global)
 * - Real WebView Thumbnails & Favicons in Tabs Switcher
 * - Clean Home/Back state handling (zero blank screens)
 * - Stronger Private/Incognito isolation (FLAG_SECURE + isolated profile + zero persistence)
 */
class MainActivity : AppCompatActivity() {

    private companion object {
        const val WALLPAPER_HOST = "wallpaper.nexoweb.invalid"
        val PREF_FLAGS = listOf("secureAll", "keepScreen", "noHistory", "clearOnStart", "thirdPartyCookies",
            "noSuggestions", "allowAutoplay", "confirmExit")
        val TOGGLE_TOOLS = setOf("night", "reader", "grayscale", "warm", "mute_media", "speed", "autoscroll", "allow_copy")
    }

    private data class TabEntry(
        val numId: Int,
        val browserTab: BrowserTab,
        var keepAlive: Boolean = false,
        var keepAliveUntil: Long = 0L,
        var keepAliveVisitsLeft: Int = 0,
        var thumbBase64: String = "",
        var faviconBase64: String = "",
        val activeTools: MutableSet<String> = mutableSetOf()
    )

    private lateinit var engine: BrowserEngine
    private lateinit var uiWebView: WebView
    private var uiFileCallback: ValueCallback<Array<Uri>>? = null
    private val REQ_WALLPAPER = 4091
    private lateinit var contentHolder: FrameLayout
    private lateinit var rootLayout: FrameLayout

    private val entries = mutableListOf<TabEntry>()
    private val closedUrls = ArrayDeque<String>()
    private var nextTabNumId = 1
    private lateinit var activeEntry: TabEntry
    private var stateJob: Job? = null
    private var suggestJob: Job? = null
    private val faviconCache = mutableMapOf<String, String>()
    private var autoRefreshJob: Job? = null
    private var bgPlayActive: Boolean = false
    private var pendingSource: String = ""
    private var overlayOpen: Boolean = true
    private var onHomeOverlay: Boolean = true
    private var uiLoaded: Boolean = false
    private var cachedErudaJs: String? = null
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val speaker by lazy { Speaker() }

    private val prefs by lazy { getSharedPreferences("nexo", MODE_PRIVATE) }
    private val blockListFile by lazy { File(filesDir, "blocklist.txt") }
    private val provider: SearchProvider
        get() = SearchProviders.byId(prefs.getString("search", "google"))

    private val saveSourceLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { contentResolver.openOutputStream(uri)?.use { it.write(pendingSource.toByteArray()) } != null }.getOrDefault(false)
            }
            toast(if (ok) getString(R.string.done) else getString(R.string.fail))
        }
    }

    private val importBlockListLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val added = withContext(Dispatchers.IO) {
                runCatching {
                    val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@withContext null
                    blockListFile.appendText("\n" + text)
                    NetFilter.add(text)
                }.getOrNull()
            }
            toast(if (added == null) getString(R.string.fail) else "+$added rules added")
            pushStateToUi()
        }
    }

    private val sourceLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.dataString?.let { openUrl(it, newTab = true) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // targetSdk 35 is edge-to-edge: pad for bars and keyboard ourselves.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false // the shell behind the bars is always dark
            isAppearanceLightNavigationBars = false
        }

        engine = EngineProvider.create(this)
        NetFilter.allowed = loadList("allowed").toSet()
        NetFilter.enabled = prefs.getBoolean("adblock", true)
        HttpsFirst.enabled = prefs.getBoolean("httpsFirst", true)

        lifecycleScope.launch(Dispatchers.IO) {
            if (blockListFile.exists()) runCatching { NetFilter.add(blockListFile.readText()) }
        }

        // Layer 1 (full-screen): Liquid Glass UI shell
        uiWebView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#070709"))
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            addJavascriptInterface(NexoBridge(), "NexoNative")
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    uiFileCallback?.onReceiveValue(null)
                    uiFileCallback = filePathCallback
                    return try {
                        val intent = fileChooserParams?.createIntent()
                            ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                            }
                        startActivityForResult(intent, FileRequest.CODE)
                        true
                    } catch (_: Exception) {
                        uiFileCallback = null
                        false
                    }
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                    val target = request?.url?.toString().orEmpty()
                    if (target.startsWith("file:///android_asset/nexo-ui/") || target == "about:blank") {
                        return false
                    }
                    if (target.startsWith("http://", true) || target.startsWith("https://", true)) {
                        runOnUiThread { openUrl(target, newTab = true) }
                    }
                    return true
                }

                override fun shouldInterceptRequest(view: WebView?, request: android.webkit.WebResourceRequest?): android.webkit.WebResourceResponse? {
                    if (request?.url?.host == WALLPAPER_HOST) return wallpaperResponse(request.requestHeaders["Range"])
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    uiLoaded = true
                    pushStateToUi()
                }
            }
            loadUrl("file:///android_asset/nexo-ui/index.html")
        }

        // Layer 2 (middle slot between top 58dp bar and bottom 74dp bar): REAL BrowserTab views
        contentHolder = object : FrameLayout(this) {
            private var edgeStartX = 0f
            private var edgeStartY = 0f
            private var edgeMode = 0
            private val edgeSlop by lazy { dp(26).toFloat() }
            private val triggerDist by lazy { dp(72).toFloat() }

            override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        edgeStartX = ev.x
                        edgeStartY = ev.y
                        edgeMode = when {
                            ev.x <= edgeSlop -> -1
                            ev.x >= width - edgeSlop -> 1
                            else -> 0
                        }
                    }
                    MotionEvent.ACTION_MOVE -> if (edgeMode != 0) {
                        val dx = ev.x - edgeStartX
                        val dy = kotlin.math.abs(ev.y - edgeStartY)
                        if (dy > dp(48)) { edgeMode = 0; return false }
                        if (edgeMode == -1 && dx > triggerDist) {
                            edgeMode = 0
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            if (activeEntry.browserTab.state.value.canGoBack) activeEntry.browserTab.goBack() else goHome()
                            return true
                        }
                        if (edgeMode == 1 && dx < -triggerDist) {
                            edgeMode = 0
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            if (activeEntry.browserTab.state.value.canGoForward) activeEntry.browserTab.goForward()
                            return true
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> edgeMode = 0
                }
                return super.onInterceptTouchEvent(ev)
            }
        }.apply {
            setBackgroundColor(Color.parseColor("#070709"))
            visibility = View.GONE
        }

        val contentParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ).apply {
            topMargin = dp(50)
            bottomMargin = dp(52)
        }

        rootLayout = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#070709"))
            addView(uiWebView, FrameLayout.LayoutParams(-1, -1))
            addView(contentHolder, contentParams)
        }
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(rootLayout)

        // Create initial tab (Home by default, or restore if within configured window!)
        val launchLink = intent?.dataString?.takeIf { savedInstanceState == null }
        val startupMode = prefs.getString("startupMode", "restore_window") ?: "restore_window"
        val restoreMinutes = prefs.getInt("restoreMinutes", 35)
        // Done at launch: Android gives no reliable callback when the app is swiped away.
        if (savedInstanceState == null && prefs.getBoolean("clearOnStart", false)) {
            saveList("history", emptyList())
            saveList("session", emptyList())
            saveList("closedUrls", emptyList())
            engine.clearBrowsingData(clearCookies = true, clearCache = true)
        }
        applyWindowFlags()
        val savedSession = loadList("session")
        val savedTime = prefs.getLong("sessionTime", 0L)
        val withinWindow = savedTime > 0L && (System.currentTimeMillis() - savedTime) <= restoreMinutes * 60_000L

        NexoMediaService.onMediaAction = { act ->
            runOnUiThread {
                if (!::activeEntry.isInitialized) return@runOnUiThread
                when (act) {
                    "toggle" -> activeEntry.browserTab.evaluateJavaScript(
                        "(function(){var m=document.querySelector('video,audio');if(!m)return 'none';if(m.paused){m.play();return 'playing';}else{m.pause();return 'paused';}})()"
                    ) { res ->
                        val playing = res?.contains("playing") == true
                        val st = activeEntry.browserTab.state.value
                        val host = runCatching { Uri.parse(st.url).host.orEmpty() }.getOrDefault("NexoWeb")
                        NexoMediaService.startOrUpdate(this, st.title, host, playing)
                    }
                    "mute" -> activeEntry.browserTab.evaluateJavaScript(
                        "(function(){document.querySelectorAll('video,audio').forEach(function(m){m.muted=!m.muted;});})()", null
                    )
                    "stop" -> {
                        bgPlayActive = false
                        activeEntry.browserTab.evaluateJavaScript(
                            "(function(){document.querySelectorAll('video,audio').forEach(function(m){m.pause();});})()", null
                        )
                    }
                }
            }
        }

        val initialEntry = createTabEntry(isPrivate = false)
        activeEntry = initialEntry

        if (savedSession.isNotEmpty() && (startupMode == "always" || (startupMode == "restore_window" && withinWindow))) {
            val savedKa = loadList("keepAliveUrls").toSet()
            selectEntry(initialEntry, isHome = false)
            val firstUrl = savedSession.first()
            if (firstUrl in savedKa) initialEntry.keepAlive = true
            initialEntry.browserTab.loadUrl(firstUrl)
            savedSession.drop(1).forEach { u ->
                val e = createTabEntry(isPrivate = false)
                if (u in savedKa) e.keepAlive = true
                e.browserTab.loadUrl(u)
            }
            // A link opened from another app must not throw away the previous session.
            if (!launchLink.isNullOrBlank()) openUrl(launchLink, newTab = true)
        } else {
            selectEntry(initialEntry, isHome = true)
            if (!launchLink.isNullOrBlank()) openUrl(launchLink)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (activeEntry.browserTab.exitFullscreen()) return
                if (findBar != null) { hideFindBar(); return }
                if (overlayOpen) {
                    uiWebView.evaluateJavascript(
                        "window.NexoUI && window.NexoUI.handleBack ? window.NexoUI.handleBack() : false"
                    ) { res ->
                        if (res != "true") {
                            if (!onHomeOverlay && activeEntry.browserTab.state.value.url.startsWith("http")) {
                                setOverlayMode(false)
                            } else {
                                exitApp()
                            }
                        }
                    }
                } else if (activeEntry.browserTab.state.value.canGoBack) {
                    activeEntry.browserTab.goBack()
                } else {
                    goHome()
                }
            }
        })
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun toast(msg: String) = runOnUiThread {
        if (isFinishing || isDestroyed) return@runOnUiThread
        if (uiLoaded && overlayOpen) {
            val q = JSONObject.quote(msg)
            uiWebView.evaluateJavascript("window.NexoUI && window.NexoUI.toast && window.NexoUI.toast($q);", null)
        } else {
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun isHomeUrl(url: String): Boolean =
        url.isBlank() || url == "about:blank" || url.startsWith("nexo://")

    private fun isKeepAliveActive(entry: TabEntry): Boolean {
        val globalMode = prefs.getString("keepAliveMode", "off") ?: "off"
        val host = runCatching { Uri.parse(entry.browserTab.state.value.url).host.orEmpty() }.getOrDefault("")
        val siteAllowed = host.isNotEmpty() && host in loadList("keepAliveSites")
        if (entry.keepAlive || siteAllowed || globalMode == "always") {
            if (entry.keepAliveUntil > 0L && System.currentTimeMillis() > entry.keepAliveUntil) {
                entry.keepAlive = false
                entry.keepAliveUntil = 0L
                return false
            }
            return true
        }
        return false
    }

    private fun encodeThumbBitmap(bmp: Bitmap): String {
        val tw = 240
        val th = (tw * (bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat())).toInt().coerceIn(150, 360)
        val scaled = Bitmap.createScaledBitmap(bmp, tw, th, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 66, out)
        if (scaled !== bmp) scaled.recycle()
        return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun captureEntryThumbnail(entry: TabEntry, onDone: ((String) -> Unit)? = null) {
        val wv = entry.browserTab.view as? WebView ?: return
        if (wv.width <= 0 || wv.height <= 0 || isHomeUrl(entry.browserTab.state.value.url)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && wv.visibility == View.VISIBLE && !overlayOpen) {
            runCatching {
                val loc = IntArray(2)
                wv.getLocationInWindow(loc)
                val rect = Rect(loc[0], loc[1], loc[0] + wv.width, loc[1] + wv.height)
                val full = Bitmap.createBitmap(wv.width, wv.height, Bitmap.Config.ARGB_8888)
                PixelCopy.request(window, rect, full, { code ->
                    if (code == PixelCopy.SUCCESS) {
                        val b64 = runCatching { encodeThumbBitmap(full) }.getOrDefault("")
                        full.recycle()
                        if (b64.isNotEmpty()) {
                            entry.thumbBase64 = b64
                            onDone?.invoke(b64)
                            pushStateToUi()
                        }
                    } else {
                        full.recycle()
                        fallbackCanvasThumb(entry, wv, onDone)
                    }
                }, Handler(Looper.getMainLooper()))
                return
            }
        }
        fallbackCanvasThumb(entry, wv, onDone)
    }

    private fun fallbackCanvasThumb(entry: TabEntry, wv: WebView, onDone: ((String) -> Unit)? = null) {
        runCatching {
            val tw = 240
            val th = (tw * (wv.height.toFloat() / wv.width.toFloat())).toInt().coerceIn(150, 360)
            val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            canvas.scale(tw.toFloat() / wv.width.toFloat(), th.toFloat() / wv.height.toFloat())
            wv.draw(canvas)
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 64, out)
            bmp.recycle()
            val b64 = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            entry.thumbBase64 = b64
            onDone?.invoke(b64)
        }
    }


    private fun createTabEntry(isPrivate: Boolean): TabEntry =
        newEntry(nextTabNumId++, isPrivate).also { entries.add(it) }

    private fun newEntry(numId: Int, isPrivate: Boolean): TabEntry {
        val tab = engine.createTab(this, isPrivate)
        val entry = TabEntry(numId, tab)
        if (prefs.getString("keepAliveMode", "off") == "always") entry.keepAlive = true
        tab.setThirdPartyCookies(prefs.getBoolean("thirdPartyCookies", false))
        tab.setAutoplayAllowed(prefs.getBoolean("allowAutoplay", false))
        applyPagePrefs(tab) // before the first load, so restored tabs get them too
        tab.setCallbacks(
            onFavicon = { bmp ->
                runCatching {
                    val scaled = Bitmap.createScaledBitmap(bmp, 64, 64, true)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.PNG, 88, out)
                    if (scaled !== bmp) scaled.recycle()
                    val b64 = "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    entry.faviconBase64 = b64
                    val h = runCatching { Uri.parse(tab.state.value.url).host.orEmpty() }.getOrDefault("")
                    if (h.isNotEmpty() && !isPrivate) faviconCache[h] = b64
                    pushStateToUi()
                }
            },
            onPageFinished = {
                entry.activeTools.clear() // page scripts do not survive a load
                val h = runCatching { Uri.parse(tab.state.value.url).host.orEmpty() }.getOrDefault("")
                if (entry.faviconBase64.isEmpty() && h in faviconCache) {
                    entry.faviconBase64 = faviconCache[h].orEmpty()
                }
                captureEntryThumbnail(entry)
                mainHandler.postDelayed({ if (!isDestroyed && !isFinishing) captureEntryThumbnail(entry) }, 450L)
                pushStateToUi()
            },
            onDownload = { url, ua, cd, mime ->
                runOnUiThread {
                    NexoDownloadManager.promptAndDownload(this, url, ua, cd, mime, isPrivate) { msg -> toast(msg) }
                }
            }
        )
        return entry
    }

    /** The tools drawer floats above the live page: the shell turns transparent and comes to front. */
    private fun showSheetOverPage() {
        if (onHomeOverlay) return
        overlayOpen = true
        hideFindBar()
        contentHolder.visibility = View.VISIBLE
        uiWebView.setBackgroundColor(Color.TRANSPARENT)
        uiWebView.bringToFront()
    }

    private fun applyWindowFlags() {
        fun flag(bit: Int, on: Boolean) = if (on) window.addFlags(bit) else window.clearFlags(bit)
        val private = ::activeEntry.isInitialized && activeEntry.browserTab.state.value.isPrivate
        flag(WindowManager.LayoutParams.FLAG_SECURE, private || prefs.getBoolean("secureAll", false))
        flag(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, prefs.getBoolean("keepScreen", false))
    }

    private fun setOverlayMode(fullUi: Boolean) {
        overlayOpen = fullUi
        uiWebView.setBackgroundColor(Color.parseColor("#070709"))
        if (fullUi) hideFindBar()
        if (fullUi) pushStateToUi()
        runOnUiThread {
            contentHolder.visibility = if (fullUi) View.GONE else View.VISIBLE
            if (!fullUi) contentHolder.bringToFront()
            if (uiLoaded) {
                uiWebView.evaluateJavascript(
                    "window.NexoUI && window.NexoUI.setNativeBrowsingMode && window.NexoUI.setNativeBrowsingMode(${!fullUi});",
                    null
                )
            }
        }
    }

    private fun selectEntry(entry: TabEntry, isHome: Boolean? = null) {
        // A closed or crashed tab is already destroyed: do not touch its view.
        if (::activeEntry.isInitialized && activeEntry !== entry && activeEntry in entries) {
            captureEntryThumbnail(activeEntry)
            val prevKeepAlive = isKeepAliveActive(activeEntry)
            if (prevKeepAlive) {
                if (activeEntry.keepAliveVisitsLeft > 0) {
                    activeEntry.keepAliveVisitsLeft--
                    if (activeEntry.keepAliveVisitsLeft == 0) activeEntry.keepAlive = false
                }
                // Keep live view attached and invisible so switching back has zero reload!
                activeEntry.browserTab.view.visibility = View.INVISIBLE
            } else {
                activeEntry.browserTab.pause()
                activeEntry.browserTab.view.visibility = View.GONE
            }
        }

        activeEntry = entry
        val tab = entry.browserTab
        tab.resume()
        if (tab.view.parent !== contentHolder) {
            (tab.view.parent as? FrameLayout)?.removeView(tab.view)
            contentHolder.addView(tab.view, FrameLayout.LayoutParams(-1, -1))
        }
        tab.view.visibility = View.VISIBLE
        tab.view.bringToFront()

        // Clean up non-keep-alive views to save memory
        for (i in contentHolder.childCount - 1 downTo 0) {
            val child = contentHolder.getChildAt(i)
            if (child !== tab.view) {
                val owner = entries.firstOrNull { it.browserTab.view === child }
                if (owner == null || !isKeepAliveActive(owner)) {
                    contentHolder.removeViewAt(i)
                }
            }
        }

        applyPagePrefs(tab)
        hideFindBar()
        applyWindowFlags()

        // Long-press context menu on links & images
        (tab.view as? WebView)?.let { wv ->
            wv.setOnLongClickListener {
                val hit = wv.hitTestResult
                val extra = hit.extra ?: return@setOnLongClickListener false
                val isLink = hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                val isImg = hit.type == WebView.HitTestResult.IMAGE_TYPE || hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                if (!isLink && !isImg) return@setOnLongClickListener false
                val opts = mutableListOf<Pair<String, () -> Unit>>()
                if (isLink) {
                    opts.add("فتح في تبويب جديد" to { openUrl(extra, newTab = true, isPrivate = false) })
                    opts.add("فتح في تبويب خفي" to { openUrl(extra, newTab = true, isPrivate = true) })
                    opts.add("نسخ الرابط" to {
                        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("url", extra))
                        toast(getString(R.string.done))
                    })
                    opts.add("مشاركة الرابط" to { shareText(extra) })
                }
                if (isImg && (extra.startsWith("http://", true) || extra.startsWith("https://", true))) {
                    opts.add("حفظ الصورة" to {
                        val name = android.webkit.URLUtil.guessFileName(extra, null, "image/*")
                        NexoDownloadManager.enqueue(this@MainActivity, extra, name, null, "image/*", tab.state.value.isPrivate) { msg -> toast(msg) }
                    })
                }
                NexoDialog.showActions(
                    activity = this@MainActivity,
                    title = if (isImg && !isLink) "خيارات الصورة" else "خيارات الرابط",
                    subtitle = extra.take(120),
                    items = opts
                )
                true
            }
        }

        stateJob?.cancel()
        stateJob = lifecycleScope.launch {
            var lastSavedUrl = ""
            tab.state.collect { st ->
                if (st.isCrashed) {
                    toast("تم استعادة التبويب بعد تعطل مفاجئ")
                    replaceCrashedEntry(entry, st.url.ifBlank { "about:blank" })
                    return@collect
                }
                if (!st.isLoading && !st.isPrivate && !prefs.getBoolean("noHistory", false) &&
                    st.url.startsWith("http") && st.url != lastSavedUrl
                ) {
                    lastSavedUrl = st.url
                    saveList("history", (listOf(lastSavedUrl) + loadList("history")).distinct().take(500))
                }
                pushStateToUi()
            }
        }

        val showHome = isHome ?: isHomeUrl(tab.state.value.url)
        onHomeOverlay = showHome
        setOverlayMode(showHome)
        pushStateToUi()
    }

    private fun replaceCrashedEntry(crashed: TabEntry, url: String) {
        val idx = entries.indexOf(crashed)
        val isPriv = crashed.browserTab.state.value.isPrivate
        crashed.browserTab.destroy()
        val fresh = newEntry(crashed.numId, isPriv)
        fresh.keepAlive = crashed.keepAlive
        if (idx >= 0) entries[idx] = fresh else entries.add(fresh)
        selectEntry(fresh, isHome = isHomeUrl(url))
        if (url.startsWith("http")) fresh.browserTab.loadUrl(url)
    }

    private fun openUrl(raw: String, newTab: Boolean = false, isPrivate: Boolean = false) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val resolved = if (trimmed.startsWith("nexo://") || trimmed.startsWith("about:")) trimmed
        else SearchProviders.resolveInput(trimmed, provider)

        if (isHomeUrl(resolved)) {
            if (newTab) {
                val e = createTabEntry(isPrivate)
                selectEntry(e, isHome = true)
            } else {
                goHome()
            }
            return
        }

        onHomeOverlay = false
        val target = if (newTab) {
            createTabEntry(isPrivate).also { selectEntry(it, isHome = false) }
        } else {
            activeEntry.also { setOverlayMode(false) }
        }
        target.browserTab.loadUrl(resolved)
        pushStateToUi()
    }

    private fun goHome() {
        if (::activeEntry.isInitialized) captureEntryThumbnail(activeEntry)
        onHomeOverlay = true
        setOverlayMode(true)
        pushStateToUi()
    }

    private fun closeEntryByNumId(numId: Int) {
        val target = entries.firstOrNull { it.numId == numId } ?: return
        val u = target.browserTab.state.value.url
        if (!target.browserTab.state.value.isPrivate && u.startsWith("http")) closedUrls.addLast(u)
        entries.remove(target)
        target.browserTab.destroy()
        if (entries.isEmpty()) {
            val fresh = createTabEntry(false)
            selectEntry(fresh, isHome = true)
        } else if (activeEntry === target) {
            val next = entries.last()
            selectEntry(next, isHome = isHomeUrl(next.browserTab.state.value.url))
        } else {
            pushStateToUi()
        }
    }

    private fun closeAllEntriesInScope(isPrivate: Boolean) {
        val toRemove = entries.filter { it.browserTab.state.value.isPrivate == isPrivate }
        if (toRemove.isEmpty()) return
        toRemove.forEach { target ->
            val u = target.browserTab.state.value.url
            if (!isPrivate && u.startsWith("http")) closedUrls.addLast(u)
            entries.remove(target)
            target.browserTab.destroy()
        }
        if (entries.isEmpty()) {
            val fresh = createTabEntry(false)
            selectEntry(fresh, isHome = true)
        } else if (toRemove.any { it === activeEntry }) {
            val next = entries.last()
            selectEntry(next, isHome = isHomeUrl(next.browserTab.state.value.url))
        } else {
            pushStateToUi()
        }
    }

    /** Page settings are global: each tab is brought in line when created or selected. */
    private fun applyPagePrefs(tab: BrowserTab) {
        tab.setUserAgent(prefs.getString("ua", "").orEmpty().ifEmpty { null })
        val st = tab.state.value
        val zoom = prefs.getInt("textZoom", 100)
        val images = prefs.getBoolean("images", true)
        val js = prefs.getBoolean("js", true)
        if (st.textZoom != zoom) tab.setTextZoom(zoom)
        if (st.imagesEnabled != images) tab.setImagesEnabled(images)
        if (st.jsEnabled != js) tab.setJavaScriptEnabled(js)
    }

    private fun savePagePref(edit: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(edit).apply()
        applyPagePrefs(activeEntry.browserTab)
        pushStateToUi()
    }

    private var findBar: View? = null

    private fun showFindBar(query: String) {
        hideFindBar()
        if (query.isBlank()) return
        val tab = activeEntry.browserTab
        fun cell(label: String, description: String?, onTap: (() -> Unit)?) = TextView(this).apply {
            text = label
            contentDescription = description
            gravity = Gravity.CENTER
            textSize = 16f
            setTextColor(Color.WHITE)
            if (onTap != null) setOnClickListener { onTap() }
        }
        val count = cell("…", null, null)
        val bar = LinearLayout(this).apply {
            setBackgroundColor(Color.parseColor("#17171D"))
            addView(count, LinearLayout.LayoutParams(0, dp(48), 1f))
            addView(cell("▲", "النتيجة السابقة") { tab.findNext(false) }, dp(56), dp(48))
            addView(cell("▼", "النتيجة التالية") { tab.findNext(true) }, dp(56), dp(48))
            addView(cell("✕", "إغلاق البحث") { hideFindBar() }, dp(56), dp(48))
        }
        rootLayout.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = dp(52) })
        findBar = bar
        tab.setFindListener { current, total -> count.text = if (total == 0) "لا نتائج" else "$current / $total" }
        tab.findInPage(query, true)
    }

    private fun hideFindBar() {
        val bar = findBar ?: return
        findBar = null
        rootLayout.removeView(bar)
        if (::activeEntry.isInitialized) activeEntry.browserTab.clearFind()
    }

    private var pushQueued = false

    private fun pushStateToUi() {
        if (pushQueued) return
        pushQueued = true
        mainHandler.postDelayed({ pushQueued = false; pushStateNow() }, 100L)
    }

    private fun pushStateNow() {
        if (!uiLoaded || !::activeEntry.isInitialized || isFinishing || isDestroyed) return
        val st = activeEntry.browserTab.state.value
        val showHome = onHomeOverlay || isHomeUrl(st.url)
        val payload = JSONObject().apply {
            put("engineName", engine.engineName)
            put("supportsExtensions", engine.supportsExtensions)
            put("activeTabId", activeEntry.numId)
            put("activeIsHome", showHome)
            put("url", if (showHome) "nexo://home" else st.url)
            put("title", if (showHome) "NexoWeb" else st.title.ifBlank { st.url })
            put("progress", st.progress)
            put("isLoading", st.isLoading)
            put("canGoBack", st.canGoBack)
            put("canGoForward", st.canGoForward)
            put("isSecure", st.isSecure)
            put("isPrivate", st.isPrivate)
            put("desktopMode", st.desktopMode)
            put("keepAlive", isKeepAliveActive(activeEntry))
            put("keepAliveMode", prefs.getString("keepAliveMode", "off"))
            put("keepAliveMinutes", prefs.getInt("keepAliveMinutes", 30))
            put("keepAliveSites", JSONArray(loadList("keepAliveSites")))
            put("textZoom", st.textZoom)
            put("imagesEnabled", st.imagesEnabled)
            put("jsEnabled", st.jsEnabled)
            put("blockedCount", st.blockedCount)
            put("totalBlocked", NetFilter.totalBlocked)
            put("adBlockEnabled", NetFilter.enabled)
            put("httpsFirst", HttpsFirst.enabled)
            put("flags", JSONObject().apply { PREF_FLAGS.forEach { put(it, prefs.getBoolean(it, false)) } })
            put("activeTools", JSONArray(activeEntry.activeTools.toList()))
            put("adBlockRules", NetFilter.ruleCount())
            put("searchProvider", provider.id)
            put("startupMode", prefs.getString("startupMode", "restore_window"))
            put("restoreMinutes", prefs.getInt("restoreMinutes", 35))
            put("uaIndex", prefs.getInt("uaIndex", 0))
            put("isOverlay", overlayOpen)
            put("tabs", JSONArray().apply {
                entries.forEach { e ->
                    val s = e.browserTab.state.value
                    val u = if (isHomeUrl(s.url)) "nexo://home" else s.url
                    put(JSONObject().apply {
                        put("id", e.numId)
                        put("url", u)
                        put("title", s.title.ifBlank { if (u == "nexo://home") "الرئيسية" else u.removePrefix("https://").removePrefix("http://").substringBefore("/") })
                        put("private", s.isPrivate)
                        put("secure", s.isSecure)
                        put("loading", s.isLoading)
                        put("keepAlive", isKeepAliveActive(e))
                        put("thumb", if (overlayOpen) e.thumbBase64 else "")
                        put("favicon", e.faviconBase64)
                        put("active", e === activeEntry)
                    })
                }
            })
            put("bgPlayEnabled", prefs.getBoolean("bgPlay", true))
            put("downloads", NexoDownloadManager.historyJson(this@MainActivity))
            put("wpUri", if (prefs.getString("wp_uri", "").isNullOrEmpty()) "" else savedWallpaperUrl())
            put("wpType", prefs.getString("wp_type", "image"))
            put("bookmarks", JSONArray(loadList("marks")))
            put("history", JSONArray(loadList("history").take(60)))
        }
        runOnUiThread {
            uiWebView.evaluateJavascript("window.NexoUI && window.NexoUI.syncFromNative && window.NexoUI.syncFromNative($payload);", null)
        }
    }

    private fun fetchSuggestionsAsync(query: String, target: String) {
        suggestJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty() || activeEntry.browserTab.state.value.isPrivate ||
            prefs.getBoolean("noSuggestions", false)
        ) return
        suggestJob = lifecycleScope.launch {
            val suggestions = withContext(Dispatchers.IO) {
                val urlStr = provider.buildSuggestUrl(trimmed)
                if (urlStr.isBlank()) return@withContext emptyList<String>()
                runCatching {
                    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 2500
                        readTimeout = 2500
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    try {
                        if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext emptyList<String>()
                        val body = conn.inputStream.bufferedReader().use { r ->
                            val sb = StringBuilder()
                            val buf = CharArray(8192)
                            while (sb.length < 131_072) {
                                val n = r.read(buf)
                                if (n < 0) break
                                sb.append(buf, 0, n)
                            }
                            sb.toString()
                        }
                        val parsed = JSONTokener(body).nextValue()
                        val list = mutableListOf<String>()
                        when (parsed) {
                            is JSONArray -> {
                                // OpenSearch format: [query, [sug1, sug2, ...]]
                                if (parsed.length() >= 2 && parsed.opt(1) is JSONArray) {
                                    val arr = parsed.getJSONArray(1)
                                    for (i in 0 until arr.length().coerceAtMost(8)) {
                                        val s = arr.optString(i).trim()
                                        if (s.isNotEmpty()) list.add(s)
                                    }
                                }
                            }
                            is JSONObject -> {
                                // Qwant format
                                val items = parsed.optJSONObject("data")?.optJSONArray("items")
                                if (items != null) {
                                    for (i in 0 until items.length().coerceAtMost(8)) {
                                        val s = items.optJSONObject(i)?.optString("value").orEmpty().trim()
                                        if (s.isNotEmpty()) list.add(s)
                                    }
                                }
                            }
                        }
                        list
                    } finally {
                        conn.disconnect()
                    }
                }.getOrDefault(emptyList())
            }
            if (isFinishing || isDestroyed || !uiLoaded) return@launch
            val arrJson = JSONArray(suggestions)
            val qJson = JSONObject.quote(trimmed)
            val targetJson = JSONObject.quote(target)
            uiWebView.evaluateJavascript(
                "window.NexoUI && window.NexoUI.onLiveSuggestions && window.NexoUI.onLiveSuggestions($qJson, $arrJson, $targetJson);",
                null
            )
        }
    }

    private fun requireActivePage(tab: BrowserTab): Boolean {
        if (onHomeOverlay || isHomeUrl(tab.state.value.url)) {
            toast("افتح موقعاً أولاً لاستخدام هذه الأداة")
            return false
        }
        return true
    }

    private fun showKeepAliveDialog() {
        val entry = activeEntry
        val host = runCatching { Uri.parse(entry.browserTab.state.value.url).host.orEmpty() }.getOrDefault("")
        val options = arrayOf(
            "إيقاف الإبقاء حياً لهذا التبويب",
            "إبقاء التبويب حياً: 15 دقيقة",
            "إبقاء التبويب حياً: 30 دقيقة",
            "إبقاء التبويب حياً: ساعة واحدة",
            "إبقاء التبويب حياً: 3 زيارات",
            "إبقاء التبويب حياً: دائم",
            if (host.isNotEmpty() && host in loadList("keepAliveSites")) "إزالة $host من القائمة الدائمة" else "إبقاء هذا الموقع ($host) حياً دائماً"
        )
        val kaActions = listOf(
            "إيقاف الإبقاء حياً لهذا التبويب" to { entry.keepAlive = false; entry.keepAliveUntil = 0L; entry.keepAliveVisitsLeft = 0; saveKeepAliveUrls(); toast("تم الإيقاف") },
            "إبقاء التبويب حياً: 15 دقيقة" to { entry.keepAlive = true; entry.keepAliveUntil = System.currentTimeMillis() + 15 * 60_000L; saveKeepAliveUrls(); toast("نشط لمدة 15 دقيقة") },
            "إبقاء التبويب حياً: 30 دقيقة" to { entry.keepAlive = true; entry.keepAliveUntil = System.currentTimeMillis() + 30 * 60_000L; saveKeepAliveUrls(); toast("نشط لمدة 30 دقيقة") },
            "إبقاء التبويب حياً: ساعة واحدة" to { entry.keepAlive = true; entry.keepAliveUntil = System.currentTimeMillis() + 60 * 60_000L; saveKeepAliveUrls(); toast("نشط لمدة ساعة") },
            "إبقاء التبويب حياً: 3 زيارات" to { entry.keepAlive = true; entry.keepAliveVisitsLeft = 3; saveKeepAliveUrls(); toast("نشط لـ 3 زيارات") },
            "إبقاء التبويب حياً: دائم (يُحفظ بعد الإغلاق)" to { entry.keepAlive = true; entry.keepAliveUntil = 0L; entry.keepAliveVisitsLeft = 0; saveKeepAliveUrls(); toast("نشط دائماً") },
            options[6] to {
                if (host.isNotEmpty()) {
                    val cur = loadList("keepAliveSites").toMutableList()
                    if (host in cur) { cur.remove(host); toast("تمت الإزالة: $host") }
                    else { cur.add(host); toast("سيبقى $host حياً دائماً") }
                    saveList("keepAliveSites", cur.distinct())
                }
            }
        )
        NexoDialog.showActions(
            activity = this,
            title = "إبقاء الصفحة نشطة (Keep-Alive)",
            subtitle = if (host.isNotEmpty()) "$host · ${if (isKeepAliveActive(entry)) "مفعّل الآن" else "متوقف"}" else "التبويب الحالي",
            items = kaActions.map { (lbl, fn) -> lbl to { fn(); pushStateToUi() } }
        )
    }

    private fun runTool(toolId: String) {
        val tab = activeEntry.browserTab
        val wv = tab.view as? WebView
        when (toolId) {
            "home" -> goHome()
            "back" -> if (tab.state.value.canGoBack) tab.goBack() else goHome()
            "forward" -> tab.goForward()
            "reload" -> if (tab.state.value.isLoading) tab.stop() else tab.reload()
            "stop" -> tab.stop()
            "new_tab" -> openUrl("nexo://home", newTab = true, isPrivate = false)
            "private_tab" -> openUrl("nexo://home", newTab = true, isPrivate = true)
            "duplicate_tab" -> openUrl(tab.state.value.url.ifBlank { "nexo://home" }, newTab = true, isPrivate = tab.state.value.isPrivate)
            "reopen_tab" -> closedUrls.removeLastOrNull()?.let { openUrl(it, newTab = true) } ?: toast("لا يوجد تبويب مغلق")
            "keep_alive" -> showKeepAliveDialog()
            "desktop" -> {
                tab.setDesktopMode(!tab.state.value.desktopMode)
                toast(if (!tab.state.value.desktopMode) "وضع سطح المكتب: متوقف" else "وضع سطح المكتب: مفعّل")
                pushStateToUi()
            }
            "images_toggle" -> savePagePref { putBoolean("images", !tab.state.value.imagesEnabled) }
            "js_toggle" -> savePagePref { putBoolean("js", !tab.state.value.jsEnabled) }
            "adblock" -> {
                NetFilter.enabled = !NetFilter.enabled
                prefs.edit().putBoolean("adblock", NetFilter.enabled).apply()
                toast(if (NetFilter.enabled) "حجب الإعلانات: مفعّل" else "حجب الإعلانات: متوقف")
                pushStateToUi()
            }
            "bookmark_add", "bookmarks" -> {
                if (toolId == "bookmark_add") {
                    val u = tab.state.value.url
                    if (u.startsWith("http")) {
                        saveList("marks", (listOf(u) + loadList("marks")).distinct())
                        toast(getString(R.string.done))
                        pushStateToUi()
                    } else toast("افتح موقعاً أولاً")
                } else showListDialog("المفضلة", loadList("marks")) { openUrl(it, false) }
            }
            "history" -> showListDialog("السجل", loadList("history")) { openUrl(it, false) }
            "share" -> shareText(tab.state.value.url.ifBlank { "https://ilya-ps.pages.dev" })
            "copy_url" -> {
                getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("url", tab.state.value.url))
                toast(getString(R.string.done))
            }
            "open_clipboard" -> {
                val text = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                if (!text.isNullOrEmpty()) openUrl(text, newTab = false) else toast("الحافظة فارغة")
            }
            "downloads" -> {
                setOverlayMode(true)
                uiWebView.evaluateJavascript("window.NexoUI && window.NexoUI.openSettings && window.NexoUI.openSettings('downloads');", null)
                pushStateToUi()
            }
            "translate" -> if (requireActivePage(tab)) PageTranslator(this, tab).choose()
            "qr_scan" -> IntentIntegrator(this).setDesiredBarcodeFormats(IntentIntegrator.QR_CODE).setBeepEnabled(false).initiateScan()
            "source" -> if (requireActivePage(tab)) fetchDomHtml { html ->
                SourceActivity.source = html
                SourceActivity.base = tab.state.value.url
                sourceLauncher.launch(Intent(this, SourceActivity::class.java))
            }
            "save_source" -> if (requireActivePage(tab)) fetchDomHtml { html ->
                pendingSource = html
                saveSourceLauncher.launch("page-source.html")
            }
            "save_archive" -> if (requireActivePage(tab)) {
                if (wv != null) PageSaver.archive(this, wv, tab.state.value.title) else toast(getString(R.string.lite))
            }
            "screenshot" -> if (requireActivePage(tab)) {
                // Wait for the tools sheet to leave the screen before copying pixels.
                if (wv != null) mainHandler.postDelayed({ PageSaver.screenshot(this, wv, tab.state.value.title) }, 350L)
                else toast(getString(R.string.lite))
            }
            "print" -> if (requireActivePage(tab)) {
                if (wv != null) {
                    val attrs = PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                        .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                        .build()
                    getSystemService(PrintManager::class.java)?.print(
                        tab.state.value.title.ifBlank { "NexoWeb" },
                        wv.createPrintDocumentAdapter(tab.state.value.title.ifBlank { "page" }),
                        attrs
                    )
                } else toast(getString(R.string.lite))
            }
            "devtools" -> if (requireActivePage(tab)) launchDevTools()
            "speak", "tts" -> {
                if (speaker.isSpeaking) { speaker.stop(); toast("تم إيقاف القراءة") }
                else if (requireActivePage(tab)) runJsTool("extract_text", showDialog = false) { txt ->
                    if (!txt.isNullOrBlank()) speaker.speak(this, txt)
                }
            }
            "netlog" -> {
                val list = NetFilter.entries()
                if (list.isEmpty()) toast("سجل الشبكة فارغ")
                else NexoDialog.showActions(
                    activity = this,
                    title = "سجل الشبكة (${list.size})",
                    items = list.take(40).map { item -> item to { shareText(item) } },
                    neutralLabel = "مسح السجل",
                    onNeutral = { NetFilter.clearLog(); toast("تم مسح سجل الشبكة") }
                )
            }
            "rotate" -> {
                requestedOrientation = if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            "fullscreen" -> {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                val hide = !prefs.getBoolean("fs", false)
                prefs.edit().putBoolean("fs", hide).apply()
                if (hide) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
            }
            "add_home" -> {
                val u = tab.state.value.url
                if (u.startsWith("http")) {
                    ShortcutManagerCompat.requestPinShortcut(
                        this,
                        ShortcutInfoCompat.Builder(this, u)
                            .setShortLabel(tab.state.value.title.ifBlank { Uri.parse(u).host ?: "Web" })
                            .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                            .setIntent(Intent(Intent.ACTION_VIEW, Uri.parse(u), this, MainActivity::class.java))
                            .build(),
                        null
                    )
                } else toast("افتح موقعاً أولاً")
            }
            "find" -> if (requireActivePage(tab)) {
                if (engine.supportsExtensions) toast(getString(R.string.lite)) else promptFindInPage()
            }
            "sniffer", "resources" -> if (requireActivePage(tab)) tab.evaluateJavaScript(PageScripts.RESOURCES) { raw ->
                val msg = raw ?: "[]"
                runOnUiThread {
                    NexoDialog.showInfo(
                        activity = this,
                        title = "الموارد والوسائط",
                        message = msg.take(4000),
                        primaryLabel = "نسخ الكل",
                        onPrimary = {
                            getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("resources", msg))
                            toast("تم النسخ")
                        }
                    )
                }
            }
            "clear", "clear_site" -> NexoDialog.showInfo(
                activity = this,
                title = "مسح بيانات المتصفح",
                message = "ستُمسح الكوكيز والكاش لكل المواقع، وسيُسجَّل خروجك منها.",
                primaryLabel = "مسح",
                onPrimary = {
                    engine.clearBrowsingData(clearCookies = true, clearCache = true)
                    tab.clearFormData()
                    toast(getString(R.string.done))
                }
            )
            "about" -> openUrl("https://ilya-ps.pages.dev", newTab = true)
            "offline_pages" -> {
                val files = PageSaver.saved(this)
                if (files.isEmpty()) toast("لا توجد صفحات محفوظة")
                else NexoDialog.showActions(
                    activity = this,
                    title = "الصفحات المحفوظة (${files.size})",
                    items = files.map { f -> f.name.removeSuffix(".mht") to { openArchive(f) } },
                    neutralLabel = "حذف الكل",
                    onNeutral = { files.forEach { it.delete() }; toast(getString(R.string.done)) }
                )
            }
            "site_shield" -> {
                val host = Uri.parse(tab.state.value.url).host.orEmpty()
                if (host.isEmpty()) { toast("افتح موقعاً أولاً"); return }
                val allowed = host in NetFilter.allowed
                NetFilter.allowed = if (allowed) NetFilter.allowed - host else NetFilter.allowed + host
                saveList("allowed", NetFilter.allowed.toList())
                toast(if (allowed) "تم تفعيل الحجب على $host" else "تم استثناء $host من الحجب")
                tab.reload()
                pushStateToUi()
            }
            "keep_screen" -> {
                val on = !prefs.getBoolean("keepScreen", false)
                prefs.edit().putBoolean("keepScreen", on).apply()
                applyWindowFlags()
                pushStateToUi()
                toast(if (on) "إبقاء الشاشة مضاءة: مفعّل" else "إبقاء الشاشة مضاءة: متوقف")
            }
            "ssl_info" -> {
                val u = tab.state.value.url
                val cert = wv?.certificate
                val msg = buildString {
                    appendLine("العنوان: $u")
                    appendLine("الاتصال: ${if (u.startsWith("https")) "🔒 HTTPS مشفّر" else "⚠ HTTP غير مشفّر"}")
                    if (cert != null) {
                        appendLine("الجهة المصدرة: ${cert.issuedBy?.cName ?: "-"}")
                        appendLine("صادر لـ: ${cert.issuedTo?.cName ?: "-"}")
                        appendLine("صالح حتى: ${cert.validNotAfterDate}")
                    }
                }
                NexoDialog.showInfo(this, "معلومات الأمان والشهادة", msg)
            }
            "force_zoom" -> if (requireActivePage(tab)) {
                tab.evaluateJavaScript(
                    "(function(){var m=document.querySelector('meta[name=viewport]');if(m)m.content='width=device-width,initial-scale=1,maximum-scale=5,user-scalable=yes';return 'Pinch zoom enabled';})()"
                ) { toast("تم تفعيل التكبير الحر") }
            }
            "bg_play" -> {
                val on = !prefs.getBoolean("bgPlay", true)
                prefs.edit().putBoolean("bgPlay", on).apply()
                if (on) requestNotifPermissionIfNeeded() else NexoMediaService.stop(this)
                toast(if (on) "التشغيل بالخلفية مع الإشعارات: مفعّل" else "التشغيل بالخلفية: متوقف")
                pushStateToUi()
            }
            "downloads_mgr" -> {
                val hist = NexoDownloadManager.historyJson(this)
                if (hist.length() == 0) toast("سجل التنزيلات فارغ")
                else {
                    val items = (0 until hist.length()).map { i ->
                        val o = hist.getJSONObject(i)
                        val name = o.optString("name", "file")
                        val url = o.optString("url", "")
                        name to {
                            NexoDownloadManager.promptAndDownload(this, url, null, null, o.optString("mime")) { msg -> toast(msg) }
                        }
                    }
                    NexoDialog.showActions(
                        activity = this,
                        title = "مدير التنزيلات الذكي (${hist.length()})",
                        items = items,
                        neutralLabel = "مسح السجل",
                        onNeutral = { NexoDownloadManager.clearHistory(this); toast("تم مسح السجل") }
                    )
                }
            }
            "auto_refresh" -> {
                if (autoRefreshJob?.isActive == true) {
                    autoRefreshJob?.cancel()
                    autoRefreshJob = null
                    toast("تم إيقاف التحديث التلقائي")
                } else {
                    autoRefreshJob = lifecycleScope.launch {
                        toast("التحديث التلقائي: كل 30 ثانية")
                        while (true) {
                            kotlinx.coroutines.delay(30_000L)
                            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                                !onHomeOverlay && !isHomeUrl(activeEntry.browserTab.state.value.url)
                            ) {
                                activeEntry.browserTab.reload()
                            }
                        }
                    }
                }
            }
            "page_zoom_in" -> {
                val next = (tab.state.value.textZoom + 15).coerceAtMost(250)
                savePagePref { putInt("textZoom", next) }
                toast("حجم النص: $next%")
            }
            "page_zoom_out" -> {
                val next = (tab.state.value.textZoom - 15).coerceAtLeast(50)
                savePagePref { putInt("textZoom", next) }
                toast("حجم النص: $next%")
            }
            "exit" -> finishAffinity()
            else -> if (requireActivePage(tab)) runJsTool(toolId, showDialog = true)
        }
    }

    private fun openArchive(file: File) {
        onHomeOverlay = false
        setOverlayMode(false)
        if (!activeEntry.browserTab.loadArchive(file)) {
            goHome()
            toast(getString(R.string.lite))
        }
    }

    private fun wallpaperFile(): File? = filesDir.listFiles()?.firstOrNull { it.name.startsWith("nexo_wallpaper.") }

    private fun wallpaperUrl() = "https://$WALLPAPER_HOST/wallpaper?t=" + System.currentTimeMillis()

    /** Stored once per chosen file; also migrates the old file:// value. */
    private fun savedWallpaperUrl(): String {
        val saved = prefs.getString("wp_uri", "").orEmpty()
        if (saved.startsWith("https://$WALLPAPER_HOST/")) return saved
        return wallpaperUrl().also { prefs.edit().putString("wp_uri", it).apply() }
    }

    /** Videos ask for byte ranges, so answer them. */
    private fun wallpaperResponse(range: String?): android.webkit.WebResourceResponse? = runCatching {
        val f = wallpaperFile() ?: return null
        val mime = when (f.extension.lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "webm" -> "video/webm"
            "mp4" -> "video/mp4"
            else -> "image/jpeg"
        }
        val total = f.length()
        val from = range?.substringAfter("bytes=")?.substringBefore('-')?.toLongOrNull()?.coerceIn(0, maxOf(0, total - 1))
        val stream = f.inputStream()
        val headers = mutableMapOf("Accept-Ranges" to "bytes", "Access-Control-Allow-Origin" to "*")
        if (from != null) {
            stream.channel.position(from)
            headers["Content-Range"] = "bytes $from-${total - 1}/$total"
        }
        headers["Content-Length"] = (total - (from ?: 0)).toString()
        android.webkit.WebResourceResponse(mime, null, if (from != null) 206 else 200, if (from != null) "Partial Content" else "OK", headers, stream)
    }.getOrNull()

    private fun exitApp() {
        if (!prefs.getBoolean("confirmExit", false)) return finish()
        NexoDialog.showInfo(this, "الخروج", "هل تريد إغلاق المتصفح؟", primaryLabel = "خروج", onPrimary = { finish() })
    }

    private fun confirmErase(message: String, erase: () -> Unit) =
        NexoDialog.showInfo(this, "تأكيد المسح", message, primaryLabel = "مسح", onPrimary = {
            erase()
            toast(getString(R.string.done))
            pushStateToUi()
        })

    private fun showListDialog(title: String, items: List<String>, onPick: (String) -> Unit) {
        if (items.isEmpty()) { toast("$title: فارغة"); return }
        NexoDialog.showActions(this, title, items = items.map { item -> item to { onPick(item) } })
    }

    private fun runJsTool(id: String, showDialog: Boolean = true, onText: ((String?) -> Unit)? = null) {
        val mapped = when (id) {
            "night" -> "dark"
            "speed" -> "speed_2x"
            "autoscroll" -> "auto_scroll"
            "hide" -> "remove_sticky"
            else -> id
        }
        val code = Tools.byId(mapped) ?: return
        val entry = activeEntry
        entry.browserTab.evaluateJavaScript(code) { raw ->
            val v = raw?.let { runCatching { JSONTokener(it).nextValue() as? String }.getOrNull() }
            // A tool that could not apply must not light up.
            if (id in TOGGLE_TOOLS && v != null && !v.startsWith("لا ") && !v.startsWith("الموقع")) {
                if (!entry.activeTools.remove(id)) entry.activeTools.add(id)
                pushStateToUi()
            }
            onText?.invoke(v)
            if (showDialog && !v.isNullOrBlank()) {
                runOnUiThread {
                    if (v.length <= 45) {
                        toast(v)
                    } else {
                        NexoDialog.showInfo(
                            activity = this,
                            title = "نتيجة الأداة",
                            message = v,
                            primaryLabel = "نسخ",
                            onPrimary = {
                                getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("nexo", v))
                                toast("تم النسخ")
                            }
                        )
                    }
                }
            }
        }
    }

    private fun promptFindInPage() {
        NexoDialog.showInput(
            activity = this,
            title = "بحث في الصفحة",
            hint = "اكتب كلمة البحث...",
            primaryLabel = "بحث",
            neutralLabel = "مسح",
            onPrimary = { q -> showFindBar(q) },
            onNeutral = { hideFindBar() }
        )
    }

    private fun fetchDomHtml(use: (String) -> Unit) {
        if (engine.supportsExtensions) { toast(getString(R.string.lite)); return }
        activeEntry.browserTab.evaluateJavaScript("'<!DOCTYPE html>\\n'+document.documentElement.outerHTML") { json ->
            val html = json?.let { runCatching { JSONTokener(it).nextValue() as? String }.getOrNull() }
            if (html == null) toast("افتح صفحة ويب صالحة أولاً") else use(html)
        }
    }

    private fun launchDevTools() {
        if (engine.supportsExtensions) { toast(getString(R.string.lite)); return }
        lifecycleScope.launch {
            val js = cachedErudaJs ?: withContext(Dispatchers.IO) {
                assets.open("nexo/devtools/eruda.js").bufferedReader().use { it.readText() }
            }.also { cachedErudaJs = it }
            activeEntry.browserTab.evaluateJavaScript("if(!window.eruda){$js\n;eruda.init();}eruda.show();")
        }
    }

    private fun shareText(text: String) {
        runCatching {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
        }.onFailure { toast(getString(R.string.fail)) }
    }

    private fun savePickedWallpaper(uri: Uri) {
        try {
            val mime = contentResolver.getType(uri).orEmpty()
            val isVideo = mime.startsWith("video/")
            val ext = when {
                isVideo && mime.contains("webm") -> "webm"
                isVideo -> "mp4"
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            lifecycleScope.launch {
                val dest = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = File(filesDir, "wallpaper.tmp")
                        contentResolver.openInputStream(uri)!!.use { input ->
                            tmp.outputStream().use { input.copyTo(it) }
                        }
                        filesDir.listFiles()?.filter { it.name.startsWith("nexo_wallpaper.") }?.forEach { it.delete() }
                        File(filesDir, "nexo_wallpaper.$ext").also { check(tmp.renameTo(it)) }
                    }.getOrNull()
                }
                if (dest == null) {
                    toast("تعذر قراءة الملف المختار")
                    return@launch
                }
                val fileUri = wallpaperUrl()
                val type = if (isVideo) "video" else "image"
                prefs.edit().putString("wp_uri", fileUri).putString("wp_type", type).apply()
                uiWebView.evaluateJavascript(
                    "window.NexoUI && window.NexoUI.onWallpaperPicked && window.NexoUI.onWallpaperPicked(${JSONObject.quote(fileUri)}, ${JSONObject.quote(type)});",
                    null
                )
                toast(if (isVideo) "تم حفظ خلفية الفيديو بنجاح" else "تم حفظ خلفية الصورة بنجاح")
                pushStateToUi()
            }
        } catch (e: Exception) {
            toast("فشل حفظ الخلفية: ${e.localizedMessage ?: "خطأ"}")
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        window.decorView.post {
            contentHolder.requestLayout()
            uiWebView.requestLayout()
            if (::activeEntry.isInitialized) (activeEntry.browserTab.view as? WebView)?.requestLayout()
            val isLand = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
            uiWebView.evaluateJavascript(
                "document.body.classList.toggle('is-landscape', $isLand);",
                null
            )
        }
    }

    private fun loadList(key: String): List<String> =
        prefs.getString(key, "").orEmpty().split("\n").filter { it.isNotBlank() }

    private fun saveList(key: String, list: List<String>) {
        prefs.edit().putString(key, list.joinToString("\n")).apply()
    }

    @Deprecated("zxing")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_WALLPAPER) {
            if (resultCode == RESULT_OK && data?.data != null) {
                savePickedWallpaper(data.data!!)
            } else {
                toast("لم يتم اختيار خلفية")
            }
            return
        }
        if (requestCode == FileRequest.CODE) {
            if (uiFileCallback != null) {
                val results = if (resultCode == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null
                uiFileCallback?.onReceiveValue(results)
                uiFileCallback = null
                return
            }
            FileRequest.onResult?.invoke(resultCode, data)
            return
        }
        IntentIntegrator.parseActivityResult(requestCode, resultCode, data)?.contents?.let {
            openUrl(it, newTab = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.dataString?.let { openUrl(it, newTab = true) }
    }

    private fun saveKeepAliveUrls() {
        val kaUrls = entries.filter { !it.browserTab.state.value.isPrivate && it.keepAlive }
            .map { it.browserTab.state.value.url }
            .filter { it.startsWith("http") }
            .distinct()
        saveList("keepAliveUrls", kaUrls)
    }

    private fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 901)
            }
        }
    }

    override fun onStop() {
        val urls = entries.filter { !it.browserTab.state.value.isPrivate }
            .map { it.browserTab.state.value.url }
            .filter { it.startsWith("http") }
        prefs.edit()
            .putString("session", urls.joinToString("\n"))
            .putLong("sessionTime", if (urls.isNotEmpty()) System.currentTimeMillis() else 0L)
            .apply()
        saveKeepAliveUrls()

        val bgEnabled = prefs.getBoolean("bgPlay", true)
        if (bgEnabled && ::activeEntry.isInitialized && !onHomeOverlay) {
            val st = activeEntry.browserTab.state.value
            val host = runCatching { Uri.parse(st.url).host.orEmpty() }.getOrDefault("NexoWeb")
            activeEntry.browserTab.evaluateJavaScript(
                "(function(){var m=document.querySelectorAll('video,audio');for(var i=0;i<m.length;i++){if(!m[i].paused&&!m[i].ended)return 'PLAYING';}return 'IDLE';})()"
            ) { res ->
                if (!isDestroyed && res?.contains("PLAYING") == true) {
                    bgPlayActive = true
                    NexoMediaService.startOrUpdate(this, st.title, host, true)
                }
            }
        }
        if (!bgEnabled && ::activeEntry.isInitialized) {
            activeEntry.browserTab.evaluateJavaScript(
                "document.querySelectorAll('video,audio').forEach(function(m){m.pause();});"
            )
            activeEntry.browserTab.pause()
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::activeEntry.isInitialized) activeEntry.browserTab.resume()
        if (bgPlayActive) {
            bgPlayActive = false
            NexoMediaService.stop(this)
        }
    }

    override fun onDestroy() {
        stateJob?.cancel()
        suggestJob?.cancel()
        autoRefreshJob?.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        NexoMediaService.onMediaAction = null
        speaker.stop()
        NexoMediaService.stop(this)
        entries.forEach { it.browserTab.destroy() }
        if (::uiWebView.isInitialized) uiWebView.destroy()
        if (::engine.isInitialized) engine.shutdown()
        super.onDestroy()
    }

    /** JavaScript Bridge exposed as window.NexoNative inside the Liquid Glass UI. */
    inner class NexoBridge {
        @JavascriptInterface fun openUrl(url: String, newTab: Boolean) = runOnUiThread { this@MainActivity.openUrl(url, newTab) }
        @JavascriptInterface fun openUrlInMode(url: String, newTab: Boolean, isPrivate: Boolean) = runOnUiThread { this@MainActivity.openUrl(url, newTab, isPrivate) }
        @JavascriptInterface fun search(query: String) = runOnUiThread { this@MainActivity.openUrl(query, newTab = false) }
        @JavascriptInterface fun fetchSuggestions(query: String, target: String) = runOnUiThread { fetchSuggestionsAsync(query, target) }
        @JavascriptInterface fun goHome() = runOnUiThread { this@MainActivity.goHome() }
        @JavascriptInterface fun goBack() = runOnUiThread { if (activeEntry.browserTab.state.value.canGoBack) activeEntry.browserTab.goBack() else this@MainActivity.goHome() }
        @JavascriptInterface fun goForward() = runOnUiThread { activeEntry.browserTab.goForward() }
        @JavascriptInterface fun reload() = runOnUiThread { if (activeEntry.browserTab.state.value.isLoading) activeEntry.browserTab.stop() else activeEntry.browserTab.reload() }
        @JavascriptInterface fun newTab(isPrivate: Boolean) = runOnUiThread { this@MainActivity.openUrl("nexo://home", newTab = true, isPrivate = isPrivate) }
        @JavascriptInterface fun selectTab(numId: Int) = runOnUiThread {
            entries.firstOrNull { it.numId == numId }?.let { selectEntry(it, isHome = isHomeUrl(it.browserTab.state.value.url)) }
        }
        @JavascriptInterface fun closeTab(numId: Int) = runOnUiThread { closeEntryByNumId(numId) }
        @JavascriptInterface fun closeAllTabs(isPrivate: Boolean) = runOnUiThread { closeAllEntriesInScope(isPrivate) }
        @JavascriptInterface fun setOverlayOpen(open: Boolean) = runOnUiThread { setOverlayMode(open || onHomeOverlay) }
        @JavascriptInterface fun runTool(toolId: String) = runOnUiThread {
            setOverlayMode(onHomeOverlay || isHomeUrl(activeEntry.browserTab.state.value.url))
            this@MainActivity.runTool(toolId)
        }
        @JavascriptInterface fun setSearchProvider(id: String) = runOnUiThread {
            prefs.edit().putString("search", id).apply()
            toast("محرك البحث: ${provider.displayName}")
            pushStateToUi()
        }
        @JavascriptInterface fun setStartupConfig(mode: String, minutes: Int) = runOnUiThread {
            prefs.edit().putString("startupMode", mode).putInt("restoreMinutes", minutes.coerceIn(1, 1440)).apply()
            toast("تم حفظ إعداد بدء التشغيل")
            pushStateToUi()
        }
        @JavascriptInterface fun setKeepAliveConfig(mode: String, minutes: Int) = runOnUiThread {
            prefs.edit().putString("keepAliveMode", mode).putInt("keepAliveMinutes", minutes.coerceIn(1, 1440)).apply()
            toast("تم حفظ إعداد Keep-Alive")
            pushStateToUi()
        }
        @JavascriptInterface fun setAdBlock(enabled: Boolean) = runOnUiThread {
            NetFilter.enabled = enabled
            prefs.edit().putBoolean("adblock", enabled).apply()
            pushStateToUi()
        }
        @JavascriptInterface fun importBlockList() = runOnUiThread { importBlockListLauncher.launch(arrayOf("*/*")) }
        @JavascriptInterface fun resetBlockList() = runOnUiThread {
            NetFilter.resetRules()
            runCatching { blockListFile.delete() }
            toast(getString(R.string.done))
            pushStateToUi()
        }
        @JavascriptInterface fun clearData(history: Boolean, cache: Boolean, cookies: Boolean, forms: Boolean) = runOnUiThread {
            val what = if (cookies) "الكوكيز والكاش وبيانات النماذج. سيُسجَّل خروجك من المواقع." else "سجل التصفح."
            confirmErase("سيُمسح $what") {
                if (history) saveList("history", emptyList())
                if (cache || cookies) engine.clearBrowsingData(cookies, cache)
                if (forms) activeEntry.browserTab.clearFormData()
            }
        }
        @JavascriptInterface fun setHttpsFirst(enabled: Boolean) = runOnUiThread {
            HttpsFirst.enabled = enabled
            prefs.edit().putBoolean("httpsFirst", enabled).apply()
            pushStateToUi()
        }
        @JavascriptInterface fun setUserAgent(index: Int) = runOnUiThread {
            val defaultUa = WebSettings.getDefaultUserAgent(this@MainActivity)
            val chromeVer = UserAgents.version(defaultUa, "159")
            val ua = if (index in UserAgents.STRINGS.indices && UserAgents.STRINGS[index].isNotEmpty())
                UserAgents.fill(index, chromeVer) else ""
            prefs.edit().putString("ua", ua).putInt("uaIndex", index).apply()
            activeEntry.browserTab.setUserAgent(ua.ifEmpty { null })
            activeEntry.browserTab.reload()
            toast(getString(R.string.done))
            pushStateToUi()
        }
        @JavascriptInterface fun setTextZoom(percent: Int) = runOnUiThread {
            savePagePref { putInt("textZoom", percent.coerceIn(50, 250)) }
        }
        @JavascriptInterface fun setImagesEnabled(enabled: Boolean) = runOnUiThread {
            savePagePref { putBoolean("images", enabled) }
        }
        @JavascriptInterface fun setJsEnabled(enabled: Boolean) = runOnUiThread {
            savePagePref { putBoolean("js", enabled) }
        }
        @JavascriptInterface fun setDesktopMode(enabled: Boolean) = runOnUiThread {
            activeEntry.browserTab.setDesktopMode(enabled)
            pushStateToUi()
        }
        @JavascriptInterface fun requestState() = runOnUiThread { pushStateToUi() }
        @JavascriptInterface fun setSheetOverPage() = runOnUiThread { showSheetOverPage() }
        @JavascriptInterface fun setFlag(name: String, on: Boolean) = runOnUiThread {
            if (name !in PREF_FLAGS) return@runOnUiThread
            prefs.edit().putBoolean(name, on).apply()
            applyWindowFlags()
            entries.forEach {
                it.browserTab.setThirdPartyCookies(prefs.getBoolean("thirdPartyCookies", false))
                it.browserTab.setAutoplayAllowed(prefs.getBoolean("allowAutoplay", false))
            }
            pushStateToUi()
        }
        @JavascriptInterface fun setBgPlayEnabled(enabled: Boolean) = runOnUiThread {
            prefs.edit().putBoolean("bgPlay", enabled).apply()
            if (enabled) requestNotifPermissionIfNeeded() else NexoMediaService.stop(this@MainActivity)
            toast(if (enabled) "التشغيل بالخلفية: مفعّل" else "التشغيل بالخلفية: متوقف")
            pushStateToUi()
        }
        @JavascriptInterface fun clearDownloadsHistory() = runOnUiThread {
            NexoDownloadManager.clearHistory(this@MainActivity)
            toast(getString(R.string.done))
            pushStateToUi()
        }
        @JavascriptInterface fun redownload(url: String, mime: String) = runOnUiThread {
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                toast("رابط التنزيل غير مدعوم")
                return@runOnUiThread
            }
            NexoDownloadManager.promptAndDownload(this@MainActivity, url, null, null, mime) { msg -> toast(msg) }
        }
        @JavascriptInterface fun pickWallpaper() = runOnUiThread {
            try {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                }
                startActivityForResult(intent, REQ_WALLPAPER)
            } catch (_: Exception) {
                try {
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                    }
                    startActivityForResult(intent, REQ_WALLPAPER)
                } catch (_: Exception) {
                    toast("لا يمكن فتح منتقي الملفات")
                }
            }
        }
        @JavascriptInterface fun clearWallpaper() = runOnUiThread {
            filesDir.listFiles()?.filter { it.name.startsWith("nexo_wallpaper.") }?.forEach { it.delete() }
            prefs.edit().remove("wp_uri").remove("wp_type").apply()
            uiWebView.evaluateJavascript("window.NexoUI && window.NexoUI.onWallpaperPicked && window.NexoUI.onWallpaperPicked('', 'image');", null)
            toast("تمت إزالة الخلفية")
            pushStateToUi()
        }
        @JavascriptInterface fun openDownloadFile(id: Long) = runOnUiThread {
            if (!NexoDownloadManager.openDownloadedFile(this@MainActivity, id)) {
                toast("الملف غير متوفر بعد — جرب مجلد الجهاز")
            }
        }
        @JavascriptInterface fun removeDownload(id: Long) = runOnUiThread {
            NexoDownloadManager.removeRecord(this@MainActivity, id)
            pushStateToUi()
        }
        @JavascriptInterface fun refreshDownloads() = runOnUiThread { pushStateToUi() }
        @JavascriptInterface fun openSystemDownloads() = runOnUiThread {
            runCatching { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
        }
        @JavascriptInterface fun removeBookmark(url: String) = runOnUiThread {
            saveList("marks", loadList("marks").filterNot { it == url })
            pushStateToUi()
        }
        @JavascriptInterface fun clearBookmarks() = runOnUiThread {
            confirmErase("ستُمسح كل المفضلة المحفوظة.") { saveList("marks", emptyList()) }
        }
    }
}
