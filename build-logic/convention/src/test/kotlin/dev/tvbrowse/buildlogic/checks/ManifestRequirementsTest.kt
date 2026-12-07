package dev.tvbrowse.buildlogic.checks

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ManifestRequirementsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val required = ManifestRequirements.parseRequired(
        "# FD-6\nandroid.webkit.WebView.MetricsOptOut=true  # both flavors\n",
    )

    private fun manifest(applicationBody: String) = temp.newFile("AndroidManifest.xml").apply {
        writeText(
            """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="x">
                <application>$applicationBody</application>
            </manifest>
            """.trimIndent(),
        )
    }

    private fun metaData(value: String) =
        """<meta-data android:name="android.webkit.WebView.MetricsOptOut" android:value="$value" />"""

    @Test
    fun aManifestWithTheOptOutPasses() {
        val file = manifest(metaData("true"))

        val metaData = ManifestRequirements.applicationMetaData(file)

        assertEquals(emptyList<String>(), ManifestRequirements.missing(metaData, required))
    }

    @Test
    fun aWrongValueIsReportedAsMissing() {
        val file = manifest(metaData("false"))

        assertEquals(
            listOf("android.webkit.WebView.MetricsOptOut=true"),
            ManifestRequirements.missing(ManifestRequirements.applicationMetaData(file), required),
        )
    }

    @Test
    fun metaDataInsideAComponentDoesNotCount() {
        val file = manifest("""<activity android:name="A">${metaData("true")}</activity>""")

        assertEquals(emptySet<String>(), ManifestRequirements.applicationMetaData(file))
    }
}
