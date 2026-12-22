package com.flowfolio.core.catalog

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URL
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Against a real server on this machine, so dropped connections and ranges are the real thing. */
class DownloaderTest {
    @get:Rule val folder = TemporaryFolder()

    private val content = ByteArray(300_000) { (it % 251).toByte() }
    private val changed = ByteArray(300_000) { (it % 13).toByte() }
    private val ranges = mutableListOf<String?>()
    private lateinit var server: HttpServer

    /** Answers the n-th request (from 0). */
    private var answer: (HttpExchange, Int) -> Unit = { x, _ -> x.send(content) }

    @Before
    fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { x ->
            ranges += x.requestHeaders.getFirst("Range")
            // A handler that breaks off mid-body closes the connection, as a lost network does.
            runCatching { answer(x, ranges.size - 1) }
            x.close()
        }
        server.start()
    }

    @After
    fun stop() = server.stop(0)

    private fun HttpExchange.send(bytes: ByteArray, tag: String? = "\"one\"", cutAt: Int? = null) {
        tag?.let { responseHeaders.set("ETag", it) }
        val from = requestHeaders.getFirst("Range")
            ?.takeIf { requestHeaders.getFirst("If-Range") == tag }
            ?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
        if (from > 0) responseHeaders.set("Content-Range", "bytes $from-${bytes.size - 1}/${bytes.size}")
        sendResponseHeaders(if (from > 0) 206 else 200, (bytes.size - from).toLong())
        val to = cutAt ?: bytes.size
        responseBody.write(bytes, from, to - from)
        responseBody.flush()
        if (cutAt != null) throw IOException("cut")
    }

    private val url get() = "http://127.0.0.1:${server.address.port}/book.epub"

    private fun book(title: String = "Odd/Name: Book?") =
        CatalogBook("x", "1", title, emptyList(), files = listOf(BookFile(url, "EPUB")))

    private fun downloader() = Downloader(folder.root, pause = {}) { URL(it).openConnection() as HttpURLConnection }

    @Test
    fun savesUnderASafeName() {
        val file = downloader().download(book())
        assertEquals("OddName Book.epub", file.name)
        assertArrayEquals(content, file.readBytes())
        assertEquals("book.epub", downloader().download(book("../..")).name)
    }

    @Test
    fun carriesOnAfterADroppedConnection() {
        answer = { x, n -> x.send(content, cutAt = if (n == 0) 200_000 else null) }
        val seen = mutableListOf<Long>()
        val file = downloader().download(book()) { got, total ->
            seen += got
            assertEquals(content.size.toLong(), total)
        }
        assertArrayEquals(content, file.readBytes())
        assertEquals(2, ranges.size)
        assertNull(ranges[0])
        assertTrue(ranges[1]!!, ranges[1]!!.removePrefix("bytes=").removeSuffix("-").toInt() in 1..200_000)
        assertEquals("the progress never goes back", seen.sorted(), seen)
    }

    @Test
    fun continuesAPartLeftByAnEarlierTry() {
        class Stopped : RuntimeException()
        assertThrows(Stopped::class.java) {
            downloader().download(book()) { got, _ -> if (got > 100_000) throw Stopped() }
        }
        assertArrayEquals(content, downloader().download(book()).readBytes())
        assertTrue(ranges.last().toString(), ranges.last()!!.startsWith("bytes="))
    }

    @Test
    fun startsAgainWhenTheFileChangedOnTheServer() {
        answer = { x, n -> if (n == 0) x.send(content, cutAt = 200_000) else x.send(changed, tag = "\"two\"") }
        assertArrayEquals(changed, downloader().download(book()).readBytes())
    }

    @Test
    fun startsAgainWhenTheServerCannotProveTheFileIsTheSame() {
        answer = { x, n -> x.send(content, tag = null, cutAt = if (n == 0) 200_000 else null) }
        assertArrayEquals(content, downloader().download(book()).readBytes())
        assertEquals(listOf<String?>(null, null), ranges)
    }

    @Test
    fun aRefusalIsNotRetriedAndABusyServerIs() {
        answer = { x, _ -> x.sendResponseHeaders(404, -1) }
        assertThrows(DownloadRefused::class.java) { downloader().download(book()) }
        assertEquals(1, ranges.size)
        answer = { x, n -> if (n == 1) x.sendResponseHeaders(503, -1) else x.send(content) }
        assertArrayEquals(content, downloader().download(book()).readBytes())
    }

    @Test
    fun givesUpAfterFiveTries() {
        answer = { x, _ -> x.sendResponseHeaders(503, -1) }
        assertThrows(IOException::class.java) { downloader().download(book()) }
        assertEquals(5, ranges.size)
    }

    @Test
    fun tidyDropsOnlyOldParts() {
        val old = File(folder.root, "old.part").apply { writeText("x") }
        val new = File(folder.root, "new.part").apply { writeText("x") }
        old.setLastModified(1_000)
        downloader().tidy()
        assertFalse(old.exists())
        assertTrue(new.exists())
    }
}
