package com.wuvilo.extensions.installer

import com.wuvilo.core.model.ExtensionSource
import com.wuvilo.core.security.UriSecurityValidator

/**
 * Enforces Wuvilo Spec §4.4 source priority & signature verification policy.
 * Never bypasses signing, disables security checks, or patches GeckoView.
 */
object SignedXpiInstaller {

    sealed interface VerificationDecision {
        data class Approved(val source: ExtensionSource, val url: String) : VerificationDecision
        data class Rejected(val reasonAr: String) : VerificationDecision
    }

    fun verifyInstallOrigin(url: String, source: ExtensionSource): VerificationDecision {
        if (url.isBlank()) {
            return VerificationDecision.Rejected("رابط التثبيت فارغ")
        }
        return when (source) {
            ExtensionSource.MOZILLA_AMO,
            ExtensionSource.MOZILLA_SIGNED_XPI -> {
                if (UriSecurityValidator.isTrustedMozillaAddonUrl(url)) {
                    VerificationDecision.Approved(source, url)
                } else {
                    VerificationDecision.Rejected("يجب أن يكون المصدر من نطاقات Mozilla الرسمية فقط")
                }
            }
            ExtensionSource.VERIFIED_EXTERNAL_SIGNED -> {
                if (url.startsWith("https://", ignoreCase = true) && url.endsWith(".xpi", ignoreCase = true)) {
                    VerificationDecision.Approved(source, url)
                } else {
                    VerificationDecision.Rejected("يجب أن تكون الإضافة الخارجية بصيغة XPI عبر HTTPS وتخضع لفحص توقيع GeckoView")
                }
            }
            ExtensionSource.LOCAL_SIGNED_XPI -> {
                if (url.startsWith("content://") || url.startsWith("file://")) {
                    VerificationDecision.Approved(source, url)
                } else {
                    VerificationDecision.Rejected("مسار الملف المحلي غير صالح")
                }
            }
        }
    }
}
