package com.wuvilo.core.browser.engine

import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession

/**
 * Default-deny site permission delegate that requires explicit user approval.
 */
class WuviloPermissionDelegate(
    private val onRequestPermission: (
        origin: String,
        permission: Int,
        callback: GeckoSession.PermissionDelegate.Callback,
    ) -> Unit = { _, _, cb -> cb.reject() },
) : GeckoSession.PermissionDelegate {

    override fun onContentPermissionRequest(
        session: GeckoSession,
        perm: GeckoSession.PermissionDelegate.ContentPermission,
    ): GeckoResult<Int> {
        // Deny silently by default until UI permission dialog approves.
        return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
    }

    override fun onAndroidPermissionsRequest(
        session: GeckoSession,
        permissions: Array<out String>?,
        callback: GeckoSession.PermissionDelegate.Callback,
    ) {
        onRequestPermission("android", 0, callback)
    }
}

/**
 * Hook for web alerts, confirms, file choosers, and WebExtension permission prompts.
 */
class WuviloPromptDelegate : GeckoSession.PromptDelegate {
    override fun onAlertPrompt(
        session: GeckoSession,
        prompt: GeckoSession.PromptDelegate.AlertPrompt,
    ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> =
        GeckoResult.fromValue(prompt.dismiss())
}
