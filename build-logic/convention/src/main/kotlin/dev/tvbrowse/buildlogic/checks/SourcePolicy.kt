package dev.tvbrowse.buildlogic.checks

/** One file to scan. [path] is relative to the scan root and always uses '/'. */
class SourceFile(val path: String, val text: String)

/** A rule hit. [key] (`ruleId@path`) is what the fail-first proof compares. */
class Violation(val ruleId: String, val path: String, val line: Int, val excerpt: String) {
    val key: String get() = "$ruleId@$path"

    override fun toString(): String = "$path:$line [$ruleId] $excerpt"
}

/** A line-based source rule. [appliesTo] receives the relative path of the file. */
class SourceRule(
    val id: String,
    val description: String,
    private val pattern: Regex,
    private val appliesTo: (String) -> Boolean,
) {
    fun scan(file: SourceFile): List<Violation> {
        if (!appliesTo(file.path)) return emptyList()
        return file.text.lineSequence()
            .mapIndexedNotNull { index, line ->
                val trimmed = line.trim()
                if (!trimmed.isCommentLine() && pattern.containsMatchIn(line)) {
                    Violation(id, file.path, index + 1, trimmed)
                } else {
                    null
                }
            }
            .toList()
    }

    private fun String.isCommentLine(): Boolean = startsWith("//") || startsWith("*") || startsWith("/*")
}

/**
 * TECH_SPEC §3.3 rule 1 (webkit only in `:engine:webview`), rule 2 (`:feature:*` never depends on
 * `:engine:webview`) and the P-9 list. Full comment lines are ignored so that KDoc can name a rule.
 */
object SourcePolicy {
    private val sourceExtensions = listOf(".kt", ".java")
    private val testSourceSets = listOf("/src/test/", "/src/androidTest/", "/src/testFixtures/")

    private fun isSource(path: String) = sourceExtensions.any { path.endsWith(it) }

    private fun isProductionSource(path: String) = isSource(path) && testSourceSets.none { it in path }

    private fun isMainSource(path: String) = isSource(path) && "/src/main/" in path

    private fun isBuildScript(path: String) = path.endsWith(".gradle.kts")

    private fun inEngineWebView(path: String) = path.startsWith("engine/webview/")

