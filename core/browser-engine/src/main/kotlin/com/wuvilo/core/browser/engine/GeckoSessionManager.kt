package com.wuvilo.core.browser.engine

import android.content.Context
import com.wuvilo.core.browser.state.BrowserAction
import com.wuvilo.core.browser.state.WuviloBrowserStore
import com.wuvilo.core.common.UrlUtils
import com.wuvilo.core.model.PrivacySettings
import com.wuvilo.core.security.UriSecurityValidator
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebRequestError
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages isolated [GeckoSession] instances keyed by Wuvilo tab ID.
 * Strictly separates regular vs. private sessions and handles process crashes safely.
 */
class GeckoSessionManager(
    appContext: Context,
    private val store: WuviloBrowserStore,
    initialPrivacy: PrivacySettings = PrivacySettings(),
    private val onHistoryVisit: (url: String, title: String) -> Unit = { _, _ -> },
    private val onExternalError: (tabId: String, message: String) -> Unit = { _, _ -> },
) {
    private val context = appContext.applicationContext
    val runtime: GeckoRuntime = GeckoEngineProvider.getOrCreateRuntime(context, initialPrivacy)

    private val sessions = ConcurrentHashMap<String, GeckoSession>()

    init {
        store.dispatch(BrowserAction.EngineStatusChanged(ready = true))
    }

    fun getOrCreateSession(tabId: String, isPrivate: Boolean, desktopMode: Boolean = false): GeckoSession {
        sessions[tabId]?.let { return it }
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(true)
            .userAgentMode(
                if (desktopMode) {
                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                },
            )
            .viewportMode(
                if (desktopMode) {
                    GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                } else {
                    GeckoSessionSettings.VIEWPORT_MODE_MOBILE
                },
            )
            .build()

        val session = GeckoSession(settings).apply {
            navigationDelegate = createNavigationDelegate(tabId, isPrivate)
            progressDelegate = createProgressDelegate(tabId)
            contentDelegate = createContentDelegate(tabId)
            permissionDelegate = WuviloPermissionDelegate()
            promptDelegate = WuviloPromptDelegate()
            open(runtime)
        }
        sessions[tabId] = session
        return session
    }

    fun loadUrl(tabId: String, url: String, isPrivate: Boolean = false) {
        if (!UrlUtils.isAllowedNavigationScheme(url)) {
            onExternalError(tabId, "رابط غير آمن أو غير مدعوم")
            return
        }
        if (url == "about:home" || url == "about:blank") {
            store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(url = url, isLoading = false, progress = 0) })
            return
        }
        val session = getOrCreateSession(tabId, isPrivate)
        session.loadUri(url)
    }

    fun reload(tabId: String) {
        sessions[tabId]?.reload()
    }

    fun stop(tabId: String) {
        sessions[tabId]?.stop()
    }

    fun goBack(tabId: String) {
        sessions[tabId]?.goBack()
    }

    fun goForward(tabId: String) {
        sessions[tabId]?.goForward()
    }

    fun toggleDesktopMode(tabId: String, desktop: Boolean) {
        val session = sessions[tabId] ?: return
        session.settings.userAgentMode = if (desktop) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (desktop) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
        session.reload()
        store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(isDesktopMode = desktop) })
    }

    fun closeSession(tabId: String) {
        sessions.remove(tabId)?.close()
    }

    fun closeAllPrivateSessions() {
        val privateTabIds = store.state.value.privateTabs.map { it.id }
        privateTabIds.forEach { closeSession(it) }
    }

    fun updatePrivacy(privacy: PrivacySettings) {
        GeckoEngineProvider.applyPrivacySettings(runtime, privacy)
    }

    private fun createNavigationDelegate(tabId: String, isPrivate: Boolean) =
        object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                val safeUrl = url ?: return
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(url = safeUrl) })
                if (!isPrivate && safeUrl.startsWith("http")) {
                    val title = store.state.value.tabs.firstOrNull { it.id == tabId }?.title ?: safeUrl
                    onHistoryVisit(safeUrl, title)
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(canGoBack = canGoBack) })
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(canGoForward = canGoForward) })
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError,
            ): GeckoResult<String>? {
                // Keep normal TLS certificate verification — never bypass certificate errors.
                val safeHost = uri?.let(UriSecurityValidator::redactUrlForLogs) ?: "page"
                onExternalError(tabId, "تعذر تحميل الصفحة ($safeHost) — رمز الخطأ: ${error.code}")
                return null
            }
        }

    private fun createProgressDelegate(tabId: String) =
        object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(isLoading = true, progress = 10, url = url) })
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(progress = progress, isLoading = progress < 100) })
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(isLoading = false, progress = if (success) 100 else 0) })
            }
        }

    private fun createContentDelegate(tabId: String) =
        object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (!title.isNullOrBlank()) {
                    store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(title = title) })
                }
            }

            override fun onCrash(session: GeckoSession) {
                // Graceful recovery without crashing the Wuvilo app.
                store.dispatch(BrowserAction.EngineStatusChanged(ready = false, error = "تعطل مسار الصفحة — جاري الاستعادة"))
                closeSession(tabId)
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(isLoading = false, isHibernated = true) })
                store.dispatch(BrowserAction.EngineStatusChanged(ready = true))
            }

            override fun onKill(session: GeckoSession) {
                closeSession(tabId)
                store.dispatch(BrowserAction.UpdateTab(tabId) { it.copy(isLoading = false, isHibernated = true) })
            }
        }
}
