package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Brief M-7 / P-7: release builds log warnings and errors only and never print sensitive values. */
class LogRedactorTest {
    private val release = LogRedactor(releaseBuild = true)
    private val debug = LogRedactor(releaseBuild = false)
    private val url = "https://bank.example/account?id=42"

    @Test
    fun releaseDropsDebugAndInfoLines() {
        assertNull(release.format(LogLevel.Debug, "page started", emptyMap(), null))
        assertNull(release.format(LogLevel.Info, "page finished", mapOf("url" to url), null))
    }

    @Test
    fun releaseDropsAUrlPassedAsASensitiveField() {
        val sensitive = mapOf("url" to url, "title" to "My bank")

        val line = release.format(LogLevel.Warn, "Renderer gone; recovering", sensitive, null)

        assertEquals("Renderer gone; recovering url=<redacted> title=<redacted>", line)
        assertFalse(line.orEmpty().contains("bank.example"))
        assertFalse(line.orEmpty().contains("My bank"))
    }

    @Test
    fun releasePrintsOnlyTheExceptionClass() {
        val error = IllegalStateException("failed to load $url")

        val line = release.format(LogLevel.Error, "load failed", emptyMap(), error).orEmpty()

        assertEquals("load failed (java.lang.IllegalStateException)", line)
        assertFalse(line.contains(url))
    }

    @Test
    fun debugPrintsEverything() {
        val line = debug.format(LogLevel.Debug, "page started", mapOf("url" to url), IllegalStateException("boom"))
            .orEmpty()

        assertTrue(line.startsWith("page started url=$url\njava.lang.IllegalStateException: boom"))
    }

    @Test
    fun linesWithoutFieldsAreUnchanged() {
        assertEquals("WebView missing", release.format(LogLevel.Error, "WebView missing", emptyMap(), null))
        assertEquals("tick", debug.format(LogLevel.Info, "tick", emptyMap(), null))
    }
}
