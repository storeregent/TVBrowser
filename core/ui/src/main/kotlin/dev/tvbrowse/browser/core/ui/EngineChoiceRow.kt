package dev.tvbrowse.browser.core.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType

/** Shared single-choice row: a visible check and text convey selection independently of colour. */
@Composable
fun EngineChoiceRow(
    label: String,
    selected: Boolean,
    selectedLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TvAction(onClick, modifier.fillMaxWidth().heightIn(min = TvLayout.MinFocusable)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = TvColors.TextPrimary, style = TvType.Body)
            if (selected) {
                Row(horizontalArrangement = Arrangement.spacedBy(TvLayout.Space2)) {
                    Image(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(TvColors.Accent),
                        modifier = Modifier.size(TvLayout.IconSize),
                    )
                    Text(selectedLabel, color = TvColors.Accent, style = TvType.Body)
                }
            }
        }
    }
}
