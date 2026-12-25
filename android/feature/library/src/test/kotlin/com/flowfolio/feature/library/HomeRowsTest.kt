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
        val austen = AuthorCount("Jane Austen", 3, listOf("Book 0", "Book 2", "Book 7"))
        assertEquals(listOf(austen, AuthorCount("H. G. Wells", 2, listOf("Book 1", "Book 6"))), top)
    }
}
