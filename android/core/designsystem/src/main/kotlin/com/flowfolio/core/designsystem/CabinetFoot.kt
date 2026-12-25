@file:Suppress("MagicNumber", "SpreadOperator") // where the light falls on the wood and the brass

package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** What the cabinet stands on: a base with a drawer, whose brass holder says which books these are ([label]). */
@Composable
internal fun CabinetFoot(look: ShelfLook, label: String, modifier: Modifier = Modifier) {
    val dark = FlowFolio.palette.dark
    val brass = dimmed(DRAWER_BRASS, dark)
    Box(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val out = PAGE_SIDE.toPx()
                val side = Size(out, (REED_HIGH + DRAWER_HIGH).toPx())
                fadeDown(besideCase(out, 0f), Rect(Offset.Zero, side)) { 1f - it }
                val right = size.width - out
                fadeDown(besideCase(right, size.width), Rect(Offset(right, 0f), side)) { 1f - it }
            }
            .padding(start = PAGE_SIDE, end = PAGE_SIDE, bottom = FOOT_ROOM)
            .height(REED_HIGH + DRAWER_HIGH)
            .softShadow(FOOT, Color.Black.copy(alpha = .5f), blur = 14.dp, offsetY = 8.dp, spread = (-6).dp)
            .clip(FOOT)
            .drawWithCache {
                val tile = CABINET_TILE.toPx()
                val reed = REED_HIGH.toPx()
                val wood = look.boards.brush(tile, Offset(-tile * .3f, 0f))
                val other = look.boards.brush(tile, Offset(-tile * .75f, reed + 9.dp.toPx()))
                val drawer = Rect(
                    18.dp.toPx(),
                    reed + 9.dp.toPx(),
                    size.width - 18.dp.toPx(),
                    size.height - 11.dp.toPx()
                )
                onDrawBehind {
                    drawRect(wood, colorFilter = look.boards.filter)
                    drawRect(Brush.verticalGradient(listOf(shade(.06f), shade(.3f)), reed, size.height))
                    outline(Rect(0f, reed - 4.dp.toPx(), size.width, size.height), 22.dp.toPx(), 3.dp.toPx(), 0f, .42f)
                    drawRect(
                        Brush.verticalGradient(*REED.stops(), startY = 0f, endY = reed),
                        size = Size(size.width, reed)
                    )
                    drawer(look, other, drawer)
                    listOf(.17f, .83f).forEach { knob(Offset(size.width * it, drawer.center.y), brass) }
                }
            }
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        CardHolder(label, brass, Modifier.padding(top = REED_HIGH - 2.dp))
    }
}

private fun DrawScope.drawer(look: ShelfLook, wood: Brush, at: Rect) {
    val round = CornerRadius(7.dp.toPx())
    val gap = at.inflate(1.6.dp.toPx())
    drawRoundRect(shade(.72f), gap.topLeft, gap.size, round)
    drawRoundRect(wood, at.topLeft, at.size, round, colorFilter = look.boards.filter)
    drawRoundRect(
        Brush.verticalGradient(listOf(tone(.12f), shade(.22f)), at.top, at.bottom),
        at.topLeft,
        at.size,
        round
    )
    outline(at, 7.dp.toPx(), 1.5.dp.toPx(), .4f, .4f)
}

/** A line inside [at], [light] along its top and [dark] along its foot: the turned edge of a panel. */
private fun DrawScope.outline(at: Rect, round: Float, width: Float, light: Float, dark: Float) {
    val line = at.deflate(width / 2)
    drawRoundRect(
        Brush.verticalGradient(
            0f to tone(light),
            .45f to tone(light * .3f),
            1f to shade(dark),
            startY = at.top,
            endY = at.bottom
        ),
        line.topLeft,
        line.size,
        CornerRadius(round - width / 2),
        style = Stroke(width)
    )
}

private fun DrawScope.knob(at: Offset, brass: Color) {
    val r = 9.dp.toPx()
    val cast = at + Offset(1.dp.toPx(), 3.dp.toPx())
    drawCircle(
        Brush.radialGradient(.5f to shade(.55f), 1f to shade(0f), center = cast, radius = r * 1.4f),
        r * 1.4f,
        cast
    )
    drawCircle(brass, r, at)
    drawCircle(
        Brush.radialGradient(0f to tone(.2f), .6f to shade(.12f), 1f to shade(.62f), center = at, radius = r),
        r,
        at
    )
    val glint = at - Offset(r * .33f, r * .38f)
    drawCircle(
        Brush.radialGradient(listOf(GLINT.copy(alpha = .9f), GLINT.copy(alpha = 0f)), glint, r * .55f),
        r * .55f,
        glint
    )
}

/** The brass holder on the drawer with a paper card in it. */
@Composable
private fun CardHolder(label: String, brass: Color, modifier: Modifier) = Box(
    modifier
        .widthIn(min = 108.dp, max = 190.dp)
        .height(27.dp)
        .drawBehind {
            val round = CornerRadius(5.dp.toPx())
            drawRoundRect(
                shade(.4f),
                Offset(-1.dp.toPx(), 1.dp.toPx()),
                Size(
                    size.width + 2.dp.toPx(),
                    size.height + 1.5.dp.toPx()
                ),
                round
            )
            drawRoundRect(brass, cornerRadius = round)
            drawRoundRect(
                Brush.verticalGradient(
                    0f to tone(.55f),
                    .3f to tone(.12f),
                    .6f to shade(.14f),
                    .85f to tone(.2f),
                    1f to shade(.35f)
                ),
                cornerRadius = round
            )
        }
        .padding(4.dp)
        .paperCard(),
    contentAlignment = Alignment.Center
) {
    Text(
        label,
        style = FlowFolioType.tileTitle.copy(fontSize = 12.sp, lineHeight = 14.sp, color = TICKET_INK),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}

@Composable
private fun Modifier.paperCard(): Modifier {
    val paper = if (FlowFolio.palette.dark) TICKET_DARK else TICKET
    return drawBehind {
        val round = CornerRadius(2.dp.toPx())
        drawRoundRect(paper, cornerRadius = round)
        drawRoundRect(Brush.verticalGradient(listOf(shade(.32f), shade(0f)), 0f, 5.dp.toPx()), cornerRadius = round)
    }
}

private val GLINT = Color(0xFFFFF6DC)
private val DRAWER_BRASS = Color(0xFFD6AA62)
private val PAGE_SIDE = 8.dp
private val REED_HIGH = 12.dp
private val DRAWER_HIGH = 66.dp
private val FOOT_ROOM = 22.dp
private val FOOT = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
