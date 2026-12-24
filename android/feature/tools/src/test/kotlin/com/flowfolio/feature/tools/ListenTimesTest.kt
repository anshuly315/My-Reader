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
}
