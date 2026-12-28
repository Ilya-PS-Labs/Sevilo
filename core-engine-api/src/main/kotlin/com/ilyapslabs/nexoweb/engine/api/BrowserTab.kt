// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.api

import android.graphics.Bitmap
import android.view.View
import kotlinx.coroutines.flow.StateFlow

/**
 * Unified contract representing a single browser tab across WebView (Lite) and GeckoView (Pro).
 */
interface BrowserTab {
    val state: StateFlow<TabState>

    /** Render view embedded in the browser content container. */
    val view: View

    fun loadUrl(url: String)
    fun reload()
    fun stop()
    fun goBack()
    fun goForward()
    fun setDesktopMode(enabled: Boolean)
    fun evaluateJavaScript(script: String, onResult: ((String?) -> Unit)? = null)
    fun destroy()

    // Extended controls implemented by engines where supported
    fun setTextZoom(percent: Int) = Unit
    fun setImagesEnabled(enabled: Boolean) = Unit
    fun setJavaScriptEnabled(enabled: Boolean) = Unit
    fun setUserAgent(userAgent: String?) = Unit
    fun findInPage(query: String, forward: Boolean = true) = Unit
    fun clearFind() = Unit
    fun findNext(forward: Boolean) = Unit
    fun setThirdPartyCookies(enabled: Boolean) = Unit
    fun setAutoplayAllowed(allowed: Boolean) = Unit
    /** Reports the 1-based current match and the total. */
    fun setFindListener(listener: (current: Int, total: Int) -> Unit) = Unit
    fun clearFormData() = Unit
    fun saveWebArchive(path: String, onDone: (Boolean) -> Unit) { onDone(false) }
    fun pause() = Unit
    fun resume() = Unit

    fun setCallbacks(
        onFavicon: (Bitmap) -> Unit,
        onPageFinished: () -> Unit,
        onDownload: (url: String, userAgent: String, contentDisposition: String, mime: String) -> Unit
    ) = Unit
    /** Opens a page saved on this device. Returns false when the engine cannot. */
    fun loadArchive(file: java.io.File): Boolean = false
    /** Leaves fullscreen video. Returns false when nothing was fullscreen. */
    fun exitFullscreen(): Boolean = false
}
