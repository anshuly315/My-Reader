@file:Suppress("MagicNumber")

package com.flowfolio.core.pdftools

import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSBoolean
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdfwriter.COSWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.IdentityHashMap
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/**
 * Writes an unencrypted PDF as small as its contents allow, with nothing lost: small objects packed together and
 * deflated (object streams, PDF 1.5), identical streams stored once, and objects nothing points to left out. PDFBox 2
 * writes each object loose, so a modern PDF saved by it comes out bigger than it went in.
 */
internal class CompactPdfWriter(private val doc: PDDocument) {
    private val numbers = IdentityHashMap<COSBase, Int>()

    /** Every object in the file; the one at index i has the number i + 1. */
    private val objects = mutableListOf<COSBase>()

    /** A repeated stream's number, and the number of the first one like it. */
    private val sameAs = HashMap<Int, Int>()

    /** Where each object ended up: a byte offset, or a place inside an object stream. */
    private class Place(val packed: Boolean, val at: Long, val index: Int = 0)

    fun write(output: File) {
        val source = doc.document.trailer
        val trailer = COSDictionary()
        for (key in listOf(COSName.ROOT, COSName.INFO, COSName.ID)) {
            source.getItem(key)?.let {
                trailer.setItem(key, it)
            }
        }
        scan(trailer, 0)
        var next = 0
        while (next < objects.size) scanInside(objects[next++], 0)
        findRepeats()

        output.outputStream().buffered().use { file -> writeTo(Counting(file), trailer) }
    }

    /** Numbers what [value] points to; a dictionary or array written in place is looked into. */
    private fun scan(value: COSBase?, depth: Int) {
        val target = resolve(value) ?: return
        if (value is COSObject || target is COSStream) {
            if (target !in numbers) {
                objects += target
                numbers[target] = objects.size
            }
        } else {
            scanInside(target, depth)
        }
    }

    private fun scanInside(value: COSBase, depth: Int) {
        // Only a file whose dictionaries contain themselves gets this deep; the caller then saves it the plain way.
        if (depth > MAX_DEPTH) throw IOException("The PDF's objects are nested too deeply.")
        when (value) {
            is COSDictionary -> value.entrySet().forEach { (key, item) ->
                if (value !is COSStream || key != COSName.LENGTH) scan(item, depth + 1)
            }

            is COSArray -> for (i in 0 until value.size()) scan(value.get(i), depth + 1)

            else -> Unit
        }
    }

    private fun resolve(value: COSBase?): COSBase? {
        var v = value
        var hops = 0
        while (v is COSObject && hops++ < MAX_DEPTH) v = v.`object`
        return v.takeIf { it !is COSObject }
    }

    private fun findRepeats() {
        val first = HashMap<String, Int>()
        objects.forEachIndexed { i, o ->
            if (o !is COSStream) return@forEachIndexed
            val digest = MessageDigest.getInstance("SHA-256")
            DigestOutputStream(Discard, digest).use { writeStream(o, it) }
            val key = digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
            first.putIfAbsent(key, i + 1)?.let { sameAs[i + 1] = it }
        }
    }

    private fun writeTo(out: Counting, trailer: COSDictionary) {
        val version = maxOf(doc.version, 1.5f)
        out.ascii("%PDF-${String.format(Locale.ROOT, "%.1f", version)}\n%")
        out.write(byteArrayOf(0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))
        val places = arrayOfNulls<Place>(objects.size + 1)
        var last = objects.size
        val extra = mutableListOf<Place>()

        objects.forEachIndexed { i, o ->
            if (o is COSStream && i + 1 !in sameAs) {
                places[i + 1] = Place(false, out.count)
                out.ascii("${i + 1} 0 obj\n")
                writeStream(o, out)
                out.ascii("\nendobj\n")
            }
        }
        objects.indices.filter { objects[it] !is COSStream }.chunked(PER_STREAM).forEach { chunk ->
            val index = StringBuilder()
            val body = ByteArrayOutputStream()
            val number = ++last
            chunk.forEachIndexed { place, i ->
                index.append(i + 1).append(' ').append(body.size()).append(' ')
                writeValue(objects[i], body)
                body.write('\n'.code)
                places[i + 1] = Place(true, number.toLong(), place)
            }
            val head = index.toString().toByteArray(Charsets.US_ASCII)
            extra += Place(false, out.count)
            packed(out, number, "/Type /ObjStm /N ${chunk.size} /First ${head.size}", head + body.toByteArray())
        }
        writeIndex(out, trailer, places.drop(1) + extra)
    }

