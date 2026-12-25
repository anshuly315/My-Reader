package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * One shelf of the bookcase, drawn behind its books: the case's back, lit from the front and shaded under the shelf
 * above; the board, seen a little from over it, so that the books have something to stand on; and the posts at its
 * sides. The books stand [SHELF_FOOT] from the bottom and keep [ShelfLook.side] from the sides. [bay] is which shelf
 * it is, so that no two show the same piece of the material.
 */
fun Modifier.shelfBay(look: ShelfLook, bay: Int): Modifier =
    if (look.cabinet) cabinetBay(look, bay) else openBay(look, bay)

private fun Modifier.openBay(look: ShelfLook, bay: Int): Modifier = drawWithCache {
    val front = size.height - SHELF_BOARD.toPx()
    val ledge = SHELF_LEDGE.toPx()
    val post = SHELF_POST.toPx()
    val across = TILE.toPx()
    val back = look.back.brush(across, Offset(post, -bay * BAY_SHIFT * across))
    val wood = look.boardBrush(this, front, bay)
    val posts = look.posts.brush(across, Offset(-post * POST_CUT, bay * BAY_SHIFT * across))
    val under = Brush.verticalGradient(listOf(shade(UNDER_SHELF), Color.Transparent), endY = UNDER_REACH.toPx())
    val sides = sideShade(size.width, post, SIDE_REACH.toPx())
    onDrawBehind {
        drawRect(back, size = Size(size.width, front), colorFilter = look.back.filter)
        drawRect(under, size = Size(size.width, UNDER_REACH.toPx()))
        drawRect(sides, size = Size(size.width, front))
        // The board's top, darker towards the back of the case.
        val top = Rect(0f, front - ledge, size.width, front)
        drawRect(wood, top.topLeft, top.size, colorFilter = look.boards.filter)
        drawRect(
            Brush.verticalGradient(listOf(shade(LEDGE_BACK), shade(LEDGE_FRONT)), top.top, top.bottom),
            top.topLeft,
            top.size
        )
        boardFront(look, wood, Rect(0f, front, size.width, size.height))
        post(look, posts, Rect(0f, 0f, post, size.height))
        post(look, posts, Rect(size.width - post, 0f, size.width, size.height))
    }
}

/** The boards' brush: a picture one board high is cut to the board, a sheet is laid as the back is. */
internal fun ShelfLook.boardBrush(density: Density, front: Float, bay: Int): ShaderBrush = with(density) {
    val slide = -bay * BAY_SHIFT * TILE.toPx()
    if (planks) {
        val across = SHELF_BOARD.toPx() * boards.picture.width / boards.picture.height
        boards.brush(across, Offset(slide, front))
    } else {
        boards.brush(TILE.toPx(), Offset(slide, front))
    }
}

private fun sideShade(width: Float, post: Float, reach: Float): Brush {
    val dark = shade(SIDE_SHADE)
    val from = post / width
    val to = (post + reach) / width
    return Brush.horizontalGradient(
        0f to dark,
        from to dark,
        to to Color.Transparent,
        1f - to to Color.Transparent,
        1f - from to dark,
        1f to dark
    )
}

/** A board's front edge: light along its top, darker as it turns under, and its lip of metal where it has one. */
internal fun DrawScope.boardFront(look: ShelfLook, brush: Brush, at: Rect) {
    if (look.cabinet) return cabinetEdge(look, brush, at)
    val line = 1.dp.toPx()
    drawRect(brush, at.topLeft, at.size, colorFilter = look.boards.filter)
    val turn = Brush.verticalGradient(
        0f to Color.White.copy(alpha = look.shine * FACE_LIGHT),
        FACE_MIDDLE to Color.Transparent,
        1f to shade(FACE_SHADE),
        startY = at.top,
        endY = at.bottom
    )
    drawRect(turn, at.topLeft, at.size)
    look.lip?.let { lip ->
        listOf(at.top, at.bottom - LIP.toPx()).forEach { y ->
            drawRect(lip.brush(TILE.toPx()), Offset(0f, y), Size(at.width, LIP.toPx()), colorFilter = lip.filter)
        }
    }
    drawRect(Color.White.copy(alpha = look.shine), at.topLeft, Size(at.width, line))
    drawRect(shade(EDGE_SHADE), Offset(0f, at.bottom - line), Size(at.width, line))
}

