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
    fun ciRunNumberMakesAnIncreasingInstallableVersionCode() {
        assertEquals(1, BuildVersion.versionCode(null))
        assertEquals(BuildVersion.VERSION_CODE_OFFSET + 1, BuildVersion.versionCode("1"))
        assertEquals(BuildVersion.VERSION_CODE_OFFSET + 42, BuildVersion.versionCode("42"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidCiRunNumberFailsClosed() {
        BuildVersion.versionCode("not-a-run")
    }

    @Test
    fun keepsTheUnknownMarkerReadable() {
        assertEquals("0.1.0-w1.1+unknown", BuildVersion.versionName("0.1.0-w1.1", GitHead.UNKNOWN))
    }
}
