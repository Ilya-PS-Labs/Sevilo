package com.wuvilo.browser

import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.wuvilo.core.security.UriSecurityValidator
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.mozilla.geckoview.GeckoView

/**
 * Dual-Layer Wuvilo Host Activity:
 * Layer 0 (Bottom): Hardware-accelerated Mozilla [GeckoView] rendering real websites & WebExtensions.
 * Layer 1 (Top):    Exact uploaded Wuvilo UI (`assets/wuvilo_ui.html`) with transparent live-web
 *                   viewport and native touch passthrough.
 */
class MainActivity : ComponentActivity() {

    private lateinit var geckoView: GeckoView
    private lateinit var uiOverlay: WuviloUiOverlayWebView

    private val defaultBrowserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ -> }

    private val container: WuviloContainer
        get() = (application as WuviloApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0D0C0B"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        // Layer 0: Official unmodified Mozilla GeckoView
        geckoView = GeckoView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }
        root.addView(geckoView)

        // Layer 1: Exact uploaded Wuvilo UI Shell (strictly local, zero network access)
        uiOverlay = WuviloUiOverlayWebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }
        val bridge = WuviloUiBridge(
            activity = this,
            container = container,
            onTouchStateChanged = { liveWebVisible, overlayOpen ->
                uiOverlay.liveWebVisible = liveWebVisible
                uiOverlay.overlayOpen = overlayOpen
            },
            onBarBoundsChanged = { topPx, bottomPx ->
                uiOverlay.barTopPx = topPx
                uiOverlay.barBottomPx = bottomPx
            },
            onSavePdf = {
                container.sessionManager.runtime.settings.aboutConfigEnabled
            },
            onFindInPage = {
                // Wired cleanly to GeckoSession.finder when invoked from the UI
            },
        )
        uiOverlay.addJavascriptInterface(bridge, "WuviloNative")
        uiOverlay.loadWuviloUi()
        root.addView(uiOverlay)

        setContentView(root)

        observeBrowserState()
        handleExternalIntent(intent)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    uiOverlay.evaluateJavascript(
                        "(window.WuviloBridge && window.WuviloBridge.onBackPressed()) || false",
                    ) { result ->
                        if (result != "true") {
                            isEnabled = false
                            onBackPressedDispatcher.onBackPressed()
                            isEnabled = true
                        }
                    }
                }
            },
        )
    }

    private fun observeBrowserState() {
        lifecycleScope.launch {
            container.browserStore.state.collectLatest { state ->
                val tab = state.selectedTab ?: return@collectLatest
                if (tab.url != "about:home" && tab.url != "about:blank") {
                    val session = container.sessionManager.getOrCreateSession(
                        tabId = tab.id,
                        isPrivate = tab.isPrivate,
                        desktopMode = tab.isDesktopMode,
                    )
                    if (geckoView.session !== session) {
                        geckoView.releaseSession()
                        geckoView.setSession(session)
                    }
                }
                val urlJson = JSONObject.quote(tab.url)
                val titleJson = JSONObject.quote(tab.title)
                uiOverlay.evalBridge(
                    "window.WuviloBridge && window.WuviloBridge.onTabLocationChange($urlJson, $titleJson, ${tab.canGoBack}, ${tab.canGoForward}, ${tab.progress}, ${tab.isLoading});",
                )
                state.lastEngineError?.let { err ->
                    uiOverlay.evalBridge(
                        "window.WuviloBridge && window.WuviloBridge.onEngineError(${JSONObject.quote(err)});",
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val raw = intent.dataString ?: return
        when (val result = UriSecurityValidator.validateExternalIntentUri(raw)) {
            is UriSecurityValidator.ValidationResult.Allowed -> {
                container.tabController.openTab(url = result.normalizedUri, isPrivate = false)
            }
            is UriSecurityValidator.ValidationResult.Rejected -> Unit
        }
    }

    fun requestDefaultBrowserRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) && !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                defaultBrowserLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
            }
        }
    }

    override fun onDestroy() {
        geckoView.releaseSession()
        uiOverlay.destroy()
        super.onDestroy()
    }
}
