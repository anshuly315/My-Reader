// The spine and sheen are the mock's CSS gradient stops, read as a table; the file holds the cover and its badges.
@file:Suppress("MagicNumber", "MatchingDeclarationName")

package com.flowfolio.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The small marks a cover carries at its bottom right (`.cov .bdg`, ADR-0052). */
enum class CoverBadge(val glyph: Glyph) {
    DYNAMIC_FLOW(Glyph.DynamicFlow),
    BOOKMARKED(Glyph.Bookmark),
    FAVORITE(Glyph.StarFilled)
}

/**
 * A book's cover, the same everywhere (`.cov`, ADR-0052): 2:3, with the spine's lit edge and shade on the left, a
 * faint sheen across, a soft drop shadow, and [badges] at the bottom right. The face is the book's own cover image or
 * the generated one ([FlatCover]). [Book3D] stays for the transitions that fly a book.
 *
 * Give it a width; the height follows the 2:3 aspect. [badgeSize] scales the badges for very small covers.
 */
@Composable
fun BookCover(
    face: BookFace,
    modifier: Modifier = Modifier,
    badges: Set<CoverBadge> = emptySet(),
    badgeSize: Dp = 20.dp
) {
    BookShell(modifier) {
        FlatCover(face, Modifier.fillMaxSize())
        if (badges.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(end = badgeSize * 0.3f, bottom = badgeSize * 0.25f),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                CoverBadge.entries.filter { it in badges }.forEach { badge ->
                    Box(
                        Modifier
                            .size(badgeSize)
                            .background(Color.Black.copy(alpha = BADGE_ALPHA), RoundedCornerShape(badgeSize * 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        FlowFolioGlyph(badge.glyph, null, color = Color.White, size = badgeSize * 0.6f, glow = false)
                    }
                }
            }
        }
    }
}

/**
 * A closed book lying face up, for whatever [face] is drawn on its cover: the spine on the left, the page block
 * showing under the right and bottom edges, and its shadow. Every book in the app is drawn by it, whether its cover
 * is on the phone or comes from a catalog. Give it a width; the height follows the 2:3 aspect.
 */
@Composable
fun BookShell(modifier: Modifier = Modifier, face: @Composable BoxScope.() -> Unit) {
    val r = LocalCoverRadius.current.dp
    val shape = RoundedCornerShape(topStart = r / 2, bottomStart = r / 2, topEnd = r, bottomEnd = r)
    Box(
        modifier
            .aspectRatio(COVER_ASPECT)
            .softShadow(shape, Color.Black.copy(alpha = 0.45f), blur = 22.dp, offsetY = 14.dp, spread = (-12).dp)
            .softShadow(shape, Color.Black.copy(alpha = 0.18f), blur = 5.dp, offsetY = 2.dp)
            .pageBlock(r, FlowFolio.palette.dark)
            .clip(shape)
    ) {
        Box(Modifier.fillMaxSize(), content = face)
        Box(Modifier.fillMaxSize().spineAndSheen())
    }
}

/**
 * The edges of the pages, a sliver past the cover on the right and at the foot, with a few leaves ruled on them. Drawn
 * outside the book's own bounds, into the gap every row of books leaves, so no layout moves for it.
 */
private fun Modifier.pageBlock(corner: Dp, dark: Boolean): Modifier = drawWithCache {
    val out = PAGES_OUT.toPx()
    val radius = CornerRadius(corner.toPx())
    val paper = if (dark) PAGES_DARK else PAGES_LIGHT
    val leaf = Color.Black.copy(alpha = if (dark) 0.34f else 0.16f)
    val hair = 0.6.dp.toPx()
    onDrawBehind {
        val inset = out * 1.2f
        drawRoundRect(
            paper,
            Offset(size.width / 2, inset),
            Size(size.width / 2 + out, size.height - inset + out),
            radius
        )
        drawRoundRect(paper, Offset(out, size.height / 2), Size(size.width - out, size.height / 2 + out), radius)
        listOf(0.45f, 0.85f).forEach { at ->
            val x = size.width + out * at
            drawLine(leaf, Offset(x, inset + radius.x), Offset(x, size.height - radius.x / 2), hair)
            val y = size.height + out * at
            drawLine(leaf, Offset(out + radius.x / 2, y), Offset(size.width - radius.x / 2, y), hair)
        }
    }
}

private val PAGES_OUT = 3.dp
private val PAGES_LIGHT = Color(0xFFF6EDDA)
private val PAGES_DARK = Color(0xFFB9AD98)

/**
 * The spine (`inset 3px 0 0 rgba(255,255,255,.16), inset 7px 0 9px -2px rgba(0,0,0,.28)`) and the sheen
 * (`linear-gradient(115deg, white .14, transparent 38%, transparent 70%, black .12)`), drawn over the face.
 */
private fun Modifier.spineAndSheen(): Modifier = drawWithCache {
    val lit = 3.dp.toPx()
    val shade = 9.dp.toPx()
    val spineShade = Brush.horizontalGradient(
        0f to Color.Black.copy(alpha = 0.28f),
        1f to Color.Transparent,
        startX = lit,
        endX = lit + shade
    )
    val sheen = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.14f),
        0.38f to Color.Transparent,
        0.7f to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.12f),
        start = Offset(0f, size.height * SHEEN_TILT),
        end = Offset(size.width, size.height * (1f - SHEEN_TILT))
    )
    onDrawBehind {
        drawRect(sheen)
        drawRect(spineShade, Offset(lit, 0f), Size(shade, size.height))
        drawRect(Color.White.copy(alpha = 0.16f), Offset.Zero, Size(lit, size.height))
    }
}

/** Width over height of every cover (2:3). */
const val COVER_ASPECT = 2f / 3f

private const val BADGE_ALPHA = 0.42f
private const val SHEEN_TILT = 0.2f
