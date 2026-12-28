// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb

import android.content.Context
import com.ilyapslabs.nexoweb.engine.api.BrowserEngine
import com.ilyapslabs.nexoweb.engine.gecko.GeckoBrowserEngine

/** نسخة Pro: تُحمّل محرك Mozilla GeckoView مع قابلية دعم إضافات Firefox. */
object EngineProvider {
    fun create(context: Context): BrowserEngine = GeckoBrowserEngine(context.applicationContext)
}
