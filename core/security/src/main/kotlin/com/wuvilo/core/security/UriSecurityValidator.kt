package com.wuvilo.core.security

import java.net.URI

/**
 * Validates incoming URIs, Intents, and extension install origins.
 * Blocks dangerous schemes (javascript:, intent: abuse, untrusted file:// execution).
 */
object UriSecurityValidator {
    private val BLOCKED_SCHEMES = setOf("javascript", "vbscript", "jar")
    private val TRUSTED_ADDON_HOSTS = setOf(
        "addons.mozilla.org",
        "addons.cdn.mozilla.net",
        "versioncheck.addons.mozilla.org",
    )

    fun validateExternalIntentUri(rawUri: String?): ValidationResult {
        if (rawUri.isNullOrBlank()) return ValidationResult.Rejected("Empty URI")
        val uri = try {
            URI(rawUri.trim())
        } catch (_: Exception) {
            return ValidationResult.Rejected("Malformed URI")
        }
        val scheme = uri.scheme?.lowercase() ?: return ValidationResult.Rejected("Missing scheme")
        if (scheme in BLOCKED_SCHEMES) {
            return ValidationResult.Rejected("Blocked scheme: $scheme")
        }
        if (scheme != "https" && scheme != "http") {
            return ValidationResult.Rejected("External intents must use http/https")
        }
        return ValidationResult.Allowed(uri.toString())
    }

    fun isTrustedMozillaAddonUrl(url: String): Boolean = try {
        val uri = URI(url)
        uri.scheme?.equals("https", ignoreCase = true) == true &&
            TRUSTED_ADDON_HOSTS.any { host ->
                uri.host?.equals(host, ignoreCase = true) == true ||
                    uri.host?.endsWith(".$host", ignoreCase = true) == true
            }
    } catch (_: Exception) {
        false
    }

    fun redactUrlForLogs(url: String): String = try {
        val uri = URI(url)
        val host = uri.host ?: "unknown-host"
        "${uri.scheme ?: "url"}://$host/<redacted>"
    } catch (_: Exception) {
        "<invalid-uri>"
    }

    sealed interface ValidationResult {
        data class Allowed(val normalizedUri: String) : ValidationResult
        data class Rejected(val reason: String) : ValidationResult
    }
}
