package com.flowfolio.feature.library

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** How much a book in a row can say, by how many share the row. */
class TileRoomTest {
    @Test
    fun narrowBooksGoWithoutTheirTitles() {
        assertEquals(listOf(2, 2, 1, 0, 0), listOf(3, 4, 5, 6, 8).map { titleLines(it, wide = false) })
        assertEquals(listOf(2, 1, 1, 0), listOf(4, 6, 8, 9).map { titleLines(it, wide = true) })
    }

    @Test
    fun aPhoneShowsTwoCardsAcrossAndAWideScreenMore() {
        assertEquals(2, cardsAcross(3, 405.dp))
        assertEquals(1, cardsAcross(1, 405.dp))
        assertEquals(5, cardsAcross(6, 752.dp))
        assertEquals(1, cardsAcross(3, 120.dp))
    }
}
