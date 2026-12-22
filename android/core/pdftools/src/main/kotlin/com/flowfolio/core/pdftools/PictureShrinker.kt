@file:Suppress("MagicNumber", "ReturnCount", "TooManyFunctions")

package com.flowfolio.core.pdftools

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

/** How a picture's pixels are to be read. [palette] holds the colours of a picture that numbers them. */
private class Pixels(val parts: Int, val palette: IntArray? = null)

/**
 * Makes one picture in a PDF smaller, in place, so every page that shows it gets the smaller one.
 *
 * Only pictures whose colours are certain to come out right are touched: plain grey, RGB and palette ones. PDFBox for
 * Android reads CMYK and other print colours as if they were RGB, which would spoil them. One-bit scans stay too: as
 * JPEG they get blurry and rarely smaller. Transparency lives in a separate mask, which is kept.
 */
internal object PictureShrinker {
    /** Returns whether [stream] was replaced with a smaller picture. */
    fun shrink(stream: COSStream, drawn: Inches, settings: PictureSettings): Boolean {
        val before = stream.length
        if (before < WORTH_IT || !plain(stream)) return false
        val width = stream.getInt(COSName.WIDTH)
        val height = stream.getInt(COSName.HEIGHT)
        if (width < 1 || height < 1 || width.toLong() * height > MOST_PIXELS) return false
        val pixels = pixelsOf(stream.getDictionaryObject(COSName.COLORSPACE)) ?: return false

        val wanted = maxOf(drawn.width * settings.dpi / width, drawn.height * settings.dpi / height)
        // A slight reduction only blurs, so a picture close to the wanted resolution keeps its pixels.
        val scale = if (wanted < 0.85f) wanted.coerceAtLeast(LEAST_SCALE) else 1f
        val bitmap = decode(stream, width, height, pixels, scale) ?: return false
        val fitted = resize(
            bitmap,
            (width * scale).roundToInt().coerceAtLeast(1),
            (height * scale).roundToInt().coerceAtLeast(1)
        )
        val jpeg = ByteArrayOutputStream()
        fitted.compress(Bitmap.CompressFormat.JPEG, settings.quality.coerceIn(1, 100), jpeg)
        val newWidth = fitted.width
        val newHeight = fitted.height
        fitted.recycle()
        if (jpeg.size() == 0 || jpeg.size() > before * 0.95) return false

        stream.createRawOutputStream().use { jpeg.writeTo(it) }
        stream.setItem(COSName.FILTER, COSName.DCT_DECODE)
        stream.removeItem(COSName.DECODE_PARMS)
        stream.removeItem(COSName.DECODE)
        stream.setInt(COSName.WIDTH, newWidth)
        stream.setInt(COSName.HEIGHT, newHeight)
        stream.setInt(COSName.BITS_PER_COMPONENT, 8)
        // Android writes three-part colour, so a grey or palette picture changes colour space; RGB ones keep theirs.
        if (pixels.parts != 3 || pixels.palette != null) stream.setItem(COSName.COLORSPACE, COSName.DEVICERGB)
        return true
    }

    /** False for stencils, pictures with a see-through colour, and those whose values are remapped. */
    private fun plain(stream: COSStream): Boolean {
        val softMask = stream.getDictionaryObject(COSName.SMASK) as? COSDictionary
        return !stream.getBoolean(COSName.IMAGE_MASK, false) &&
            stream.getDictionaryObject(COSName.MASK) !is COSArray &&
            usual(stream.getDictionaryObject(COSName.DECODE)) &&
            softMask?.getDictionaryObject(COSName.MATTE) == null
    }

    /** Whether a picture's values are read as they stand: no remapping given, or one that changes nothing. */
    private fun usual(decode: COSBase?): Boolean = decode == null ||
        (decode as? COSArray)?.toFloatArray()?.withIndex()?.all { (i, v) -> v == (i % 2).toFloat() } == true

    private fun pixelsOf(space: COSBase?): Pixels? = when (space) {
        COSName.DEVICERGB -> Pixels(3)

        COSName.DEVICEGRAY -> Pixels(1)

        is COSArray -> when (space.getObject(0)) {
            COSName.CALRGB -> Pixels(3)

            COSName.CALGRAY -> Pixels(1)

            COSName.ICCBASED -> (space.getObject(1) as? COSStream)?.getInt(COSName.N)
                ?.takeIf { it == 1 || it == 3 }?.let { Pixels(it) }

            COSName.INDEXED -> palette(space)

            else -> null
        }

        else -> null
    }

    private fun palette(space: COSArray): Pixels? {
        val base = pixelsOf(space.getObject(1))?.takeIf { it.palette == null } ?: return null
        val table = when (val lookup = space.getObject(3)) {
            is COSString -> lookup.bytes
            is COSStream -> lookup.createInputStream().use { it.readBytes() }
            else -> return null
        }
        return Pixels(1, IntArray(table.size / base.parts) { i -> colour(table, i * base.parts, base.parts) })
    }

