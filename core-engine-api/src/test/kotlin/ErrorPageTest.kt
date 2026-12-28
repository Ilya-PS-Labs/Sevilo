// (c) 2026 Ilya-PS Labs. See LICENSE.
import com.ilyapslabs.nexoweb.engine.api.ErrorPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ErrorPageTest {
    @Test fun explainsSslError() {
        assertEquals("الاتصال غير آمن", ErrorPage.explain("net::ERR_SSL_UNRECOGNIZED_NAME_ALERT").first)
    }

    @Test fun escapesAndRejectsUnsafeLinks() {
        val html = ErrorPage.html("https://a/<script>", "x", "h", "a", "javascript:alert(1)", "go")
        assertFalse(html.contains("<script>"))
        assertFalse(html.contains("javascript:"))
    }
}
