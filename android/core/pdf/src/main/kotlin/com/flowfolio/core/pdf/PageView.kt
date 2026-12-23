package com.flowfolio.core.pdf

import com.flowfolio.core.model.PageRect
import kotlin.math.roundToInt

/** White margins of a page, as fractions of its width (left, right) and height (top, bottom). */
data class PageMarginsCut(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f) {
    /** The same margins after [turns] clockwise quarter turns: a page's bottom ends up on the left, and so on. */
    fun turned(turns: Int): PageMarginsCut = when (turns.mod(FULL_TURN)) {
        1 -> PageMarginsCut(bottom, left, top, right)
        2 -> PageMarginsCut(right, bottom, left, top)
        THREE_QUARTERS -> PageMarginsCut(top, right, bottom, left)
        else -> this
    }
}

/**
 * How a page is shown without changing the file: [cut] margins left out, then [turns] clockwise quarter turns. Places
 * on the page are fractions (0..1, top left origin), of the printed page or of the page as shown.
 */
data class PageView(val cut: PageMarginsCut = PageMarginsCut(), val turns: Int = 0) {
    private val width = (1f - cut.left - cut.right).coerceAtLeast(MIN_SIDE)
    private val height = (1f - cut.top - cut.bottom).coerceAtLeast(MIN_SIDE)

    val plain: Boolean get() = turns.mod(FULL_TURN) == 0 && cut == PageMarginsCut()

    /** Whether the page lies on its side: its shown width is the printed page's height. */
    val sideways: Boolean get() = turns.mod(2) == 1

    /** Share of the printed page's own width and height that is shown. */
    val shownWidth: Float get() = width
    val shownHeight: Float get() = height

    /** A place on the printed page, on the page as shown (outside 0..1 when it was cut away). */
    fun toShown(r: PageRect): PageRect {
        val left = (r.left - cut.left) / width
        val right = (r.right - cut.left) / width
        val top = (r.top - cut.top) / height
        val bottom = (r.bottom - cut.top) / height
        return when (turns.mod(FULL_TURN)) {
            1 -> PageRect(1f - bottom, left, 1f - top, right)
            2 -> PageRect(1f - right, 1f - bottom, 1f - left, 1f - top)
            THREE_QUARTERS -> PageRect(top, 1f - right, bottom, 1f - left)
            else -> PageRect(left, top, right, bottom)
        }
    }

    /** A place on the page as shown, on the printed page (what is stored with a highlight). */
    fun toPrinted(r: PageRect): PageRect {
        val back = when (turns.mod(FULL_TURN)) {
            1 -> PageRect(r.top, 1f - r.right, r.bottom, 1f - r.left)
            2 -> PageRect(1f - r.right, 1f - r.bottom, 1f - r.left, 1f - r.top)
            THREE_QUARTERS -> PageRect(1f - r.bottom, r.left, 1f - r.top, r.right)
            else -> r
        }
        return PageRect(
            cut.left + back.left * width,
            cut.top + back.top * height,
            cut.left + back.right * width,
            cut.top + back.bottom * height
        )
    }

    /** What to render of the whole turned page so that [region] of the page as shown lands in the bitmap. */
    fun region(region: RenderRegion): RenderRegion {
        if (plain) return region
        val c = cut.turned(turns)
        val fullWidth = (region.pageWidthPx / (1f - c.left - c.right).coerceAtLeast(MIN_SIDE)).roundToInt()
        val fullHeight = (region.pageHeightPx / (1f - c.top - c.bottom).coerceAtLeast(MIN_SIDE)).roundToInt()
        return RenderRegion(
            fullWidth.coerceAtLeast(1),
            fullHeight.coerceAtLeast(1),
            region.offsetX + (c.left * fullWidth).roundToInt(),
            region.offsetY + (c.top * fullHeight).roundToInt(),
            region.turns + turns.mod(FULL_TURN)
        )
    }
}

/**
 * Finds the white margins of a book's pages. A page's own margins alone would make every page a different size, so the
 * book's usual margins are cut, less where a page prints further out: no page ever loses anything printed on it.
 */
object MarginFinder {
    /**
     * The margins of one page drawn small as [pixels] (ARGB, [w] x [h]): what lies outside everything that differs
     * from the page's corners. A page with nothing on it, or with print to every edge, has no margins to cut.
     */
    @Suppress("ReturnCount") // a page with nothing to measure, or nothing on it
    fun of(pixels: IntArray, w: Int, h: Int): PageMarginsCut? {
        if (w <= 0 || h <= 0 || pixels.size < w * h) return null
        val paper = corners(pixels, w, h)
        var left = w
        var right = -1
        var top = h
        var bottom = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (kotlin.math.abs(luma(pixels[y * w + x]) - paper) <= NOISE) continue
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                bottom = y
            }
        }
        if (right < 0) return null
        return PageMarginsCut(
            left.toFloat() / w,
            top.toFloat() / h,
            (w - 1 - right).toFloat() / w,
            (h - 1 - bottom).toFloat() / h
        )
    }

    /** The book's usual margins: on each side, narrower than most of the [samples] have, so few pages differ. */
    fun usual(samples: List<PageMarginsCut>): PageMarginsCut {
        if (samples.isEmpty()) return PageMarginsCut()
        fun side(of: (PageMarginsCut) -> Float): Float = samples.map(of).sorted()[(samples.size - 1) / QUARTER]
        return PageMarginsCut(side { it.left }, side { it.top }, side { it.right }, side { it.bottom })
    }

    /** What to cut from a page with [own] margins (null: a blank page) in a book with [usual] ones. */
    fun cut(own: PageMarginsCut?, usual: PageMarginsCut): PageMarginsCut {
        fun side(book: Float, page: Float?): Float = (minOf(book, page ?: book) - BREATHING).coerceIn(0f, MOST)
        return PageMarginsCut(
            side(usual.left, own?.left),
            side(usual.top, own?.top),
            side(usual.right, own?.right),
            side(usual.bottom, own?.bottom)
        )
    }

    /** Pages to look at for the usual margins of a book: up to [SAMPLES], spread over it, odd and even alike. */
    fun samplePages(pageCount: Int): List<Int> = if (pageCount <= SAMPLES * 2) {
        (0 until pageCount).toList()
    } else {
        // An odd step, so left and right pages are both seen.
        val widest = (pageCount - 1) / (SAMPLES - 1)
        val step = if (widest % 2 == 0) widest - 1 else widest
        val start = (pageCount - 1 - step * (SAMPLES - 1)) / 2
        List(SAMPLES) { start + it * step }
    }

    /** The paper's lightness: the middle one of the four corners, so a mark in one of them does not count. */
    private fun corners(pixels: IntArray, w: Int, h: Int): Int =
        listOf(pixels[0], pixels[w - 1], pixels[(h - 1) * w], pixels[h * w - 1]).map(::luma).sorted()[2]

    @Suppress("MagicNumber") // the usual weights of red, green and blue in lightness, in 1/256ths
    private fun luma(c: Int): Int = ((c shr 16 and 0xFF) * 77 + (c shr 8 and 0xFF) * 150 + (c and 0xFF) * 29) shr 8

    /** How far from the paper's lightness still counts as paper: scans are never perfectly even. */
    private const val NOISE = 40
    private const val QUARTER = 4

    /** White left around the text, and the most cut from one side. */
    private const val BREATHING = 0.02f
    private const val MOST = 0.3f
    private const val SAMPLES = 12
}

private const val FULL_TURN = 4
private const val THREE_QUARTERS = 3
private const val MIN_SIDE = 0.1f
