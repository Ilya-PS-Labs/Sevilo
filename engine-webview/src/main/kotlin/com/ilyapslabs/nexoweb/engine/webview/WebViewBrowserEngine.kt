// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.webview

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.ilyapslabs.nexoweb.engine.api.BrowserEngine
import com.ilyapslabs.nexoweb.engine.api.BrowserTab

class WebViewBrowserEngine(private val appContext: Context) : BrowserEngine {
    override val engineName: String = "Android System WebView (Chromium)"
    override val supportsExtensions: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun createTab(context: Context, isPrivate: Boolean): BrowserTab =
        WebViewBrowserTab(context, isPrivate)

    override fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean) {
        val task = Runnable {
            if (clearCookies) {
                runCatching {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                }
            }
            if (clearCache) {
                runCatching {
                    WebStorage.getInstance().deleteAllData()
                    WebView(appContext).apply {
                        clearCache(true)
                        clearHistory()
                        destroy()
                    }
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) task.run() else mainHandler.post(task)
    }

    override fun shutdown() = Unit
}
