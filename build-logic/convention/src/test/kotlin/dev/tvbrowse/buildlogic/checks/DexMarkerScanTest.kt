package dev.tvbrowse.buildlogic.checks

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DexMarkerScanTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun apk(vararg entries: Pair<String, String>): File {
        val file = temp.newFile("test.apk")
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.US_ASCII))
                zip.closeEntry()
            }
        }
        return file
    }

    @Test
    fun findsPrefixInAnyDexFile() {
        val file = apk(
            "classes.dex" to "dex\nLandroidx/core/A;",
            "classes2.dex" to "dex\nLdev/tvbrowse/browser/debug/DebugOnlyMarker;",
        )
        val prefixes = listOf("Ldev/tvbrowse/browser/debug/", "Ldev/tvbrowse/browser/core/engine/testing/")
        assertEquals(setOf("Ldev/tvbrowse/browser/debug/"), DexMarkerScan.prefixesFoundIn(file, prefixes))
    }

    @Test
    fun ignoresNonDexEntries() {
        val file = apk("assets/notes.txt" to "Ldev/tvbrowse/browser/debug/", "classes.dex" to "dex")
        assertEquals(emptySet<String>(), DexMarkerScan.prefixesFoundIn(file, listOf("Ldev/tvbrowse/browser/debug/")))
    }
}
