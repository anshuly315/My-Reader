package com.flowfolio.core.pdf

import android.graphics.Bitmap
import com.flowfolio.core.model.PageRect
import com.flowfolio.core.model.PageSize
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A document read with its margins cut away or its pages turned, without a new file. Everything a page gives (its
 * size, picture, text and links) is as shown, so the reader needs to know nothing about it. Highlights are stored on
 * the printed page: [toShown] and [toPrinted] go between the two.
 */
class ViewedPdfDocument(private val inner: PdfDocument) : PdfDocument by inner {
    @Volatile
    private var turns = 0

    @Volatile
    private var crop = false

    private val lock = Mutex()
    private var usual: PageMarginsCut? = null
    private val own = ConcurrentHashMap<Int, Found>()

    /** A page's own margins; null [margins] for a blank page (a map cannot hold a null). */
    private class Found(val margins: PageMarginsCut?)

    /** Shows the pages after [turns] clockwise quarter turns, with their white margins cut away when [crop]. */
    fun show(turns: Int, crop: Boolean) {
        this.turns = turns
        this.crop = crop
    }

    /** How page [index] is shown now. */
    suspend fun view(index: Int): PageView {
        if (!crop) return PageView(turns = turns)
        val book = lock.withLock {
            usual ?: MarginFinder.usual(MarginFinder.samplePages(pageCount).mapNotNull { ownMargins(it) })
                .also { usual = it }
        }
        return PageView(MarginFinder.cut(ownMargins(index), book), turns)
    }

    suspend fun toShown(index: Int, rects: List<PageRect>): List<PageRect> = view(index).let { v ->
        if (v.plain) rects else rects.map(v::toShown)
    }

    suspend fun toPrinted(index: Int, rects: List<PageRect>): List<PageRect> = view(index).let { v ->
        if (v.plain) rects else rects.map(v::toPrinted)
    }

    override suspend fun pageSize(index: Int): PageSize {
        val size = inner.pageSize(index)
        val v = view(index)
        val w = size.widthPt * v.shownWidth
        val h = size.heightPt * v.shownHeight
        return if (v.sideways) PageSize(h, w) else PageSize(w, h)
    }

    override suspend fun render(index: Int, target: Bitmap, region: RenderRegion, tint: PageTint?) =
        inner.render(index, target, view(index).region(region), tint)

    override suspend fun links(index: Int): List<PdfLink> {
        val v = view(index)
        val links = inner.links(index)
        return if (v.plain) {
            links
        } else {
            links.map { l ->
                val r = v.toShown(PageRect(l.left, l.top, l.right, l.bottom))
                l.copy(left = r.left, top = r.top, right = r.right, bottom = r.bottom)
            }
        }
    }

    override suspend fun pageText(index: Int): PageText {
        val v = view(index)
        val text = inner.pageText(index)
        return if (v.plain) text else text.shown(v)
    }

    private suspend fun ownMargins(index: Int): PageMarginsCut? = own[index]?.margins
        ?: if (own.containsKey(index)) null else measure(index).also { own[index] = Found(it) }

    /** Draws page [index] small and looks for its white edges; a page that cannot be drawn keeps its margins. */
    private suspend fun measure(index: Int): PageMarginsCut? = try {
        val size = inner.pageSize(index)
        val h = (LOOK_PX * size.heightPt / size.widthPt).roundToInt().coerceIn(1, LOOK_PX * LOOK_TALLEST)
        val small = Bitmap.createBitmap(LOOK_PX, h, Bitmap.Config.ARGB_8888)
        try {
            inner.render(index, small)
            val pixels = IntArray(LOOK_PX * h)
            small.getPixels(pixels, 0, LOOK_PX, 0, 0, LOOK_PX, h)
            MarginFinder.of(pixels, LOOK_PX, h)
        } finally {
            small.recycle()
        }
    } catch (_: PdfException.PageError) {
        PageMarginsCut()
    }

    private companion object {
        /** Wide enough to see a page number, small enough to draw in a few milliseconds. */
        const val LOOK_PX = 200
        const val LOOK_TALLEST = 4
    }
}

/** The text with its characters where [view] shows them. */
internal fun PageText.shown(view: PageView): PageText {
    val moved = FloatArray(boxes.size) { -1f }
    for (i in 0 until boxes.size / PageText.FIELDS) {
        if (!hasBox(i)) continue
        val r = view.toShown(PageRect(left(i), top(i), right(i), bottom(i)))
        // A box is known by its left edge being on the page; a margin's edge can come out a hair below zero.
        floatArrayOf(r.left.coerceAtLeast(0f), r.top, r.right, r.bottom).copyInto(moved, i * PageText.FIELDS)
    }
    return PageText(text, moved)
}
