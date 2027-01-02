package com.wuvilo.extensions.compatibility

import com.wuvilo.core.model.CompatibilityStatus
import com.wuvilo.core.model.ExtensionCompatibilityReport

/**
 * Classifies Firefox WebExtensions strictly into the three required tiers:
 * COMPATIBLE, PARTIALLY_COMPATIBLE, UNSUPPORTED (Wuvilo Spec §4.5).
 * Never marks an extension COMPATIBLE just because install succeeded.
 */
object ManifestCompatibilityChecker {

    private val SUPPORTED_ANDROID_APIS = setOf(
        "activeTab", "alarms", "bookmarks", "browsingData", "clipboardWrite",
        "contextMenus", "cookies", "declarativeNetRequest", "downloads",
        "i18n", "management", "notifications", "privacy", "scripting",
        "storage", "tabs", "theme", "webNavigation", "webRequest",
        "webRequestBlocking",
    )

    private val PARTIAL_OR_LIMITED_APIS = setOf(
        "browserSettings", "clipboardRead", "commands", "identity",
        "nativeMessaging", "proxy", "sidebarAction", "sessions",
    )

    private val UNSUPPORTED_ON_ANDROID_APIS = setOf(
        "devtools", "experiment_apis", "menus", "pkcs11", "theme.update",
        "windows", "topSites", "userScripts",
    )

    fun evaluate(
        extensionId: String,
        manifestVersion: Int,
        requestedPermissions: List<String>,
        hasDesktopOnlyRequirement: Boolean = false,
    ): ExtensionCompatibilityReport {
        val normalized = requestedPermissions.map { it.substringBefore(":") }.distinct()
        val missing = normalized.filter { it in UNSUPPORTED_ON_ANDROID_APIS }
        val limited = normalized.filter { it in PARTIAL_OR_LIMITED_APIS }
        val supported = normalized.filter { it in SUPPORTED_ANDROID_APIS }
        val manifestOk = manifestVersion == 2 || manifestVersion == 3

        val status = when {
            !manifestOk || hasDesktopOnlyRequirement || missing.isNotEmpty() -> CompatibilityStatus.UNSUPPORTED
            limited.isNotEmpty() -> CompatibilityStatus.PARTIALLY_COMPATIBLE
            else -> CompatibilityStatus.COMPATIBLE
        }

        val notes = when (status) {
            CompatibilityStatus.COMPATIBLE -> "جميع واجهات WebExtension المطلوبة مدعومة على Android."
            CompatibilityStatus.PARTIALLY_COMPATIBLE -> "بعض الواجهات (${limited.joinToString()}) محدودة على Android."
            CompatibilityStatus.UNSUPPORTED -> when {
                !manifestOk -> "إصدار Manifest ($manifestVersion) غير مدعوم."
                hasDesktopOnlyRequirement -> "تتطلب هذه الإضافة واجهات سطح مكتب غير متاحة على Android."
                else -> "تعتمد على واجهات غير مدعومة على Android: ${missing.joinToString()}"
            }
            CompatibilityStatus.PENDING_TEST -> "بانتظار فحص التوافق."
        }

        return ExtensionCompatibilityReport(
            extensionId = extensionId,
            status = status,
            manifestSupported = manifestOk,
            supportedApis = supported,
            missingApis = missing + limited,
            notesAr = notes,
        )
    }
}
