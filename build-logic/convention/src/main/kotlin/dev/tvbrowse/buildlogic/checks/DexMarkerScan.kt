package dev.tvbrowse.buildlogic.checks

import java.io.File
import java.util.zip.ZipFile

/**
 * Finds class-descriptor prefixes (for example `Ldev/tvbrowse/browser/debug/`) in the dex files of an APK.
 * Dex string tables store descriptors as MUTF-8, which is plain ASCII for these names.
 */
object DexMarkerScan {
    fun prefixesFoundIn(apk: File, prefixes: Collection<String>): Set<String> {
        val found = mutableSetOf<String>()
        ZipFile(apk).use { zip ->
            zip.entries().asSequence()
                .filter { it.name.startsWith("classes") && it.name.endsWith(".dex") }
                .forEach { entry ->
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    prefixes.filterTo(found) { prefix -> bytes.contains(prefix.toByteArray(Charsets.US_ASCII)) }
                }
        }
        return found
    }

    internal fun ByteArray.contains(needle: ByteArray): Boolean {
        if (needle.isEmpty() || needle.size > size) return needle.isEmpty()
        val first = needle[0]
        return (0..size - needle.size).any { start ->
            this[start] == first && needle.indices.all { offset -> this[start + offset] == needle[offset] }
        }
    }
}
