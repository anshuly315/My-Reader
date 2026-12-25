package com.flowfolio.feature.tools

import com.flowfolio.core.catalog.AudioBook
import com.flowfolio.core.catalog.AudioTrack
import com.flowfolio.core.catalog.CatalogBook
import org.junit.Assert.assertEquals
import org.junit.Test

class ListenTimesTest {
    private val book = AudioBook(
        CatalogBook("librivox", "x", "X", emptyList()),
        listOf(AudioTrack("1", "a", 100), AudioTrack("2", "b", 300))
    )

    @Test
    fun aClockShowsHoursOnlyWhenThereAreAny() {
        assertEquals("0:07", clock(7))
        assertEquals("10:36", clock(636))
        assertEquals("1:04:07", clock(3847))
    }

    @Test
    fun aLengthIsInWords() {
        assertEquals("42 min", length(42 * 60 + 10))
        assertEquals("10 h 18 min", length(10 * 3600 + 18 * 60))
    }

    @Test
    fun aSpeedDropsItsEmptyDecimals() {
        assertEquals(listOf("1×", "1.25×", "1.5×", "2×"), listOf(1f, 1.25f, 1.5f, 2f).map(::speed))
    }

    @Test
    fun howFarThroughCountsTheChaptersBefore() {
        assertEquals(0.5f, Heard(book, 1, 100_000).fraction, 0.001f)
        assertEquals(0f, Heard(book, 0, 0).fraction, 0.001f)
    }

    @Test
    fun everyBookKeepsItsPlaceHoweverManyFollow() {
        val all = (1..30).map { n -> Heard(book.copy(book = book.book.copy(id = "$n")), 1, n, n.toLong()) }
        val kept = all.fold(emptyList<Heard>()) { list, heard -> list.heardNow(heard) }
        assertEquals(all.reversed(), kept)
        val again = all.first().copy(index = 0, position = 5)
        assertEquals(listOf(again) + all.drop(1).reversed(), kept.heardNow(again))
    }

    @Test
    fun aPlaceIsReadBackAsItWasWritten() {
        val heard = Heard(book, 1, 42_000, 1_700_000_000_000)
        assertEquals(heard, book.heardAt(heard.placeText()))
        listOf("", "1,2", "2,0,0", "-1,0,0", "x,y,z").forEach { assertEquals(it, null, book.heardAt(it)) }
    }

    @Test
    fun aCallThatEndsAfterTheSleepTimerLeavesTheBookAsleep() {
        assertEquals(true, Listening(book, 0, sleepAt = 1_000).sleptBy(1_000))
        assertEquals(false, Listening(book, 0, sleepAt = 1_000).sleptBy(999))
        assertEquals(false, Listening(book, 0).sleptBy(5))
    }

    @Test
    fun aSleepTimerThatRanOutWhilePausedIsOver() {
        val paused = Listening(book, 0, sleepAt = 1_000)
        assertEquals(null, paused.awakeAt(1_000).sleepAt)
        assertEquals(1_000L, paused.awakeAt(999).sleepAt)
        assertEquals(Listening(book, 0), Listening(book, 0).awakeAt(5))
    }

    @Test
    fun aCoverIsShrunkOnlyWhileItStaysSharp() {
        assertEquals(listOf(1, 1, 1, 2, 4), listOf(0, 200, 1_279, 1_280, 3_000).map(::coverSample))
    }
}
