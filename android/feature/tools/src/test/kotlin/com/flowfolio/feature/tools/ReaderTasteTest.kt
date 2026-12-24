package com.flowfolio.feature.tools

import com.flowfolio.core.catalog.BookFile
import com.flowfolio.core.catalog.CatalogBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderTasteTest {
    private fun online(title: String, id: String = title) = CatalogBook(
        source = "gutenberg",
        id = id,
        title = title,
        authors = emptyList(),
        files = listOf(BookFile("https://example.org/$id.epub", "EPUB"))
    )

    @Test
    fun theShelvesComeFromTheSubjectsOfTheBooks() {
        val books = listOf(
            OwnedBook("Meditations", subjects = listOf("Ethics", "Stoics", "Life")),
            OwnedBook("The Hound", subjects = listOf("Detective and mystery stories"), liking = 3),
            OwnedBook("Untitled scan")
        )
        assertEquals(ExploreShelf.MYSTERY, shelvesFor(books).first())
        assertTrue(ExploreShelf.PHILOSOPHY in shelvesFor(books))
    }

    @Test
    fun aBookTheReaderLikedWeighsMoreThanOneTheyOnlyHave() {
        val poem = OwnedBook("Leaves", subjects = listOf("American poetry"))
        val travel = OwnedBook("Roughing It", subjects = listOf("Travel"))
        assertEquals(ExploreShelf.POETRY, shelvesFor(listOf(poem.copy(liking = 2), travel)).first())
        assertEquals(ExploreShelf.TRAVEL, shelvesFor(listOf(poem, travel.copy(liking = 2))).first())
    }

    @Test
    fun textbooksDoNotCrowdOutWhatIsReadForPleasure() {
        val study = List(2) { OwnedBook("Textbook of Surgery $it", subjects = listOf("Surgery")) }
        val novel = OwnedBook("Dracula", subjects = listOf("Horror tales"))
        assertEquals(ExploreShelf.STORIES, shelvesFor(study + novel).first())
    }

    @Test
    fun wordsInsideOtherWordsDoNotCount() {
        assertEquals(emptyList<ExploreShelf>(), shelvesFor(listOf(OwnedBook("Lovelace"), OwnedBook("Romeo"))))
        assertEquals(listOf(ExploreShelf.ANCIENT), shelvesFor(listOf(OwnedBook("A History of Rome"))))
    }

    @Test
    fun aLibraryThatSaysNothingGivesNoShelves() {
        assertEquals(emptyList<ExploreShelf>(), shelvesFor(emptyList()))
        assertEquals(emptyList<ExploreShelf>(), shelvesFor(listOf(OwnedBook("IMG_2024 0001"))))
    }

    @Test
    fun theRowTakesFromEveryShelfAndLeavesOutWhatTheReaderHas() {
        val first = listOf("Emma", "Persuasion", "Dracula").map(::online)
        val second = listOf("The Prince", "Dracula", "Republic").map { online(it, "2-$it") }
        val row = pick(listOf(first, second), listOf(OwnedBook("Emma: A Novel")), day = 5, max = 12)
        val titles = row.map { it.title }
        assertFalse("Emma" in titles)
        assertEquals("a book on two shelves shows once", 1, titles.count { it == "Dracula" })
        assertEquals(setOf("Persuasion", "Dracula", "The Prince", "Republic"), titles.toSet())
    }

    @Test
    fun theRowStaysTheSameAllDayAndChangesOvernight() {
        val shelf = listOf(('A'..'Z').map { online("Book $it") })
        assertEquals(pick(shelf, emptyList(), 100, 12), pick(shelf, emptyList(), 100, 12))
        assertNotEquals(pick(shelf, emptyList(), 100, 12), pick(shelf, emptyList(), 101, 12))
        assertEquals(12, pick(shelf, emptyList(), 100, 12).size)
        assertEquals(emptyList<CatalogBook>(), pick(emptyList(), emptyList(), 100, 12))
    }

    @Test
    fun theSameBookIsKnownUnderItsOtherSpellings() {
        assertEquals("frankenstein", plainTitle("Frankenstein; Or, The Modern Prometheus"))
        assertEquals("moby dick", plainTitle("Moby Dick; or, The Whale"))
        assertEquals(plainTitle("The Adventures of Sherlock Holmes"), plainTitle("Adventures of  Sherlock Holmes"))
        assertTrue("letters of any script are kept", plainTitle("गोदान").isNotEmpty())
    }
}