    private fun colour(bytes: ByteArray, at: Int, parts: Int): Int {
        fun part(i: Int) = bytes[at + i].toInt() and 0xFF
        return if (parts == 3) Color.rgb(part(0), part(1), part(2)) else Color.rgb(part(0), part(0), part(0))
    }

    private fun decode(stream: COSStream, width: Int, height: Int, pixels: Pixels, scale: Float): Bitmap? {
        val filters = when (val f = stream.filters) {
            is COSName -> listOf(f)
            is COSArray -> (0 until f.size()).map { f.getObject(it) }
            else -> emptyList()
        }
        if (filters.any { it == COSName.DCT_DECODE || it == COSName.DCT_DECODE_ABBREVIATION }) {
            return if (pixels.palette == null) decodeJpeg(stream, width, height, pixels, scale) else null
        }
        if (filters.any { it !in LOSSLESS }) return null
        val bits = stream.getInt(COSName.BITS_PER_COMPONENT)
        val known = if (pixels.palette != null) setOf(8, 4, 2) else setOf(8)
        if (bits !in known) return null
        return stream.createInputStream().use { readRows(it, width, height, bits, pixels) }
    }

    private fun decodeJpeg(stream: COSStream, width: Int, height: Int, pixels: Pixels, scale: Float): Bitmap? {
        // A JPEG that says how its own colours were mixed may be read differently by Android.
        val parms = stream.getDictionaryObject(COSName.DECODE_PARMS)
        if (parms is COSArray || (parms as? COSDictionary)?.containsKey("ColorTransform") == true) return null
        // PDFBox leaves JPEG data as it is, undoing only the filters around it.
        val jpeg = stream.createInputStream().use { it.readBytes() }
        if (jpegParts(jpeg) != pixels.parts) return null
        val options = BitmapFactory.Options()
        while (scale * options.inSampleSize.coerceAtLeast(1) * 2 <= 1f) {
            options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        }
        val sample = options.inSampleSize.coerceAtLeast(1)
        return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, options)
            // The size in the PDF must be the JPEG's own, or the picture is not what it says it is.
            ?.takeIf { (it.width - width / sample) in 0..1 && (it.height - height / sample) in 0..1 }
    }

    /** How many colour parts a JPEG has, from its frame header; 0 when there is none. */
    internal fun jpegParts(jpeg: ByteArray): Int {
        fun at(i: Int) = jpeg[i].toInt() and 0xFF
        var i = 2
        while (i + 9 < jpeg.size) {
            if (at(i) != 0xFF) return 0
            val marker = at(i + 1)
            when {
                marker == 0xFF -> i++
                marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC -> return at(i + 9)
                else -> i += 2 + (at(i + 2) shl 8) + at(i + 3)
            }
        }
        return 0
    }

    private fun readRows(input: InputStream, width: Int, height: Int, bits: Int, pixels: Pixels): Bitmap? {
        val row = ByteArray((width * pixels.parts * bits + 7) / 8)
        val colours = IntArray(width)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (y in 0 until height) {
            if (!fill(input, row)) {
                bitmap.recycle()
                return null
            }
            for (x in 0 until width) {
                colours[x] = if (pixels.palette != null) {
                    val shift = 8 - bits - x * bits % 8
                    val number = (row[x * bits / 8].toInt() shr shift) and ((1 shl bits) - 1)
                    pixels.palette.getOrElse(number) { Color.BLACK }
                } else {
                    colour(row, x * pixels.parts, pixels.parts)
                }
            }
            bitmap.setPixels(colours, 0, width, 0, y, width, 1)
        }
        return bitmap
    }

    private fun fill(input: InputStream, row: ByteArray): Boolean {
        var at = 0
        while (at < row.size) {
            val n = input.read(row, at, row.size - at)
            if (n < 0) return false
            at += n
        }
        return true
    }

    /** Scales [from] down by halves and then the rest, so fine print does not break up as it does in one big step. */
    private fun resize(from: Bitmap, width: Int, height: Int): Bitmap {
        var now = from
        while (now.width > width || now.height > height) {
            val next = Bitmap.createScaledBitmap(
                now,
                maxOf(width, (now.width + 1) / 2).coerceAtMost(now.width),
                maxOf(height, (now.height + 1) / 2).coerceAtMost(now.height),
                true
            )
            if (next !== now) now.recycle()
            now = next
        }
        return now
    }

    private const val WORTH_IT = 4096L

    /** A picture drawn at no size at all still keeps some pixels. */
    private const val LEAST_SCALE = 1 / 64f
    private const val MOST_PIXELS = 60_000_000L
    val LOSSLESS: Set<COSBase> = setOf(
        COSName.FLATE_DECODE,
        COSName.FLATE_DECODE_ABBREVIATION,
        COSName.LZW_DECODE,
        COSName.LZW_DECODE_ABBREVIATION,
        COSName.ASCII85_DECODE,
        COSName.ASCII85_DECODE_ABBREVIATION,
        COSName.ASCII_HEX_DECODE,
        COSName.ASCII_HEX_DECODE_ABBREVIATION,
        COSName.RUN_LENGTH_DECODE,
        COSName.RUN_LENGTH_DECODE_ABBREVIATION
    )
}
