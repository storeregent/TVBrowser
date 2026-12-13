package dev.tvbrowse.browser

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.tvbrowse.browser.core.engine.LogLevel
import dev.tvbrowse.browser.core.engine.Logger
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.WebViewStatus
import dev.tvbrowse.browser.core.engine.horizontalWheelSign
import dev.tvbrowse.browser.core.engine.webViewMajor
import dev.tvbrowse.browser.core.ui.EngineSurface
import dev.tvbrowse.browser.core.ui.theme.TvBrowseTheme
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.diagnostics.DiagnosticsOverlay
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import dev.tvbrowse.browser.feature.browser.BackDecision
import dev.tvbrowse.browser.feature.browser.BrowserIntent
import dev.tvbrowse.browser.feature.browser.BrowserScreen
import dev.tvbrowse.browser.feature.browser.BrowserViewModel
import dev.tvbrowse.browser.feature.browser.InputController
import dev.tvbrowse.browser.feature.browser.PageModeCallbacks
import dev.tvbrowse.browser.feature.browser.Screen
import dev.tvbrowse.browser.feature.browser.StartupMessage
import dev.tvbrowse.browser.feature.browser.StartupRoute
import dev.tvbrowse.browser.feature.browser.StartupViewModel
import dev.tvbrowse.browser.feature.browser.WelcomeScreen
import dev.tvbrowse.browser.feature.browser.pageHudKeysAllowed
import dev.tvbrowse.browser.feature.browser.pageKeysAllowed
import dev.tvbrowse.browser.feature.settings.SettingsScreen
import dev.tvbrowse.browser.feature.settings.SettingsViewModel
import java.util.Optional
import javax.inject.Inject
import dev.tvbrowse.browser.feature.browser.R as BrowserR

/**
 * The single Activity. It is the launcher entry point and the only exported component: it reads no
 * intent extras and runs no hooks (P-10, M-1). Back is handled by the feature's InputController (FD-7).
 * Visible-IME insets dispatches disarm the guard. Home's address-field IME cannot do so after an arm:
 * Home is not reachable while armed, and reaching Home does not issue an engine GoBack.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    // Hilt's default factory of this @AndroidEntryPoint Activity creates the @HiltViewModel.
    private val viewModel: BrowserViewModel by viewModels()
    private val startup: StartupViewModel by viewModels()
    private val settings: SettingsViewModel by viewModels()
    private var settingsOpen by mutableStateOf(false)
    private var settingsBack: (() -> Unit)? = null

    private val inputController by lazy {
        InputController(
            onBack = {
                when {
                    settingsOpen -> settingsBack?.invoke()
                    fullscreenBackAllowed() -> engineSurface.exitFullscreen()
                    else -> viewModel.onIntent(BrowserIntent.Back)
                }
            },
            onInput = viewModel::onUserInput,
            onMenu = { viewModel.onIntent(BrowserIntent.OpenHudMenu) },
            onFocusHud = { viewModel.onIntent(BrowserIntent.FocusHud) },
            horizontalWheelSign = { horizontalWheelSign(webViewMajor(processOwner.currentWebViewVersion())) },
            onTrace = diagnostics.orElse(null)?.let { overlay -> { event -> overlay.onInputTrace(event) } },
            onEdgeTrace = diagnostics.orElse(null)?.let { overlay -> { event -> overlay.onEdgeTrace(event) } },
            pageModeCallbacks = PageModeCallbacks(
                exitScroll = viewModel::exitScrollMode,
                fallback = viewModel::fallbackFromFocus,
                onInvalidBounds = {
                    logger.log(LogLevel.Debug, "PageFocus", "Focus bounds unavailable")
                },
                requestValid = { pageId ->
                    val state = viewModel.state.value
                    cursorInputAllowed() && !state.loading && state.navigationId == pageId &&
                        state.pageInputMode == PageInputMode.Focus
                },
            ),
            onIdleTrace = { event, deadline, posted ->
                diagnostics.orElse(null)?.onCursorIdleTrace(event, deadline, posted)
            },
        )
    }

    @Inject
    lateinit var logger: Logger

    @Inject
    lateinit var processOwner: WebViewProcessOwner

    @Inject
    lateinit var engineSurface: EngineSurface

    @Inject
    lateinit var diagnostics: Optional<DiagnosticsOverlay>

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The WebView is created later, on the first navigation, with this Activity as its context.
        processOwner.attachHost(this, lifecycle)
        val overlay = diagnostics.orElse(null)
        viewModel.traceIntent = overlay?.let { debug -> { event -> debug.onInputTrace(event) } }
        window.callback = ObservingWindowCallback(
            window.callback,
            inputController,
            ::cursorInputAllowed,
            { engineSurface.isFullscreen() },
        ) {
            val state = viewModel.state.value
            val dialogVisible = state.signInDialog || state.externalTarget != null ||
                state.recoveryLimitShown || state.pendingSearch != null
            val modalVisible = dialogVisible || state.pageError != null
            val keyboardVisible = ViewCompat.getRootWindowInsets(window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            pageKeysAllowed(
                onPage = !settingsOpen && state.screen == Screen.Page,
                blocked = modalVisible || keyboardVisible,
            )
        }
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { _, insets ->
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            inputController.updateImeVisibility(imeVisible)
            if (imeVisible) inputController.onUserInput()
            insets
        }
        setContent {
            AppContent(
                browser = BrowserHost(viewModel, engineSurface, inputController, overlay),
                startup = startup,
                settings = SettingsHost(settings, settingsOpen, { settingsOpen = it }, { settingsBack = it }),
            )
        }
    }

    private fun fullscreenBackAllowed(): Boolean {
        val state = viewModel.state.value
        val modal = state.signInDialog || state.externalTarget != null || state.recoveryLimitShown ||
            state.pendingSearch != null || state.pageError != null
        return engineSurface.isFullscreen() && !state.hudFocused && !modal
    }

    private fun cursorInputAllowed(): Boolean {
        val state = viewModel.state.value
        val modal = state.signInDialog || state.externalTarget != null || state.recoveryLimitShown ||
            state.pendingSearch != null || state.pageError != null
        val keyboard = ViewCompat.getRootWindowInsets(window.decorView)
            ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        val browserPage = !settingsOpen && state.screen == Screen.Page
        val unobstructed = !modal && !keyboard
        return browserPage && !state.hudFocused && unobstructed
    }
}

/** Browser dependencies are grouped separately from the Settings destination. */
private class BrowserHost(
    val model: BrowserViewModel,
    val surface: EngineSurface,
    val input: InputController,
    val overlay: DiagnosticsOverlay?,
)

