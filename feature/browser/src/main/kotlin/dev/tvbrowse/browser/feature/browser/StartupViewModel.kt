package dev.tvbrowse.browser.feature.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.SafeBrowsingController
import dev.tvbrowse.browser.core.engine.WebViewStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** Startup never creates a WebView; preferences are loaded asynchronously by the DataStore owner. */
@HiltViewModel
class StartupViewModel @Inject constructor(
    private val preferences: BrowserPreferences,
    val webViewStatus: WebViewStatus,
    private val safeBrowsing: SafeBrowsingController,
) : ViewModel() {
    private val initialRoute = when (webViewStatus) {
        WebViewStatus.Missing -> StartupRoute.WebViewMissing
        is WebViewStatus.TooOld -> StartupRoute.WebViewTooOld
        is WebViewStatus.Supported -> StartupRoute.Loading
    }
    val route: StateFlow<StartupRoute> = if (initialRoute != StartupRoute.Loading) {
        MutableStateFlow(initialRoute)
    } else {
        preferences.values.map {
            // Apply before Browser can be shown; subsequent changes update the live instance as well.
            safeBrowsing.setEnabled(it.safeBrowsingEnabled)
            if (it.firstRunComplete) StartupRoute.Browser else StartupRoute.Welcome
        }
            .catch { error -> if (error is IOException) emit(StartupRoute.StorageError) else throw error }
            .stateIn(viewModelScope, SharingStarted.Eagerly, StartupRoute.Loading)
    }

    private val mutableWelcome = MutableStateFlow(WelcomeState())
    val welcome: StateFlow<WelcomeState> = mutableWelcome.asStateFlow()
    private val mutableSaveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = mutableSaveFailed.asStateFlow()
    private var saving = false

    fun onWelcomeAction(action: WelcomeAction) {
        if (saving || route.value != StartupRoute.Welcome) return
        val result = WelcomeReducer.reduce(mutableWelcome.value, action)
        mutableWelcome.value = result.state
        val effect = result.effect
        if (effect is WelcomeEffect.CompleteFirstRun) {
            saving = true
            mutableSaveFailed.value = false
            viewModelScope.launch {
                try {
                    preferences.completeFirstRun(effect.engine, effect.suggestionsEnabled)
                } catch (_: IOException) {
                    mutableSaveFailed.value = true
                } finally {
                    saving = false
                }
            }
        }
        // Back is dispatched by the Activity's system callback and never completes first run.
    }
}

enum class StartupRoute { Loading, WebViewMissing, WebViewTooOld, StorageError, Welcome, Browser }
