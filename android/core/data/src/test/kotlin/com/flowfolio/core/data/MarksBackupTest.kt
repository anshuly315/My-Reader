package com.flowfolio.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarksBackupTest {
    private val folder = "content://sync"
    private val known = setOf("a", "b")

    private fun ribbon(book: String, page: Int, made: Long, locator: String = "", color: String = "TITLE") =
        listOf("B", book, page, locator, color, made).joinToString("\t")

    private fun highlight(book: String, page: Int, start: Int, made: Long, note: String = "") =
        listOf("H", book, page, "", "YELLOW", start, start + 9, "ten letters", "", note, "", made, made)
            .joinToString("\t")

    private fun after(vararg mine: String, at: Long = 100, memory: MarksBackup.Memory? = null) =
        MarksBackup.remember(folder, at, mine.toList(), memory, known)

    @Test
    fun aNewPhoneTakesEveryMarkOfTheBooksItHas() {
        val file = listOf(highlight("a", 3, 10, 1), ribbon("b", 4, 2), ribbon("elsewhere", 1, 3))
        assertEquals(file.take(2), MarksBackup.news(file, emptyList(), memory = null, known = known))
    }

    @Test
    fun aMarkDeletedHereStaysAway() {
        val gone = highlight("a", 3, 10, 1)
        val kept = ribbon("a", 4, 2)
        val memory = after(gone, kept)
        assertTrue(MarksBackup.news(listOf(gone, kept), listOf(kept), memory, known).isEmpty())
        // And at the sync after that, though this phone no longer had it at the last one.
        val later = after(kept, at = 200, memory = memory)
        assertTrue(MarksBackup.news(listOf(gone, kept), listOf(kept), later, known).isEmpty())
    }

    @Test
    fun aMarkMadeOnAnotherPhoneComesIn() {
        val mine = highlight("a", 3, 10, 1)
        val theirs = highlight("a", 8, 40, 5, note = "from the tablet")
        assertEquals(listOf(theirs), MarksBackup.news(listOf(mine, theirs), listOf(mine), after(mine), known))
    }

    @Test
    fun aMarkMadeAgainInTheSamePlaceIsNew() {
        val memory = after(ribbon("a", 4, 2))
        val again = ribbon("a", 4, 90)
        assertEquals(listOf(again), MarksBackup.news(listOf(again), emptyList(), memory, known))
    }

    @Test
    fun aBookPutBackGetsItsMarksBack() {
        val marks = listOf(highlight("a", 3, 10, 1), ribbon("a", 4, 2))
        val memory = after(*marks.toTypedArray())
        assertEquals(marks, MarksBackup.news(marks, emptyList(), memory, known, readded = setOf("a")))
        // A sync while the book is away forgets its marks too.
        val away = MarksBackup.remember(folder, 200, emptyList(), memory, known = setOf("b"))
        assertEquals(marks, MarksBackup.news(marks, emptyList(), away, known))
    }

    @Test
    fun anEpubMarkIsTheSameMarkOnAnotherPageAndInAnotherColour() {
        val here = ribbon("a", 12, 2, locator = "3:450")
        val there = ribbon("a", 31, 2, locator = "3:450", color = "GREEN")
        assertTrue(MarksBackup.news(listOf(there), listOf(here), memory = null, known = known).isEmpty())
    }

    @Test
    fun linesThatAreNotMarksAreLeftOut() {
        val broken = listOf("", "H\ta\t3", "X\ta\t3\t\tTITLE\t1", "B")
        assertTrue(MarksBackup.news(broken, emptyList(), memory = null, known = known).isEmpty())
    }

    @Test
    fun whatIsRememberedReadsBackTheSame() {
        val memory = after(highlight("a", 3, 10, 1), ribbon("b", 4, 2, locator = "3:450"))
        assertEquals(memory, MarksBackup.Memory.of(memory.text()))
        assertNull(MarksBackup.Memory.of(""))
    }
}
