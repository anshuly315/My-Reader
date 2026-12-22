package com.flowfolio.core.data

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** One stretch of reading: [bookId] from [startedAt] to [endedAt], in epoch milliseconds. */
data class ReadingSpan(val bookId: String, val startedAt: Long, val endedAt: Long)

/**
 * What the reader read on which day: the statistics page, its calendar and Home's week come from this. A stretch that
 * runs past midnight counts towards both days. A day counts as read with at least a minute, as the streak has it
 * ([ReadingStreak]).
 */
class ReadingHistory(private val days: Map<LocalDate, Map<String, Long>>, val today: LocalDate) {
    /** Time read on [day], in milliseconds. */
    fun millisOn(day: LocalDate): Long = days[day]?.values?.sum() ?: 0L

    fun readOn(day: LocalDate): Boolean = millisOn(day) >= MIN_DAY_MS

    /** Each book's time from [from] to [to], both included, the most read first. */
    fun books(from: LocalDate, to: LocalDate): List<Pair<String, Long>> {
        val total = HashMap<String, Long>()
        days.forEach { (day, books) ->
            if (day in from..to) books.forEach { (id, ms) -> total[id] = (total[id] ?: 0L) + ms }
        }
        return total.toList().sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
    }

    fun books(month: YearMonth): List<Pair<String, Long>> = books(month.atDay(1), month.atEndOfMonth())

    fun millis(from: LocalDate, to: LocalDate): Long = books(from, to).sumOf { it.second }

    fun daysRead(month: YearMonth): Int = (1..month.lengthOfMonth()).count { readOn(month.atDay(it)) }

    /** Days in a row with reading, up to today, or up to yesterday while today has none yet. */
    val streak: Int
        get() {
            var day = if (readOn(today)) today else today.minusDays(1)
            var count = 0
            while (readOn(day)) {
                count++
                day = day.minusDays(1)
            }
            return count
        }

    /** The longest run of days in a row with reading. */
    val longestStreak: Int
        get() {
            var best = 0
            var run = 0
            var last: LocalDate? = null
            for (day in days.keys.filter(::readOn).sorted()) {
                run = if (last?.plusDays(1) == day) run + 1 else 1
                best = maxOf(best, run)
                last = day
            }
            return best
        }

    /** The first month with any reading, or this one: how far back the calendar goes. */
    val firstMonth: YearMonth get() = YearMonth.from(days.keys.minOrNull() ?: today)

    companion object {
        private const val MIN_DAY_MS = 60_000L

        fun of(spans: List<ReadingSpan>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): ReadingHistory {
            val days = HashMap<LocalDate, HashMap<String, Long>>()
            for (span in spans) {
                var from = span.startedAt
                while (from < span.endedAt) {
                    val day = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
                    val until = minOf(span.endedAt, day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
                    val books = days.getOrPut(day) { HashMap() }
                    books[span.bookId] = (books[span.bookId] ?: 0L) + (until - from)
                    from = until
                }
            }
            return ReadingHistory(days, Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate())
        }
    }
}
