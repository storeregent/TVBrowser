package dev.tvbrowse.browser.feature.browser

import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcher
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.LifecycleOwner

/**
 * Owns the Back callback stack on the OnBackPressedDispatcher (TECH_SPEC §3.4, §3.5, FD-7).
 * No other class registers Back callbacks. W1.1 has one callback, derived from [BackDecision]:
 * on Home it is disabled, so the system finishes the Activity.
 */
class InputController(private val onBack: () -> Unit, private val onInput: () -> Unit = {}) {
    /** Observe user input without consuming it or registering an additional Back callback. */
    fun onUserInput() = onInput()

    @VisibleForTesting
    internal val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            onBack()
        }
    }

    fun attach(dispatcher: OnBackPressedDispatcher, owner: LifecycleOwner) {
        dispatcher.addCallback(owner, backCallback)
    }

    fun detach() {
        backCallback.remove()
    }

    fun render(decision: BackDecision) {
        backCallback.isEnabled = decision == BackDecision.AppHandles
    }
}
