package dev.tvbrowse.browser.debug

import android.content.Context
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.tv.material3.Text
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.BuildConfig
import dev.tvbrowse.browser.R
import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType
import dev.tvbrowse.browser.diagnostics.DiagnosticsOverlay
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Length of the commit SHA on the strip, as in the APK names and the versionName. */
private const val SHORT_SHA_LENGTH = 7
private const val INPUT_TRACE_LIMIT = 32

/**
 * Debug diagnostics (TECH_SPEC §7.5, brief §4.5): the always-visible strip and the JSONL journal. All file work
 * runs on one background thread, never on the main thread (StrictMode stays clean).
 */
@Singleton
class DebugDiagnostics @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val processOwner: WebViewProcessOwner,
    private val engine: BrowserEngine,
) : DiagnosticsOverlay {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val appRestarts = MutableStateFlow<Int?>(null)
    private val webViewVersion = MutableStateFlow<String?>(null)
    private val lastKey = MutableStateFlow<String?>(null)
    private val backState = MutableStateFlow<EngineEvent.HistoryChanged?>(null)
    private val inputTrace = ArrayDeque<String>()
    var edgeTrace: String = "edge=none wheel=none canScroll=not-queried"
        private set

    fun inputTraceSnapshot(): List<String> = inputTrace.toList()
    fun resetEdgeTrace() {
        edgeTrace = "edge=none wheel=none canScroll=not-queried"
    }

    override fun onInputTrace(event: String) {
        if (inputTrace.size == INPUT_TRACE_LIMIT) inputTrace.removeFirst()
        inputTrace.addLast("${SystemClock.uptimeMillis()} $event")
    }

    override fun onEdgeTrace(event: String) {
        edgeTrace = event
    }

    var cursorIdleTrace = CursorIdleTrace("none", "none", null, false, 0L, 0L)
        private set

    override fun start() {
        scope.launch {
            val journal = DiagnosticsJournal(File(context.filesDir, "diagnostics"))
            appRestarts.value = journal.recordAppStart()
            webViewVersion.value = processOwner.currentWebViewVersion()
            val build = mapOf(
                "build" to BuildConfig.GIT_SHA,
                "flavor" to BuildConfig.FLAVOR,
                "webview" to webViewVersion.value,
            )
            journal.append("AppStart", build)
            engine.events.collect { event ->
                if (event is EngineEvent.HistoryChanged) backState.value = event
                journal.append(event)
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent) {
        lastKey.value = KeyEventDescription.describe(event)
    }

    override fun onCursorIdleTrace(event: String, deadline: Long?, posted: Boolean) {
        val restart = if (event.startsWith("restart:")) event else cursorIdleTrace.lastRestartReason
        cursorIdleTrace = CursorIdleTrace(event, restart, deadline, posted, SystemClock.uptimeMillis(), 0L)
    }

    @Composable
    override fun Strip(modifier: Modifier) {
        val restarts by appRestarts.collectAsState()
        val version by webViewVersion.collectAsState()
        val counters by processOwner.diagnostics.collectAsState()
        val key by lastKey.collectAsState()
        val history by backState.collectAsState()
        val unknown = stringResource(R.string.diagnostics_unknown)
        val text = stringResource(
            R.string.diagnostics_strip,
            BuildConfig.GIT_SHA.take(SHORT_SHA_LENGTH),
            BuildConfig.FLAVOR,
            version ?: unknown,
            counters.rendererCrashesRecovered,
            restarts?.toString() ?: unknown,
        )
        val keyText = stringResource(R.string.diagnostics_last_key, key ?: unknown)
        val currentHistory = history
        val backText = if (currentHistory == null) {
            stringResource(R.string.diagnostics_back_unknown)
        } else {
            stringResource(
                R.string.diagnostics_back,
                currentHistory.canGoBack.toString(),
                currentHistory.currentIndex + 1,
                currentHistory.historySize,
                currentHistory.currentUrl?.toUri()?.host ?: unknown,
            )
        }
        TvSafeArea(modifier = modifier) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(TvColors.BgBase)
                    .padding(TvLayout.SurfacePadding),
            ) {
                Text(text = text, style = TvType.Micro, color = TvColors.TextSecondary)
                Text(text = keyText, style = TvType.Micro, color = TvColors.TextSecondary)
                Text(text = backText, style = TvType.Micro, color = TvColors.TextSecondary)
            }
        }
    }
}

data class CursorIdleTrace(
    val event: String,
    val lastRestartReason: String,
    val deadline: Long?,
    val posted: Boolean,
    val eventUptime: Long,
    val snapshotUptime: Long,
)

@Module
@InstallIn(SingletonComponent::class)
interface DebugDiagnosticsModule {
    @Binds
    fun bindDiagnosticsOverlay(diagnostics: DebugDiagnostics): DiagnosticsOverlay
}
