package dev.tvbrowse.buildlogic.checks

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Application meta-data that every merged manifest must carry, for example the FD-6 WebView metrics opt-out
 * (`android.webkit.WebView.MetricsOptOut = true`, TECH_SPEC §5.1). Entries are `name=value`.
 */
object ManifestRequirements {
    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    fun parseRequired(text: String): Set<String> = text.lineSequence()
        .map { it.substringBefore('#').trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    /** The `name=value` pairs of the `meta-data` elements directly under `<application>`. */
    fun applicationMetaData(manifest: File): Set<String> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val document = factory.newDocumentBuilder().parse(manifest)
        val applications = document.getElementsByTagName("application")
        val entries = mutableSetOf<String>()
        for (index in 0 until applications.length) {
            val children = applications.item(index).childNodes
            for (child in 0 until children.length) {
                val node = children.item(child)
                if (node is Element && node.tagName == "meta-data") {
                    entries += node.getAttributeNS(ANDROID_NS, "name") + "=" + node.getAttributeNS(ANDROID_NS, "value")
                }
            }
        }
        return entries
    }

    /** Required entries that the manifest does not carry with the required value (sorted). */
    fun missing(metaData: Set<String>, required: Set<String>): List<String> = (required - metaData).sorted()
}
