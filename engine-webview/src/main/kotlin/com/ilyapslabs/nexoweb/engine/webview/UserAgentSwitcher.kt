// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.webview

import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * Makes one WebView look like the chosen device: UA header, Client Hints, and layout width.
 * Without all three, sites mix mobile and desktop layouts.
 */
internal class UserAgentSwitcher(private val webView: WebView) {
    private var script: ScriptHandler? = null
    private var width = 0

    /** The engine's real major version, so the UA never claims features it lacks. */
    private val major: String =
        Regex("Chrome/(\\d+)").find(WebSettings.getDefaultUserAgent(webView.context))?.groupValues?.get(1) ?: "159"

    val desktopUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/$major.0.0.0 Safari/537.36"

    /** The engine's own UA without the embedded-WebView markers, so sites treat this as a browser. */
    private val browserUa: String = WebSettings.getDefaultUserAgent(webView.context)
        .replace("; wv)", ")")
        .replace(Regex(" Version/\\d+\\.\\d+"), "")

    fun apply(ua: String?) {
        val desktop = ua != null && ("Windows NT" in ua || "Macintosh" in ua || ("X11; Linux" in ua && "Android" !in ua))
        width = when {
            desktop -> 1280
            ua != null && "iPad" in ua -> 820
            else -> 0
        }
        val s = webView.settings
        s.userAgentString = ua ?: browserUa
        s.useWideViewPort = width > 0
        s.loadWithOverviewMode = width > 0
        s.layoutAlgorithm = if (width > 0) WebSettings.LayoutAlgorithm.NORMAL else WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
        webView.setInitialScale(0)
        applyClientHints(ua ?: browserUa, desktop) // hints must agree with the header

        script?.remove()
        script = null
        if (width > 0 && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            script = WebViewCompat.addDocumentStartJavaScript(webView, viewportScript(), setOf("*"))
        }
    }

    /** For engines without document-start scripts: applied again when the page finishes. */
    fun onPageFinished() {
        if (width > 0) webView.evaluateJavascript(viewportScript(), null)
    }

    // Pages ship "width=device-width", which would squeeze the desktop layout to phone width.
    private fun viewportScript() = """
        (function(){
          if (window !== window.top) return;
          var want = 'width=$width';
          function fix(){
            var head = document.head || document.documentElement; if (!head) return;
            var all = document.querySelectorAll('meta[name=viewport]');
            if (!all.length) { var m = document.createElement('meta'); m.name = 'viewport'; m.content = want; head.appendChild(m); return; }
            for (var i = 0; i < all.length; i++) if (all[i].content !== want) all[i].content = want;
          }
          new MutationObserver(fix).observe(document, {childList: true, subtree: true});
          document.addEventListener('DOMContentLoaded', fix);
          fix();
        })();
    """.trimIndent()

    private fun applyClientHints(ua: String, desktop: Boolean) {
        // Safari UAs send no Chromium hints.
        if ("Chrome/" !in ua || !WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        val platform = when {
            "Windows NT" in ua -> "Windows"
            "Macintosh" in ua -> "macOS"
            "Android" in ua -> "Android"
            else -> "Linux"
        }
        val brands = listOf("Chromium", if ("Edg/" in ua) "Microsoft Edge" else "Google Chrome").map {
            UserAgentMetadata.BrandVersion.Builder().setBrand(it).setMajorVersion(major).setFullVersion("$major.0.0.0").build()
        }
        val data = UserAgentMetadata.Builder()
            .setBrandVersionList(brands)
            .setPlatform(platform)
            .setMobile(!desktop && "Mobile" in ua)
            .build()
        runCatching { WebSettingsCompat.setUserAgentMetadata(webView.settings, data) }
    }
}
