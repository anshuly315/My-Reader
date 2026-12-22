package com.flowfolio.feature.tools

import org.junit.Assert.assertEquals
import org.junit.Test

/** The tool choices kept between runs, and the reader's tool order. */
class ToolOptionsTest {
    @Test
    fun `kept choices survive a round trip`() {
        val chosen = ToolOptions(degrees = 180, quality = 0.4f, jpeg = true, perSheet = 2, keepText = false)
        assertEquals(chosen, ToolOptions.decode(chosen.encode()))
    }

    @Test
    fun `passwords and page lists are never kept`() {
        val chosen = ToolOptions(pages = "1-3", password = "secret", owner = "owner", title = "A book")
        val back = ToolOptions.decode(chosen.encode())
        assertEquals("", back.pages)
        assertEquals("", back.password)
        assertEquals("", back.owner)
        assertEquals("", back.title)
    }

    @Test
    fun `unreadable or missing values keep their defaults`() {
        assertEquals(ToolOptions(), ToolOptions.decode(null))
        assertEquals(ToolOptions(), ToolOptions.decode("degrees=sideways\nnonsense\njpeg=maybe"))
    }

    @Test
    fun `tools the order does not mention follow it in their usual place`() {
        val prefs = ToolPrefs(order = listOf(PdfTool.COMPRESS.name, PdfTool.MERGE.name))
        val ordered = prefs.ordered
        assertEquals(listOf(PdfTool.COMPRESS, PdfTool.MERGE, PdfTool.SPLIT), ordered.take(3))
        assertEquals(PdfTool.entries.size, ordered.size)
    }
}
