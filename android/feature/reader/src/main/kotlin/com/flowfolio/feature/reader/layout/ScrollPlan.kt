package com.flowfolio.feature.reader.layout

/** The pages Scroll holds, most wanted first; the first [onScreen] of them can be on screen at once. */
internal data class ScrollPlan(val pages: List<Int>, val onScreen: Int)

/**
 * What Scroll needs drawn with [first] at the top of a screen [screenPx] tall. Counted from the bottom edge of
 * [first], since the reader may have scrolled almost past it: every page that can then show, the one a scroll back
 * reveals, and one more ahead. Pages turned sideways are short, so there may be several (the old fixed three left
 * the lower half of the screen blank).
 */
internal inline fun scrollPlan(first: Int, count: Int, screenPx: Int, heightOf: (Int) -> Int): ScrollPlan {
    if (first !in 0 until count) return ScrollPlan(emptyList(), 0)
    val showing = mutableListOf(first)
    var next = first + 1
    var filled = 0
    while (next < count && filled < screenPx && showing.size < MAX_ON_SCREEN) {
        showing += next
        filled += heightOf(next)
        next++
    }
    val pages = showing + listOf(first - 1, next).filter { it in 0 until count }
    return ScrollPlan(pages, showing.size)
}

/** A stop for damaged files whose pages have next to no height. */
internal const val MAX_ON_SCREEN = 12
