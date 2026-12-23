package com.flowfolio.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarkDesignTest {
    @Test
    fun `the plain ribbon is used until another is chosen`() {
        assertEquals(BookmarkDesign.RIBBON, Options.bookmarkDesign(emptyMap()))
    }

    @Test
    fun `every design reads back as it was saved`() {
        for (design in BookmarkDesign.entries) {
            assertEquals(design, Options.bookmarkDesign(mapOf(Options.BOOKMARK_DESIGN to design.name)))
        }
    }

    @Test
    fun `a design this version does not know is the plain ribbon`() {
        assertEquals(BookmarkDesign.RIBBON, Options.bookmarkDesign(mapOf(Options.BOOKMARK_DESIGN to "PEACOCK")))
    }
}
