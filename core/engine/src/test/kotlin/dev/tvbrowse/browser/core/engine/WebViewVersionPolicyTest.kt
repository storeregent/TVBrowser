package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

/** NFR-12: one test per branch of the ok / missing / too-old decision. */
class WebViewVersionPolicyTest {
    @Test
    fun noPackageIsMissing() {
        assertEquals(WebViewStatus.Missing, WebViewVersionPolicy.decide(null))
    }

    @Test
    fun aCurrentWebViewIsSupported() {
        assertEquals(WebViewStatus.Supported("158.0.7204.180"), WebViewVersionPolicy.decide("158.0.7204.180"))
    }

    @Test
    fun theMinimumVersionItselfIsSupported() {
        val name = "${WebViewVersionPolicy.MIN_MAJOR_VERSION}.0.7204.181"

        assertEquals(WebViewStatus.Supported(name), WebViewVersionPolicy.decide(name))
    }

    @Test
    fun oneMajorBelowTheMinimumIsTooOld() {
        val major = WebViewVersionPolicy.MIN_MAJOR_VERSION - 1

        assertEquals(WebViewStatus.TooOld("$major.0.1", major), WebViewVersionPolicy.decide("$major.0.1"))
    }

    @Test
    fun anOldEmulatorWebViewIsTooOld() {
        assertEquals(WebViewStatus.TooOld("58.0.3029.125", 58), WebViewVersionPolicy.decide("58.0.3029.125"))
    }

    @Test
    fun aNameWithoutALeadingNumberIsAccepted() {
        assertEquals(WebViewStatus.Supported("dev-build"), WebViewVersionPolicy.decide("dev-build"))
        assertEquals(WebViewStatus.Supported(""), WebViewVersionPolicy.decide(""))
    }

    @Test
    fun theMinimumIsTheLastReleaseForApi26To28() {
        assertEquals(138, WebViewVersionPolicy.MIN_MAJOR_VERSION)
    }
}
