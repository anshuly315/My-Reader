@file:Suppress("MagicNumber") // the cloths, and where the light falls on a rounded spine

package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * A book standing on its side, seen from its spine: bound in cloth of its own [cloth] colour, rounded by the light,
 * with gilt lines, its [title] running down it and its [author] at the foot where the spine is wide enough. As wide
 * and tall as it is given. The words are drawn, so whoever places it names the book for a screen reader.
 */
@Composable
fun BookSpine(title: String, author: String?, cloth: SpineCloth, modifier: Modifier = Modifier) {
    val words = rememberTextMeasurer(cacheSize = 2)
    val weave = ImageBitmap.imageResource(R.drawable.cabinet_cloth)
    Spacer(
        modifier.drawWithCache {
            val look = SpineWords(words, title, author, cloth.ink, size, this)
            val threads = ShaderBrush(ImageShader(weave, TileMode.Repeated, TileMode.Repeated))
            val round = CornerRadius(2.dp.toPx())
            onDrawBehind {
                drawRoundRect(cloth.color, cornerRadius = round)
                drawRoundRect(threads, cornerRadius = round)
                drawRoundRect(ROUNDED, cornerRadius = round)
                val ends = Brush.verticalGradient(
                    0f to shade(.45f),
                    .02f to shade(.08f),
                    .05f to shade(0f),
                    .9f to shade(.08f),
                    .98f to shade(.2f),
                    1f to shade(.5f)
                )
                drawRoundRect(ends, cornerRadius = round)
                gilt(cloth.ink)
                look.draw(this)
            }
        }
    )
}

/** The four lines pressed across a spine. */
private fun DrawScope.gilt(ink: Color) {
    val line = 1.dp.toPx()
    val inset = size.width * .13f
    val across = Size(size.width - inset * 2, line)
    listOf(.055f, .075f, NAME_LINE, .945f).forEach { at ->
        drawRect(shade(.35f), Offset(inset, size.height * at + line * .7f), across)
        drawRect(ink.copy(alpha = .85f), Offset(inset, size.height * at), across)
    }
}

/** What is printed on a spine [size] big, laid out once. */
private class SpineWords(
    private val measurer: TextMeasurer,
    title: String,
    author: String?,
    private val ink: Color,
    private val size: Size,
    private val density: Density
) {
    private val room = size.height * (NAME_LINE - TITLE_FROM) * .95f
    private val title: TextLayoutResult
    private val author: TextLayoutResult?

    init {
        with(density) {
            // As big as the spine allows, whatever the phone's text size: a longer word is no use on a thin book.
            val big = minOf(18.dp.toPx(), size.width * .46f)
            // A long title is set smaller, up to a point; then on two lines where the spine is thick enough for them;
            // and only then cut short.
            val whole = line(title, big, null, FlowFolioType.sectionTitle).size.width
            val fit = room / whole.coerceAtLeast(1)
            val two = minOf(13.dp.toPx(), size.width * .27f)
            val lines = if (fit < SMALLEST && two >= 8.dp.toPx()) 2 else 1
            val px = if (lines == 2) two else big * fit.coerceIn(SMALLEST, 1f)
            this@SpineWords.title = line(title, px, room, FlowFolioType.sectionTitle, lines)
            val small = minOf(8.dp.toPx(), size.width * .27f)
            this@SpineWords.author = author?.takeIf { small >= 6.dp.toPx() }
                ?.let { line(it, small, size.width, FlowFolioType.tileDetail) }
                ?.takeIf { it.size.width <= size.width * .8f }
        }
    }

    fun draw(scope: DrawScope) = with(scope) {
        val shadow = Shadow(shade(if (ink.luminance() > .4f) .6f else 0f), Offset(1f, 1f), 1.5f)
        // Turned a quarter to the right, so that it reads from the top down, as English spines do.
        val middle = size.height * (TITLE_FROM + NAME_LINE) / 2
        withTransform({
            translate((size.width + title.size.height) / 2, middle - title.size.width / 2)
            rotate(90f, Offset.Zero)
        }) { drawText(title, ink, shadow = shadow) }
        author?.let {
            val y = size.height * (NAME_LINE + .945f) / 2 - it.size.height / 2
            drawText(it, ink.copy(alpha = .92f), Offset((size.width - it.size.width) / 2, y))
        }
    }

    /** [text] at [px] on so many [lines], cut short where it is longer than [room]. */
    private fun line(text: String, px: Float, room: Float?, style: TextStyle, lines: Int = 1) = with(density) {
        measurer.measure(
            text,
            style.copy(fontSize = px.toSp(), lineHeight = (px * 1.25f).toSp(), textAlign = TextAlign.Center),
            overflow = TextOverflow.Ellipsis,
            maxLines = lines,
            softWrap = lines > 1,
            constraints = Constraints(maxWidth = room?.toInt()?.coerceAtLeast(1) ?: Constraints.Infinity)
        )
    }
}

/** What a spine is bound in: its [color], and the [ink] its words are pressed in. */
data class SpineCloth(val color: Color, val ink: Color) {
    companion object {
        /**
         * The cloth for a book whose cover has the colours [cover]. One with no cover, or a cover that is only paper
         * (the first page of most PDFs), is bound in one of our own, always the same for the same [book]. Its words are
         * pressed in gilt, or in a dark ink where gilt would not show.
         */
        fun of(cover: BookColors?, book: String): SpineCloth {
            val own = CLOTHS[(book.hashCode() and Int.MAX_VALUE) % CLOTHS.size]
            val color = cover?.start?.takeIf { !it.isPaper() } ?: own
            return SpineCloth(color, if (contrast(GILT, color) < SHOWS) DARK_INK else GILT)
        }

        /** Nearly white, or a pale grey: the page itself, not a colour someone chose. */
        private fun Color.isPaper(): Boolean {
            val light = maxOf(red, green, blue)
            return light > .72f && light - minOf(red, green, blue) < .14f
        }

        private val GILT = Color(0xFFEED092)
        private val DARK_INK = Color(0xFF2A1A0C)
        private const val SHOWS = 3f
        internal val CLOTHS = listOf(
            0xFF2F5D43, 0xFF7C2F2A, 0xFF2D4F77, 0xFF4A2A22, 0xFFA06A28, 0xFF5A3A5E,
            0xFF1F6D72, 0xFF8D4A26, 0xFF3E4A2C, 0xFF2A3B5C, 0xFFD9C49A, 0xFF33291F
        ).map { Color(it) }
    }
}

/** A spine is rounded: brightest a third of the way across, with a crease at each side where the boards are hinged. */
private val ROUNDED = Brush.horizontalGradient(
    0f to shade(.55f),
    .06f to shade(.24f),
    .09f to shade(.4f),
    .13f to shade(.06f),
    .2f to Color.White.copy(alpha = .16f),
    .34f to Color.White.copy(alpha = .22f),
    .5f to Color.White.copy(alpha = .06f),
    .78f to shade(.14f),
    .88f to shade(.3f),
    .91f to shade(.5f),
    .95f to shade(.4f),
    1f to shade(.66f)
)

/** Where the title starts down a spine, and the line it ends at. */
private const val TITLE_FROM = .1f
private const val SMALLEST = .68f
private const val NAME_LINE = .8f
