package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

private val TvColorScheme = darkColorScheme(
    primary = TvColors.Accent,
    onPrimary = TvColors.BgBase,
    background = TvColors.BgBase,
    onBackground = TvColors.TextPrimary,
    surface = TvColors.Surface,
    onSurface = TvColors.TextPrimary,
    onSurfaceVariant = TvColors.TextSecondary,
    error = TvColors.Error,
)

private val TvTypography = Typography(
    displayMedium = TvType.Display,
    displaySmall = TvType.Hero,
    titleLarge = TvType.Title,
    bodyLarge = TvType.Body,
    bodySmall = TvType.Caption,
    labelSmall = TvType.Micro,
)

/** The TVBrowse theme: dark only, tokens from TV_UI_BASELINE.md §2 and §3. */
@Composable
fun TvBrowseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TvColorScheme, typography = TvTypography, content = content)
}
