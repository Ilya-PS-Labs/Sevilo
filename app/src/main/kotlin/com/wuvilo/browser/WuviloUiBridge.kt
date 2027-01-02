package com.wuvilo.browser

import android.content.Intent
import android.webkit.JavascriptInterface
import com.wuvilo.core.model.Bookmark
import com.wuvilo.core.model.ExtensionSource
import kotlinx.coroutines.launch

/**
 * Strictly scoped JavaScript <-> Kotlin bridge between the exact Wuvilo UI shell
 * (bundled local asset ONLY, zero network access) and the real Mozilla GeckoView kernel.
 */
class WuviloUiBridge(
    private val activity: MainActivity,
    private val container: WuviloContainer,
    private val onTouchStateChanged: (liveWebVisible: Boolean, overlayOpen: Boolean) -> Unit,
    private val onBarBoundsChanged: (topPx: Int, bottomPx: Int) -> Unit,
    private val onSavePdf: () -> Unit,
    private val onFindInPage: () -> Unit,
) {
    @JavascriptInterface
    fun navigate(rawQuery: String, engineId: String) {
        activity.runOnUiThread {
            val engine = container.searchEngineProvider.byId(engineId)
            container.navigator.submitQuery(rawQuery, engine)
        }
    }

    @JavascriptInterface
    fun goHome() {
        activity.runOnUiThread {
            val tabId = container.browserStore.state.value.selectedTabId ?: return@runOnUiThread
            container.sessionManager.loadUrl(tabId, "about:home")
        }
    }

    @JavascriptInterface
    fun goBack() {
        activity.runOnUiThread { container.navigator.goBack() }
    }

    @JavascriptInterface
    fun goForward() {
        activity.runOnUiThread { container.navigator.goForward() }
    }

    @JavascriptInterface
    fun reload() {
        activity.runOnUiThread { container.navigator.reload() }
    }

    @JavascriptInterface
    fun stop() {
        activity.runOnUiThread { container.navigator.stop() }
    }

    @JavascriptInterface
    fun setDesktopMode(desktop: Boolean) {
        activity.runOnUiThread {
            val tabId = container.browserStore.state.value.selectedTabId ?: return@runOnUiThread
            container.sessionManager.toggleDesktopMode(tabId, desktop)
        }
    }

    @JavascriptInterface
    fun setAdblockEnabled(enabled: Boolean) {
        activity.runOnUiThread {
            container.appScope.launch {
                container.preferences.update {
                    val updated = it.copy(privacy = it.privacy.copy(blockAdsEnabled = enabled))
                    container.sessionManager.updatePrivacy(updated.privacy)
                    updated
                }
            }
        }
    }

    @JavascriptInterface
    fun toggleBookmark(url: String, title: String) {
        container.appScope.launch {
            container.bookmarksRepository.add(
                Bookmark(url = url, title = title.ifBlank { url }),
            )
        }
    }

    @JavascriptInterface
    fun shareCurrentUrl() {
        activity.runOnUiThread {
            val url = container.browserStore.state.value.selectedTab?.url ?: return@runOnUiThread
            if (url == "about:home" || url == "about:blank") return@runOnUiThread
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
            activity.startActivity(Intent.createChooser(shareIntent, "مشاركة الرابط"))
        }
    }

    @JavascriptInterface
    fun savePdf() {
        activity.runOnUiThread { onSavePdf() }
    }

    @JavascriptInterface
    fun findInPage() {
        activity.runOnUiThread { onFindInPage() }
    }

    @JavascriptInterface
    fun installExtension(url: String) {
        activity.runOnUiThread {
            container.extensionManager.installFromUrl(url, ExtensionSource.MOZILLA_AMO) {}
        }
    }

    @JavascriptInterface
    fun setExtensionEnabled(extensionId: String, enabled: Boolean) {
        activity.runOnUiThread {
            container.extensionManager.setEnabled(extensionId, enabled)
        }
    }

    @JavascriptInterface
    fun setExtensionPrivateAllowed(extensionId: String, allowed: Boolean) {
        activity.runOnUiThread {
            container.extensionManager.setAllowedInPrivateBrowsing(extensionId, allowed)
        }
    }

    @JavascriptInterface
    fun uninstallExtension(extensionId: String) {
        activity.runOnUiThread {
            container.extensionManager.uninstall(extensionId)
        }
    }

    @JavascriptInterface
    fun requestDefaultBrowser() {
        activity.runOnUiThread { activity.requestDefaultBrowserRole() }
    }

    @JavascriptInterface
    fun saveSettings(jsonPayload: String) {
        container.appScope.launch {
            container.preferences.importFromJson(jsonPayload)
        }
    }

    @JavascriptInterface
    fun clearBrowsingData() {
        container.appScope.launch {
            container.historyRepository.clearAll()
        }
    }

    @JavascriptInterface
    fun setLiveWebState(liveWebVisible: Boolean, overlayOpen: Boolean) {
        activity.runOnUiThread {
            onTouchStateChanged(liveWebVisible, overlayOpen)
        }
    }

    @JavascriptInterface
    fun updateBarBounds(topPx: Int, bottomPx: Int) {
        activity.runOnUiThread {
            onBarBoundsChanged(topPx, bottomPx)
        }
    }
}
