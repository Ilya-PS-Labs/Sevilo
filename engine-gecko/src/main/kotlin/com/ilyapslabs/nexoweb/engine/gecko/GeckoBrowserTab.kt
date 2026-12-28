// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.gecko

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.ilyapslabs.nexoweb.engine.api.BrowserTab
import com.ilyapslabs.nexoweb.engine.api.NetFilter
import com.ilyapslabs.nexoweb.engine.api.TabState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.util.UUID

class GeckoBrowserTab(
    context: Context,
    runtime: GeckoRuntime,
    isPrivate: Boolean
) : BrowserTab {

    private val _state = MutableStateFlow(TabState(id = UUID.randomUUID().toString(), isPrivate = isPrivate))
    override val state: StateFlow<TabState> = _state.asStateFlow()
    @Volatile private var destroyed = false

    private val session = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(true)
            .build()
    ).apply {
        navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val safeUrl = url.orEmpty()
                _state.update {
                    it.copy(
                        url = safeUrl,
                        error = null,
                        isSecure = safeUrl.startsWith("https://", ignoreCase = true)
                    )
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                _state.update { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                _state.update { it.copy(canGoForward = canGoForward) }
            }
        }

        progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                _state.update { it.copy(url = url, isLoading = true, progress = 10, error = null) }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                _state.update { it.copy(progress = progress, isLoading = progress < 100) }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                _state.update { it.copy(isLoading = false, progress = if (success) 100 else 0) }
            }
        }

        contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                _state.update { it.copy(title = title.orEmpty()) }
            }

            override fun onCrash(session: GeckoSession) {
                _state.update { it.copy(isCrashed = true, isLoading = false, error = "Gecko session crashed") }
            }

            override fun onKill(session: GeckoSession) {
                _state.update { it.copy(isCrashed = true, isLoading = false, error = "Gecko session killed") }
            }
        }

        permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): org.mozilla.geckoview.GeckoResult<Int>? {
                return org.mozilla.geckoview.GeckoResult.fromValue(
                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                )
            }
        }

        open(runtime)
    }

    private val geckoView = GeckoView(context).apply {
        setSession(session)
    }

    override val view: View get() = geckoView

    override fun loadUrl(url: String) {
        if (destroyed) return
        val trimmed = url.trim()
        val allowed = trimmed.startsWith("http://", true) ||
            trimmed.startsWith("https://", true) ||
            trimmed.startsWith("about:", true)
        if (!allowed) return
        val clean = if (trimmed.startsWith("http", true)) NetFilter.clean(trimmed) else trimmed
        session.loadUri(clean)
    }

    override fun reload() { if (!destroyed) session.reload() }
    override fun stop() { if (!destroyed) session.stop() }
    override fun goBack() { if (!destroyed) session.goBack() }
    override fun goForward() { if (!destroyed) session.goForward() }

    override fun setDesktopMode(enabled: Boolean) {
        session.settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        _state.update { it.copy(desktopMode = enabled) }
        session.reload()
    }

    override fun setUserAgent(userAgent: String?) {
        if (!destroyed) session.settings.userAgentOverride = userAgent
    }

    override fun setJavaScriptEnabled(enabled: Boolean) {
        session.settings.allowJavascript = enabled
        _state.update { it.copy(jsEnabled = enabled) }
        session.reload()
    }

    override fun evaluateJavaScript(script: String, onResult: ((String?) -> Unit)?) {
        onResult?.invoke(null)
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        runCatching {
            (geckoView.parent as? ViewGroup)?.removeView(geckoView)
            geckoView.releaseSession()
            session.close()
        }
    }
}
