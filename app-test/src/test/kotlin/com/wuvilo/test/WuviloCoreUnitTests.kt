package com.wuvilo.test

import com.wuvilo.core.browser.state.BrowserAction
import com.wuvilo.core.browser.state.WuviloBrowserStore
import com.wuvilo.core.common.UrlUtils
import com.wuvilo.core.model.CompatibilityStatus
import com.wuvilo.core.model.ExtensionSource
import com.wuvilo.core.security.UriSecurityValidator
import com.wuvilo.extensions.compatibility.ManifestCompatibilityChecker
import com.wuvilo.extensions.installer.SignedXpiInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WuviloCoreUnitTests {

    @Test
    fun `url normalization distinguishes domains from search queries`() {
        val template = "https://duckduckgo.com/?q=%s"
        assertEquals("https://example.com", UrlUtils.normalizeUserInput("example.com", template))
        assertEquals("https://mozilla.org/en-US/", UrlUtils.normalizeUserInput("https://mozilla.org/en-US/", template))
        assertEquals("https://duckduckgo.com/?q=wuvilo+browser", UrlUtils.normalizeUserInput("wuvilo browser", template))
    }

    @Test
    fun `security validator blocks javascript intent URIs`() {
        val result = UriSecurityValidator.validateExternalIntentUri("javascript:alert(1)")
        assertTrue(result is UriSecurityValidator.ValidationResult.Rejected)

        val ok = UriSecurityValidator.validateExternalIntentUri("https://mozilla.org")
        assertTrue(ok is UriSecurityValidator.ValidationResult.Allowed)
    }

    @Test
    fun `private tabs are isolated and never restored`() {
        val store = WuviloBrowserStore()
        store.dispatch(BrowserAction.OpenTab(url = "https://example.com", isPrivate = false, tabId = "t1"))
        store.dispatch(BrowserAction.OpenTab(url = "https://secret.example", isPrivate = true, tabId = "p1"))
        assertEquals(1, store.state.value.regularTabs.size)
        assertEquals(1, store.state.value.privateTabs.size)

        store.dispatch(BrowserAction.CloseAllPrivateTabs())
        assertTrue(store.state.value.privateTabs.isEmpty())
        assertEquals(1, store.state.value.regularTabs.size)
    }

    @Test
    fun `extension compatibility classifies three tiers strictly`() {
        val compat = ManifestCompatibilityChecker.evaluate(
            extensionId = "ublock",
            manifestVersion = 2,
            requestedPermissions = listOf("storage", "tabs", "webRequest", "webRequestBlocking"),
        )
        assertEquals(CompatibilityStatus.COMPATIBLE, compat.status)

        val partial = ManifestCompatibilityChecker.evaluate(
            extensionId = "proxy-ext",
            manifestVersion = 2,
            requestedPermissions = listOf("storage", "proxy"),
        )
        assertEquals(CompatibilityStatus.PARTIALLY_COMPATIBLE, partial.status)

        val unsupported = ManifestCompatibilityChecker.evaluate(
            extensionId = "desktop-ext",
            manifestVersion = 2,
            requestedPermissions = listOf("devtools", "tabs"),
        )
        assertEquals(CompatibilityStatus.UNSUPPORTED, unsupported.status)
    }

    @Test
    fun `installer rejects untrusted AMO origins`() {
        val bad = SignedXpiInstaller.verifyInstallOrigin("https://evil.example/addon.xpi", ExtensionSource.MOZILLA_AMO)
        assertTrue(bad is SignedXpiInstaller.VerificationDecision.Rejected)

        val good = SignedXpiInstaller.verifyInstallOrigin(
            "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi",
            ExtensionSource.MOZILLA_AMO,
        )
        assertTrue(good is SignedXpiInstaller.VerificationDecision.Approved)
        assertFalse(UriSecurityValidator.isTrustedMozillaAddonUrl("http://addons.mozilla.org/insecure.xpi"))
    }
}
