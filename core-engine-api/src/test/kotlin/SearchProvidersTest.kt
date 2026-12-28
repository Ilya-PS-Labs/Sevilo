// (c) 2026 Ilya-PS Labs. See LICENSE.
import com.ilyapslabs.nexoweb.engine.api.NetFilter
import com.ilyapslabs.nexoweb.engine.api.SearchProviders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchProvidersTest {
    private val provider = SearchProviders.all.first()
    private fun resolve(s: String) = SearchProviders.resolveInput(s, provider)

    @Test fun addressesAndHosts() {
        assertEquals("http://192.168.1.1:8080/a", resolve("192.168.1.1:8080/a"))
        assertEquals("http://localhost", resolve("localhost"))
        assertEquals("https://example.com/x", resolve("example.com/x"))
    }

    @Test fun repairsMistypedScheme() {
        listOf("ttps//neverssl.com", "https//neverssl.com", "https:/neverssl.com", "htps://neverssl.com")
            .forEach { assertEquals(it, "https://neverssl.com", resolve(it)) }
        assertEquals("http://neverssl.com", resolve("http://neverssl.com"))
    }

    @Test fun blocksDangerousSchemes() {
        listOf("javascript:alert(1)", "file:///etc/hosts", "data:text/html,x", "content://a")
            .forEach { assertEquals("about:blank", resolve(it)) }
    }

    @Test fun youtubeIsNotBlocked() {
        assertEquals(false, NetFilter.blocks("m.youtube.com", "ad.doubleclick.net", "https://ad.doubleclick.net/x"))
        assertEquals(true, NetFilter.blocks("notyoutube.com", "ad.doubleclick.net", "https://ad.doubleclick.net/x"))
    }

    @Test fun logStripsControlCharacters() {
        NetFilter.clearLog()
        NetFilter.blocks("a.example", "b.example", "https://b.example/\r\nx")
        assertTrue(NetFilter.entries().first().endsWith("https://b.example/x"))
    }
}
