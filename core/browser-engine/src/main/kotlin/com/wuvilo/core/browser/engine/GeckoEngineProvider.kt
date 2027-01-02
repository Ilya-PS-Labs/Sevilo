package com.wuvilo.core.browser.engine

import android.content.Context
import com.wuvilo.core.model.PrivacySettings
import com.wuvilo.core.model.TrackingProtectionLevel
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * Isolated singleton provider for Mozilla's official unmodified [GeckoRuntime].
 *
 * Mandatory rules (Wuvilo Spec §3):
 * - NEVER create a new GeckoRuntime per tab.
 * - NEVER bind GeckoRuntime or GeckoSession directly to Activity/View references.
 * - Always apply privacy defaults & normal TLS certificate verification.
 */
object GeckoEngineProvider {
    @Volatile
    private var runtime: GeckoRuntime? = null

    fun getOrCreateRuntime(
        applicationContext: Context,
        privacy: PrivacySettings = PrivacySettings(),
        remoteDebugging: Boolean = false,
    ): GeckoRuntime {
        runtime?.let { return it }
        synchronized(this) {
            runtime?.let { return it }
            val appCtx = applicationContext.applicationContext
            val runtimeSettings = buildRuntimeSettings(privacy, remoteDebugging)
            return GeckoRuntime.create(appCtx, runtimeSettings).also { created ->
                runtime = created
            }
        }
    }

    fun applyPrivacySettings(runtime: GeckoRuntime, privacy: PrivacySettings) {
        runtime.settings.apply {
            contentBlocking.apply {
                val level = when (privacy.protectionLevel) {
                    TrackingProtectionLevel.STRICT -> ContentBlocking.AntiTracking.STRICT
                    TrackingProtectionLevel.STANDARD -> ContentBlocking.AntiTracking.DEFAULT
                    TrackingProtectionLevel.CUSTOM -> ContentBlocking.AntiTracking.DEFAULT
                }
                setAntiTracking(level)
                setCookieBehavior(
                    if (privacy.blockThirdPartyCookies) {
                        ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                    } else {
                        ContentBlocking.CookieBehavior.ACCEPT_ALL
                    },
                )
                setSafeBrowsing(
                    if (privacy.safeBrowsingEnabled) {
                        ContentBlocking.SafeBrowsing.DEFAULT
                    } else {
                        ContentBlocking.SafeBrowsing.NONE
                    },
                )
            }
            setAllowInsecureConnections(
                if (privacy.httpsOnly) {
                    GeckoRuntimeSettings.HTTPS_ONLY
                } else {
                    GeckoRuntimeSettings.ALLOW_ALL
                },
            )
        }
    }

    private fun buildRuntimeSettings(
        privacy: PrivacySettings,
        remoteDebugging: Boolean,
    ): GeckoRuntimeSettings {
        val cbSettings = ContentBlocking.Settings.Builder()
            .antiTracking(
                when (privacy.protectionLevel) {
                    TrackingProtectionLevel.STRICT -> ContentBlocking.AntiTracking.STRICT
                    else -> ContentBlocking.AntiTracking.DEFAULT
                },
            )
            .cookieBehavior(
                if (privacy.blockThirdPartyCookies) {
                    ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                } else {
                    ContentBlocking.CookieBehavior.ACCEPT_ALL
                },
            )
            .safeBrowsing(
                if (privacy.safeBrowsingEnabled) {
                    ContentBlocking.SafeBrowsing.DEFAULT
                } else {
                    ContentBlocking.SafeBrowsing.NONE
                },
            )
            .build()

        return GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(true)
            .contentBlocking(cbSettings)
            .remoteDebuggingEnabled(remoteDebugging)
            .consoleOutput(false)
            .allowInsecureConnections(
                if (privacy.httpsOnly) {
                    GeckoRuntimeSettings.HTTPS_ONLY
                } else {
                    GeckoRuntimeSettings.ALLOW_ALL
                },
            )
            .build()
    }
}
