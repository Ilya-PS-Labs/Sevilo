package com.wuvilo.browser.navigation

import com.wuvilo.core.browser.engine.GeckoSessionManager
import com.wuvilo.core.browser.state.BrowserAction
import com.wuvilo.core.browser.state.WuviloBrowserStore
import com.wuvilo.core.common.UrlUtils
import com.wuvilo.core.model.SearchEngine

class BrowserNavigator(
    private val store: WuviloBrowserStore,
    private val sessionManager: GeckoSessionManager,
) {
    fun submitQuery(raw: String, engine: SearchEngine) {
        val state = store.state.value
        val tabId = state.selectedTabId ?: run {
            val open = BrowserAction.OpenTab(isPrivate = state.isPrivateMode)
            store.dispatch(open)
            open.tabId
        }
        val normalized = UrlUtils.normalizeUserInput(raw, engine.searchUrlTemplate)
        val isPrivate = store.state.value.tabs.firstOrNull { it.id == tabId }?.isPrivate ?: false
        sessionManager.loadUrl(tabId, normalized, isPrivate)
    }

    fun goBack() = store.state.value.selectedTabId?.let(sessionManager::goBack)
    fun goForward() = store.state.value.selectedTabId?.let(sessionManager::goForward)
    fun reload() = store.state.value.selectedTabId?.let(sessionManager::reload)
    fun stop() = store.state.value.selectedTabId?.let(sessionManager::stop)
}
