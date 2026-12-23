package com.flowfolio.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The codes a text setting is stored under: they must read what older versions wrote. */
class ReaderTextTest {
    @Test
    fun codesRoundTrip() {
        for (font in ReadingFont.entries) {
            for (lines in LineSpacing.entries) {
                for (paragraphs in ParagraphSpacing.entries) {
                    val text = ReaderText(font = font, lineSpacing = lines, paragraphs = paragraphs)
                    assertEquals(text, ReaderText().withFont(text.fontCode).withSpacing(text.spacingCode))
                }
            }
        }
        val own = ReaderText(ownFont = "My Font.otf")
        assertEquals(own, ReaderText().withFont(own.fontCode))
    }

    @Test
    fun whatOlderVersionsWroteStillReads() {
        assertEquals("CHARTER", ReaderText(font = ReadingFont.CHARTER).fontCode)
        assertEquals("LOOSE", ReaderText(lineSpacing = LineSpacing.LOOSE).spacingCode)
        assertEquals(ReadingFont.CHARTER, ReaderText().withFont("CHARTER").font)
        assertEquals(LineSpacing.LOOSE, ReaderText().withSpacing("LOOSE").lineSpacing)
        assertEquals(
            ParagraphSpacing.STANDARD,
            ReaderText(paragraphs = ParagraphSpacing.AIRY).withSpacing("LOOSE").paragraphs
        )
    }

    @Test
    fun nothingOrNonsenseGivesTheDefaults() {
        for (code in listOf(null, "", "COMIC", "file:", "/")) {
            assertEquals(ReadingFont.LITERATA, ReaderText().withFont(code).font)
            assertNull(ReaderText().withFont(code).ownFont)
            assertEquals(ReaderText(), ReaderText().withSpacing(code))
        }
    }
}
