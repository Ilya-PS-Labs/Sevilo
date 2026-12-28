// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.webview

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ilyapslabs.nexoweb.engine.api.BrowserTab
import com.ilyapslabs.nexoweb.engine.api.ErrorPage
import com.ilyapslabs.nexoweb.engine.api.FileRequest
import com.ilyapslabs.nexoweb.engine.api.HttpsFirst
import com.ilyapslabs.nexoweb.engine.api.NetFilter
import com.ilyapslabs.nexoweb.engine.api.TabState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

class WebViewBrowserTab(
    context: Context,
    private val isPrivate: Boolean
) : BrowserTab {

    private companion object {
        val clearOldPrivateProfile by lazy {
            runCatching { ProfileStore.getInstance().deleteProfile("private") }
            Unit
        }
    }

    private val _state = MutableStateFlow(TabState(id = UUID.randomUUID().toString(), isPrivate = isPrivate))
    override val state: StateFlow<TabState> = _state.asStateFlow()

    private var onFaviconReceived: ((Bitmap) -> Unit)? = null
    private var onPageFinishedCallback: (() -> Unit)? = null
    private var onDownloadRequest: ((String, String, String, String) -> Unit)? = null
    private var showingArchive = false
    private var upgradedFrom: String? = null
    private var insecureChoice: String? = null

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var customUserAgent: String? = null
    @Volatile private var pageHost: String = ""
    private val tabBlockedCount = AtomicInteger(0)
    @Volatile private var destroyed: Boolean = false

    private val webView = WebView(context).apply {
        if (isPrivate && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            clearOldPrivateProfile
            runCatching { WebViewCompat.setProfile(this, "private") }
        }
        configureSecurity(isPrivate)
        runCatching { CookieManager.getInstance().setAcceptThirdPartyCookies(this, false) }
        // Do NOT force-darken pages blindly; sites like YouTube already have native dark themes
        // and NexoWeb's smart luminance-aware Dark Mode tool handles light pages safely.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching { WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false) }
        }
        setLayerType(View.LAYER_TYPE_HARDWARE, null)

        setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                onDownloadRequest?.invoke(url, userAgent.orEmpty(), contentDisposition.orEmpty(), mimeType.orEmpty())
            }
        }

        webViewClient = object : WebViewClient() {
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                if (upgradeFailed(view, request.url.toString())) return
                showError(view, request.url.toString(), error.description?.toString().orEmpty())
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val host = request.url.host ?: return null
                if (request.isForMainFrame) {
                    pageHost = host
                    return null
                }
                return if (NetFilter.blocks(pageHost, host, request.url.toString(), log = !isPrivate)) {
                    val count = tabBlockedCount.incrementAndGet()
                    _state.update { it.copy(blockedCount = count) }
                    WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                } else null
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                // Subresource failures must not replace a page that loaded fine.
                if (upgradeFailed(view, error.url)) return
                if (error.url == _state.value.url) showError(view, error.url, "SSL error (${error.primaryError})")
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                _state.update { it.copy(isCrashed = true, isLoading = false, error = "Renderer crashed") }
                (view.parent as? ViewGroup)?.removeView(view)
                runCatching { view.destroy() }
                destroyed = true
                return true
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase() ?: return true
                if (scheme == "http" || scheme == "https") {
                    if (request.isForMainFrame && request.method == "GET") {
                        val original = uri.toString()
                        if (HttpsFirst.sameAddress(original, insecureChoice) && request.hasGesture()) {
                            HttpsFirst.allowInsecure(original)
                            insecureChoice = null
                            return false
                        }
                        val cleaned = NetFilter.clean(original)
                        val secure = HttpsFirst.upgrade(cleaned)
                        if (secure != null) {
                            // A server that redirects https back to http would loop forever.
                            val from = upgradedFrom
                            if (request.isRedirect && from != null && HttpsFirst.sameAddress(HttpsFirst.upgrade(from), secure)) {
                                showInsecureWarning(view, cleaned)
                            } else {
                                upgradedFrom = cleaned
                                view.loadUrl(secure)
                            }
                            return true
                        }
                        if (cleaned != original) {
                            view.loadUrl(cleaned)
                            return true
                        }
                    }
                    return false
                }
                if ((scheme == "tel" || scheme == "mailto" || scheme == "sms") && request.hasGesture()) {
                    runCatching { view.context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                }
                if (scheme == "intent" && request.isForMainFrame) {
                    // Never launch arbitrary intents from a page; only follow its web fallback.
                    val fallback = runCatching {
                        Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url")
                    }.getOrNull()
                    if (fallback != null && (fallback.startsWith("https://") || fallback.startsWith("http://"))) view.loadUrl(fallback)
                }
                return true
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                // Single-page apps change the URL without a page load.
                syncState(view, loading = _state.value.isLoading, url = url)
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (showingArchive && url?.startsWith("http") == true) leaveArchive()
                tabBlockedCount.set(0)
                _state.update { it.copy(error = null, blockedCount = 0) }
                syncState(view, loading = true, url = url)
                if (favicon != null) onFaviconReceived?.invoke(favicon)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                identity.onPageFinished()
                if (HttpsFirst.sameAddress(url, upgradedFrom?.let { HttpsFirst.upgrade(it) })) upgradedFrom = null
                syncState(view, loading = false, url = url)
                onPageFinishedCallback?.invoke()
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onReceivedIcon(view: WebView, icon: Bitmap) {
                onFaviconReceived?.invoke(icon)
            }

            override fun onShowFileChooser(
                v: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                val act = context as? Activity ?: return false
                FileRequest.onResult?.invoke(0, null)
                FileRequest.onResult = { code, data ->
                    val clip = data?.clipData
                    callback.onReceiveValue(
                        if (code == Activity.RESULT_OK && clip != null) Array(clip.itemCount) { clip.getItemAt(it).uri }
                        else FileChooserParams.parseResult(code, data)
                    )
                    FileRequest.onResult = null
                }
                runCatching {
                    val intent = params.createIntent()
                    if (params.mode == FileChooserParams.MODE_OPEN_MULTIPLE) intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    act.startActivityForResult(intent, FileRequest.CODE)
                }.onFailure { FileRequest.onResult?.invoke(0, null) }
                return true // the callback is ours from here on
            }

            override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
                callback?.invoke(origin, false, false)
            }

            override fun onShowCustomView(v: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = v
                customViewCallback = callback
                (context as? Activity)?.let { act ->
                    (act.window.decorView as? ViewGroup)?.addView(
                        v, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            }

            override fun onHideCustomView() { exitFullscreen() }

            override fun onProgressChanged(view: WebView, newProgress: Int) {
                _state.update { it.copy(progress = newProgress, isLoading = newProgress < 100) }
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                _state.update { it.copy(title = title.orEmpty()) }
            }
        }
    }

    override val view: View get() = webView

    private val identity: UserAgentSwitcher by lazy { UserAgentSwitcher(webView) }

    init {
        identity.apply(null)
    }

    private fun showInsecureWarning(view: WebView, httpUrl: String) {
        upgradedFrom = null
        insecureChoice = httpUrl
        showError(
            view, "https://" + httpUrl.substring(7), "HTTPS unavailable",
            heading = "الموقع لا يدعم الاتصال الآمن",
            advice = "المتابعة عبر HTTP تعني أن ما تقرؤه أو ترسله قد يراه غيرك.",
            linkUrl = httpUrl, linkText = "المتابعة دون تشفير"
        )
    }

    /** True when the failure was caused by our own https upgrade. */
    private fun upgradeFailed(view: WebView, url: String): Boolean {
        val from = upgradedFrom ?: return false
        if (!HttpsFirst.sameAddress(HttpsFirst.upgrade(from), url)) return false
        showInsecureWarning(view, from)
        return true
    }

    private fun showError(
        view: WebView,
        failedUrl: String,
        description: String,
        heading: String = ErrorPage.explain(description).first,
        advice: String = ErrorPage.explain(description).second,
        linkUrl: String = failedUrl,
        linkText: String = "إعادة المحاولة"
    ) {
        val isHttp = failedUrl.startsWith("http://", true) || failedUrl.startsWith("https://", true)
        _state.update { it.copy(error = description, isLoading = false, progress = 0, isSecure = false) }
        val base = if (isHttp) failedUrl else "about:blank"
        view.loadDataWithBaseURL(base, ErrorPage.html(failedUrl, description, heading, advice, linkUrl, linkText), "text/html", "utf-8", base)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun WebView.configureSecurity(isPrivate: Boolean) {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = !isPrivate
            databaseEnabled = !isPrivate
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            saveFormData = false
            setGeolocationEnabled(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = false
            loadWithOverviewMode = false
            layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
            textZoom = 100
            if (isPrivate) {
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
        }
    }

    private fun syncState(view: WebView, loading: Boolean, url: String?) {
        val currentUrl = url ?: view.url.orEmpty()
        _state.update {
            it.copy(
                url = currentUrl,
                title = view.title.orEmpty(),
                isLoading = loading,
                canGoBack = view.canGoBack(),
                canGoForward = view.canGoForward(),
                isSecure = currentUrl.startsWith("https://", ignoreCase = true)
            )
        }
    }

    override fun setCallbacks(
        onFavicon: (Bitmap) -> Unit,
        onPageFinished: () -> Unit,
        onDownload: (String, String, String, String) -> Unit
    ) {
        onFaviconReceived = onFavicon
        onPageFinishedCallback = onPageFinished
        onDownloadRequest = onDownload
    }

    override fun exitFullscreen(): Boolean {
        val v = customView ?: return false
        (v.parent as? ViewGroup)?.removeView(v)
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        return true
    }

    // File access is on only while an offline copy is shown, with scripts off.
    override fun loadArchive(file: java.io.File): Boolean {
        if (destroyed) return false
        showingArchive = true
        webView.settings.allowFileAccess = true
        webView.settings.javaScriptEnabled = false
        webView.loadUrl(Uri.fromFile(file).toString())
        return true
    }

    private fun leaveArchive() {
        showingArchive = false
        webView.settings.allowFileAccess = false
        webView.settings.javaScriptEnabled = _state.value.jsEnabled
    }

    override fun loadUrl(url: String) {
        if (destroyed) return
        if (showingArchive) leaveArchive()
        val clean = if (url.startsWith("http", true)) NetFilter.clean(url) else url
        val secure = HttpsFirst.upgrade(clean)
        upgradedFrom = if (secure != null) clean else null
        webView.loadUrl(secure ?: clean)
    }

    override fun reload() { if (!destroyed) webView.reload() }
    override fun stop() { if (!destroyed) webView.stopLoading() }
    override fun goBack() { if (!destroyed && webView.canGoBack()) webView.goBack() }
    override fun goForward() { if (!destroyed && webView.canGoForward()) webView.goForward() }

    override fun setDesktopMode(enabled: Boolean) {
        if (destroyed) return
        identity.apply(if (enabled) identity.desktopUa else customUserAgent)
        _state.update { it.copy(desktopMode = enabled) }
        webView.reload()
    }

    override fun setTextZoom(percent: Int) {
        if (destroyed) return
        val clamped = percent.coerceIn(50, 250)
        webView.settings.textZoom = clamped
        _state.update { it.copy(textZoom = clamped) }
    }

    override fun setImagesEnabled(enabled: Boolean) {
        if (destroyed) return
        webView.settings.loadsImagesAutomatically = enabled
        _state.update { it.copy(imagesEnabled = enabled) }
        webView.reload()
    }

    override fun setJavaScriptEnabled(enabled: Boolean) {
        if (destroyed) return
        webView.settings.javaScriptEnabled = enabled
        _state.update { it.copy(jsEnabled = enabled) }
        webView.reload()
    }

    override fun setUserAgent(userAgent: String?) {
        if (destroyed) return
        val ua = userAgent?.ifBlank { null }
        if (ua == customUserAgent) return
        customUserAgent = ua
        if (!_state.value.desktopMode) identity.apply(ua)
    }

    override fun findInPage(query: String, forward: Boolean) {
        if (destroyed) return
        // findAllAsync already selects the first match.
        if (query.isEmpty()) webView.clearMatches() else webView.findAllAsync(query)
    }

    override fun setThirdPartyCookies(enabled: Boolean) {
        if (!destroyed) CookieManager.getInstance().setAcceptThirdPartyCookies(webView, enabled)
    }

    override fun setAutoplayAllowed(allowed: Boolean) {
        if (!destroyed) webView.settings.mediaPlaybackRequiresUserGesture = !allowed
    }

    override fun findNext(forward: Boolean) {
        if (!destroyed) webView.findNext(forward)
    }

    override fun setFindListener(listener: (current: Int, total: Int) -> Unit) {
        if (!destroyed) webView.setFindListener { index, count, done ->
            if (done) listener(if (count == 0) 0 else index + 1, count)
        }
    }

    override fun clearFind() {
        if (!destroyed) webView.clearMatches()
    }

    override fun clearFormData() {
        if (!destroyed) webView.clearFormData()
    }

    override fun saveWebArchive(path: String, onDone: (Boolean) -> Unit) {
        if (destroyed) { onDone(false); return }
        webView.saveWebArchive(path, false) { result -> onDone(result != null) }
    }

    override fun pause() { if (!destroyed) webView.onPause() }
    override fun resume() { if (!destroyed) webView.onResume() }

    override fun evaluateJavaScript(script: String, onResult: ((String?) -> Unit)?) {
        if (destroyed) { onResult?.invoke(null); return }
        webView.evaluateJavascript(script) { value -> onResult?.invoke(value) }
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        customView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        customView = null
        customViewCallback = null
        onFaviconReceived = null
        onPageFinishedCallback = null
        onDownloadRequest = null
        runCatching {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.webChromeClient = null
            webView.clearHistory()
            webView.removeAllViews()
            webView.destroy()
        }
    }
}
