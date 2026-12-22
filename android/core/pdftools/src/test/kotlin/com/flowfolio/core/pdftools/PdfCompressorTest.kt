package com.flowfolio.core.pdftools

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Compress on PDFs made here, with real JPEG encoding (native graphics). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfCompressorTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var kit: PdfToolkit

    @Before
    fun setUp() {
        kit = PdfToolkit(ApplicationProvider.getApplicationContext<Context>())
    }

    private fun save(name: String, build: (PDDocument) -> Unit): File = File(tmp.root, name).also { f ->
        PDDocument().use { d ->
            build(d)
            d.save(f)
        }
    }

    /** A picture of [SIDE] by [SIDE] pixels whose bytes are [data], unfiltered. */
    private fun picture(d: PDDocument, data: ByteArray, space: COSBase): COSStream =
        d.document.createCOSStream().apply {
            createOutputStream().use { it.write(data) }
            setItem(COSName.TYPE, COSName.XOBJECT)
            setItem(COSName.SUBTYPE, COSName.IMAGE)
            setInt(COSName.WIDTH, SIDE)
            setInt(COSName.HEIGHT, SIDE)
            setInt(COSName.BITS_PER_COMPONENT, 8)
            setItem(COSName.COLORSPACE, space)
        }

    /** A page that draws [image] one inch square, with its own resources. */
    private fun show(d: PDDocument, image: COSStream) {
        val page = PDPage()
        page.resources = PDResources().apply {
            cosObject.setItem(
                COSName.XOBJECT,
                com.tom_roush.pdfbox.cos.COSDictionary().apply { setItem(COSName.getPDFName("Im0"), image) }
            )
        }
        d.addPage(page)
        val content = d.document.createCOSStream()
        content.createOutputStream().use { it.write("q 72 0 0 72 100 100 cm /Im0 Do Q".toByteArray()) }
        page.cosObject.setItem(COSName.CONTENTS, content)
    }

    private fun solid(vararg colour: Int) = ByteArray(SIDE * SIDE * colour.size) { colour[it % colour.size].toByte() }

    private fun images(d: PDDocument): List<COSStream> = d.pages.map { p ->
        val all = p.resources.cosObject.getDictionaryObject(COSName.XOBJECT) as com.tom_roush.pdfbox.cos.COSDictionary
        all.getDictionaryObject(COSName.getPDFName("Im0")) as COSStream
    }

    private fun colourOf(image: COSStream): Int {
        val jpeg = image.createRawInputStream().use { it.readBytes() }
        return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size).let { it.getPixel(it.width / 2, it.height / 2) }
    }

    private fun assertNear(expected: Int, actual: Int) {
        val far = listOf(Color.red(expected) - Color.red(actual), Color.green(expected) - Color.green(actual))
            .plus(Color.blue(expected) - Color.blue(actual))
        assertTrue("wanted $expected, got $actual", far.all { it in -12..12 })
    }

    @Test
    fun aPictureIsReducedToTheSizeItIsDrawnAndSharedByEveryPage() {
        val input = save("shared.pdf") { d ->
            val image = picture(d, solid(200, 40, 40), COSName.DEVICERGB)
            repeat(3) { show(d, image) }
        }
        val out = File(tmp.root, "shared-out.pdf")
        assertNotNull(kit.compress(input, out, PictureSettings(100, 70)))
        PDDocument.load(out).use { d ->
            val images = images(d)
            assertEquals(1, images.distinctBy { System.identityHashCode(it) }.size)
            assertEquals(COSName.DCT_DECODE, images[0].filters)
            assertEquals(100, images[0].getInt(COSName.WIDTH))
            assertNear(Color.rgb(200, 40, 40), colourOf(images[0]))
        }
    }

    @Test(timeout = 60_000)
    fun aJpegDrawnAtNoSizeDoesNotHang() {
        val once = File(tmp.root, "jpeg.pdf")
        val noise = ByteArray(SIDE * SIDE * 3) { (it * 7919 shr 3).toByte() }
        kit.compress(
            save("n.pdf") { d ->
                show(d, picture(d, noise, COSName.DEVICERGB))
            },
            once,
            PictureSettings(600, 95)
        )
        val flat = File(tmp.root, "flat.pdf")
        PDDocument.load(once).use { d ->
            val content = d.document.createCOSStream()
            content.createOutputStream().use { it.write("q 0 0 0 0 9 9 cm /Im0 Do Q".toByteArray()) }
            d.getPage(0).cosObject.setItem(COSName.CONTENTS, content)
            d.save(flat)
        }
        assertNotNull(kit.compress(flat, File(tmp.root, "flat-out.pdf"), PictureSettings.STRONG))
    }

    @Test
    fun aPalettePictureKeepsItsColours() {
        val input = save("palette.pdf") { d ->
            val palette = COSString(byteArrayOf(0, 0, 0, 30, 160.toByte(), 60))
            val space = COSArray().apply {
                add(COSName.INDEXED)
                add(COSName.DEVICERGB)
                add(COSInteger.get(1))
                add(palette)
            }
            show(d, picture(d, solid(1), space))
        }
        val out = File(tmp.root, "palette-out.pdf")
        // Not a flat colour's natural format, but the point is the colours; loose bytes are what makes it worth doing.
        assertNotNull(kit.compress(input, out, PictureSettings(100, 70)))
        PDDocument.load(out).use { assertNear(Color.rgb(30, 160, 60), colourOf(images(it)[0])) }
    }

    @Test
    fun aPictureInPrintColoursIsLeftAsItIs() {
        val data = solid(10, 20, 30, 40)
        val input = save("cmyk.pdf") { d -> show(d, picture(d, data, COSName.DEVICECMYK)) }
        val out = File(tmp.root, "cmyk-out.pdf")
        kit.compress(input, out, PictureSettings.STRONG)
        PDDocument.load(out).use { d ->
            val image = images(d)[0]
            assertEquals(SIDE, image.getInt(COSName.WIDTH))
            assertTrue(data.contentEquals(image.createInputStream().use { it.readBytes() }))
        }
    }

    @Test
    fun withoutPicturesTextDetailsAndPagesStayAndTheFileShrinks() {
        val input = save("words.pdf") { d ->
            d.documentInformation.title = "A Title"
            repeat(30) { n ->
                val page = PDPage()
                d.addPage(page)
                PDPageContentStream(d, page).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 12f)
                    cs.newLineAtOffset(72f, 700f)
                    cs.showText("Page number $n")
                    cs.endText()
                }
            }
        }
        val out = File(tmp.root, "words-out.pdf")
        val size = kit.compress(input, out, null)
        assertTrue(size!! < input.length() / 2)
        assertEquals("A Title", kit.info(out).title)
        assertTrue(kit.compare(input, out).contains("same on every page"))
    }

    @Test
    fun nothingIsWrittenWhenAFileWillNotShrink() {
        val input = save("a.pdf") { d -> repeat(20) { d.addPage(PDPage()) } }
        val once = File(tmp.root, "once.pdf")
        assertNotNull(kit.compress(input, once, null))
        val twice = File(tmp.root, "twice.pdf")
        assertNull(kit.compress(once, twice, null))
        assertTrue(!twice.exists())
    }

    @Test
    fun aProtectedPdfSaysWhatToDo() {
        val input = save("locked.pdf") { d ->
            d.addPage(PDPage())
            d.protect(StandardProtectionPolicy("owner", "", AccessPermission()))
        }
        val e = assertThrows(PdfToolException::class.java) { kit.compress(input, File(tmp.root, "l.pdf"), null) }
        assertTrue(e.message!!.contains("Remove password"))
    }

    private companion object {
        const val SIDE = 300
    }
}
