package dev.tvbrowse.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildVersionTest {
    @Test
    fun appendsTheShortShaAsBuildMetadata() {
        assertEquals(
            "0.1.0-w1.1+3e1fed3",
            BuildVersion.versionName("0.1.0-w1.1", "3e1fed3c0ffee0123456789abcdef0123456789a"),
        )
    }

    @Test
    fun keepsTheUnknownMarkerReadable() {
        assertEquals("0.1.0-w1.1+unknown", BuildVersion.versionName("0.1.0-w1.1", GitHead.UNKNOWN))
    }
}
