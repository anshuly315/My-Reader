package com.flowfolio.feature.tools

import com.flowfolio.core.pdftools.PictureSettings
import com.flowfolio.core.pdftools.SizeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompressReportTest {
    private val mb = 1024L * 1024

    @Test
    fun `one file says its sizes and the saving`() {
        assertEquals(
            "Made 2.00 MB from 8.00 MB (75% smaller).",
            compressReport(listOf(Compressed("a.pdf", 8 * mb, 2 * mb)))
        )
    }

    @Test
    fun `a file that will not shrink says nothing was changed`() {
        assertTrue(compressReport(listOf(Compressed("a.pdf", mb, null))).contains("Nothing was changed."))
    }

    @Test
    fun `a missed target offers pictures only when they were not tried`() {
        fun report(tried: Boolean) = compressReport(
            listOf(Compressed("a.pdf", 8 * mb, 4 * mb, mb, SizeResult(4 * mb, false, tried, tried)))
        )
        assertTrue(report(false).contains("Pictures if needed"))
        assertFalse(report(true).contains("Pictures if needed"))
        assertTrue(report(true).contains("text can't be selected"))
    }

    @Test
    fun `several files give a total and name the ones that failed`() {
        val report = compressReport(
            listOf(
                Compressed("a.pdf", 6 * mb, 2 * mb),
                Compressed("b.pdf", 4 * mb, 3 * mb),
                Compressed("c.pdf", 4 * mb, null, error = "The password is wrong, or this PDF needs one.")
            )
        )
        assertEquals(
            "Made 2 of 3 PDFs smaller: 5.00 MB in all, from 10.00 MB (50% smaller).\n" +
                "c.pdf: The password is wrong, or this PDF needs one.",
            report
        )
    }

    @Test
    fun `a tiny saving is not called nothing`() {
        assertEquals("under 1% smaller", saved(1000, 999))
        assertEquals("99% smaller", saved(1_000_000, 1))
    }

    @Test
    fun `custom settings must be in range`() {
        val custom = ToolOptions(compress = CompressMode.CUSTOM, pictureDpi = "120", pictureQuality = "55")
        assertEquals(PictureSettings(120, 55), pictureSettings(custom))
        assertNull(pictureSettings(custom.copy(pictureDpi = "9000")))
        assertNull(pictureSettings(custom.copy(pictureQuality = "")))
        assertEquals(PictureSettings.STRONG, pictureSettings(ToolOptions(compress = CompressMode.STRONG)))
    }

    @Test
    fun `compress choices survive a round trip`() {
        val chosen = ToolOptions(compress = CompressMode.CUSTOM, pictureDpi = "96", pictureQuality = "40")
        assertEquals(chosen, ToolOptions.decode(chosen.encode()))
        assertEquals(CompressMode.TARGET, ToolOptions.decode("targetMb=3").compress)
    }
}
