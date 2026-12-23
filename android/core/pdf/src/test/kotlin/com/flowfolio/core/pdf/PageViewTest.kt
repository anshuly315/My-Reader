package com.flowfolio.core.pdf

import com.flowfolio.core.model.PageRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageViewTest {
    private val cut = PageMarginsCut(0.1f, 0.2f, 0.15f, 0.05f)

    @Test
    fun `a quarter turn puts the printed page where PDFium draws it`() {
        // Measured with PDFium: 20..60 x 40..100 on a 200 x 400 page lands at 300..360 x 20..60 of 400 x 200.
        val shown = PageView(turns = 1).toShown(PageRect(0.1f, 0.1f, 0.3f, 0.25f))
        near(PageRect(0.75f, 0.1f, 0.9f, 0.3f), shown)
        near(PageRect(0.1f, 0.7f, 0.25f, 0.9f), PageView(turns = 3).toShown(PageRect(0.1f, 0.1f, 0.3f, 0.25f)))
    }

    @Test
    fun `places go to the page as shown and back in every turn`() {
        val r = PageRect(0.25f, 0.3f, 0.5f, 0.45f)
        for (turns in 0..3) {
            val view = PageView(cut, turns)
            near(r, view.toPrinted(view.toShown(r)))
        }
    }

    @Test
    fun `a place and its pixels agree when cut and turned`() {
        val r = PageRect(0.25f, 0.3f, 0.5f, 0.45f)
        for (turns in 0..3) {
            val view = PageView(cut, turns)
            val region = view.region(RenderRegion(3000, 4000))
            // On the whole turned page as rendered, less the offset: where the reader draws a highlight.
            val whole = PageView(turns = turns).toShown(r)
            val shown = view.toShown(r)
            assertEquals(shown.left * 3000, whole.left * region.pageWidthPx - region.offsetX, 2f)
            assertEquals(shown.bottom * 4000, whole.bottom * region.pageHeightPx - region.offsetY, 2f)
            assertEquals(turns, region.turns)
        }
    }

    @Test
    fun `an unchanged page renders as asked`() {
        val tile = RenderRegion(3000, 4000, 512, 1024)
        assertEquals(tile, PageView().region(tile))
    }

    @Test
    fun `margins are what lies outside the print`() {
        val w = 100
        val h = 200
        val pixels = IntArray(w * h) { WHITE }
        for (y in 20 until 150) for (x in 10 until 80) pixels[y * w + x] = BLACK
        assertEquals(PageMarginsCut(0.1f, 0.1f, 0.2f, 0.25f), MarginFinder.of(pixels, w, h))
        assertNull("a blank page has no print", MarginFinder.of(IntArray(w * h) { WHITE }, w, h))
    }

    @Test
    fun `one full page picture does not stop the book from being cut, and is not cut itself`() {
        val usual = MarginFinder.usual(List(9) { PageMarginsCut(0.12f, 0.1f, 0.12f, 0.1f) } + PageMarginsCut())
        assertEquals(0.12f, usual.left, 0.001f)
        assertEquals(PageMarginsCut(), MarginFinder.cut(PageMarginsCut(), usual))
        // A page with wider margins than usual is cut like the others, so the text keeps one size.
        assertEquals(0.10f, MarginFinder.cut(PageMarginsCut(0.25f, 0.3f, 0.25f, 0.6f), usual).left, 0.001f)
        assertEquals(0.10f, MarginFinder.cut(null, usual).left, 0.001f)
    }

    @Test
    fun `sampled pages are in the book and see both sides of a spread`() {
        for (count in listOf(0, 1, 5, 12, 13, 24, 25, 300, 959)) {
            val pages = MarginFinder.samplePages(count)
            assertTrue("$count: $pages", pages.all { it in 0 until count } && pages.size == pages.toSet().size)
            if (count > 40) assertEquals("$count", 2, pages.map { it % 2 }.toSet().size)
        }
    }

    @Test
    fun `text moves with the page and line breaks keep no box`() {
        val text = PageText("a\n", floatArrayOf(0.1f, 0.2f, 0.2f, 0.3f, -1f, -1f, -1f, -1f)).shown(PageView(cut))
        assertEquals(0f, text.left(0), 0.001f)
        assertEquals(0f, text.top(0), 0.001f)
        assertTrue(!text.hasBox(1))
    }

    private fun near(expected: PageRect, actual: PageRect) {
        assertEquals(expected.left, actual.left, 0.001f)
        assertEquals(expected.top, actual.top, 0.001f)
        assertEquals(expected.right, actual.right, 0.001f)
        assertEquals(expected.bottom, actual.bottom, 0.001f)
    }

    private companion object {
        const val WHITE = -1
        const val BLACK = -0x1000000
    }
}
