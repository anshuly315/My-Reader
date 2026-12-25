package com.flowfolio.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A glyph for a tab or a tool (owner, 2026-12-25): an outline that fills in while it is [on] or [pressed], and makes
 * one small movement of its own each time [plays] goes up: a compass needle finds north, a notebook's lines are
 * written, a gear turns. A glyph with no movement of its own ([LIVELY]) swells a little. Nothing moves when the phone
 * asks for less motion; the outline still fills.
 *
 * It says nothing to a screen reader: the button it is on does.
 */
@Composable
fun LivelyGlyph(
    glyph: Glyph,
    on: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    pressed: Boolean = false,
    plays: Int = 0
) {
    val still = reducedMotion
    val fill by animateFloatAsState(if (on || pressed) 1f else 0f, tween(FILL_MS), label = "glyphFill")
    val dip by animateFloatAsState(if (pressed && !still) DIPPED else 1f, Motion.bouncySpec(), label = "glyphDip")
    val moved = remember { Animatable(0f) }
    LaunchedEffect(plays) {
        if (plays > 0 && !still) {
            moved.snapTo(0f)
            moved.animateTo(1f, tween(MOVE_MS, easing = LinearEasing))
        }
        moved.snapTo(0f)
    }
    val pieces = remember(glyph) {
        val shapes = LIVELY[glyph] ?: listOf(GlyphPiece(glyph.pathData, plainKind(glyph)) { t -> swell(t) })
        shapes.map { it to PathParser().parsePathString(it.path).toPath() }
    }
    val pose = remember { Pose() }
    Canvas(
        modifier.size(size).graphicsLayer {
            // Its own layer, so that a hole is cut out of the glyph and not out of what is behind it.
            compositingStrategy = CompositingStrategy.Offscreen
            scaleX = dip
            scaleY = dip
        }
    ) {
        val unit = this.size.minDimension / GRID
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            pieces.forEach { (piece, path) ->
                pose.rest()
                with(piece) { pose.move(moved.value) }
                draw(piece, path, pose, Look(color, fill, glyph.stroke))
            }
        }
    }
}

/** What every piece of a glyph is drawn with: its colour, how far it has filled in, and its line's width. */
private class Look(val color: Color, val fill: Float, val stroke: Float)

private fun DrawScope.draw(piece: GlyphPiece, path: Path, pose: Pose, look: Look) {
    val line = Stroke(look.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val pivot = Offset(piece.pivotX, piece.pivotY)
    withTransform({
        translate(pose.dx, pose.dy)
        rotate(pose.turn, pivot)
        scale(pose.scaleX, pose.scaleY, pivot)
    }) {
        when (piece.kind) {
            PieceKind.LINE -> drawPath(path, look.color, style = line)

            PieceKind.BODY -> {
                drawPath(path, look.color, style = line)
                if (look.fill > 0f) drawPath(path, look.color, alpha = look.fill, style = Fill)
            }

            PieceKind.DETAIL, PieceKind.HOLE -> {
                if (look.fill < 1f) drawPath(path, look.color, alpha = 1f - look.fill, style = line)
                val cut = if (piece.kind == PieceKind.HOLE) Fill else line
                if (look.fill > 0f) drawPath(path, Color.Black, look.fill, cut, blendMode = BlendMode.DstOut)
            }
        }
    }
}

private fun plainKind(glyph: Glyph) = if (glyph.filled) PieceKind.BODY else PieceKind.LINE

private fun Pose.swell(t: Float) {
    scaleX = 1f + SWELL * kotlin.math.sin(t * kotlin.math.PI.toFloat())
    scaleY = scaleX
}

private const val GRID = 24f
private const val FILL_MS = 200

/** Long enough to see what moved, short enough to be over before the page it opened has settled. */
private const val MOVE_MS = 620
private const val DIPPED = 0.86f
private const val SWELL = 0.2f
