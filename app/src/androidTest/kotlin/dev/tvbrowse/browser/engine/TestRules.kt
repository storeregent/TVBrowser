package dev.tvbrowse.browser.engine

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import kotlin.time.Duration.Companion.minutes

/** Page loads and three renderer crashes take longer than the 60 s default test timeout. */
private val ENGINE_TEST_TIMEOUT = 5.minutes

/**
 * The tests launch [dev.tvbrowse.browser.MainActivity] themselves (T-2 and T-5 need an exit and a relaunch).
 * Keyboard input mode: the app runs on a TV with a D-pad, never in touch mode.
 */
internal fun engineComposeRule(): ComposeTestRule =
    createEmptyComposeRule(ComposeUiTestConfig(testTimeout = ENGINE_TEST_TIMEOUT, inputMode = InputMode.Keyboard))
