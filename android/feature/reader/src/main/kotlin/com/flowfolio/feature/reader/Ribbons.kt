package com.flowfolio.feature.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.picture
import com.flowfolio.core.designsystem.ribbonPath
import com.flowfolio.core.model.BookmarkColor
import com.flowfolio.core.model.BookmarkDesign

/** Ribbons by page, for the page panes. */
internal val LocalRibbons = staticCompositionLocalOf<Map<Int, BookmarkColor>> { emptyMap() }

/** What those bookmarks look like (Settings → Reading → Bookmark). */
internal val LocalBookmarkDesign = staticCompositionLocalOf { BookmarkDesign.RIBBON }

/**
 * A page's bookmark in the reader's [design]. It drops in on a spring when the page is marked (`.marked`, 700 ms) and
 * is drawn as part of the page, so it turns with it.
 */
@Composable
internal fun Ribbon(color: Color, design: BookmarkDesign, modifier: Modifier = Modifier) {
    // Pages are recomposed as they turn; only a ribbon that appears on a page in view drops in.
    val drop = remember { Animatable(-1f) }
    LaunchedEffect(Unit) { drop.animateTo(0f, tween(DROP_MS, easing = Motion.Spring)) }
    val dropping = modifier.graphicsLayer { translationY = drop.value * size.height * DROP_REACH }
    val picture = design.picture
    if (picture == null) {
        Canvas(dropping.size(RIBBON_WIDTH, RIBBON_HEIGHT)) { silk(color, size) }
    } else {
        PaintedBookmark(color, picture, dropping)
    }
}

/** One of our painted bookmarks, with the mark's own colour as a narrow ribbon showing under it. */
@Composable
private fun PaintedBookmark(color: Color, @DrawableRes picture: Int, modifier: Modifier) {
    Box(modifier.size(PAINTED_WIDTH, PAINTED_HEIGHT + TAIL_SHOWS)) {
        Canvas(Modifier.align(Alignment.BottomCenter).size(TAIL_WIDTH, TAIL_HEIGHT)) { silk(color, size) }
        Image(painterResource(picture), contentDescription = null, Modifier.size(PAINTED_WIDTH, PAINTED_HEIGHT))
    }
}

/**
 * The mock's ribbon (`.ribbon`): a flat, solid silk ribbon with a swallowtail notch, with a soft drop shadow under it
 * (`drop-shadow(0 4px 6px rgba(0,0,0,.4))`, drawn as two offset copies rather than a blur).
 */
private fun DrawScope.silk(color: Color, size: Size) {
    val ribbon = ribbonPath(size, size.height * NOTCH_DEPTH)
    drawPath(Path().apply { addPath(ribbon, Offset(0f, 2 * SHADOW_STEP.toPx())) }, Color.Black.copy(alpha = SHADOW_FAR))
    drawPath(Path().apply { addPath(ribbon, Offset(0f, SHADOW_STEP.toPx())) }, Color.Black.copy(alpha = SHADOW_NEAR))
    drawPath(ribbon, color)
}

private const val DROP_MS = 700
private val RIBBON_WIDTH = 22.dp
private val RIBBON_HEIGHT = 62.dp

/** A painted bookmark is a little larger than the ribbon, so its picture can be made out. */
private val PAINTED_WIDTH = 28.dp
private val PAINTED_HEIGHT = 77.dp
private val TAIL_WIDTH = 10.dp
private val TAIL_HEIGHT = 30.dp
private val TAIL_SHOWS = 13.dp

/** The notch is the bottom 20% (`polygon(... 50% 80% ...)`). */
private const val NOTCH_DEPTH = 0.2f

/** Hidden, the ribbon sits 110% of its height up (`translateY(-110%)`). */
private const val DROP_REACH = 1.1f
private val SHADOW_STEP = 2.dp
private const val SHADOW_FAR = 0.14f
private const val SHADOW_NEAR = 0.16f
