package com.wuvilo.core.browser.state

import com.wuvilo.core.model.WuviloTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

sealed interface BrowserAction {
    data class OpenTab(
        val url: String = "about:home",
        val title: String = "علامة تبويب جديدة",
        val isPrivate: Boolean = false,
        val select: Boolean = true,
        val tabId: String = UUID.randomUUID().toString(),
    ) : BrowserAction

    data class SelectTab(val tabId: String) : BrowserAction
    data class CloseTab(val tabId: String) : BrowserAction
    data class CloseAllPrivateTabs(val unit: Unit = Unit) : BrowserAction
    data class TogglePinTab(val tabId: String) : BrowserAction
    data class SetSpace(val spaceId: String) : BrowserAction
    data class SetPrivateMode(val enabled: Boolean) : BrowserAction
    data class UpdateTab(val tabId: String, val transform: (WuviloTab) -> WuviloTab) : BrowserAction
    data class EngineStatusChanged(val ready: Boolean, val error: String? = null) : BrowserAction
    data class RestoreTabs(val tabs: List<WuviloTab>, val selectedTabId: String?) : BrowserAction
    data class HibernateIdleTabs(val thresholdMs: Long, val keepPinned: Boolean, val keepAudio: Boolean) : BrowserAction
    data class UpdateSuggestions(val query: String, val items: List<String>) : BrowserAction
}

/**
 * Predictable state reducer store wrapping Wuvilo UI & GeckoView events.
 */
class WuviloBrowserStore(initialState: WuviloBrowserState = WuviloBrowserState()) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<WuviloBrowserState> = _state.asStateFlow()

    fun dispatch(action: BrowserAction) {
        _state.update { current -> reduce(current, action) }
    }

    private fun reduce(state: WuviloBrowserState, action: BrowserAction): WuviloBrowserState =
        when (action) {
            is BrowserAction.OpenTab -> {
                val tab = WuviloTab(
                    id = action.tabId,
                    title = action.title,
                    url = action.url,
                    spaceId = state.activeSpaceId,
                    isPrivate = action.isPrivate,
                )
                state.copy(
                    tabs = state.tabs + tab,
                    selectedTabId = if (action.select) tab.id else state.selectedTabId,
                    isPrivateMode = if (action.select) action.isPrivate else state.isPrivateMode,
                )
            }
            is BrowserAction.SelectTab -> {
                val target = state.tabs.firstOrNull { it.id == action.tabId } ?: return state
                state.copy(
                    selectedTabId = target.id,
                    isPrivateMode = target.isPrivate,
                    tabs = state.tabs.map {
                        if (it.id == target.id) it.copy(lastAccessedAt = System.currentTimeMillis(), isHibernated = false) else it
                    },
                )
            }
            is BrowserAction.CloseTab -> {
                val remaining = state.tabs.filterNot { it.id == action.tabId }
                val nextSelected = if (state.selectedTabId == action.tabId) {
                    remaining.lastOrNull { it.isPrivate == state.isPrivateMode }?.id
                        ?: remaining.lastOrNull()?.id
                } else {
                    state.selectedTabId
                }
                state.copy(tabs = remaining, selectedTabId = nextSelected)
            }
            is BrowserAction.CloseAllPrivateTabs -> {
                val remaining = state.tabs.filterNot { it.isPrivate }
                state.copy(
                    tabs = remaining,
                    isPrivateMode = false,
                    selectedTabId = remaining.lastOrNull()?.id,
                )
            }
            is BrowserAction.TogglePinTab -> state.copy(
                tabs = state.tabs.map {
                    if (it.id == action.tabId) it.copy(isPinned = !it.isPinned) else it
                },
            )
            is BrowserAction.SetSpace -> state.copy(
                activeSpaceId = action.spaceId,
                isPrivateMode = false,
            )
            is BrowserAction.SetPrivateMode -> state.copy(isPrivateMode = action.enabled)
            is BrowserAction.UpdateTab -> state.copy(
                tabs = state.tabs.map {
                    if (it.id == action.tabId) action.transform(it) else it
                },
            )
            is BrowserAction.EngineStatusChanged -> state.copy(
                isEngineReady = action.ready,
                lastEngineError = action.error,
            )
            is BrowserAction.RestoreTabs -> state.copy(
                tabs = action.tabs.filterNot { it.isPrivate },
                selectedTabId = action.selectedTabId ?: action.tabs.firstOrNull { !it.isPrivate }?.id,
            )
            is BrowserAction.HibernateIdleTabs -> {
                val now = System.currentTimeMillis()
                state.copy(
                    tabs = state.tabs.map { tab ->
                        val isProtected = tab.id == state.selectedTabId ||
                            (action.keepPinned && tab.isPinned) ||
                            (action.keepAudio && tab.isPlayingAudio)
                        if (!isProtected && now - tab.lastAccessedAt >= action.thresholdMs) {
                            tab.copy(isHibernated = true)
                        } else {
                            tab
                        }
                    },
                )
            }
            is BrowserAction.UpdateSuggestions -> state.copy(
                searchQuery = action.query,
                suggestions = action.items,
            )
        }
}
