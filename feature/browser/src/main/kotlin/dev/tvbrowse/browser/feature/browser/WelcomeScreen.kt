package dev.tvbrowse.browser.feature.browser

import androidx.activity.compose.ReportDrawn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.core.ui.EngineChoiceRow
import dev.tvbrowse.browser.core.ui.TvAction
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType
import dev.tvbrowse.browser.core.ui.tvFocus

private const val LARGE_FONT_SCALE = 1.3f

/** The unselected picker and privacy disclosure are visible before the first WebView exists. */
@Composable
fun WelcomeScreen(state: WelcomeState, saveFailed: Boolean, onAction: (WelcomeAction) -> Unit) {
    ReportDrawn()
    val firstChoice = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(TvColors.BgBase).testTag("welcome")) {
        TvSafeArea {
            val fallback = LocalDensity.current.fontScale > LARGE_FONT_SCALE
            Row(
                modifier = Modifier.fillMaxSize().then(
                    if (fallback) Modifier.verticalScroll(rememberScrollState()) else Modifier,
                ),
                horizontalArrangement = Arrangement.spacedBy(TvLayout.Space8),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TvLayout.Space4)) {
                    WelcomeDisclosure()
                    Text(
                        stringResource(R.string.welcome_choose_engine),
                        color = TvColors.TextPrimary,
                        style = TvType.Title,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TvLayout.Space1)) {
                    EngineChoices(state.engine, firstChoice, onAction)
                    SuggestionsChoice(state.suggestionsEnabled, onAction)
                    if (saveFailed) {
                        Text(
                            stringResource(R.string.welcome_storage_error),
                            color = TvColors.Warning,
                            style = TvType.Body,
                        )
                    }
                    TvAction(
                        onClick = { onAction(WelcomeAction.Continue) },
                        modifier = Modifier.heightIn(min = TvLayout.MinFocusable).testTag("welcome_continue"),
                    ) {
                        Text(
                            stringResource(R.string.welcome_continue),
                            color = TvColors.TextPrimary,
                            style = TvType.Body,
                        )
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { firstChoice.requestFocus() }
}

@Composable
private fun WelcomeDisclosure() {
    Text(
        stringResource(R.string.welcome_title),
        color = TvColors.TextPrimary,
        style = TvType.Display,
        modifier = Modifier.testTag("welcome_title"),
    )
    Text(stringResource(R.string.welcome_privacy), color = TvColors.TextSecondary, style = TvType.Caption)
    Text(stringResource(R.string.welcome_privacy_crashes), color = TvColors.TextSecondary, style = TvType.Caption)
}

@Composable
internal fun EngineChoices(
    selectedEngine: SearchEngine?,
    firstChoice: FocusRequester,
    onAction: (WelcomeAction) -> Unit,
) {
    SearchEngine.entries.forEachIndexed { index, engine ->
        val focus = if (index == 0) Modifier.focusRequester(firstChoice) else Modifier
        EngineChoiceRow(
            label = engine.label,
            selected = selectedEngine == engine,
            selectedLabel = stringResource(R.string.welcome_selected),
            modifier = focus.testTag("welcome_engine_${engine.id}"),
        ) { onAction(WelcomeAction.SelectEngine(engine)) }
    }
}

@Composable
private fun SuggestionsChoice(enabled: Boolean, onAction: (WelcomeAction) -> Unit) {
    val toggleState = stringResource(if (enabled) R.string.welcome_suggestions_on else R.string.welcome_suggestions_off)
    Row(
        Modifier.fillMaxWidth().heightIn(min = TvLayout.MinFocusable)
            .semantics { stateDescription = toggleState }
            .tvFocus()
            .toggleable(
                value = enabled,
                role = Role.Switch,
                onValueChange = { onAction(WelcomeAction.SetSuggestions(it)) },
            )
            .padding(TvLayout.Space3)
            .testTag("welcome_suggestions"),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                stringResource(R.string.welcome_suggestions),
                color = TvColors.TextPrimary,
                style = TvType.Body,
            )
            Text(
                stringResource(R.string.welcome_suggestions_caption),
                color = TvColors.TextSecondary,
                style = TvType.Caption,
            )
        }
        Text(toggleState, color = TvColors.TextPrimary, style = TvType.Body)
    }
}

/** A version or storage error is shown before Welcome, with Back left to the system. */
@Composable
fun StartupMessage(route: StartupRoute) {
    val message = when (route) {
        StartupRoute.WebViewMissing -> R.string.message_webview_missing
        StartupRoute.WebViewTooOld -> R.string.message_webview_too_old
        else -> R.string.startup_storage_error
    }
    Box(Modifier.fillMaxSize().background(TvColors.BgBase)) {
        TvSafeArea {
            Text(
                stringResource(message),
                color = TvColors.TextPrimary,
                style = TvType.Body,
                modifier = Modifier.testTag(BrowserTestTags.MESSAGE),
            )
        }
    }
}
