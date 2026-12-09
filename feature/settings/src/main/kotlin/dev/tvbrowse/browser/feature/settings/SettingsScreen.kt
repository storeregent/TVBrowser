package dev.tvbrowse.browser.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.engine.BrowserPreferenceValues
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.core.ui.EngineChoiceRow
import dev.tvbrowse.browser.core.ui.TvAction
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType
import dev.tvbrowse.browser.core.ui.tvFocus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

private enum class SettingsPage { Main, Engines, Privacy, About, Licence }

/** Settings is a separate feature, with no dependency on the browser or DataStore implementation. */
@Composable
// This route composes each of the five subpages and delegates its Back behavior to InputController.
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
fun SettingsScreen(
    model: SettingsViewModel,
    appVersion: String,
    webViewVersion: String?,
    privacy: String,
    crashes: String,
    onClose: () -> Unit,
    registerBack: (() -> Unit) -> Unit,
) {
    val values by model.values.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var page by remember { mutableStateOf(SettingsPage.Main) }
    val focus = remember(page) { FocusRequester() }
    SideEffect {
        registerBack {
            page = when (page) {
                SettingsPage.Main -> {
                    onClose()
                    SettingsPage.Main
                }
                SettingsPage.Licence -> SettingsPage.About
                else -> SettingsPage.Main
            }
        }
    }
    Box(Modifier.fillMaxSize().background(TvColors.BgBase).testTag("settings")) {
        TvSafeArea {
            val scrollFocus = if (page == SettingsPage.Privacy || page == SettingsPage.Licence) {
                Modifier.focusRequester(focus).focusable()
            } else {
                Modifier
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).then(scrollFocus),
                verticalArrangement = Arrangement.spacedBy(TvLayout.Space2),
            ) {
                Text(stringResource(R.string.settings_title), color = TvColors.TextPrimary, style = TvType.Display)
                if (error) {
                    Text(stringResource(R.string.settings_storage_error), color = TvColors.Warning, style = TvType.Body)
                }
                when (page) {
                    SettingsPage.Main -> values?.let { current ->
                        SettingsRows(current, model, focus) { page = it }
                    }
                    SettingsPage.Engines -> EngineRows(values?.engine, focus) { engine ->
                        model.setEngine(engine)
                        page = SettingsPage.Main
                    }
                    SettingsPage.Privacy -> {
                        Text(privacy, color = TvColors.TextPrimary, style = TvType.Body)
                        Text(crashes, color = TvColors.TextPrimary, style = TvType.Body)
                    }
                    SettingsPage.About -> About(appVersion, webViewVersion, focus) { page = SettingsPage.Licence }
                    SettingsPage.Licence -> Licence()
                }
            }
        }
    }
    LaunchedEffect(page, values != null) {
        if (page != SettingsPage.Main || values != null) focus.requestFocus()
    }
}

@Composable
private fun SettingsRows(
    values: BrowserPreferenceValues,
    model: SettingsViewModel,
    focus: FocusRequester,
    navigate: (SettingsPage) -> Unit,
) {
    SettingAction(
        stringResource(R.string.settings_engine),
        values.engine?.label ?: stringResource(R.string.settings_no_engine),
        Modifier.focusRequester(focus).testTag("settings_engine"),
    ) { navigate(SettingsPage.Engines) }
    SettingSwitch(
        stringResource(R.string.settings_suggestions),
        stringResource(R.string.settings_suggestions_caption),
        values.suggestionsEnabled,
        Modifier.testTag("settings_suggestions"),
        model::setSuggestions,
    )
    if (safeBrowsingAvailable(model.distribution)) {
        SettingSwitch(
            stringResource(R.string.settings_safe_browsing),
            "",
            values.safeBrowsingEnabled,
            Modifier.testTag("settings_safe_browsing"),
            model::setSafeBrowsing,
        )
    } else {
        SettingAction(
            stringResource(R.string.settings_safe_browsing),
            stringResource(R.string.settings_unavailable),
            Modifier.testTag("settings_safe_browsing_unavailable"),
            enabled = false,
        ) {}
    }
    SettingAction(stringResource(R.string.settings_privacy), "", Modifier.testTag("settings_privacy")) {
        navigate(SettingsPage.Privacy)
    }
    SettingAction(stringResource(R.string.settings_about), "", Modifier.testTag("settings_about")) {
        navigate(SettingsPage.About)
    }
}

@Composable
private fun EngineRows(selected: SearchEngine?, focus: FocusRequester, select: (SearchEngine) -> Unit) {
    SearchEngine.entries.forEachIndexed { index, engine ->
        val modifier = if (index == 0) Modifier.focusRequester(focus) else Modifier
        EngineChoiceRow(
            engine.label,
            selected == engine,
            stringResource(R.string.settings_selected),
            modifier.testTag("settings_engine_${engine.id}"),
        ) { select(engine) }
    }
}

@Composable
private fun SettingAction(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    click: () -> Unit,
) {
    TvAction(click, modifier.fillMaxWidth().heightIn(min = TvLayout.MinFocusable), enabled) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TvColors.TextPrimary, style = TvType.Body)
            Text(value, color = TvColors.TextSecondary, style = TvType.Caption)
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    caption: String,
    enabled: Boolean,
    modifier: Modifier,
    change: (Boolean) -> Unit,
) {
    val description = stringResource(if (enabled) R.string.settings_on else R.string.settings_off)
    Row(
        modifier.fillMaxWidth().heightIn(min = TvLayout.MinFocusable)
            .semantics { stateDescription = description }.tvFocus()
            .toggleable(value = enabled, role = Role.Switch, onValueChange = change).padding(TvLayout.Space3),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(label, color = TvColors.TextPrimary, style = TvType.Body)
            if (caption.isNotEmpty()) Text(caption, color = TvColors.TextSecondary, style = TvType.Caption)
        }
        Text(description, color = TvColors.TextPrimary, style = TvType.Body)
    }
}

@Composable
private fun About(appVersion: String, webViewVersion: String?, focus: FocusRequester, showLicence: () -> Unit) {
    Text(stringResource(R.string.settings_app_version, appVersion), color = TvColors.TextPrimary, style = TvType.Body)
    Text(
        stringResource(R.string.settings_webview_version, webViewVersion ?: stringResource(R.string.settings_unknown)),
        color = TvColors.TextPrimary,
        style = TvType.Body,
    )
    SettingAction(
        stringResource(R.string.settings_licences),
        stringResource(R.string.settings_figtree),
        Modifier.focusRequester(focus).testTag("settings_licences"),
        click = showLicence,
    )
}

@Composable
private fun Licence() {
    val context = LocalContext.current
    var text by remember { mutableStateOf<String?>(null) }
    val error = stringResource(R.string.settings_licence_error)
    LaunchedEffect(context) {
        text = withContext(Dispatchers.IO) {
            try {
                context.assets.open("OFL.txt").bufferedReader().use { it.readText() }
            } catch (_: IOException) {
                error
            }
        }
    }
    text?.let { Text(it, color = TvColors.TextPrimary, style = TvType.Caption) }
}
