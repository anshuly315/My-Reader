package com.flowfolio.feature.library

import com.flowfolio.core.data.ReadingQuotes
import com.flowfolio.core.model.Annotation
import com.flowfolio.core.model.HighlightColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeptLineTest {
    private val book = book("b", "Meditations")

    private fun mark(id: Long, text: String, bookId: String = "b") = Annotation(
        id = id,
        bookId = bookId,
        page = 1,
        label = null,
        start = 0,
        end = text.length,
        text = text,
        rects = emptyList(),
        color = HighlightColor.entries.first(),
        note = null,
        createdAtMillis = 0,
        updatedAtMillis = 0
    )

    @Test
    fun theLineIsOneTheReaderKept() {
        val marks = listOf(mark(1, "Waste no more time arguing\nwhat a good man should be."), mark(2, "stoic"))
        val line = keptLine(marks, listOf(book), day = 4)
        assertEquals("Waste no more time arguing what a good man should be.", line.text)
        assertEquals("Meditations", line.from)
        assertEquals(book, line.book)
    }

    @Test
    fun eachDayTurnsToTheNextLine() {
        val marks = listOf(mark(1, "The first line that was kept."), mark(2, "The second line that was kept."))
        assertEquals("The first line that was kept.", keptLine(marks, listOf(book), 10).text)
        assertEquals("The second line that was kept.", keptLine(marks, listOf(book), 11).text)
        assertEquals("The first line that was kept.", keptLine(marks, listOf(book), 12).text)
    }

    @Test
    fun withoutAHighlightItIsALineAboutReading() {
        val none = keptLine(emptyList(), emptyList(), 3)
        assertEquals(ReadingQuotes.all[3].quote, none.text)
        assertNull(none.book)
        val orphan = keptLine(listOf(mark(1, "A line from a book that is gone.", "gone")), listOf(book), 3)
        assertNull("a book no longer in the library is not quoted", orphan.book)
    }

    @Test
    fun theGreetingKnowsTheHour() {
        assertEquals(R.string.home_night, greeting(1))
        assertEquals(R.string.home_morning, greeting(4))
        assertEquals(R.string.home_afternoon, greeting(12))
        assertEquals(R.string.home_evening, greeting(22))
        assertEquals(R.string.home_night, greeting(23))
        assertEquals(R.string.home_night_line, greetingLine(2))
        assertEquals(R.string.home_morning_line, greetingLine(9))
    }
}
