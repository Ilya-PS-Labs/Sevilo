// (c) 2026 Ilya-PS Labs. See LICENSE.
import com.ilyapslabs.nexoweb.engine.api.NetFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetFilterTest {
    @Test fun cleansTrackingParams() {
        val url = "https://example.com/page?utm_source=x&fbclid=123&gclid=456&id=7#top"
        assertEquals("https://example.com/page?id=7#top", NetFilter.clean(url))
    }

    @Test fun preservesCleanUrl() {
        val url = "https://example.com/search?q=nexoweb&page=2"
        assertEquals(url, NetFilter.clean(url))
    }

    @Test fun blocksAdDomainAndSubdomain() {
        NetFilter.enabled = true
        NetFilter.allowed = emptySet()
        assertTrue(NetFilter.blocks("news.example", "pagead2.googlesyndication.com", "https://pagead2.googlesyndication.com/ad.js"))
        assertFalse(NetFilter.blocks("news.example", "example.com", "https://example.com/app.js"))
    }

    @Test fun respectsAllowlist() {
        NetFilter.enabled = true
        NetFilter.allowed = setOf("Trusted.Example.")
        assertFalse(NetFilter.blocks("trusted.example", "doubleclick.net", "https://doubleclick.net/a.js"))
        assertFalse(NetFilter.blocks("sub.trusted.example", "doubleclick.net", "https://doubleclick.net/a.js"))
        NetFilter.allowed = emptySet()
    }

    @Test fun rejectsInvalidHostsInAdd() {
        val added = NetFilter.add("bad domain.com\n127.0.0.1 localhost\nvalid-tracker.example")
        assertEquals(1, added)
        NetFilter.resetRules()
    }
}
