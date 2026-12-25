package com.flowfolio.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-book search snippets (ADR-0052): blocks keep a space between them, and one letter finds nothing. */
class SearchSnippetTest {
    @Test
    fun blocksThatMeetGetASpace() {
        // "Brief Contents" and "Title Page" are separate blocks: their chapter offsets jump between them.
        val text = "Brief ContentsTitle Page"
        val offsets = IntArray(text.length) { if (it < 14) it else it + 1 }
        val range = text.indexOf("Title")..(text.indexOf("Title") + 4)
        assertEquals("Brief Contents Title Page", snippet(text, range, offsets))
    }

    @Test
    fun textWithinOneBlockIsUntouched() {
        val text = "the whale, the whale"
        val offsets = IntArray(text.length) { it }
        assertEquals("the whale, the whale", snippet(text, 4..8, offsets))
    }

    @Test
    fun anExcerptIsCutBetweenWordsAndHasSingleSpaces() {
        val text = "copyrights in economic\n development,  was awarded the Alice prize for outstanding work"
        val at = text.indexOf("Alice")
        assertEquals("…was awarded the Alice prize for…", snippet(text, at..at + 4, radius = 18))
        // A word longer than the room is cut rather than losing the match.
        assertEquals("…aaaMOBYbbb…", snippet("aaaaaaMOBYbbbbbb", 6..9, radius = 3))
    }

    @Test
    fun matchesAreCaseBlindAndBlankFindsNothing() {
        assertEquals(2, findMatches("Whale whale", "whale").size)
        assertTrue(findMatches("anything", "  ").isEmpty())
    }
}
