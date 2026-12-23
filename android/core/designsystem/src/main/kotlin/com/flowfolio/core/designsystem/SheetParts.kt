package com.flowfolio.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A glyph on a soft rounded square, in the accent (or the danger colour): the mark at the head of a row. */
@Composable
fun SoftTile(glyph: Glyph, modifier: Modifier = Modifier, danger: Boolean = false, size: Dp = 38.dp) {
    val p = FlowFolio.palette
    Box(
        modifier.size(
            size
        ).background(if (danger) p.dangerSoft else p.accentSoft, RoundedCornerShape(size * TILE_ROUND)),
        contentAlignment = Alignment.Center
    ) {
        FlowFolioGlyph(glyph, null, color = if (danger) p.danger else p.accent, size = size * TILE_GLYPH, glow = false)
    }
}

/** A titled block of [SheetRow]s on a sheet: one rounded panel, so related actions read as one group. */
@Composable
fun SheetGroup(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = FlowFolio.palette
    Column(modifier.fillMaxWidth().padding(top = 14.dp)) {
        if (title != null) {
            Text(
                title.uppercase(),
                style = FlowFolioType.eyebrow.copy(color = p.ink3),
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )
        }
        Column(Modifier.fillMaxWidth().clip(GROUP).background(p.surface2).padding(4.dp), content = content)
    }
}

/** One action on a sheet: its glyph, its name, what it does if that is not plain, and a check when it is in force. */
@Composable
fun SheetRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    detail: String? = null,
    checked: Boolean = false,
    destructive: Boolean = false
) {
    val p = FlowFolio.palette
    Row(
        modifier
            .fillMaxWidth()
            .clip(ROW)
            .then(if (checked) Modifier.background(p.accentSoft) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (checked) selected = true }
            .heightIn(min = 50.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (glyph != null) {
            FlowFolioGlyph(glyph, null, color = if (destructive) p.danger else p.accent, size = 21.dp, glow = false)
        }
        Column(Modifier.weight(1f)) {
            Text(text, style = FlowFolioType.rowLabel.copy(color = if (destructive) p.danger else p.ink))
            if (detail != null) Text(detail, style = FlowFolioType.rowDetail.copy(color = p.ink2))
        }
        if (checked) FlowFolioGlyph(Glyph.Check, null, color = p.accent, size = 18.dp, glow = false)
    }
}

/** One of a row of equal tiles at the head of a sheet: a glyph over a short name; [on] fills it with the accent. */
@Composable
fun SheetTile(text: String, glyph: Glyph, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = false) {
    val p = FlowFolio.palette
    Column(
        modifier
            .pressFeel()
            .clip(GROUP)
            .background(if (on) p.accent else p.surface2)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (on) selected = true }
            .heightIn(min = 72.dp)
            .padding(horizontal = 4.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        FlowFolioGlyph(glyph, null, color = if (on) p.accentInk else p.accent, size = 22.dp, glow = false)
        Text(
            text,
            style = FlowFolioType.pill.copy(
                fontSize = 12.sp,
                lineHeight = 14.sp,
                color = if (on) p.accentInk else p.ink,
                textAlign = TextAlign.Center
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val GROUP = RoundedCornerShape(18.dp)
private val ROW = RoundedCornerShape(14.dp)
private const val TILE_ROUND = 0.32f
private const val TILE_GLYPH = 0.54f
