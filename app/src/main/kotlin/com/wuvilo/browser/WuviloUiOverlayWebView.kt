package com.wuvilo.browser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

/**
 * Sandboxed local-only UI shell rendering the EXACT uploaded Wuvilo interface
 * (`assets/wuvilo_ui.html`) on top of Mozilla's hardware-accelerated [org.mozilla.geckoview.GeckoView].
 *
 * Security (OWASP MASVS):
 * - `blockNetworkLoads = true`: ZERO external web requests are allowed here.
 * - All real web browsing, JS, cookies, TLS, and WebExtensions run EXCLUSIVELY in GeckoView.
 * - Touch passthrough: When browsing a live website with no open overlay, touches outside
 *   the floating `#barHost` bounds pass directly to GeckoView for native 60/120Hz scrolling.
 */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class WuviloUiOverlayWebView(context: Context) : WebView(context) {

    @Volatile var liveWebVisible: Boolean = false
    @Volatile var overlayOpen: Boolean = true
    @Volatile var barTopPx: Int = 0
    @Volatile var barBottomPx: Int = 0

    private val assetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .build()

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false

        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true // Strictly local bundled UI only!
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = false
        }

        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                // Never navigate the UI shell away from the local Wuvilo asset.
                return request.url.host != "appassets.androidplatform.net"
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (liveWebVisible && !overlayOpen) {
            val y = event.y
            val insideBar = y >= barTopPx && y <= barBottomPx && barBottomPx > barTopPx
            if (!insideBar) {
                // Let GeckoView underneath handle scrolling, clicks, zoom, videos & forms natively.
                return false
            }
        }
        return super.onTouchEvent(event)
    }

    fun loadWuviloUi() {
        loadUrl(WUVILO_UI_URL)
    }

    fun evalBridge(jsCall: String) {
        post { evaluateJavascript(jsCall, null) }
    }

    companion object {
        const val WUVILO_UI_URL = "https://appassets.androidplatform.net/assets/wuvilo_ui.html"
    }
}