/** One of the case's posts, standing in front of its boards: rounded by the light, with a dark line on either side. */
private fun DrawScope.post(look: ShelfLook, brush: Brush, at: Rect) {
    val line = 1.dp.toPx()
    drawRect(brush, at.topLeft, at.size, colorFilter = look.posts.filter)
    val round = Brush.horizontalGradient(
        0f to shade(POST_SHADE),
        POST_LIGHT to Color.White.copy(alpha = look.shine * FACE_LIGHT),
        1f to shade(POST_SHADE),
        startX = at.left,
        endX = at.right
    )
    drawRect(round, at.topLeft, at.size)
    drawRect(shade(EDGE_SHADE), at.topLeft, Size(line, at.height))
    drawRect(shade(EDGE_SHADE), Offset(at.right - line, at.top), Size(line, at.height))
}

/** The shadows of a book in the case: on the back behind it, and where it meets the board it stands on. */
fun Modifier.standsOnShelf(): Modifier = drawBehind {
    val reach = CONTACT.toPx()
    val gap = 1.dp.toPx()
    // The book's shadow on the case behind it, falling to the right; its pages stand out over the first of it.
    val cast = CAST.toPx()
    val drop = CAST_DROP.toPx()
    val fall = Brush.horizontalGradient(listOf(shade(CAST_SHADE), Color.Transparent), size.width, size.width + cast)
    val soft = Rect(Offset(size.width, drop), Size(cast, minOf(cast, size.height - drop)))
    fadeDown(fall, soft) { it }
    drawRect(fall, soft.bottomLeft, Size(cast, size.height - soft.bottom))
    // As wide as the gap to the next book too, so that a row of spines stands in one shadow.
    drawRect(
        Brush.verticalGradient(listOf(shade(CONTACT_SHADE), Color.Transparent), size.height, size.height + reach),
        Offset(0f, size.height),
        Size(size.width + gap, reach)
    )
}

internal fun shade(alpha: Float) = Color.Black.copy(alpha = alpha)

/** A board on its own, [Modifier] as wide as it is given: a shelf on a page, without a case round it. */
internal fun DrawScope.looseBoard(look: ShelfLook, brush: Brush) = boardFront(look, brush, Rect(Offset.Zero, size))

/** How far a book stands from the bottom of its [shelfBay]: the board's edge, and part of its top. */
val SHELF_FOOT = 33.dp

/** The front edge of a board, which the tickets are pinned to. */
val SHELF_BOARD = 28.dp
private val SHELF_LEDGE = 9.dp
private val SHELF_POST = 9.dp
private val TILE = 256.dp
private val UNDER_REACH = 26.dp
private val SIDE_REACH = 18.dp
private val LIP = 3.dp
private val CONTACT = 4.dp
private val CAST = 13.dp
private val CAST_DROP = 7.dp
private const val BAY_SHIFT = 0.37f
private const val POST_CUT = 2.2f
internal const val UNDER_SHELF = 0.42f
private const val SIDE_SHADE = 0.26f
private const val LEDGE_BACK = 0.42f
private const val LEDGE_FRONT = 0.08f
private const val FACE_LIGHT = 0.7f
private const val FACE_MIDDLE = 0.42f
private const val FACE_SHADE = 0.24f
private const val EDGE_SHADE = 0.34f
private const val POST_SHADE = 0.3f
private const val POST_LIGHT = 0.4f
internal const val CONTACT_SHADE = 0.4f
private const val CAST_SHADE = 0.42f
