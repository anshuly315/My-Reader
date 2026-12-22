package com.flowfolio.feature.reader

import com.flowfolio.core.model.OutlineEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    private val outline = listOf(
        OutlineEntry(0, 0, "One"),
        OutlineEntry(1, 4, "One, part two"),
        OutlineEntry(0, 9, "Two"),
        OutlineEntry(0, -1, "No page")
    )

    @Test
    fun `minutes left count down to one, then nothing`() {
        assertEquals(10, Sleep.minutes(10 * Sleep.MINUTE_MS))
        assertEquals(10, Sleep.minutes(9 * Sleep.MINUTE_MS + 1))
        assertEquals(1, Sleep.minutes(1))
        assertEquals(0, Sleep.minutes(0))
    }

    @Test
    fun `it waits for the next whole minute`() {
        assertEquals(Sleep.MINUTE_MS, Sleep.untilNextMinute(10 * Sleep.MINUTE_MS))
        assertEquals(500, Sleep.untilNextMinute(2 * Sleep.MINUTE_MS + 500))
    }

    @Test
    fun `a chapter ends at the next chapter, not at a section`() {
        assertFalse(Sleep.endsChapter(outline, 3, 4))
        assertTrue(Sleep.endsChapter(outline, 8, 9))
        assertTrue("a blank page before the chapter was passed over", Sleep.endsChapter(outline, 7, 10))
        assertFalse(Sleep.endsChapter(outline, 9, 10))
    }

    @Test
    fun `a book without contents has no chapters to stop at`() {
        assertTrue(Sleep.knowsChapters(outline))
        assertFalse(Sleep.knowsChapters(emptyList()))
    }
}
