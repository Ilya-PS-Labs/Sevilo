package com.wuvilo.browser.tabs

import com.wuvilo.core.browser.engine.GeckoSessionManager
import com.wuvilo.core.browser.state.BrowserAction
import com.wuvilo.core.browser.state.WuviloBrowserStore

class TabController(
    private val store: WuviloBrowserStore,
    private val sessionManager: GeckoSessionManager,
) {
    fun openTab(url: String = "about:home", isPrivate: Boolean = false) {
        val action = BrowserAction.OpenTab(url = url, isPrivate = isPrivate)
        store.dispatch(action)
        if (url != "about:home") {
            sessionManager.loadUrl(action.tabId, url, isPrivate)
        }
    }

    fun selectTab(tabId: String) {
        store.dispatch(BrowserAction.SelectTab(tabId))
    }

    fun closeTab(tabId: String) {
        sessionManager.closeSession(tabId)
        store.dispatch(BrowserAction.CloseTab(tabId))
    }

    fun closeAllPrivateTabs() {
        sessionManager.closeAllPrivateSessions()
        store.dispatch(BrowserAction.CloseAllPrivateTabs())
    }

    fun togglePin(tabId: String) {
        store.dispatch(BrowserAction.TogglePinTab(tabId))
    }
}
