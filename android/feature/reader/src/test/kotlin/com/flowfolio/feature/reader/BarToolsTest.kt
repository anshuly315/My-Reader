package com.flowfolio.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarToolsTest {
    @Test
    fun fiveToolsInTheOrderAReaderReachesForThem() {
        val panels = listOf(Panel.CONTENTS, Panel.LIGHT, Panel.SETTINGS, Panel.NARRATOR, Panel.ANNOTATIONS)
        assertEquals(panels, barTools(reflowable = true).map { it.panel })
        assertEquals(panels, barTools(reflowable = false).map { it.panel })
    }

    @Test
    fun aPdfHasAPageToolWhereABookOfWordsHasText() {
        val (text, page) = listOf(true, false).map { book -> barTools(book).first { it.panel == Panel.SETTINGS } }
        assertEquals(R.string.reader_tab_text, text.label)
        assertEquals(R.string.reader_tab_page, page.label)
    }

    @Test
    fun everyToolHasItsOwnIconAndTag() {
        val tools = barTools(reflowable = true)
        assertEquals(tools.size, tools.map { it.glyph }.distinct().size)
        assertTrue(tools.map { it.tag }.distinct().size == tools.size)
    }
}
