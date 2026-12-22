package com.flowfolio.core.catalog

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.security.MessageDigest

/** The server refused the file, so asking again would not help. */
class DownloadRefused(code: Int) : IOException("The download answered $code.")

/**
 * Downloads books into [dir], straight to disk. A dropped connection carries on from the bytes already there, up to
 * [ATTEMPTS] times; after that the part stays, and asking for the same book again continues it.
 *
 * It continues only when the server can confirm the file has not changed (`If-Range`), and starts again otherwise.
 */
class Downloader internal constructor(
    private val dir: File,
    private val pause: (Long) -> Unit,
    private val connect: (String) -> HttpURLConnection
) {
    constructor(dir: File) : this(dir, Thread::sleep, UrlHttp::connect)

    /**
     * The book's [CatalogBook.preferred] file, named after its title. [onProgress] gets the bytes so far and the
     * total (-1 when the server does not say); throwing from it stops the download and keeps the part.
     */
    fun download(book: CatalogBook, onProgress: (Long, Long) -> Unit = { _, _ -> }): File {
        val file = book.preferred ?: error("This book has no EPUB or PDF to download.")
        dir.mkdirs()
        val key = key(file.url)
        val part = File(dir, "$key.part")
        val stamp = File(dir, "$key.stamp")
        fetch(file.url, part, stamp, onProgress)
        stamp.delete()
        // The key keeps two books of the same title apart while both are on their way to the library.
        val folder = File(dir, key).apply { mkdirs() }
        val done = File(folder, safeName(book) + "." + file.format.lowercase())
        done.delete()
        if (!part.renameTo(done)) throw IOException("The download could not be saved.")
        return done
    }

    /** Deletes parts nobody came back for in [maxAge] milliseconds. */
    fun tidy(maxAge: Long = WEEK, now: Long = System.currentTimeMillis()) {
        dir.listFiles().orEmpty().filter { now - it.lastModified() > maxAge }.forEach { it.deleteRecursively() }
    }

    private fun fetch(url: String, part: File, stamp: File, onProgress: (Long, Long) -> Unit) {
        var attempt = 1
        while (true) {
            try {
                if (attempt(url, part, stamp, onProgress)) return
            } catch (e: DownloadRefused) {
                throw e
            } catch (e: IOException) {
                if (attempt >= ATTEMPTS) throw e
            }
            check(attempt < ATTEMPTS) { "The download did not finish." }
            pause(PAUSE * attempt)
            attempt++
        }
    }

    /** One request; true when the file is whole, false to ask again from the start. */
    private fun attempt(url: String, part: File, stamp: File, onProgress: (Long, Long) -> Unit): Boolean {
        val validator = if (stamp.exists()) stamp.readText() else ""
        val have = if (validator.isEmpty()) 0L else part.length()
        val c = connect(url)
        try {
            // Compressed bytes could not be continued from the middle.
            c.setRequestProperty("Accept-Encoding", "identity")
            if (have > 0) {
                c.setRequestProperty("Range", "bytes=$have-")
                c.setRequestProperty("If-Range", validator)
            }
            val from = start(c, have)
            if (from == null) {
                part.delete()
                stamp.delete()
            } else {
                if (from == 0L) stamp.writeText(validator(c))
                save(c, part, from, onProgress)
            }
            return from != null
        } finally {
            c.disconnect()
        }
    }

    /** Where in the file the answer begins: at [have], at 0, or null when it fits neither. */
    private fun start(c: HttpURLConnection, have: Long): Long? = when (val code = c.responseCode) {
        HttpURLConnection.HTTP_OK -> 0

        HttpURLConnection.HTTP_PARTIAL -> have.takeIf {
            c.getHeaderField("Content-Range")?.startsWith("bytes $it-") ==
                true
        }

        RANGE_NOT_SATISFIABLE -> null

        in RETRYABLE -> throw IOException("The download answered $code.")

        else -> throw DownloadRefused(code)
    }

    private fun save(c: HttpURLConnection, part: File, from: Long, onProgress: (Long, Long) -> Unit) {
        val total = c.contentLengthLong.let { if (it < 0) -1 else from + it }
        var got = from
        onProgress(got, total)
        FileOutputStream(part, from > 0).use { out ->
            c.inputStream.forEachChunk { buffer, n ->
                out.write(buffer, 0, n)
                got += n
                onProgress(got, total)
            }
        }
        if (total >= 0 && got != total) throw IOException("The connection closed early.")
    }

    /** What proves later that the file is still the same; a weak ETag does not, so the date stands in for it. */
    private fun validator(c: HttpURLConnection): String =
        c.getHeaderField("ETag")?.takeIf { it.startsWith("\"") } ?: c.getHeaderField("Last-Modified").orEmpty()

    private fun key(url: String): String = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        .take(KEY_BYTES).joinToString("") { "%02x".format(it) }

    private fun safeName(book: CatalogBook): String =
        book.title.replace(UNSAFE, "").trim(' ', '.').take(MAX_NAME).ifEmpty { "book" }

    private companion object {
        const val ATTEMPTS = 5
        const val PAUSE = 1_000L
        const val KEY_BYTES = 8
        const val MAX_NAME = 80
        const val WEEK = 7L * 24 * 60 * 60 * 1000
        const val RANGE_NOT_SATISFIABLE = 416
        val RETRYABLE = setOf(408, 429, 500, 502, 503, 504)
        val UNSAFE = Regex("[^\\p{L}\\p{M}\\p{N} ._-]")
    }
}
