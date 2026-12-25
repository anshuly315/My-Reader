package com.flowfolio.feature.library

import com.flowfolio.core.model.Shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfCountsTest {
    private val shelf = Shelf(id = 1, name = "Classics", bookIds = emptyList())

    @Test
    fun aShelfShowsOnlyWhatItHas() {
        val card = ShelfCard(shelf, books = emptyList(), annotationsCount = 4, dictionaryCount = 2)
        assertEquals(
            listOf(4 to R.string.stats_annotations, 2 to R.string.stats_words),
            shelfCounts(card).map { it.second to it.third }
        )
    }

    @Test
    fun anEmptyShelfHasNoNoughts() = assertTrue(shelfCounts(ShelfCard(shelf, books = emptyList())).isEmpty())
}
