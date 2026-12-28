// (c) 2026 Ilya-PS Labs. See LICENSE.
import com.ilyapslabs.nexoweb.engine.api.HttpsFirst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpsFirstTest {
    @Test fun upgradesPublicHosts() {
        assertEquals("https://example.com/a?b=1", HttpsFirst.upgrade("http://example.com/a?b=1"))
    }

    @Test fun matchesWebViewSpellingAndDropsPort80() {
        assertEquals("https://example.com/a", HttpsFirst.upgrade("http://example.com:80/a"))
        assertTrue(HttpsFirst.sameAddress("https://Example.com", "https://example.com/"))
        assertFalse(HttpsFirst.sameAddress("https://example.com/a", "https://example.com/b"))
    }

    @Test fun leavesLocalAndSecureAlone() {
        listOf("https://example.com", "http://192.168.1.1/", "http://localhost:3000", "http://router/",
            "http://printer.local/", "http://example.com:8080/").forEach { assertNull(it, HttpsFirst.upgrade(it)) }
    }

    @Test fun remembersUserChoice() {
        HttpsFirst.allowInsecure("http://neverssl.example/x")
        assertNull(HttpsFirst.upgrade("http://neverssl.example/y"))
    }
}
