package com.flowfolio.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Picture
import com.flowfolio.core.designsystem.PictureArt
import com.flowfolio.core.designsystem.SoftTile
import com.flowfolio.core.designsystem.card

/** The way to more books: a parcel of them, and where they come from. */
@Composable
internal fun FreeBooksCard(onOpen: () -> Unit, modifier: Modifier) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .card(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = 8.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PictureArt(Picture.PARCEL, 88.dp)
        Column(Modifier.weight(1f).padding(vertical = 10.dp), Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.discover_free_books),
                style = FlowFolioType.rowLabel.copy(color = p.ink)
            )
            Text(stringResource(R.string.home_free_detail), style = FlowFolioType.rowDetail.copy(color = p.ink2))
        }
        Chevron()
    }
}

/** Half a line's card: a glyph, a name and a few words, for two that stand side by side. */
@Composable
internal fun RowScope.LinkTile(
    glyph: Glyph,
    title: String,
    detail: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .weight(1f)
            .fillMaxHeight()
            .card(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        SoftTile(glyph, Modifier.padding(bottom = 7.dp), size = 34.dp)
        Text(title, style = FlowFolioType.rowLabel.copy(color = p.ink))
        Text(detail, style = FlowFolioType.rowDetail.copy(color = p.ink2))
    }
}

/** A card that leads somewhere: a glyph, a name and a line on what is there. */
@Composable
internal fun LinkCard(glyph: Glyph, title: String, detail: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .card(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SoftTile(glyph)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = FlowFolioType.rowLabel.copy(color = p.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(detail, style = FlowFolioType.body.copy(fontSize = 12.5.sp, color = p.ink2), maxLines = 2)
        }
        Chevron()
    }
}

@Composable
internal fun Chevron() = FlowFolioGlyph(
    Glyph.Back,
    null,
    color = FlowFolio.palette.ink3,
    size = 20.dp,
    glow = false,
    modifier = Modifier.rotate(HALF_TURN)
)

private const val HALF_TURN = 180f
