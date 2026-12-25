package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The shelf the books stand on (`.plank`, ADR-0052): a board of what the reader's shelves are made of
 * ([LocalShelfMaterial]), with a short soft shadow under it. A shelf with a colour of its own ([accent], owner
 * 2026-10-22) shows it as a 2 dp edge along the top.
 */
@Composable
fun ShelfPlank(modifier: Modifier = Modifier, accent: Color? = null) {
    val look = rememberShelfLook()
    val shape = RoundedCornerShape(2.dp)
    Spacer(
        modifier
            .fillMaxWidth()
            .height(PLANK)
            .softShadow(shape, Color.Black.copy(alpha = 0.35f), blur = 10.dp, offsetY = 6.dp, spread = (-6).dp)
            .clip(shape)
            .drawWithCache {
                val across = with(look.boards.picture) { if (look.planks) PLANK_TILE.toPx() else width.toFloat() }
                val wood = look.boards.brush(across)
                val edge = 2.dp.toPx()
                onDrawBehind {
                    looseBoard(look, wood)
                    if (accent != null) drawRect(accent, Offset.Zero, Size(size.width, edge))
                }
            }
    )
}

private val PLANK = 12.dp
private val PLANK_TILE = 160.dp
