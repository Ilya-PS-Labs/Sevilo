// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.api

import android.content.Context

/**
 * الواجهة الموحّدة للمحرك. كل نسخة (Flavor) تقدّم تطبيقها الخاص:
 * - lite -> Android System WebView (Chromium)
 * - pro  -> Mozilla GeckoView (Firefox)
 */
interface BrowserEngine {
    val engineName: String
    val supportsExtensions: Boolean

    fun createTab(context: Context, isPrivate: Boolean = false): BrowserTab
    fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean)
    fun shutdown()
}
