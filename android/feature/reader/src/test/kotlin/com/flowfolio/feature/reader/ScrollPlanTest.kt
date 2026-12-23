package com.flowfolio.feature.reader

import com.flowfolio.feature.reader.layout.MAX_ON_SCREEN
import com.flowfolio.feature.reader.layout.scrollPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which pages Scroll has drawn, so no part of the screen stays blank. */
class ScrollPlanTest {
    private val phone = 2640

    @Test
    fun `upright pages need the two that can show below the first`() {
        val plan = scrollPlan(first = 4, count = 12, screenPx = phone) { 1574 }
        assertEquals(listOf(4, 5, 6, 3, 7), plan.pages)
        assertEquals(3, plan.onScreen)
    }

    @Test
    fun `pages turned sideways fill the screen however short they are`() {
        val height = 860
        val plan = scrollPlan(first = 0, count = 12, screenPx = phone) { height }
        assertEquals(listOf(0, 1, 2, 3, 4, 5), plan.pages)
        // Even with the first page scrolled almost away, the rest reach the bottom edge.
        assertTrue((plan.onScreen - 1) * height >= phone)
    }

    @Test
    fun `the last page asks for nothing past the end`() {
        assertEquals(listOf(11, 10), scrollPlan(first = 11, count = 12, screenPx = phone) { 860 }.pages)
        assertEquals(emptyList<Int>(), scrollPlan(first = 0, count = 0, screenPx = phone) { 860 }.pages)
    }

    @Test
    fun `pages with no height do not pull in the whole book`() {
        assertEquals(MAX_ON_SCREEN, scrollPlan(first = 0, count = 5000, screenPx = phone) { 0 }.onScreen)
    }
}
