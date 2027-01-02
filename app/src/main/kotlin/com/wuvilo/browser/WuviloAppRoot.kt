package com.wuvilo.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wuvilo.browser.toolbar.ToolbarUrlFormatter
import com.wuvilo.core.browser.state.BrowserAction
import com.wuvilo.core.model.BarPosition
import com.wuvilo.core.model.SpaceType
import com.wuvilo.core.model.WuviloSettings
import com.wuvilo.design.theme.LocalWuviloColors
import com.wuvilo.design.theme.WuviloTheme
import com.wuvilo.features.home.HomeDashboard
import com.wuvilo.features.home.PagedToolsOrb
import com.wuvilo.features.home.WelcomeScreen
import com.wuvilo.features.home.WuviloOmniBar
import com.wuvilo.features.home.WuviloSidebarDrawerContent
import com.wuvilo.features.settings.ExtensionsScreen
import com.wuvilo.features.settings.SettingsHubScreen
import kotlinx.coroutines.launch

private enum class AppRoute { BROWSER, SETTINGS, EXTENSIONS }

@Composable
fun WuviloAppRoot(
    container: WuviloContainer,
    onRequestDefaultBrowser: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val settings by container.preferences.settingsFlow.collectAsState(initial = WuviloSettings())
    val browserState by container.browserStore.state.collectAsState()
    val installedExtensions by container.extensionManager.installed.collectAsState(initial = emptyList())
    val extStatus by container.extensionManager.statusMessage.collectAsState()

    var route by remember { mutableStateOf(AppRoute.BROWSER) }
    var drawerOpen by remember { mutableStateOf(false) }
    var toolsOpen by remember { mutableStateOf(false) }
    var addressText by remember { mutableStateOf("") }

    val selectedTab = browserState.selectedTab
    val activeSpace = SpaceType.entries.firstOrNull { it.id == browserState.activeSpaceId } ?: SpaceType.HOME
    val activeEngine = container.searchEngineProvider.byId(settings.defaultSearchEngineId)

    WuviloTheme(
        accentHex = settings.accentHex,
        isRtl = settings.languageCode == "ar",
    ) {
        val colors = LocalWuviloColors.current

        if (!settings.onboardingCompleted) {
            WelcomeScreen(
                selectedEngineId = settings.defaultSearchEngineId,
                onSelectEngine = { engineId ->
                    scope.launch { container.preferences.update { it.copy(defaultSearchEngineId = engineId) } }
                },
                onRequestDefaultBrowser = onRequestDefaultBrowser,
                onComplete = {
                    scope.launch { container.preferences.update { it.copy(onboardingCompleted = true) } }
                },
            )
            return@WuviloTheme
        }

        when (route) {
            AppRoute.SETTINGS -> SettingsHubScreen(
                settings = settings,
                geckoVersion = "GeckoView 162.0",
                onUpdateSettings = { transform ->
                    scope.launch {
                        container.preferences.update(transform)
                        container.sessionManager.updatePrivacy(transform(settings).privacy)
                    }
                },
                onOpenExtensions = { route = AppRoute.EXTENSIONS },
                onClearBrowsingData = {
                    scope.launch { container.historyRepository.clearAll() }
                },
                onBack = { route = AppRoute.BROWSER },
            )

            AppRoute.EXTENSIONS -> ExtensionsScreen(
                catalog = container.extensionManager.catalog,
                installed = installedExtensions,
                statusMessage = extStatus,
                onInstall = { ext ->
                    val url = ext.installUrl ?: return@ExtensionsScreen
                    container.extensionManager.installFromUrl(url, ext.source) {}
                },
                onToggleEnabled = container.extensionManager::setEnabled,
                onTogglePrivate = container.extensionManager::setAllowedInPrivateBrowsing,
                onUninstall = container.extensionManager::uninstall,
                onBack = { route = AppRoute.BROWSER },
            )

            AppRoute.BROWSER -> Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
                val omniBar: @Composable () -> Unit = {
                    WuviloOmniBar(
                        query = addressText.ifEmpty { selectedTab?.let { ToolbarUrlFormatter.displayLabel(it.url) } ?: "" },
                        engineId = settings.defaultSearchEngineId,
                        layout = settings.barLayout,
                        material = settings.barMaterial,
                        isPrivate = browserState.isPrivateMode,
                        isLoading = selectedTab?.isLoading == true,
                        progress = selectedTab?.progress ?: 0,
                        onQueryChange = { addressText = it },
                        onSubmit = {
                            if (addressText.isNotBlank()) {
                                container.navigator.submitQuery(addressText, activeEngine)
                                addressText = ""
                            }
                        },
                        onOpenDrawer = { drawerOpen = true },
                        onOpenTools = { toolsOpen = true },
                        onOpenSettings = { route = AppRoute.SETTINGS },
                        onReload = { container.navigator.reload() },
                    )
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (settings.barPosition == BarPosition.TOP) {
                        Box(modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)) { omniBar() }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        val current = selectedTab
                        if (current == null || current.url == "about:home" || current.url == "about:blank") {
                            HomeDashboard(
                                home = settings.home,
                                activeSpace = activeSpace,
                                isPrivateMode = browserState.isPrivateMode,
                            )
                        } else {
                            GeckoViewHost(
                                tabId = current.id,
                                isPrivate = current.isPrivate,
                                desktopMode = current.isDesktopMode,
                                sessionManager = container.sessionManager,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    if (settings.barPosition == BarPosition.BOTTOM) {
                        Box(modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)) { omniBar() }
                    }
                }

                // Paged Glass Tools Orb overlay
                if (toolsOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000))
                            .clickable { toolsOpen = false },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(modifier = Modifier.padding(bottom = 78.dp)) {
                            PagedToolsOrb(
                                material = settings.barMaterial,
                                onToolSelected = { toolId ->
                                    toolsOpen = false
                                    when (toolId) {
                                        "extensions" -> route = AppRoute.EXTENSIONS
                                        "settings", "customize", "wallpaper" -> route = AppRoute.SETTINGS
                                        "reload" -> container.navigator.reload()
                                        "desktop" -> selectedTab?.let {
                                            container.sessionManager.toggleDesktopMode(it.id, !it.isDesktopMode)
                                        }
                                    }
                                },
                                onDismiss = { toolsOpen = false },
                            )
                        }
                    }
                }

                // Wuvilo Sidebar Drawer overlay
                if (drawerOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000))
                            .clickable { drawerOpen = false },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        WuviloSidebarDrawerContent(
                            tabs = browserState.visibleTabsForActiveSpace,
                            selectedTabId = browserState.selectedTabId,
                            activeSpaceId = browserState.activeSpaceId,
                            isPrivateMode = browserState.isPrivateMode,
                            material = settings.sidebarMaterial,
                            onSelectSpace = { spaceId ->
                                if (spaceId == SpaceType.PRIVATE.id) {
                                    container.browserStore.dispatch(BrowserAction.SetPrivateMode(true))
                                } else {
                                    container.browserStore.dispatch(BrowserAction.SetSpace(spaceId))
                                }
                            },
                            onSelectTab = { tabId ->
                                container.tabController.selectTab(tabId)
                                addressText = ""
                                drawerOpen = false
                            },
                            onTogglePin = container.tabController::togglePin,
                            onCloseTab = container.tabController::closeTab,
                            onNewTab = { isPriv ->
                                container.tabController.openTab("about:home", isPrivate = isPriv)
                                addressText = ""
                                drawerOpen = false
                            },
                            onOpenSettings = {
                                drawerOpen = false
                                route = AppRoute.SETTINGS
                            },
                            onOpenExtensions = {
                                drawerOpen = false
                                route = AppRoute.EXTENSIONS
                            },
                            onCloseDrawer = { drawerOpen = false },
                        )
                    }
                }
            }
        }
    }
}
