package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-56 is an exact host rule, not a substring rule. */
class SignInPolicyTest {
    @Test
    fun exactAccountsHostIsBlockedForWebNavigations() {
        val blocked = listOf(
            "https://accounts.google.com/",
            "http://accounts.google.com",
            "https://ACCOUNTS.GOOGLE.COM/login",
            "https://accounts.google.com:443/path",
            "https://accounts.google.com./",
            "https://user@accounts.google.com/",
            "https://accounts.google.com?continue=x",
            "https://accounts.google.com/#fragment",
        )
        blocked.forEach { assertTrue(it, SignInPolicy.isBlockedUrl(it)) }
    }

    @Test
    fun lookalikesOtherSchemesAndInvalidInputsDoNotMatch() {
        val allowed = listOf(
            "https://accounts.google.com.evil.example/",
            "https://notaccounts.google.com/",
            "https://sub.accounts.google.com/",
            "https://google.com/accounts.google.com",
            "https://evil.example/?next=accounts.google.com",
            "https://accounts-google.com/",
            "https://accounts.google.co/",
            "https://accounts.google.com@evil.example/",
            "javascript:accounts.google.com",
            "file://accounts.google.com/path",
            "not a url",
            "",
            "https:///accounts.google.com",
        )
        allowed.forEach { assertFalse(it, SignInPolicy.isBlockedUrl(it)) }
    }
}
