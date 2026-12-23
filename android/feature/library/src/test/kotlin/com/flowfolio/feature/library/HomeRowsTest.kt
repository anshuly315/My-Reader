package com.flowfolio.feature.library

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRowsTest {
    @Test
    fun initialsTakeTheFirstAndLastName() {
        assertEquals("WS", authorInitials("William Shakespeare"))
        assertEquals("AD", authorInitials("Arthur Conan Doyle"))
        assertEquals("HO", authorInitials("Homer"))
        assertEquals("AJ", authorInitials("Austen, Jane"))
        assertEquals("", authorInitials("  "))
    }

    @Test
    fun authorsWithTheMostBooksComeFirst() {
        val books = listOf(
            "Jane Austen",
            "H. G. Wells",
            "jane  austen",
            null,
            " ",
            "Homer",
            "H. G. Wells",
            "Jane Austen"
        )
            .mapIndexed { i, author -> book("b$i", "Book $i").copy(author = author) }
        val top = topAuthors(books, 2)
        assertEquals(listOf(AuthorCount("Jane Austen", 3), AuthorCount("H. G. Wells", 2)), top)
    }
}
