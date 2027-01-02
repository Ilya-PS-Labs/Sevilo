package com.wuvilo.core.browser.state

import com.wuvilo.core.model.SpaceType
import com.wuvilo.core.model.WuviloTab

/**
 * Single centralized state snapshot for Wuvilo Browser (Fenix-inspired architecture).
 */
data class WuviloBrowserState(
    val tabs: List<WuviloTab> = emptyList(),
    val selectedTabId: String? = null,
    val activeSpaceId: String = SpaceType.HOME.id,
    val isPrivateMode: Boolean = false,
    val isEngineReady: Boolean = false,
    val lastEngineError: String? = null,
    val searchQuery: String = "",
    val suggestions: List<String> = emptyList(),
) {
    val selectedTab: WuviloTab?
        get() = tabs.firstOrNull { it.id == selectedTabId }

    val regularTabs: List<WuviloTab>
        get() = tabs.filter { !it.isPrivate }

    val privateTabs: List<WuviloTab>
        get() = tabs.filter { it.isPrivate }

    val visibleTabsForActiveSpace: List<WuviloTab>
        get() = tabs.filter {
            if (isPrivateMode) it.isPrivate else (!it.isPrivate && it.spaceId == activeSpaceId)
        }
}
