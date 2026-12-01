package dev.tvbrowse.w0harness.util

import org.junit.Assert.*
import org.junit.Test
import dev.tvbrowse.w0harness.util.FullscreenMediaKeys.Action.*

class FullscreenMediaKeysTest {
    @Test fun okAndPlayPauseToggle() { for (key in listOf(23,66,160,85)) assertEquals(TOGGLE, FullscreenMediaKeys.action(key)) }
    @Test fun dedicatedPlayPause() { assertEquals(PLAY,FullscreenMediaKeys.action(126)); assertEquals(PAUSE,FullscreenMediaKeys.action(127)) }
    @Test fun seekPairs() { for (key in listOf(21,89)) assertEquals(REWIND,FullscreenMediaKeys.action(key)); for (key in listOf(22,90)) assertEquals(FORWARD,FullscreenMediaKeys.action(key)) }
    @Test fun backMenuAndVerticalStayNative() { for (key in listOf(4,82,19,20,183)) assertNull(FullscreenMediaKeys.action(key)) }
}
