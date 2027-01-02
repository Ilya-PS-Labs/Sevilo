package com.wuvilo.browser

import android.content.Context
import com.wuvilo.browser.bookmarks.BookmarksRepository
import com.wuvilo.browser.downloads.DownloadsRepository
import com.wuvilo.browser.history.HistoryRepository
import com.wuvilo.browser.navigation.BrowserNavigator
import com.wuvilo.browser.search.SearchEngineProvider
import com.wuvilo.browser.tabs.TabController
import com.wuvilo.core.browser.engine.GeckoSessionManager
import com.wuvilo.core.browser.state.BrowserAction
import com.wuvilo.core.browser.state.WuviloBrowserStore
import com.wuvilo.core.common.DefaultAppDispatchers
import com.wuvilo.core.database.WuviloDatabase
import com.wuvilo.core.datastore.WuviloPreferencesDataStore
import com.wuvilo.core.security.KeystoreManager
import com.wuvilo.extensions.manager.WuviloExtensionManager
import com.wuvilo.extensions.repository.ExtensionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight manual dependency container owned by [WuviloApplication].
 * Ensures a single GeckoRuntime and clean separation between engine and UI.
 */
class WuviloContainer(context: Context) {
    private val appContext = context.applicationContext
    val dispatchers = DefaultAppDispatchers()
    val appScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    val keystoreManager = KeystoreManager()
    val database = WuviloDatabase.create(appContext)
    val preferences = WuviloPreferencesDataStore(appContext)

    val historyRepository = HistoryRepository(database.historyDao())
    val bookmarksRepository = BookmarksRepository(database.bookmarkDao())
    val downloadsRepository = DownloadsRepository(database.downloadDao())
    val extensionRepository = ExtensionRepository(database.extensionDao())
    val searchEngineProvider = SearchEngineProvider()

    val browserStore = WuviloBrowserStore()

    val sessionManager = GeckoSessionManager(
        appContext = appContext,
        store = browserStore,
        onHistoryVisit = { url, title ->
            appScope.launch { historyRepository.recordVisit(url, title) }
        },
        onExternalError = { tabId, message ->
            browserStore.dispatch(BrowserAction.EngineStatusChanged(ready = true, error = message))
        },
    )

    val tabController = TabController(browserStore, sessionManager)
    val navigator = BrowserNavigator(browserStore, sessionManager)

    val extensionManager = WuviloExtensionManager(
        runtime = sessionManager.runtime,
        repository = extensionRepository,
        scope = appScope,
    )

    init {
        if (browserStore.state.value.tabs.isEmpty()) {
            browserStore.dispatch(BrowserAction.OpenTab(url = "about:home", title = "الرئيسية"))
        }
    }
}