private class SettingsHost(
    val model: SettingsViewModel,
    val open: Boolean,
    val setOpen: (Boolean) -> Unit,
    val registerBack: (() -> Unit) -> Unit,
)

/** Route first-run and browser content without creating an engine view on Welcome. */
@Composable
private fun AppContent(
    browser: BrowserHost,
    startup: StartupViewModel,
    settings: SettingsHost,
) {
    val dispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(browser.input, dispatcherOwner, lifecycleOwner) {
        dispatcherOwner?.let { browser.input.attach(it.onBackPressedDispatcher, lifecycleOwner) }
        onDispose { browser.input.detach() }
    }
    TvBrowseTheme {
        val keys = if (browser.overlay == null) {
            Modifier
        } else {
            Modifier.onPreviewKeyEvent { event ->
                browser.overlay.onKeyEvent(event.nativeKeyEvent)
                false
            }
        }
        Box(modifier = Modifier.fillMaxSize().then(keys)) {
            val route by startup.route.collectAsStateWithLifecycle()
            SideEffect {
                if (settings.open) {
                    browser.input.render(BackDecision.AppHandles)
                } else if (route != StartupRoute.Browser) {
                    browser.input.render(BackDecision.SystemFinishes)
                }
            }
            when (route) {
                StartupRoute.Loading -> Box(Modifier.fillMaxSize().background(TvColors.BgBase))
                StartupRoute.Welcome -> {
                    val welcome by startup.welcome.collectAsStateWithLifecycle()
                    val saveFailed by startup.saveFailed.collectAsStateWithLifecycle()
                    WelcomeScreen(welcome, saveFailed, startup::onWelcomeAction)
                }
                StartupRoute.Browser -> if (settings.open) {
                    SettingsScreen(
                        model = settings.model,
                        appVersion = BuildConfig.VERSION_NAME,
                        webViewVersion = (startup.webViewStatus as? WebViewStatus.Supported)?.versionName,
                        privacy = stringResource(BrowserR.string.welcome_privacy),
                        crashes = stringResource(BrowserR.string.welcome_privacy_crashes),
                        onClose = { settings.setOpen(false) },
                        registerBack = settings.registerBack,
                    )
                } else {
                    BrowserScreen(
                        viewModel = browser.model,
                        engineSurface = browser.surface,
                        inputController = browser.input,
                        onSettings = { settings.setOpen(true) },
                    )
                }
                else -> StartupMessage(route)
            }
            browser.overlay?.Strip(modifier = Modifier.fillMaxSize())
        }
    }
}

/** Observes physical events before forwarding them to the original Activity callback. */
private class ObservingWindowCallback(
    private val original: Window.Callback,
    private val input: InputController,
    private val cursorFocused: () -> Boolean,
    private val inputFullscreen: () -> Boolean,
    private val pageFocused: () -> Boolean,
) : Window.Callback by original {
    @Suppress("ReturnCount") // Each input owner consumes independently before the original dispatcher.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) input.onUserInput()
        val page = cursorFocused()
        if (input.handleScrollKey(event, page)) return true
        if (input.handleCursorWake(event, page)) return true
        if (input.handleCursorKey(event, page)) return true
        val hudAllowed = { pageHudKeysAllowed(pageFocused(), blocked = false, fullscreen = inputFullscreen()) }
        val handled = input.handlePageKey(event, pageFocused, hudAllowed, cursorFocused) {
            original.dispatchKeyEvent(it)
        }
        return if (handled) {
            true
        } else {
            input.onNativePageKey(event, page)
            original.dispatchKeyEvent(event)
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        input.onPointerEvent(event)
        return original.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        input.onPointerEvent(event)
        return original.dispatchGenericMotionEvent(event)
    }
}
