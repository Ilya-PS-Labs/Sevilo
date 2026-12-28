// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.api

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Upgrades public http:// addresses to https://; local devices are left alone. */
object HttpsFirst {
    @Volatile var enabled: Boolean = true
    private val insecureAllowed: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val IPV4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")

    private fun host(url: String): String =
        url.substring(7).takeWhile { it != '/' && it != '?' && it != '#' }.substringAfterLast('@').lowercase(Locale.ROOT)

    /** The https address to load instead, or null to load [url] as it is. */
    fun upgrade(url: String): String? {
        if (!enabled || !url.startsWith("http://", ignoreCase = true)) return null
        val host = host(url).removeSuffix(":80")
        val local = ':' in host || '.' !in host || IPV4.matches(host) ||
            host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home.arpa")
        if (local || host in insecureAllowed) return null
        val rest = url.substring(7)
        val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }
        return "https://" + authority.removeSuffix(":80") + rest.substring(authority.length)
    }

    /** WebView reports "https://Host" as "https://host/": compare addresses in that form. */
    fun sameAddress(a: String?, b: String?): Boolean = a != null && b != null && canonical(a) == canonical(b)

    private fun canonical(url: String): String {
        val start = url.indexOf("://").let { if (it < 0) 0 else it + 3 }
        val end = url.indexOfAny(charArrayOf('/', '?', '#'), start).let { if (it < 0) url.length else it }
        val tail = url.substring(end)
        return url.substring(0, end).lowercase(Locale.ROOT) + if (tail.startsWith("/")) tail else "/$tail"
    }

    /** The person chose to continue over http for this site, until the app restarts. */
    fun allowInsecure(url: String) {
        if (url.startsWith("http://", ignoreCase = true)) insecureAllowed.add(host(url).removeSuffix(":80"))
    }
}
