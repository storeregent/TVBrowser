package dev.tvbrowse.buildlogic.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourcePolicyTest {
    private fun keys(vararg files: SourceFile) = SourcePolicy.scan(files.toList()).map { it.key }.toSet()

    @Test
    fun webkitImportOutsideEngineWebViewIsReported() {
        val file = SourceFile("feature/browser/src/test/kotlin/a/Leak.kt", "import android.webkit.WebView\n")
        assertEquals(setOf("webkit-outside-engine-webview@${file.path}"), keys(file))
    }

    @Test
    fun webkitImportInsideEngineWebViewIsAllowed() {
        val file = SourceFile("engine/webview/src/main/kotlin/a/Ok.kt", "import androidx.webkit.WebViewFeature\n")
        assertTrue(keys(file).isEmpty())
    }

    @Test
    fun productionOnlyRulesIgnoreTestSources() {
        val text = "fun f() { runBlocking { }; Thread.sleep(1); GlobalScope }\n"
        val test = SourceFile("core/engine/src/test/kotlin/a/T.kt", text)
        val main = SourceFile("core/engine/src/main/kotlin/a/M.kt", text)
        assertTrue(keys(test).isEmpty())
        assertEquals(
            setOf("run-blocking@${main.path}", "thread-sleep@${main.path}", "global-scope@${main.path}"),
            keys(main),
        )
    }

    @Test
    fun fullCommentLinesAreIgnored() {
        val file = SourceFile("feature/browser/src/main/kotlin/a/C.kt", "// no KEYCODE_BACK here\n * runBlocking\n")
        assertTrue(keys(file).isEmpty())
    }

    @Test
    fun literalVersionsInBuildScriptsAreReported() {
        val file = SourceFile(
            "app/build.gradle.kts",
            "dependencies { implementation(\"a.b:c:1.2.3\") }\nplugins { id(\"x\") version \"1.0\" }\n",
        )
        val violations = SourcePolicy.scan(listOf(file))
        assertEquals(listOf(1, 2), violations.map { it.line })
        assertTrue(violations.all { it.ruleId == "literal-dependency-version" })
    }

    @Test
    fun catalogAccessorsAndTaskPathsAreNotVersions() {
        val file = SourceFile(
            "build.gradle.kts",
            "implementation(libs.androidx.core.ktx)\ndependsOn(\":app:assembleGmsDebug\")\nversionCode = 1\n",
        )
        assertTrue(keys(file).isEmpty())
    }

    @Test
    fun featureModuleMustNotDependOnEngineWebView() {
        val file = SourceFile("feature/browser/build.gradle.kts", "implementation(project(\":engine:webview\"))\n")
        assertEquals(setOf("feature-depends-on-engine-webview@${file.path}"), keys(file))
    }

    @Test
    fun androidLogIsAllowedOnlyInLoggingPackage() {
        val leak = SourceFile("app/src/main/kotlin/a/L.kt", "import android.util.Log\n")
        val logger = SourceFile("core/ui/src/main/kotlin/a/logging/LogcatLogger.kt", "import android.util.Log\n")
        assertEquals(setOf("android-log-outside-logger@${leak.path}"), keys(leak, logger))
    }

    @Test
    fun failFirstOutcomeDetectsMissingAndUnexpectedHits() {
        val outcome = FailFirstOutcome.compare(expected = setOf("a", "b"), actual = setOf("b", "c"))
        assertEquals(setOf("a"), outcome.missing)
        assertEquals(setOf("c"), outcome.unexpected)
        assertTrue(!outcome.isProven)
        assertTrue(FailFirstOutcome.compare(setOf("a"), setOf("a")).isProven)
    }
}
