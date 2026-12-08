package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Untrusted intent URI metadata never reaches the external ACTION_VIEW intent. */
class ExternalNavigationPolicyTest {
    @Test
    fun stripsIntentMetadataAndKeepsOnlyTheDataUrl() {
        val inputs = listOf(
            "intent://scan/#Intent;scheme=zxing;end",
            "intent://scan/#Intent;scheme=zxing;package=evil.example;component=evil/.Activity;end",
            "intent://scan/#Intent;scheme=zxing;S.browser_fallback_url=javascript%3Aalert(1);end",
            "intent://scan/#Intent;scheme=zxing;SEL;scheme=javascript;component=evil/.Activity;end",
        )
        inputs.forEach { assertEquals("zxing://scan/", ExternalNavigationPolicy.sanitizedTarget(it)) }
        assertEquals(
            "market://details?id=example",
            ExternalNavigationPolicy.sanitizedTarget("market://details?id=example"),
        )
        assertEquals("tel:12345", ExternalNavigationPolicy.sanitizedTarget("tel:12345"))
    }

    @Test
    fun malformedAndDangerousTargetsFailClosed() {
        val inputs = listOf(
            "", "not a uri", "javascript:alert(1)", "file:///etc/passwd", "content://host/file",
            "intent://scan/#Intent;scheme=javascript;end", "intent://scan/#Intent;scheme=zxing",
            "intent://scan/#Intent;scheme=zxing;scheme=market;end", "intent://scan/#Intent;end",
            "intent://scan/#Intent;scheme=zxing;end;more", "market://bad%zz", "market://a\nheader",
        )
        inputs.forEach { assertNull(it, ExternalNavigationPolicy.sanitizedTarget(it)) }
    }
}
