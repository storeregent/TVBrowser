package dev.tvbrowse.buildlogic.checks

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * NFR-10: everything a merged manifest requests or declares must be on the allow-list.
 *
 * Entries: `android.permission.X` for `uses-permission` / `uses-permission-sdk-23`,
 * `feature:X` for `uses-feature`, and `declares:X` for a `permission` the app defines.
 */
object PermissionAllowlist {
    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    private const val FEATURE_PREFIX = "feature:"
    private const val DECLARES_PREFIX = "declares:"

    fun parseAllowlist(text: String): Set<String> = text.lineSequence()
        .map { it.substringBefore('#').trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    fun entriesOf(manifest: File): Set<String> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val document = factory.newDocumentBuilder().parse(manifest)
        val entries = mutableSetOf<String>()
        fun collect(tag: String, prefix: String) {
            val nodes = document.getElementsByTagName(tag)
            for (index in 0 until nodes.length) {
                val name = (nodes.item(index) as Element).getAttributeNS(ANDROID_NS, "name")
                entries += prefix + name
            }
        }
        collect("uses-permission", "")
        collect("uses-permission-sdk-23", "")
        collect("uses-feature", FEATURE_PREFIX)
        collect("permission", DECLARES_PREFIX)
        return entries
    }

    /** Entries in the manifest that are not on the allow-list (sorted). */
    fun extras(manifestEntries: Set<String>, allowlist: Set<String>): List<String> =
        (manifestEntries - allowlist).sorted()
}