    /** The cross-reference stream: one 9-byte row an object, then where to find it. */
    private fun writeIndex(out: Counting, trailer: COSDictionary, places: List<Place?>) {
        val start = out.count
        val number = places.size + 1
        val rows = ByteArrayOutputStream()
        fun row(type: Int, a: Long, b: Int) {
            rows.write(type)
            for (shift in 40 downTo 0 step 8) rows.write((a shr shift).toInt() and 0xFF)
            rows.write(b shr 8 and 0xFF)
            rows.write(b and 0xFF)
        }
        row(0, 0, 0xFFFF)
        places.forEach { p ->
            when {
                p == null -> row(0, 0, 0xFFFF)
                p.packed -> row(2, p.at, p.index)
                else -> row(1, p.at, 0)
            }
        }
        row(1, start, 0)
        val entries = ByteArrayOutputStream()
        trailer.entrySet().forEach { (key, value) ->
            key.writePDF(entries)
            entries.write(' '.code)
            writeRef(value, entries)
        }
        val dict = "/Type /XRef /Size ${number + 1} /W [1 6 2] ${entries.toString("ISO-8859-1")}"
        packed(out, number, dict, rows.toByteArray())
        out.ascii("startxref\n$start\n%%EOF\n")
    }

    private fun packed(out: Counting, number: Int, dict: String, content: ByteArray) {
        val small = deflate(content)
        out.ascii("$number 0 obj\n<<")
        out.write(dict.toByteArray(Charsets.ISO_8859_1))
        out.ascii(" /Filter /FlateDecode /Length ${small.size}>>\nstream\n")
        out.write(small)
        out.ascii("\nendstream\nendobj\n")
    }

    private fun writeStream(stream: COSStream, out: OutputStream) {
        out.ascii("<<")
        writeEntries(stream, out)
        out.ascii("/Length ${stream.length}>>\nstream\n")
        if (stream.length > 0) stream.createRawInputStream().use { it.copyTo(out) }
        out.ascii("\nendstream")
    }

    private fun writeEntries(dict: COSDictionary, out: OutputStream) {
        dict.entrySet().forEach { (key, value) ->
            if (dict is COSStream && key == COSName.LENGTH) return@forEach
            key.writePDF(out)
            out.write(' '.code)
            writeRef(value, out)
        }
    }

    /** Writes [value] in place, or as a pointer when it is an object of its own. */
    private fun writeRef(value: COSBase?, out: OutputStream) {
        val target = resolve(value)
        val number = if (value is COSObject || target is COSStream) target?.let { numbers[it] } else null
        if (number != null) out.ascii("${sameAs[number] ?: number} 0 R ") else writeValue(target, out)
    }

    private fun writeValue(value: COSBase?, out: OutputStream) {
        when (value) {
            is COSDictionary -> {
                out.ascii("<<")
                writeEntries(value, out)
                out.ascii(">>")
            }

            is COSArray -> {
                out.ascii("[")
                for (i in 0 until value.size()) writeRef(value.get(i), out)
                out.ascii("]")
            }

            is COSString -> COSWriter.writeString(value, out)

            is COSName -> value.writePDF(out)

            is COSInteger -> value.writePDF(out)

            is COSFloat -> value.writePDF(out)

            is COSBoolean -> value.writePDF(out)

            else -> out.ascii("null")
        }
        out.write(' '.code)
    }

    /** Counts what passes, since a PDF's index is made of byte offsets. */
    private class Counting(private val to: OutputStream) : OutputStream() {
        var count = 0L
            private set

        override fun write(b: Int) {
            to.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            to.write(b, off, len)
            count += len
        }
    }

    private object Discard : OutputStream() {
        override fun write(b: Int) = Unit

        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }

    companion object {
        private const val PER_STREAM = 200
        private const val MAX_DEPTH = 200

        private fun OutputStream.ascii(text: String) = write(text.toByteArray(Charsets.US_ASCII))

        fun deflate(content: ByteArray): ByteArray {
            val deflater = Deflater(Deflater.BEST_COMPRESSION)
            val result = ByteArrayOutputStream()
            DeflaterOutputStream(result, deflater).use { it.write(content) }
            deflater.end()
            return result.toByteArray()
        }
    }
}
