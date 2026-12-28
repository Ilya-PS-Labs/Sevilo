// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.gecko

import android.content.Context
import com.ilyapslabs.nexoweb.engine.api.BrowserEngine
import com.ilyapslabs.nexoweb.engine.api.BrowserTab
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.StorageController

class GeckoBrowserEngine(context: Context) : BrowserEngine {
    override val engineName: String = "Mozilla GeckoView (Firefox)"
    override val supportsExtensions: Boolean = true

    private companion object {
        // Gecko allows one runtime per process; a recreated Activity must reuse it.
        var shared: GeckoRuntime? = null
    }

    private val runtime: GeckoRuntime by lazy {
        shared ?: GeckoRuntime.create(context.applicationContext).also { shared = it }
    }

    override fun createTab(context: Context, isPrivate: Boolean): BrowserTab =
        GeckoBrowserTab(context, runtime, isPrivate)

    override fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean) {
        var flags = 0L
        if (clearCookies) flags = flags or StorageController.ClearFlags.COOKIES
        if (clearCache) flags = flags or StorageController.ClearFlags.ALL_CACHES
        if (flags != 0L) runtime.storageController.clearData(flags)
    }

    override fun shutdown() = Unit
}
