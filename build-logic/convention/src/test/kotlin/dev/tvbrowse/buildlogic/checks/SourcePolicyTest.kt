package dev.tvbrowse.buildlogic.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourcePolicyTest {
    private fun keys(vararg files: SourceFile) = SourcePolicy.scan(files.toList()).map { it.key }.toSet()

    @Test
    fun pageScriptIsTheOnlyMainSourceJavascriptEvaluator() {
        val body = "view.evaluateJavascript(script, callback)\n"
        val leak = SourceFile("app/src/main/kotlin/a/Leak.kt", body)
        val owner = SourceFile("engine/webview/src/main/kotlin/dev/tvbrowse/browser/engine/webview/PageScript.kt", body)
        val debug = SourceFile("engine/webview/src/debug/kotlin/a/Probe.kt", body)
        val test = SourceFile("app/src/androidTest/kotlin/a/Probe.kt", body)
        assertEquals(setOf("evaluate-javascript-outside-page-script@${leak.path}"), keys(leak, owner, debug, test))
    }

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
        val text = "fun f() { runBlocking { }; GlobalScope }\n"
        val test = SourceFile("core/engine/src/test/kotlin/a/T.kt", text)
        val main = SourceFile("core/engine/src/main/kotlin/a/M.kt", text)
        assertTrue(keys(test).isEmpty())
        assertEquals(setOf("run-blocking@${main.path}", "global-scope@${main.path}"), keys(main))
    }

    @Test
    fun sleepsAreReportedInEverySourceSet() {
        val paths = listOf(
            "core/engine/src/main/kotlin/a/M.kt",
            "core/engine/src/test/kotlin/a/T.kt",
            "app/src/androidTest/kotlin/a/I.kt",
            "core/engine/src/testFixtures/kotlin/a/F.kt",
            "app/src/debug/kotlin/a/D.kt",
        )
        paths.forEach { path ->
            assertEquals(setOf("thread-sleep@$path"), keys(SourceFile(path, "Thread.sleep(1)\n")))
            assertEquals(setOf("thread-sleep@$path"), keys(SourceFile(path, "SystemClock.sleep(1)\n")))
        }
    }

    @Test
    fun intentExtrasAreReportedOnlyInMainSources() {
        val reads = listOf(
            "intent.getStringExtra(\"u\")",
            "intent.getIntExtra(\"n\", 0)",
            "intent.getBooleanExtra(\"b\", false)",
            "intent.getExtras()",
            "val e = intent.extras",
        )
        reads.forEach { read ->
            val main = SourceFile("app/src/main/kotlin/a/A.kt", "$read\n")
            val androidTest = SourceFile("app/src/androidTest/kotlin/a/A.kt", "$read\n")
            assertEquals(read, setOf("intent-extras-in-main@${main.path}"), keys(main, androidTest))
        }
    }

    @Test
    fun externalStorageIsReportedOnlyInMainSources() {
        val calls = listOf(
            "getExternalFilesDir(null)",
            "context.getExternalCacheDir()",
            "Environment.getExternalStorageDirectory()",
            "Environment.getExternalStoragePublicDirectory(x)",
            "val d = context.externalCacheDir",
            "val f = context.externalFilesDirs",
        )
        calls.forEach { call ->
            val main = SourceFile("core/ui/src/main/kotlin/a/S.kt", "$call\n")
            val test = SourceFile("core/ui/src/test/kotlin/a/S.kt", "$call\n")
            assertEquals(call, setOf("external-storage-in-main@${main.path}"), keys(main, test))
        }
    }

    @Test
    fun privateStorageIsAllowed() {
        val file = SourceFile("app/src/main/kotlin/a/P.kt", "val d = context.filesDir\nnoBackupFilesDir\n")
        assertTrue(keys(file).isEmpty())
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
    fun featureModulesCannotDependOnDataImplementation() {
        for (module in listOf("browser", "settings")) {
            val file = SourceFile("feature/$module/build.gradle.kts", "implementation(project(\":core:data\"))\n")
            assertEquals(setOf("feature-depends-on-core-data@${file.path}"), keys(file))
        }
        val app = SourceFile("app/build.gradle.kts", "implementation(project(\":core:data\"))\n")
        assertTrue(keys(app).isEmpty())
    }

    @Test
    fun coreDataCannotDependOnFeatureOrEngineImplementations() {
        val data = SourceFile(
            "core/data/build.gradle.kts",
            "implementation(project(\":feature:settings\"))\nimplementation(project(\":engine:webview\"))\n",
        )
        assertEquals(setOf("core-data-depends-on-implementation@${data.path}"), keys(data))
    }

    @Test
    fun androidLogIsAllowedOnlyInLoggingPackage() {
        val leak = SourceFile("app/src/main/kotlin/a/L.kt", "import android.util.Log\n")
        val logger = SourceFile("core/ui/src/main/kotlin/a/logging/LogcatLogger.kt", "import android.util.Log\n")
        assertEquals(setOf("android-log-outside-logger@${leak.path}"), keys(leak, logger))
    }

    @Test
    fun featureChromeMustUseSharedTokensInsteadOfLiterals() {
        val path = "feature/browser/src/main/kotlin/a/Chrome.kt"
        val file = SourceFile(
            path,
            "val x = 24.dp\nval text = 16.sp\nval c = Color(0xFF000000)\nval a = tween(180)\n",
        )
        assertEquals(setOf("feature-ui-literals@$path"), keys(file))
        val shared = SourceFile("core/ui/src/main/kotlin/a/Tokens.kt", "val x = 24.dp\n")
        val test = SourceFile("feature/browser/src/test/kotlin/a/Test.kt", "val x = 24.dp\n")
        assertTrue(keys(shared, test).isEmpty())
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
