package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputControllerTest {
    @Test
    fun observedInputIsForwardedWithoutChangingBackCallback() {
        var inputs = 0
        val controller = InputController(onBack = {}, onInput = { inputs++ })
        controller.onUserInput()
        assertEquals(1, inputs)
        assertFalse(controller.backCallback.isEnabled)
    }

    @Test
    fun backCallbackIsDisabledOnHome() {
        val controller = InputController(onBack = {})

        controller.render(BrowserReducer.backDecision(BrowserReducer.initialState(openTabs = 1)))

        assertFalse(controller.backCallback.isEnabled)
    }

    @Test
    fun enabledCallbackForwardsBackToTheFeature() {
        var backPresses = 0
        val controller = InputController(onBack = { backPresses++ })

        controller.render(BackDecision.AppHandles)
        controller.backCallback.handleOnBackPressed()

        assertTrue(controller.backCallback.isEnabled)
        assertEquals(1, backPresses)
    }
}
