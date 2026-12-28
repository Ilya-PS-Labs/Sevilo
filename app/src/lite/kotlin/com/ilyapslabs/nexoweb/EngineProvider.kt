// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb

import android.content.Context
import com.ilyapslabs.nexoweb.engine.api.BrowserEngine
import com.ilyapslabs.nexoweb.engine.webview.WebViewBrowserEngine

/** نسخة Lite: تُحمّل محرك WebView فقط ولا تتضمن GeckoView نهائياً في APK. */
object EngineProvider {
    fun create(context: Context): BrowserEngine = WebViewBrowserEngine(context.applicationContext)
}
