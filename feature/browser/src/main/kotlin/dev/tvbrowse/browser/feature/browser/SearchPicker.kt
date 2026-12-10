package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType

/** A pending search stays local until the user explicitly selects an engine. */
@Composable
internal fun SearchPicker(onSelect: (SearchEngine) -> Unit) {
    val focus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(TvColors.Scrim).testTag("search_engine_picker")) {
        TvSafeArea {
            Column(
                Modifier.align(Alignment.Center).widthIn(max = TvLayout.ColumnMaxWidth)
                    .background(TvColors.SurfaceElevated, RoundedCornerShape(TvLayout.RadiusDialog))
                    .padding(TvLayout.Space6),
            ) {
                Text(stringResource(R.string.welcome_choose_engine), color = TvColors.TextPrimary, style = TvType.Title)
                EngineChoices(null, focus) { action ->
                    if (action is WelcomeAction.SelectEngine) onSelect(action.engine)
                }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
