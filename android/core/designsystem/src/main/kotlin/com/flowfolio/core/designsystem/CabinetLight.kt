@file:Suppress("MagicNumber", "SpreadOperator") // where the light falls on the wood

package com.flowfolio.core.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform

/* The light on the Cabinet (Cabinet.kt): on its polished frame, from the lamps in its boxes, and on the page. */

/** The light along the frame, from its outer edge (0) to its inner one (1): a rounded rail, a groove, and a bead. */
internal val FRAME = listOf(
    0f to -.55f, .05f to -.1f, .10f to .30f, .17f to .62f, .25f to .16f, .33f to .03f, .52f to -.04f,
    .60f to -.12f, .645f to -.5f, .69f to -.42f, .73f to .46f, .80f to .14f, .90f to -.12f, 1f to -.62f
)

/** Down a board's front edge, which is rounded over. */
internal val EDGE = listOf(
    0f to -.25f,
    .03f to .5f,
    .09f to .46f,
    .2f to .12f,
    .5f to 0f,
    .8f to -.16f,
    .93f to -.36f,
    1f to -.72f
)

/** Down the moulding on top of the base. */
internal val REED = listOf(0f to -.55f, .1f to -.1f, .22f to .42f, .45f to .1f, .7f to -.1f, .86f to -.45f, 1f to -.6f)

/** Light (above 0) or shade (below it) laid over the wood. */
internal fun tone(light: Float): Color = if (light >= 0f) SHEEN.copy(alpha = light) else shade(-light)

internal fun List<Pair<Float, Float>>.stops(place: (Float) -> Float = { it }): Array<Pair<Float, Color>> =
    map { (at, light) -> place(at) to tone(light) }.sortedBy { it.first }.toTypedArray()

internal fun between(from: Float, to: Float, startX: Float, endX: Float): Brush =
    Brush.horizontalGradient(listOf(tone(from), tone(to)), startX, endX)

/** The lamp under the board above lights the middle of the [back]; its corners and edges stay dark. */
internal fun DrawScope.lampLight(back: Rect, near: Float) = clipRect(back.left, back.top, back.right, back.bottom) {
    withTransform({
        translate(back.center.x, back.top)
        scale(back.width * LAMP_WIDE, back.height * LAMP_DEEP, Offset.Zero)
    }) { drawRect(LAMP, Offset(-1f, 0f), Size(2f, 1f)) }
    val sides = listOf(back.left to back.left + near, back.right to back.right - near)
    sides.forEach { (edge, end) ->
        drawRect(falling(.5f) { Brush.horizontalGradient(*it, startX = edge, endX = end) }, back.topLeft, back.size)
    }
    val top = falling(.62f) { Brush.verticalGradient(*it, startY = back.top, endY = back.top + near * TOP_DARK) }
    val foot = falling(.42f) { Brush.verticalGradient(*it, startY = back.bottom, endY = back.bottom - near) }
    drawRect(top, back.topLeft, back.size)
    drawRect(foot, back.topLeft, back.size)
}

/** Shade of [from] that falls away quickly, as light does into a corner. */
private inline fun falling(from: Float, brush: (Array<Pair<Float, Color>>) -> Brush): Brush =
    brush(arrayOf(0f to shade(from), .25f to shade(from * .55f), .55f to shade(from * .2f), 1f to shade(0f)))

/** The case's shadow on the page beside it, from its [outer] edge to the edge of the [page]. */
internal fun besideCase(outer: Float, page: Float): Brush =
    Brush.horizontalGradient(listOf(shade(PAGE_SHADE), shade(0f)), outer, page)

/** Draws [brush] over [at] with a strength that runs down it as [strength] says, from 0 at its top to 1 at its foot. */
internal inline fun DrawScope.fadeDown(brush: Brush, at: Rect, strength: (Float) -> Float) {
    val high = at.height / SLICES
    repeat(SLICES) {
        val slice = Offset(at.left, at.top + it * high)
        drawRect(brush, slice, Size(at.width, high), strength((it + .5f) / SLICES).coerceIn(0f, 1f))
    }
}

/** The light on polished wood, and the lamp's glow. */
private val SHEEN = Color(0xFFFFECCD)
private val GLOW = Color(0xFFFFCE80)
private val LAMP = Brush.radialGradient(
    0f to GLOW.copy(alpha = .5f),
    .35f to GLOW.copy(alpha = .34f),
    .7f to GLOW.copy(alpha = .1f),
    1f to GLOW.copy(alpha = 0f),
    center = Offset.Zero,
    radius = 1f
)
private const val LAMP_WIDE = .62f
private const val LAMP_DEEP = 1.05f
private const val TOP_DARK = .77f
internal const val PAGE_SHADE = .2f

/** How finely [fadeDown] steps. */
internal const val SLICES = 12
