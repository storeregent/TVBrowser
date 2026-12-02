package dev.tvbrowse.w0harness.util
import org.junit.Assert.*
import org.junit.Test
import dev.tvbrowse.w0harness.util.FullscreenMediaKeys.Action.*

class FullscreenMediaLabelTest {
    @Test fun measuredNotRequestedSeek() {
        assertEquals("+10 s",FullscreenMediaLabel.text(FORWARD,true,true,1.0,11.0,null))
        assertEquals("-10 s",FullscreenMediaLabel.text(REWIND,true,true,11.0,1.0,null))
        assertEquals("+3 s",FullscreenMediaLabel.text(FORWARD,true,true,22.0,25.0,null))
        assertEquals("-2 s",FullscreenMediaLabel.text(FORWARD,true,true,4.0,2.0,null))
        assertEquals("Seek did not move",FullscreenMediaLabel.text(REWIND,true,true,0.0,0.0,null))
    }
    @Test fun pausedAndFoundAreMeasured() {
        assertEquals("Paused",FullscreenMediaLabel.text(PLAY,true,true,null,null,null))
        assertEquals("Playing",FullscreenMediaLabel.text(PAUSE,true,false,null,null,null))
        assertEquals("No video in page",FullscreenMediaLabel.text(TOGGLE,false,null,null,null,null))
    }
    @Test fun noResultIsNamed() {
        for(error in listOf("controller_closed","js_timeout","js_result_unavailable"))
            assertEquals("No JS result: $error",FullscreenMediaLabel.text(TOGGLE,null,null,null,null,error))
        assertEquals("No JS result: missing_time",FullscreenMediaLabel.text(FORWARD,true,true,null,1.0,null))
        assertEquals("No JS result: missing_paused",FullscreenMediaLabel.text(TOGGLE,true,null,null,null,null))
    }
}
