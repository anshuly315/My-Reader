package com.flowfolio.core.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingHistoryTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 3, 30)

    private fun at(day: LocalDate, hour: Int, minute: Int = 0) =
        LocalDateTime.of(day.year, day.month, day.dayOfMonth, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun read(day: LocalDate, minutes: Int, book: String = "a") =
        at(day, 9).let { ReadingSpan(book, it, it + minutes * MINUTE) }

    private fun history(vararg spans: ReadingSpan) = ReadingHistory.of(spans.toList(), at(today, 12), zone)

    @Test
    fun readingPastMidnightCountsForBothDays() {
        val night = ReadingSpan("a", at(today.minusDays(1), 23, 30), at(today, 0, 45))
        val h = history(night)
        assertEquals(30 * MINUTE, h.millisOn(today.minusDays(1)))
        assertEquals(45 * MINUTE, h.millisOn(today))
    }

    /** 29 March 2026 has 23 hours in Berlin. */
    @Test
    fun aShortDayDoesNotBreakTheStreak() {
        val h = history(*Array(4) { read(today.minusDays(it.toLong()), 5) })
        assertEquals(4, h.streak)
        assertEquals(4, h.longestStreak)
    }

    @Test
    fun todayUnreadKeepsTheStreakAndTheLongestIsRemembered() {
        val h = history(
            read(today.minusDays(1), 5),
            read(today.minusDays(2), 5),
            read(today.minusDays(10), 5),
            read(today.minusDays(11), 5),
            read(today.minusDays(12), 5)
        )
        assertEquals(2, h.streak)
        assertEquals(3, h.longestStreak)
    }

    @Test
    fun aGlanceIsNotADayOfReading() {
        val start = at(today, 9)
        val h = history(ReadingSpan("a", start, start + 20_000))
        assertFalse(h.readOn(today))
        assertEquals(0, h.streak)
    }

    @Test
    fun aMonthsBooksAreTheMostReadFirst() {
        val march = YearMonth.of(2026, 3)
        val h = history(read(today, 5), read(today, 20, "b"), read(LocalDate.of(2026, 2, 3), 90))
        assertEquals(listOf("b" to 20 * MINUTE, "a" to 5 * MINUTE), h.books(march))
        assertEquals(1, h.daysRead(march))
        assertEquals(YearMonth.of(2026, 2), h.firstMonth)
        assertEquals(115 * MINUTE, h.millis(LocalDate.of(2026, 1, 1), today))
    }

    @Test
    fun nothingReadYet() {
        val h = history()
        assertEquals(0, h.longestStreak)
        assertEquals(YearMonth.from(today), h.firstMonth)
        assertTrue(h.books(YearMonth.from(today)).isEmpty())
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
