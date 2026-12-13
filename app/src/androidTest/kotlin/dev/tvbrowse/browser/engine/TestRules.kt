package dev.tvbrowse.browser.engine

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.debug.DebugHooks
import kotlinx.coroutines.runBlocking
import org.junit.runner.Description
import org.junit.runners.model.Statement
import kotlin.time.Duration.Companion.minutes

/** Page loads and three renderer crashes take longer than the 60 s default test timeout. */
private val ENGINE_TEST_TIMEOUT = 5.minutes

/**
 * The tests launch [dev.tvbrowse.browser.MainActivity] themselves (T-2 and T-5 need an exit and a relaunch).
 * Keyboard input mode: the app runs on a TV with a D-pad, never in touch mode.
 */
internal fun engineComposeRule(): ComposeTestRule {
    val compose = createEmptyComposeRule(
        ComposeUiTestConfig(testTimeout = ENGINE_TEST_TIMEOUT, inputMode = InputMode.Keyboard),
    )
    return object : ComposeTestRule by compose {
        override fun apply(base: Statement, description: Description): Statement {
            val seeded = object : Statement() {
                override fun evaluate() {
                    if (description.testClass.getAnnotation(FreshProcessFirstRun::class.java) == null) {
                        val context = InstrumentationRegistry.getInstrumentation().targetContext
                        runBlocking { DebugHooks.from(context).preferences().completeFirstRun(null, true) }
                    }
                    try {
                        base.evaluate()
                    } finally {
                        CursorEdgeProbe.awaitReports()
                    }
                }
            }
            return compose.apply(seeded, description)
        }
    }
}
