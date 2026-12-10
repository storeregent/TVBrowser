package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Part B: classification never bypasses the address-field scheme restrictions. */
class SearchInputPolicyTest {
    private val policy = SearchInputPolicy(UrlPolicy(allowChromeTestUrls = false))

    @Test
    fun classifiesAtLeastThirtyInputs() {
        val cases = listOf(
            "weather lahore" to SearchInput.Search("weather lahore"),
            "what is 2.5" to SearchInput.Search("what is 2.5"),
            "foo.bar baz" to SearchInput.Search("foo.bar baz"),
            "cat" to SearchInput.Search("cat"),
            "  cat  " to SearchInput.Search("cat"),
            "2.5" to SearchInput.Search("2.5"),
            "one two three" to SearchInput.Search("one two three"),
            "☀️" to SearchInput.Search("☀️"),
            "😀 weather" to SearchInput.Search("😀 weather"),
            "x".repeat(2_000) to SearchInput.Search("x".repeat(2_000)),
            "example.com" to SearchInput.Address("https://example.com"),
            "example.com/a" to SearchInput.Address("https://example.com/a"),
            "EXAMPLE.COM?q=1" to SearchInput.Address("https://example.com?q=1"),
            "example.com:443/a" to SearchInput.Address("https://example.com:443/a"),
            "localhost" to SearchInput.Address("https://localhost"),
            "localhost:8080" to SearchInput.Address("https://localhost:8080"),
            "localhost:8080/a" to SearchInput.Address("https://localhost:8080/a"),
            "192.168.1.1:8080" to SearchInput.Address("https://192.168.1.1:8080"),
            "10.0.2.2" to SearchInput.Address("https://10.0.2.2"),
            "[::1]" to SearchInput.Address("https://[::1]"),
            "http://[::1]:8080" to SearchInput.Address("http://[::1]:8080"),
            "bücher.de" to SearchInput.Address("https://xn--bcher-kva.de"),
            "http://example.com" to SearchInput.Address("http://example.com"),
            "HTTPS://EXAMPLE.COM" to SearchInput.Address("https://example.com"),
            "https://example.com/a?q=1" to SearchInput.Address("https://example.com/a?q=1"),
            "" to SearchInput.Refused(RefusalReason.Empty),
            "  " to SearchInput.Refused(RefusalReason.Empty),
            "javascript:alert(1)" to SearchInput.Refused(RefusalReason.UnsupportedScheme),
            "file:///sdcard" to SearchInput.Refused(RefusalReason.UnsupportedScheme),
            "intent://scan/#Intent;end" to SearchInput.Refused(RefusalReason.UnsupportedScheme),
            "data:text/html,hello" to SearchInput.Refused(RefusalReason.UnsupportedScheme),
            "chrome://crash" to SearchInput.Refused(RefusalReason.UnsupportedScheme),
            "https://" to SearchInput.Refused(RefusalReason.Malformed),
            "example.com:99999" to SearchInput.Refused(RefusalReason.Malformed),
            "foo\tbar" to SearchInput.Refused(RefusalReason.Malformed),
            "x".repeat(8_193) to SearchInput.Refused(RefusalReason.Malformed),
        )
        assertTrue(cases.size >= 30)
        cases.forEach { (input, expected) -> assertEquals("input=$input", expected, policy.evaluate(input)) }
    }

    @Test
    fun debugChromePolicyIsStillExplicitlyControlled() {
        val debug = SearchInputPolicy(UrlPolicy(allowChromeTestUrls = true))
        assertEquals(SearchInput.Address("chrome://crash"), debug.evaluate("chrome://crash"))
    }
}
