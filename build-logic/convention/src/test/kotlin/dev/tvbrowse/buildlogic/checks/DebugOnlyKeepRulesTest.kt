package dev.tvbrowse.buildlogic.checks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DebugOnlyKeepRulesTest {
    @Test
    fun aDescriptorPrefixBecomesAPackageKeepRule() {
        assertEquals(
            listOf("-keep class dev.tvbrowse.browser.debug.** { *; }"),
            DebugOnlyKeepRules.rulesFor(listOf("Ldev/tvbrowse/browser/debug/")),
        )
    }

    @Test
    fun everyDebugOnlyPrefixHasExactlyOneRule() {
        val rules = DebugOnlyKeepRules.rulesFor(DEBUG_ONLY_PREFIXES)

        assertEquals(DEBUG_ONLY_PREFIXES.size, rules.size)
        assertEquals(
            listOf(
                "-keep class dev.tvbrowse.browser.debug.** { *; }",
                "-keep class dev.tvbrowse.browser.core.engine.testing.** { *; }",
                "-keep class dev.tvbrowse.browser.feature.browser.debug.** { *; }",
                "-keep class dev.tvbrowse.browser.engine.webview.debug.** { *; }",
            ),
            rules,
        )
    }

    @Test
    fun theRulesFileStartsWithItsSourceAndListsEveryRule() {
        val file = DebugOnlyKeepRules.render(DEBUG_ONLY_PREFIXES)

        assertEquals(DebugOnlyKeepRules.rulesFor(DEBUG_ONLY_PREFIXES), file.lines().filter { it.startsWith("-") })
        assertEquals(true, file.startsWith("# Generated"))
    }

    @Test
    fun aConfigurationWithoutTheRulesReportsEachMissingRule() {
        val configuration = "# from proguard-rules.pro\n  -keep class dev.tvbrowse.browser.debug.** { *; }  \n"

        assertEquals(
            listOf(
                "-keep class dev.tvbrowse.browser.core.engine.testing.** { *; }",
                "-keep class dev.tvbrowse.browser.feature.browser.debug.** { *; }",
                "-keep class dev.tvbrowse.browser.engine.webview.debug.** { *; }",
            ),
            DebugOnlyKeepRules.missingIn(configuration, DEBUG_ONLY_PREFIXES),
        )
    }

    @Test
    fun aRuleInsideACommentDoesNotCount() {
        val configuration = "# -keep class dev.tvbrowse.browser.debug.** { *; }\n"

        assertEquals(
            listOf("-keep class dev.tvbrowse.browser.debug.** { *; }"),
            DebugOnlyKeepRules.missingIn(configuration, listOf("Ldev/tvbrowse/browser/debug/")),
        )
    }

    @Test
    fun aRuleWithDifferentSpacingStillCounts() {
        // R8 copies the rule files into configuration.txt; a tab or a doubled space must not fail the check.
        val configuration = "  -keep class\tdev.tvbrowse.browser.debug.**  {   *;  }\r\n"

        assertEquals(
            emptyList<String>(),
            DebugOnlyKeepRules.missingIn(configuration, listOf("Ldev/tvbrowse/browser/debug/")),
        )
    }

    @Test
    fun aPrefixThatIsNotAPackageDescriptorIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DebugOnlyKeepRules.rulesFor(listOf("dev.tvbrowse.browser.debug"))
        }
    }
}
