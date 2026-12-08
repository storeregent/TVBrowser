package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class WebViewNetworkFailureTest {
    @Test
    fun mappedAndUnknownMainFrameCodesUseBrowserErrorPanels() {
        assertEquals(NetworkFailure.Dns, WebViewNetworkFailure.classify(WebViewNetworkFailure.HOST_LOOKUP, true))
        assertEquals(NetworkFailure.Timeout, WebViewNetworkFailure.classify(WebViewNetworkFailure.TIMEOUT, true))
        assertEquals(NetworkFailure.Connection, WebViewNetworkFailure.classify(WebViewNetworkFailure.CONNECT, true))
        assertEquals(NetworkFailure.Connection, WebViewNetworkFailure.classify(WebViewNetworkFailure.IO, true))
        assertEquals(NetworkFailure.NoConnection, WebViewNetworkFailure.classify(WebViewNetworkFailure.CONNECT, false))
        assertEquals(NetworkFailure.Connection, WebViewNetworkFailure.classify(-9999, true))
        assertEquals(NetworkFailure.Connection, WebViewNetworkFailure.classify(-9999, false))
    }
}
