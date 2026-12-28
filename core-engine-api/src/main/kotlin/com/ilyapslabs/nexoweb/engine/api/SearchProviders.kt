// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.api

import android.net.Uri

data class SearchProvider(
    val id: String,
    val displayName: String,
    val queryUrlTemplate: String,
    val suggestUrlTemplate: String = ""
) {
    fun buildUrl(query: String): String =
        queryUrlTemplate.replace("{q}", Uri.encode(query.trim()))

    fun buildSuggestUrl(query: String): String =
        if (suggestUrlTemplate.isBlank()) ""
        else suggestUrlTemplate.replace("{q}", Uri.encode(query.trim()))
}

object SearchProviders {
    val all = listOf(
        SearchProvider(
            "google",
            "Google",
            "https://www.google.com/search?q={q}",
            "https://suggestqueries.google.com/complete/search?client=firefox&q={q}"
        ),
        SearchProvider(
            "duckduckgo",
            "DuckDuckGo",
            "https://duckduckgo.com/?q={q}",
            "https://duckduckgo.com/ac/?q={q}&type=list"
        ),
        SearchProvider(
            "brave",
            "Brave Search",
            "https://search.brave.com/search?q={q}",
            "https://search.brave.com/api/suggest?q={q}"
        ),
        SearchProvider(
            "bing",
            "Bing",
            "https://www.bing.com/search?q={q}",
            "https://api.bing.com/osjson.aspx?query={q}"
        ),
        SearchProvider(
            "yandex",
            "Yandex",
            "https://yandex.com/search/?text={q}",
            "https://suggest.yandex.com/suggest-ff.cgi?part={q}"
        ),
        SearchProvider(
            "startpage",
            "Startpage",
            "https://www.startpage.com/do/search?query={q}",
            "https://suggestqueries.google.com/complete/search?client=firefox&q={q}"
        ),
        SearchProvider(
            "qwant",
            "Qwant",
            "https://www.qwant.com/?q={q}",
            "https://api.qwant.com/v3/suggest?q={q}"
        )
    )

    private val TYPO_SCHEME = Regex("^(?:ttps?|htp|htps|htttps?|https?(?=//|;|:/(?!/)))[:;]?/{1,2}", RegexOption.IGNORE_CASE)
    private const val OCTET = """(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)"""
    private val ipOrLocal = Regex(
        """^(localhost|\[[0-9a-fA-F:]+\]|$OCTET(?:\.$OCTET){3})(:\d{1,5})?(/.*)?$""",
        RegexOption.IGNORE_CASE
    )

    fun resolveInput(raw: String, provider: SearchProvider): String {
        // "ttps//site" or "htp:/site" is a mistyped scheme, not a host called "ttps".
        val text = raw.trim().replaceFirst(TYPO_SCHEME, "https://")
        if (text.isEmpty()) return "about:blank"
        if (text.startsWith("http://", true) || text.startsWith("https://", true) ||
            text.startsWith("about:", true) || text.startsWith("nexo://", true)) {
            return text
        }
        if (text.startsWith("file://", true) || text.startsWith("javascript:", true) ||
            text.startsWith("data:", true) || text.startsWith("content:", true)) {
            return "about:blank"
        }
        if (ipOrLocal.matches(text)) return "http://$text"
        if (!text.contains(' ') && text.contains('.') && !text.startsWith('.')) {
            return "https://$text"
        }
        return provider.buildUrl(text)
    }

    fun byId(id: String?): SearchProvider =
        all.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: all.first()
}
