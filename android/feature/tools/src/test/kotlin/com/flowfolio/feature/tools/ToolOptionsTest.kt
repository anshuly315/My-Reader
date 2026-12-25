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

    @Test
    fun `tools are grouped by what they are for, each once, without the hidden ones`() {
        val hidden = setOf(PdfTool.COMPARE, PdfTool.PDF_TO_IMAGES)
        val groups = ToolPrefs(hidden = hidden.map { it.name }.toSet()).groups
        assertEquals(listOf(ToolKind.PAGES, ToolKind.FILE, ToolKind.SHAPE), groups.map { it.first })
        assertEquals(PdfTool.entries.toSet() - hidden, groups.flatMap { it.second }.toSet())
        assertEquals(PdfTool.entries.size - 2, groups.sumOf { it.second.size })
    }

    @Test
    fun `an order of one's own is one group`() {
        val groups = ToolPrefs(order = listOf(PdfTool.COMPRESS.name)).groups
        assertEquals(1, groups.size)
        assertEquals(null, groups.single().first)
        assertEquals(PdfTool.COMPRESS, groups.single().second.first())
    }
}
