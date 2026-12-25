package com.flowfolio.feature.library

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What stands on each shelf of the bookcase when its books are on their side. */
class SpinesTest {
    private fun items(count: Int, pages: Int = 300) = List(count) { LibraryItem(book("b$it").copy(pageCount = pages)) }

    @Test
    fun everyBookIsOnAShelfOnceAndInOrder() {
        val items = items(60)
        val rows = spineRows(items, room = 320.dp, tall = 150.dp, facing = null)
        assertEquals(items.map { it.book.id }, rows.flatten().map { it.item.book.id })
        assertTrue("${rows.size} shelves", rows.size > 1)
    }

    @Test
    fun noShelfIsFullerThanItsRoomAndNoBookTallerThanIt() {
        spineRows(items(60, pages = 1200), room = 320.dp, tall = 150.dp, facing = "b3").forEach { row ->
            val wide = row.fold(0.dp) { sum, spine -> sum + spine.room } + BETWEEN * (row.size - 1)
            assertTrue("$wide", wide <= 320.dp)
            assertTrue(row.all { it.height <= 150.dp })
        }
    }

    @Test
    fun aBookWiderThanTheShelfStillStandsSomewhere() {
        assertEquals(listOf(1, 1), spineRows(items(2), room = 10.dp, tall = 150.dp, facing = null).map { it.size })
    }

    @Test
    fun onlyTheBookBeingReadFacesOut() {
        val shelf = spineRows(items(5), room = 320.dp, tall = 150.dp, facing = "b2").flatten()
        assertEquals(listOf("b2"), shelf.filter { it.faces }.map { it.item.book.id })
        assertEquals(100f, shelf[2].width.value, 0.01f)
    }

    @Test
    fun aLongerBookIsThicker() {
        assertEquals(0f, thickness(4, 0.5f), 0f)
        assertEquals(1f, thickness(5000, 0.5f), 0f)
        assertTrue(thickness(900, 0.5f) > thickness(120, 0.5f))
        assertEquals("pages not counted yet", 0.5f, thickness(0, 0.5f), 0f)
    }

    @Test
    fun aThinBookCanStillBeTapped() {
        assertEquals(24.dp, spineRows(items(1, pages = 8), 320.dp, 100.dp, null).single().single().width)
    }

    @Test
    fun aSpineNamesItsAuthorByTheFamilyName() {
        fun named(author: String?) = book("a").copy(author = author).spineAuthor()
        assertEquals("Austen", named("Jane Austen"))
        assertEquals("Austen", named("Austen, Jane"))
        assertEquals("Marx", named("Karl Marx; Friedrich Engels"))
        assertNull(named(null))
        assertNull(named("  "))
    }
}
