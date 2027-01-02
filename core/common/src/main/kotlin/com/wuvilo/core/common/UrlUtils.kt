package com.wuvilo.core.common

import java.net.URI

object UrlUtils {
    private val DOMAIN_REGEX = Regex("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+(:\\d{1,5})?(/.*)?$")
    private val ALLOWED_SCHEMES = setOf("https", "http", "about", "file", "content", "data")

    fun normalizeUserInput(raw: String, searchTemplate: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "about:blank"
        if (trimmed.startsWith("about:")) return trimmed
        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return trimmed
        }
        if (!trimmed.contains(" ") && DOMAIN_REGEX.matches(trimmed)) {
            return "https://$trimmed"
        }
        val encoded = java.net.URLEncoder.encode(trimmed, Charsets.UTF_8.name())
        return searchTemplate.replace("%s", encoded)
    }

    fun extractHost(url: String): String = try {
        URI(url).host?.removePrefix("www.") ?: url
    } catch (_: Exception) {
        url
    }

    fun isAllowedNavigationScheme(url: String): Boolean = try {
        val scheme = URI(url).scheme?.lowercase() ?: return false
        scheme in ALLOWED_SCHEMES
    } catch (_: Exception) {
        false
    }

    fun isHttps(url: String): Boolean = url.startsWith("https://", ignoreCase = true)
}
