package com.flowfolio.feature.reader

import com.flowfolio.core.model.OutlineEntry

/** When reading aloud stops by itself: never, after some [minutes], or where the chapter ends. */
@Suppress("MagicNumber") // the minutes themselves
internal enum class SleepAfter(val minutes: Int = 0) {
    OFF,
    TEN(10),
    TWENTY(20),
    THIRTY(30),
    FORTY_FIVE(45),
    HOUR(60),
    CHAPTER
}

/** The sleep timer as chosen, with the minutes it has left (0 when it does not count time). */
internal data class SleepTimer(val after: SleepAfter = SleepAfter.OFF, val minutesLeft: Int = 0)

internal object Sleep {
    /** Minutes left of [millis], as a person counts them: the last one is 1 until it is over. */
    fun minutes(millis: Long): Int = ((millis + MINUTE_MS - 1) / MINUTE_MS).toInt().coerceAtLeast(0)

    /** How long until the minutes shown change, with [millis] left. */
    fun untilNextMinute(millis: Long): Long = (millis % MINUTE_MS).takeIf { it > 0 } ?: MINUTE_MS

    /** Whether going on from page [from] to page [to] leaves the chapter: a top-level contents entry starts between. */
    fun endsChapter(outline: List<OutlineEntry>, from: Int, to: Int): Boolean =
        outline.any { it.depth == 0 && it.pageIndex > from && it.pageIndex <= to }

    /** Whether the book's contents say where its chapters start. */
    fun knowsChapters(outline: List<OutlineEntry>): Boolean = outline.any { it.depth == 0 && it.pageIndex >= 0 }

    const val MINUTE_MS = 60_000L
}
