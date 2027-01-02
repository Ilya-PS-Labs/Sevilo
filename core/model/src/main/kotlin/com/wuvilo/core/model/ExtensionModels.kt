package com.wuvilo.core.model

import kotlinx.serialization.Serializable

/**
 * Three-tier compatibility classification required by Wuvilo Engineering Spec §4.5.
 * Never classify an extension as COMPATIBLE merely because installation succeeded.
 */
@Serializable
enum class CompatibilityStatus(val labelAr: String, val labelEn: String) {
    COMPATIBLE("متوافق", "Compatible"),
    PARTIALLY_COMPATIBLE("متوافق جزئياً", "Partially Compatible"),
    UNSUPPORTED("غير مدعوم", "Unsupported"),
    PENDING_TEST("بانتظار الاختبار", "Pending Test"),
}

@Serializable
enum class ExtensionSource(val priority: Int, val labelAr: String) {
    MOZILLA_AMO(1, "متجر Mozilla AMO الرسمي"),
    MOZILLA_SIGNED_XPI(2, "حزمة XPI موقعة من Mozilla"),
    VERIFIED_EXTERNAL_SIGNED(3, "إضافة خارجية موقعة ومتحقق منها"),
    LOCAL_SIGNED_XPI(4, "إضافة محلية موقعة"),
}

@Serializable
data class ExtensionCompatibilityReport(
    val extensionId: String,
    val status: CompatibilityStatus,
    val manifestSupported: Boolean,
    val supportedApis: List<String> = emptyList(),
    val missingApis: List<String> = emptyList(),
    val hostPermissionsValid: Boolean = true,
    val contentScriptsSupported: Boolean = true,
    val backgroundScriptsSupported: Boolean = true,
    val privateModeAllowed: Boolean = false,
    val notesAr: String = "",
)

@Serializable
data class ExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val developer: String = "",
    val source: ExtensionSource = ExtensionSource.MOZILLA_AMO,
    val installUrl: String? = null,
    val iconUrl: String? = null,
    val isInstalled: Boolean = false,
    val isEnabled: Boolean = false,
    val allowedInPrivateBrowsing: Boolean = false,
    val permissions: List<String> = emptyList(),
    val hostPermissions: List<String> = emptyList(),
    val pendingPermissions: List<String> = emptyList(),
    val compatibilityStatus: CompatibilityStatus = CompatibilityStatus.PENDING_TEST,
    val compatibilityNotesAr: String = "",
    val lastError: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