    val rules: List<SourceRule> = listOf(
        SourceRule(
            id = "webkit-outside-engine-webview",
            description = "android.webkit / androidx.webkit are used only in :engine:webview (§3.3 rule 1)",
            pattern = Regex("""\b(android|androidx)\.webkit\."""),
            appliesTo = { isSource(it) && !inEngineWebView(it) },
        ),
        SourceRule(
            id = "webkit-dependency-outside-engine-webview",
            description = "Only :engine:webview depends on androidx.webkit (§3.3 rule 1)",
            pattern = Regex("""libs\.androidx\.webkit|androidx\.webkit:webkit"""),
            appliesTo = { isBuildScript(it) && !inEngineWebView(it) },
        ),
        SourceRule(
            id = "feature-depends-on-engine-webview",
            description = ":feature:* never depends on :engine:webview (§3.3 rule 2)",
            pattern = Regex(""":engine:webview"""),
            appliesTo = { isBuildScript(it) && it.startsWith("feature/") },
        ),
        SourceRule(
            id = "feature-depends-on-core-data",
            description = ":feature:* reaches persistence only through :core:engine (§3.3 rule 2)",
            pattern = Regex(""":core:data"""),
            appliesTo = { isBuildScript(it) && it.startsWith("feature/") },
        ),
        SourceRule(
            id = "core-data-depends-on-implementation",
            description = ":core:data never depends on feature or engine implementation modules (§3.3 rule 2)",
            pattern = Regex(""":(?:feature|engine):[a-zA-Z0-9_-]+"""),
            appliesTo = { isBuildScript(it) && it.startsWith("core/data/") },
        ),
        SourceRule(
            id = "evaluate-javascript-outside-page-script",
            description = "Only PageScript evaluates page scripts in main source sets (L-18)",
            pattern = Regex("""\bevaluateJavascript\s*\("""),
            appliesTo = {
                isMainSource(it) &&
                    it != "engine/webview/src/main/kotlin/dev/tvbrowse/browser/engine/webview/PageScript.kt"
            },
        ),
        SourceRule(
            id = "add-javascript-interface",
            description = "No addJavascriptInterface (P-9, §5)",
            pattern = Regex("""\baddJavascriptInterface\b"""),
            appliesTo = ::isSource,
        ),
        SourceRule(
            id = "keycode-back",
            description = "No KEYCODE_BACK handling; Back goes through OnBackPressedDispatcher (FD-7)",
            pattern = Regex("""\bKEYCODE_BACK\b"""),
            appliesTo = ::isSource,
        ),
        SourceRule(
            id = "on-back-pressed-override",
            description = "No onBackPressed override (FD-7)",
            pattern = Regex("""override\s+fun\s+onBackPressed\s*\(|\bvoid\s+onBackPressed\s*\("""),
            appliesTo = ::isSource,
        ),
        SourceRule(
            id = "global-scope",
            description = "No GlobalScope in production code (P-9)",
            pattern = Regex("""\bGlobalScope\b"""),
            appliesTo = ::isProductionSource,
        ),
        SourceRule(
            id = "run-blocking",
            description = "No runBlocking in production code (P-9)",
            pattern = Regex("""\brunBlocking\b"""),
            appliesTo = ::isProductionSource,
        ),
        SourceRule(
            id = "thread-sleep",
            description = "No Thread.sleep / SystemClock.sleep in any source set, tests included (P-9, W1.2 M-6)",
            pattern = Regex("""\b(Thread|SystemClock)\.sleep\s*\("""),
            appliesTo = ::isSource,
        ),
        SourceRule(
            id = "intent-extras-in-main",
            description = "No intent extras in main sources: the exported launcher reads none (W1.2 M-1, CR-01)",
            pattern = Regex("""\b(getStringExtra|getIntExtra|getBooleanExtra|getExtras)\b|\bintent\.extras\b"""),
            appliesTo = ::isMainSource,
        ),
        SourceRule(
            id = "external-storage-in-main",
            description = "App-private storage only: no external storage in main sources (W1.2 M-8)",
            pattern = Regex(
                """\b(getExternalFilesDirs?|getExternalCacheDirs?|getExternalStorageDirectory|""" +
                    """getExternalStoragePublicDirectory|externalFilesDirs?|externalCacheDirs?)\b""",
            ),
            appliesTo = ::isMainSource,
        ),
        SourceRule(
            id = "hidden-api-reflection",
            description = "No reflection on hidden APIs in production code (§3.3 rule 6)",
            pattern = Regex(
                """\b(getDeclaredMethod|getDeclaredField|getMethod|setAccessible)\s*\(|\bisAccessible\s*=\s*true""",
            ),
            appliesTo = ::isProductionSource,
        ),
        SourceRule(
            id = "webview-timers-outside-owner",
            description = "pauseTimers / resumeTimers only in WebViewProcessOwner (§3.4)",
            pattern = Regex("""\b(pauseTimers|resumeTimers)\s*\("""),
            appliesTo = { isSource(it) && !it.endsWith("/WebViewProcessOwner.kt") },
        ),
        SourceRule(
            id = "android-log-outside-logger",
            description = "android.util.Log only in the logger implementation under a 'logging' package (§5.4)",
            pattern = Regex("""\bandroid\.util\.Log\b"""),
            appliesTo = { isProductionSource(it) && "/logging/" !in it },
        ),
        SourceRule(
            id = "feature-ui-literals",
            description = "Browser feature chrome uses the shared :core:ui colour, size and motion tokens (W1.3)",
            pattern = Regex(
                """\b\d+(?:\.\d+)?\.(?:dp|sp|milliseconds)\b|\bColor\s*\(\s*0x|""" +
                    """\bColor\.(?:Black|White|Red|Blue|Green|Yellow|Gray|DarkGray|LightGray)\b|""" +
                    """\b(?:tween|delay)\s*\(\s*\d+|\bdurationMillis\s*=\s*\d+""",
            ),
            appliesTo = { isMainSource(it) && it.startsWith("feature/") },
        ),
        SourceRule(
            id = "literal-dependency-version",
            description = "No literal dependency or plugin versions in build scripts (ES-7.1)",
            pattern = Regex(
                """"[\w.\-]+:[\w.\-]+:\d[^"]*"|\bversion\s*\(?\s*"\d|\bversion\s*=\s*"\d""",
            ),
            appliesTo = ::isBuildScript,
        ),
    )

    fun scan(files: Iterable<SourceFile>): List<Violation> =
        files.flatMap { file -> rules.flatMap { rule -> rule.scan(file) } }
            .sortedWith(compareBy({ it.path }, { it.line }, { it.ruleId }))
}
