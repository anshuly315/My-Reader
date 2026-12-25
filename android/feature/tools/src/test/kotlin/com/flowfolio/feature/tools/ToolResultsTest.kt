package com.flowfolio.feature.tools

import com.flowfolio.core.designsystem.Glyph
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class ToolResultsTest {
    @Test
    fun aResultIsMarkedByWhatItIs() {
        val tool = PdfTool.entries.first()
        assertEquals(tool.glyph, resultGlyph(tool, File("thesis.PDF")))
        assertEquals(Glyph.Picture, resultGlyph(tool, File("page-1.png")))
        assertEquals(Glyph.Book, resultGlyph(tool, File("thesis.epub")))
        assertEquals(Glyph.Page, resultGlyph(tool, File("thesis.txt")))
    }
}
