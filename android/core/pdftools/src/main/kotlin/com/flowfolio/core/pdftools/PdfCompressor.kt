package com.flowfolio.core.pdftools

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.IdentityHashMap

/** How far pictures may be reduced: [dpi], the sharpness kept at the size they are drawn, and JPEG [quality] 1..100. */
data class PictureSettings(val dpi: Int, val quality: Int) {
    companion object {
        /** Hard to tell from the original on a screen, and still good in print. */
        val LIGHT = PictureSettings(200, 85)

        /** Sharp on a phone or tablet. */
        val BALANCED = PictureSettings(150, 70)

        /** Small first: pictures are visibly softer when zoomed in. */
        val STRONG = PictureSettings(96, 50)
    }
}

/** Shrinks a PDF without touching its text: leftovers dropped, data packed better, and pictures reduced if asked. */
internal object PdfCompressor {
    /**
     * Writes a smaller [d] to [output]. With no [pictures] nothing visible changes at all. [onPicture] hears of each
     * picture looked at, and how many there are.
     */
    fun compress(d: PDDocument, output: File, pictures: PictureSettings?, onPicture: (Int, Int) -> Unit) {
        if (d.isEncrypted) {
            throw PdfToolException("This PDF is protected. Use Remove password on it first, then compress the result.")
        }
        val objects = d.document.objects.mapNotNull { it.`object` }
        dropLeftovers(objects.filterIsInstance<COSDictionary>(), d.documentCatalog.cosObject)
        val streams = objects.filterIsInstance<COSStream>()
        if (pictures != null) shrinkPictures(d, streams, pictures, onPicture)
        streams.forEach { s -> runCatching { repack(s) } }
        output.parentFile?.mkdirs()
        try {
            CompactPdfWriter(d).write(output)
        } catch (_: IOException) {
            d.save(output)
        }
    }

    /** Page thumbnails, editors' private working data and the notes attached to single pictures: nothing shows them. */
    private fun dropLeftovers(all: List<COSDictionary>, catalog: COSDictionary) {
        for (dict in all) {
            dict.removeItem(COSName.getPDFName("PieceInfo"))
            if (dict !== catalog && dict is COSStream) dict.removeItem(COSName.METADATA)
            if (dict.getCOSName(COSName.TYPE) == COSName.PAGE) dict.removeItem(COSName.getPDFName("Thumb"))
        }
    }

    private fun shrinkPictures(
        d: PDDocument,
        streams: List<COSStream>,
        settings: PictureSettings,
        onPicture: (Int, Int) -> Unit
    ) {
        val images = streams.filter { it.getCOSName(COSName.SUBTYPE) == COSName.IMAGE }
        if (images.isEmpty()) return
        val masks = Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
        images.forEach { image ->
            image.getDictionaryObject(COSName.SMASK)?.let { masks += it }
            image.getDictionaryObject(COSName.MASK)?.let { masks += it }
        }
        val sizes = PictureSizes(d).measure()
        // A picture the pages do not show directly (in a pattern or a note) is taken to fill the longest page.
        val longest = d.pages.maxOfOrNull { maxOf(it.mediaBox.width, it.mediaBox.height) / POINTS_PER_INCH } ?: 0f
        images.forEachIndexed { i, image ->
            onPicture(i + 1, images.size)
            if (image in masks) return@forEachIndexed
            // A picture that can't be read, or is too big for memory, is left as it was.
            runCatching { PictureShrinker.shrink(image, sizes[image] ?: Inches(longest, longest), settings) }
        }
    }

    /** Deflates data stored loose or with an older, weaker method. */
    private fun repack(stream: COSStream) {
        val filters = when (val f = stream.filters) {
            null -> emptyList()
            is COSArray -> (0 until f.size()).map { f.getObject(it) }
            else -> listOf(f)
        }
        val before = stream.length
        val modern = filters.size == 1 && filters[0] == COSName.FLATE_DECODE
        val readable = filters.all { it in PictureShrinker.LOSSLESS }
        // A stream that points to another file (F) holds no data of its own.
        val here = before in SMALL..BIG && !stream.containsKey(COSName.F)
        if (modern || !readable || !here) return
        val small = CompactPdfWriter.deflate(stream.createInputStream().use { it.readBytes() })
        if (small.size >= before) return
        stream.createRawOutputStream().use { it.write(small) }
        stream.setItem(COSName.FILTER, COSName.FLATE_DECODE)
        stream.removeItem(COSName.DECODE_PARMS)
    }

    private const val POINTS_PER_INCH = 72f
    private const val SMALL = 64L
    private const val BIG = 64L * 1024 * 1024
}
