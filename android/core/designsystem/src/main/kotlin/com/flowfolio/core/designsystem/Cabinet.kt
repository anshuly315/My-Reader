@file:Suppress("MagicNumber", "SpreadOperator") // where the light falls on the wood

package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp

/*
 * The Cabinet: one piece of furniture round all the library's shelves. A thick, rounded and polished frame runs down
 * both sides and over the top; inside it each shelf is a box, seen from the front, with a lamp under the board above;
 * and it stands on a base with a drawer. Our own drawing (docs/brand/pagewell-art/make_cabinet.py grows the wood).
 */

/** The cabinet's measures, [unit] px to each: its own size on the page, smaller in a sample. */
private class Joinery(unit: Float) {
    /** The page showing beside the case, where its shadow falls. */
    val out = 8 * unit
    val frame = 16 * unit
    val round = 30 * unit

    /** How much of a box's sides, ceiling and floor is seen from the front. */
    val wall = 12 * unit
    val ceiling = 9 * unit
    val ledge = 15 * unit
    val tile = CABINET_TILE.value * unit
}

/** One box of the cabinet, drawn behind its books; [bay] is which, so that no two show the same piece of wood. */
internal fun Modifier.cabinetBay(look: ShelfLook, bay: Int): Modifier = drawWithCache {
    val c = Joinery(density)
    val slide = bay * BOX_SHIFT * c.tile
    val front = size.height - SHELF_BOARD.toPx()
    val inner = Rect(c.out + c.frame, 0f, size.width - c.out - c.frame, front)
    val back = Rect(inner.left + c.wall, c.ceiling, inner.right - c.wall, front - c.ledge)
    val panel = look.back.brush(c.tile, Offset(back.left, -slide))
    // The frame is one length of wood from the top to the base, so its grain runs on from shelf to shelf.
    val rails = look.posts.brush(c.tile, Offset(0f, -(CORNER.toPx() + bay * size.height)), upright = true)
    val boards = look.boards.brush(c.tile, Offset(-slide, front))
    val faces = Faces(inner, back)
    onDrawBehind {
        drawRect(panel, back.topLeft, back.size, colorFilter = look.back.filter)
        lampLight(back, SIDE_DARK.toPx())
        // The three faces turned towards the lamp, darker the deeper they go.
        drawPath(faces.left, rails, colorFilter = look.back.filter)
        drawPath(faces.right, rails, colorFilter = look.back.filter)
        drawPath(faces.left, between(-.36f, -.68f, inner.left, back.left))
        drawPath(faces.right, between(-.36f, -.68f, inner.right, back.right))
        drawPath(faces.ceiling, boards, colorFilter = look.back.filter)
        drawPath(faces.ceiling, Brush.verticalGradient(listOf(shade(.6f), shade(.78f)), 0f, back.top))
        drawPath(faces.floor, boards, colorFilter = look.boards.filter)
        drawPath(faces.floor, Brush.verticalGradient(listOf(shade(.52f), tone(.14f)), back.bottom, inner.bottom))
        cabinetEdge(look, boards, Rect(inner.left, front, inner.right, size.height))
        rail(look, rails, c, onLeft = true)
        rail(look, rails, c, onLeft = false)
    }
}

/** The faces of a box between its opening ([inner]) and its [back]. */
private class Faces(inner: Rect, back: Rect) {
    val left = face(listOf(inner.topLeft, back.topLeft, back.bottomLeft, inner.bottomLeft))
    val right = face(listOf(inner.topRight, back.topRight, back.bottomRight, inner.bottomRight))
    val ceiling = face(listOf(inner.topLeft, inner.topRight, back.topRight, back.topLeft))
    val floor = face(listOf(inner.bottomLeft, inner.bottomRight, back.bottomRight, back.bottomLeft))

