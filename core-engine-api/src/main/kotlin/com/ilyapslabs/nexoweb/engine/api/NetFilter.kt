// (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev. See LICENSE.
package com.ilyapslabs.nexoweb.engine.api

import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe ad/tracker domain filter, URL tracking-parameter cleaner, and network request log.
 */
object NetFilter {
    private val defaultAds: Set<String> = hashSetOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "google-analytics.com", "googletagmanager.com", "adnxs.com", "taboola.com", "outbrain.com",
        "criteo.com", "criteo.net", "scorecardresearch.com", "amazon-adsystem.com", "popads.net",
        "propellerads.com", "rubiconproject.com", "pubmatic.com", "adsterra.com", "openx.net",
        "moatads.com", "adsafeprotected.com", "quantserve.com", "hotjar.com", "clarity.ms",
        "media.net", "adroll.com", "adsrvr.org", "casalemedia.com", "smartadserver.com",
        "exoclick.com", "juicyads.com", "popcash.net", "onclickads.net", "mgid.com"
    )

    @Volatile private var ads: Set<String> = HashSet(defaultAds)
    @Volatile var enabled: Boolean = true
    @Volatile var allowed: Set<String> = emptySet()
        set(value) {
            field = value.map { it.lowercase(Locale.ROOT).trim().trimStart('.').trimEnd('.') }
                .filter { it.isNotEmpty() }.toSet()
        }

    private val lock = Any()
    private val log = ArrayDeque<String>()
    private val totalBlockedCounter = AtomicLong(0L)

    val totalBlocked: Long get() = totalBlockedCounter.get()

    private val DOMAIN_RE = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")

    private val HOSTS_IPS = setOf("0.0.0.0", "127.0.0.1", "::", "::1")

    private val trackingParams: Set<String> = hashSetOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid",
        "ttclid", "twclid", "igshid", "mc_cid", "mc_eid", "_hsenc", "_hsmi",
        "si", "ref_src", "ref_url", "oly_anon_id", "oly_enc_id", "rb_clickid", "s_kwcid"
    )

    fun blocks(pageHost: String, host: String, url: String, log: Boolean = true): Boolean {
        val cleanHost = host.lowercase(Locale.ROOT).trimEnd('.')
        val cleanPageHost = pageHost.lowercase(Locale.ROOT).trimEnd('.')
        if (!enabled || cleanHost.isEmpty() || isAllowedHost(cleanPageHost) || breaksWithBlocking(cleanPageHost)) {
            if (log) record(false, url)
            return false
        }
        var d = cleanHost
        var hit = false
        val currentAds = ads
        while (d.contains('.') && !hit) {
            if (d in currentAds) hit = true
            else d = d.substringAfter('.')
        }
        if (hit) totalBlockedCounter.incrementAndGet()
        if (log) record(hit, url)
        return hit
    }

    // These players and sign-in flows stop working when ad or measurement requests are cut.
    private val compatibilitySites = listOf("youtube.com", "accounts.google.com")

    private fun breaksWithBlocking(pageHost: String) =
        compatibilitySites.any { pageHost == it || pageHost.endsWith(".$it") }

    private fun isAllowedHost(host: String): Boolean {
        val current = allowed
        if (host.isEmpty() || current.isEmpty()) return false
        var d = host
        while (d.isNotEmpty()) {
            if (d in current) return true
            val dot = d.indexOf('.')
            if (dot < 0) break
            d = d.substring(dot + 1)
        }
        return false
    }

    private fun record(blocked: Boolean, url: String) {
        val safeUrl = url.replace(Regex("\\p{Cntrl}"), "").take(300)
        synchronized(lock) {
            log.addFirst((if (blocked) "✕ " else "• ") + safeUrl)
            if (log.size > 300) log.removeLast()
        }
    }

    /** Parses hosts-file format or one domain per line. Returns count of newly added rules. */
    fun add(text: String): Int {
        val found = text.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .flatMap { line ->
                // "domain" or hosts format "ip domain…"; anything else is not a rule.
                val parts = line.split(Regex("\\s+"))
                when {
                    parts.size == 1 -> parts.asSequence()
                    parts[0] in HOSTS_IPS -> parts.asSequence().drop(1)
                    else -> emptySequence()
                }
            }
            .map { it.lowercase(Locale.ROOT).trimStart('.').trimEnd('.') }
            .filter { DOMAIN_RE.matches(it) && it != "0.0.0.0" && it != "127.0.0.1" && it != "localhost" }
            .toList()
        synchronized(lock) {
            val before = ads.size
            ads = HashSet(ads).apply { addAll(found) }
            return ads.size - before
        }
    }

    fun ruleCount(): Int = ads.size

    fun resetRules() {
        synchronized(lock) { ads = HashSet(defaultAds) }
    }

    fun clearLog() {
        synchronized(lock) { log.clear() }
    }

    fun resetCounters() {
        totalBlockedCounter.set(0L)
    }

    /** Strips known ad/analytics query parameters while keeping all functional parameters intact. */
    fun clean(url: String): String {
        val hashIdx = url.indexOf('#')
        val fragment = if (hashIdx < 0) "" else url.substring(hashIdx)
        val main = if (hashIdx < 0) url else url.substring(0, hashIdx)
        val qIdx = main.indexOf('?')
        if (qIdx < 0) return url
        val base = main.substring(0, qIdx)
        val query = main.substring(qIdx + 1)
        if (query.isEmpty()) return url
        val all = query.split('&')
        val kept = all.filter { pair ->
            val eqIdx = pair.indexOf('=')
            val key = (if (eqIdx < 0) pair else pair.substring(0, eqIdx)).lowercase(Locale.ROOT)
            key.isNotEmpty() && !key.startsWith("utm_") && key !in trackingParams
        }
        if (kept.size == all.size) return url
        return base + (if (kept.isEmpty()) "" else kept.joinToString("&", "?")) + fragment
    }

    fun entries(): List<String> = synchronized(lock) { log.toList() }
}
