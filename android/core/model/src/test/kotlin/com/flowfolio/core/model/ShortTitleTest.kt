package com.flowfolio.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortTitleTest {
    @Test
    fun aSecondNameIsLeftOut() {
        assertEquals("Frankenstein", shortTitle("Frankenstein; or, The Modern Prometheus"))
        assertEquals("Moby Dick", shortTitle("Moby Dick; Or, The Whale"))
        assertEquals("Moby-Dick", shortTitle("Moby-Dick or, The Whale"))
        assertEquals("Twelfth Night", shortTitle("Twelfth Night: Or What You Will"))
    }

    @Test
    fun otherTitlesAreLeftAsTheyAre() {
        listOf(
            "Trick or Treat",
            "Now or Never",
            "Truth, or Something Like It",
            "Orlando: A Biography",
            "; or, ",
            ""
        ).forEach {
            assertEquals(it, shortTitle(it))
        }
    }
}
