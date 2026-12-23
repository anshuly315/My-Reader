package com.flowfolio.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioPill
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.model.Availability

/**
 * "File missing" or "Password" on a cover. Where the words don't fit on one line of a small cover, an icon stands for
 * them (its description says the words), rather than a label broken into pieces.
 */
@Composable
internal fun CoverStatus(item: LibraryItem) {
    val label = stringResource(item.statusLabel() ?: return)
    val glyph = if (item.availability == Availability.MISSING) Glyph.MissingFile else Glyph.Lock
    val measurer = rememberTextMeasurer()
    val style = FlowFolioType.pill.merge(FlowFolio.subItem)
    BoxWithConstraints(Modifier.padding(EDGE)) {
        val words = with(LocalDensity.current) { measurer.measure(label, style, maxLines = 1).size.width.toDp() }
        if (words + PILL_SIDES <= maxWidth) {
            FlowFolioPill(label, FlowFolio.subItem)
        } else {
            Box(Modifier.size(DISC).background(FlowFolio.palette.surface2, CircleShape), Alignment.Center) {
                FlowFolioGlyph(glyph, contentDescription = label, color = FlowFolio.palette.ink, size = ICON)
            }
        }
    }
}

private val EDGE = 4.dp

/** The pill's padding, both sides, and a little to spare. */
private val PILL_SIDES = 24.dp
private val DISC = 26.dp
private val ICON = 16.dp
