package dev.tvbrowse.buildlogic.checks

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PermissionAllowlistTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val manifest = """
        <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="x">
            <uses-permission android:name="android.permission.INTERNET" />
            <uses-permission-sdk-23 android:name="android.permission.CAMERA" />
            <uses-feature android:name="android.hardware.touchscreen" android:required="false" />
            <permission android:name="x.OWN" android:protectionLevel="signature" />
        </manifest>
    """.trimIndent()

    @Test
    fun readsPermissionsFeaturesAndDeclarations() {
        val file = temp.newFile("AndroidManifest.xml").apply { writeText(manifest) }
        assertEquals(
            setOf(
                "android.permission.INTERNET",
                "android.permission.CAMERA",
                "feature:android.hardware.touchscreen",
                "declares:x.OWN",
            ),
            PermissionAllowlist.entriesOf(file),
        )
    }

    @Test
    fun reportsEntriesThatAreNotAllowListed() {
        val file = temp.newFile("AndroidManifest.xml").apply { writeText(manifest) }
        val allowlist = PermissionAllowlist.parseAllowlist(
            "# comment\nandroid.permission.INTERNET\nfeature:android.hardware.touchscreen  # TV\n",
        )
        assertEquals(
            listOf("android.permission.CAMERA", "declares:x.OWN"),
            PermissionAllowlist.extras(PermissionAllowlist.entriesOf(file), allowlist),
        )
    }
}