    private fun face(corners: List<Offset>) = Path().apply {
        moveTo(corners[0].x, corners[0].y)
        corners.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
}

/** A board's front edge in the cabinet's wood, rounded over and catching the lamp in its middle. */
internal fun DrawScope.cabinetEdge(look: ShelfLook, brush: Brush, at: Rect) {
    drawRect(brush, at.topLeft, at.size, colorFilter = look.boards.filter)
    drawRect(Brush.verticalGradient(*EDGE.stops(), startY = at.top, endY = at.bottom), at.topLeft, at.size)
    val dim = Brush.horizontalGradient(
        0f to shade(.4f),
        .05f to shade(0f),
        .5f to tone(.1f),
        .95f to shade(0f),
        1f to shade(.4f),
        startX = at.left,
        endX = at.right
    )
    drawRect(dim, at.topLeft, at.size)
}

/** The frame down one side, and its shadow on the page beside it. */
private fun DrawScope.rail(look: ShelfLook, brush: Brush, c: Joinery, onLeft: Boolean) {
    val outer = if (onLeft) c.out else size.width - c.out
    val inner = if (onLeft) outer + c.frame else outer - c.frame
    val page = if (onLeft) 0f else size.width
    val at = Offset(minOf(outer, inner), 0f)
    val room = Size(c.frame, size.height)
    drawRect(brush, at, room, colorFilter = look.posts.filter)
    drawRect(Brush.horizontalGradient(*FRAME.stops(), startX = outer, endX = inner), at, room)
    drawRect(besideCase(outer, page), Offset(minOf(page, outer), 0f), Size(c.out, size.height))
}

/** The cabinet's top: the frame turning over in two round corners, and the dark under it. */
@Composable
internal fun CabinetTop(look: ShelfLook, modifier: Modifier = Modifier) = Spacer(
    modifier.fillMaxWidth().padding(top = TOP_ROOM).height(CORNER).drawWithCache {
        val c = Joinery(density)
        val case = Rect(c.out, 0f, size.width - c.out, size.height)
        val hole = case.deflate(c.frame).copy(bottom = size.height)
        val shape = case.roundedOnTop(c.round)
        val ring = Path.combine(PathOperation.Difference, shape, hole.roundedOnTop(c.round - c.frame))
        // The top's grain runs along it, the sides' down them; they meet in a mitre at each corner.
        val mitre = Path().apply {
            moveTo(case.left, 0f)
            lineTo(case.right, 0f)
            lineTo(case.right - size.height, size.height)
            lineTo(case.left + size.height, size.height)
            close()
        }
        val over = Path.combine(PathOperation.Intersect, ring, mitre)
        val rails = look.posts.brush(c.tile, upright = true)
        val boards = look.boards.brush(c.tile, Offset(0f, c.tile / 8))
        val flat = Brush.verticalGradient(*FRAME.stops(), startY = 0f, endY = c.frame)
        val corners = listOf(case.left + c.round, case.right - c.round).map { x ->
            val bend = FRAME.stops { 1f - it * c.frame / c.round }
            Offset(x, c.round) to Brush.radialGradient(*bend, center = Offset(x, c.round), radius = c.round)
        }
        val reach = c.round + c.out
        onDrawBehind {
            corners.forEachIndexed { i, (at, _) ->
                val fall = arrayOf(0f to shade(PAGE_SHADE), c.round / reach to shade(PAGE_SHADE), 1f to shade(0f))
                val left = if (i == 0) 0f else at.x
                val beside = Rect(Offset(left, 0f), Size(reach, size.height))
                fadeDown(Brush.radialGradient(*fall, center = at, radius = reach), beside) { it }
            }
            clipPath(shape) {
                drawRect(boards, hole.topLeft, hole.size, colorFilter = look.back.filter)
                drawRect(
                    Brush.verticalGradient(listOf(shade(.74f), shade(.6f)), hole.top, hole.bottom),
                    hole.topLeft,
                    hole.size
                )
            }
            drawPath(ring, rails, colorFilter = look.posts.filter)
            drawPath(over, boards, colorFilter = look.boards.filter)
            clipPath(ring) {
                drawRect(flat, Offset(corners[0].first.x, 0f), Size(corners[1].first.x - corners[0].first.x, c.frame))
                corners.forEachIndexed { i, (at, bend) ->
                    drawRect(bend, Offset(if (i == 0) case.left else at.x, 0f), Size(c.round, c.round))
                }
            }
        }
    }
)

private fun Rect.roundedOnTop(radius: Float): Path = Path().apply {
    val round = CornerRadius(radius)
    addRoundRect(RoundRect(this@roundedOnTop, topLeft = round, topRight = round))
}

/** A small cabinet, for choosing between finishes. */
internal fun Modifier.cabinetSample(look: ShelfLook): Modifier = drawWithCache {
    val c = Joinery(density * .42f)
    val case = Rect(Offset.Zero, size)
    val hole = case.deflate(c.frame)
    val outer = CornerRadius(SAMPLE_ROUND.toPx())
    val ring = Path.combine(
        PathOperation.Difference,
        Path().apply { addRoundRect(RoundRect(case, outer)) },
        Path().apply { addRoundRect(RoundRect(hole, CornerRadius(outer.x - c.frame))) }
    )
    val panel = look.back.brush(c.tile)
    val boards = look.boards.brush(c.tile)
    val board = Rect(hole.left, size.height * .56f, hole.right, size.height * .74f)
    val near = size.width * .16f
    onDrawBehind {
        drawRect(panel, hole.topLeft, hole.size, colorFilter = look.back.filter)
        lampLight(Rect(hole.left, hole.top, hole.right, board.top), near)
        lampLight(Rect(hole.left, board.bottom, hole.right, hole.bottom), near)
        cabinetEdge(look, boards, board)
        drawPath(ring, boards, colorFilter = look.posts.filter)
        val line = 1.2.dp.toPx()
        listOf(
            0f to -.5f,
            line * 1.4f to .6f,
            c.frame - line * 2 to .3f,
            c.frame - line to -.55f
        ).forEach { (inset, light) ->
            val at = case.deflate(inset + line / 2)
            drawRoundRect(
                tone(light),
                at.topLeft,
                at.size,
                CornerRadius((outer.x - inset).coerceAtLeast(line)),
                Stroke(line)
            )
        }
    }
}

/** How wide a piece of the wood is before it repeats. */
internal val CABINET_TILE = 256.dp
private const val BOX_SHIFT = .37f
private val SIDE_DARK = 44.dp
private val CORNER = 30.dp
private val TOP_ROOM = 2.dp
private val SAMPLE_ROUND = 14.dp
