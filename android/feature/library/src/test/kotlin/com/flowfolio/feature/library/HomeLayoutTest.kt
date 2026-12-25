package com.flowfolio.feature.library

import com.flowfolio.core.model.Options
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    private fun HomeLayout.after(change: Pair<String, String>, options: Map<String, String> = emptyMap()) =
        HomeLayout.of(options + change)

    @Test
    fun withNothingSavedEveryPartIsShownAndOpen() {
        val layout = HomeLayout.of(emptyMap())
        assertEquals(HomePart.entries, layout.shown)
        assertTrue(layout.usual && layout.folded.isEmpty())
        assertEquals(HomeBooks.RECENT, layout.books)
    }

    @Test
    fun partsAreHiddenShownAndFolded() {
        val hidden = HomeLayout().let { it.after(it.show(HomePart.AUTHORS, false)) }
        assertFalse(HomePart.AUTHORS in hidden.shown)
        assertFalse(hidden.usual)
        assertEquals(HomePart.entries, hidden.after(hidden.show(HomePart.AUTHORS, true)).shown)
        val folded = HomeLayout().let { it.after(it.fold(HomePart.BOOKS)) }
        assertEquals(setOf(HomePart.BOOKS), folded.folded)
        assertTrue(folded.after(folded.fold(HomePart.BOOKS)).folded.isEmpty())
    }

    @Test
    fun partsMoveOnePlaceAndStayAtTheEnds() {
        val usual = HomeLayout()
        val moved = usual.after(usual.move(HomePart.BOOKS, -1))
        assertEquals(listOf(HomePart.BOOKS, HomePart.TODAY), moved.order.take(2))
        assertEquals(usual.order, usual.after(usual.move(HomePart.TODAY, -1)).order)
        assertEquals(usual.order, usual.after(usual.move(HomePart.MORE, 1)).order)
    }

    @Test
    fun aSavedOrderSurvivesNamesItDoesNotKnow() {
        val layout = HomeLayout.of(mapOf(Options.HOME_ORDER to "LINE,GONE,BOOKS", Options.HOME_BOOKS to "GONE"))
        assertEquals(listOf(HomePart.LINE, HomePart.BOOKS, HomePart.TODAY), layout.order.take(3))
        assertEquals(HomePart.entries.toSet(), layout.order.toSet())
        assertEquals(HomeBooks.RECENT, layout.books)
    }
}
