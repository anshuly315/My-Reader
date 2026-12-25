package com.flowfolio.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A running stitch a little inside the edge, as on our painted bookmarks. It marks the one card of a page that is the
 * reader's own (the book being read, a line they kept); on every card it would mean nothing.
 */
@Composable
fun Modifier.stitched(corner: Dp = 22.dp, inset: Dp = 6.dp): Modifier {
    val p = FlowFolio.palette
    val thread = p.accent.copy(alpha = if (p.dark) STITCH_DARK else STITCH_LIGHT)
    return drawWithCache {
        val away = inset.toPx()
        val radius = CornerRadius((corner - inset).toPx())
        val dashes = floatArrayOf(5.dp.toPx(), 4.5.dp.toPx())
        val stroke = Stroke(1.1.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(dashes))
        onDrawBehind {
            val room = Size(size.width - away * 2, size.height - away * 2)
            drawRoundRect(thread, Offset(away, away), room, radius, style = stroke)
        }
    }
}

/**
 * The heading over a row of books, the same on every page: [title], an optional line [sub] on what the row holds, and
 * [action] with a small arrow where the row leads somewhere.
 */
@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    val p = FlowFolio.palette
    Row(
        modifier.fillMaxWidth().heightIn(min = 44.dp).padding(bottom = if (sub.isNullOrEmpty()) 4.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(title, style = FlowFolioType.sectionTitle.merge(FlowFolio.title))
            if (!sub.isNullOrEmpty()) {
                Text(
                    sub,
                    style = FlowFolioType.rowDetail.copy(color = p.ink2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (action != null) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClickLabel = title, onClick = onAction)
                    .heightIn(min = 44.dp)
                    .padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(action, style = FlowFolioType.sectionAction.copy(color = p.accent))
                FlowFolioGlyph(
                    Glyph.Back,
                    null,
                    color = p.accent,
                    size = 15.dp,
                    glow = false,
                    modifier = Modifier.rotate(HALF_TURN)
                )
            }
        }
    }
}

private const val STITCH_LIGHT = 0.34f
private const val STITCH_DARK = 0.30f
private const val HALF_TURN = 180f
