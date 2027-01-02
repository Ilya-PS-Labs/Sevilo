package com.wuvilo.browser

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.wuvilo.core.browser.engine.GeckoSessionManager
import org.mozilla.geckoview.GeckoView

/**
 * Safely attaches/re-attaches an isolated [org.mozilla.geckoview.GeckoSession] to Compose UI.
 * Never creates a GeckoRuntime here and releases the session reference on dispose.
 */
@Composable
fun GeckoViewHost(
    tabId: String,
    isPrivate: Boolean,
    desktopMode: Boolean,
    sessionManager: GeckoSessionManager,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            GeckoView(context).apply {
                setSession(sessionManager.getOrCreateSession(tabId, isPrivate, desktopMode))
            }
        },
        update = { view ->
            val targetSession = sessionManager.getOrCreateSession(tabId, isPrivate, desktopMode)
            if (view.session !== targetSession) {
                view.releaseSession()
                view.setSession(targetSession)
            }
        },
        onRelease = { view ->
            view.releaseSession()
        },
    )
}
