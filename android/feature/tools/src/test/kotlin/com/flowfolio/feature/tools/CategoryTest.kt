package com.flowfolio.feature.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryTest {
    @Test
    fun `a folder's name gives its kind`() {
        assertEquals(Category.FICTION, Category.of("Short Stories"))
        assertEquals(Category.HISTORY, Category.of("World history"))
        assertEquals(Category.POETRY, Category.of("Poems"))
        assertEquals(Category.SPIRITUAL, Category.of("Religion & Spirituality"))
    }

    @Test
    fun `the narrower kind wins`() {
        assertEquals(Category.MYSTERY, Category.of("Crime Fiction"))
        assertEquals(Category.FICTION, Category.of("Science Fiction"))
    }

    @Test
    fun `other folders have none`() {
        assertNull(Category.of("Newest first"))
        assertNull(Category.of("Non-fiction"))
        assertNull(Category.of("Nonfiction"))
        assertNull(Category.of("Conscience"))
    }

    @Test
    fun `a kind's own search is found again as that kind`() {
        for (c in Category.entries) assertEquals(c, Category.of(c.search))
    }
}
