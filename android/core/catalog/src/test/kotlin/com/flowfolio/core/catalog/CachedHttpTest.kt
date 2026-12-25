package com.flowfolio.core.catalog

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CachedHttpTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var clock = 1_000_000_000_000L
    private var asked = 0
    private var online = true

    private fun http() = CachedHttp(folder.root, maxAge = 1_000_000, now = { clock }) {
        asked++
        if (!online) throw IOException("offline")
        "$it $asked".toByteArray()
    }

    @Test
    fun anAnswerIsKeptForAWhileAndThenAskedForAgain() {
        val http = http()
        assertEquals("a 1", http.get("a"))
        assertEquals("a 1", http.get("a"))
        clock += 2_000_000
        assertEquals("a 2", http.get("a"))
    }

    @Test
    fun anOldAnswerIsBetterThanNoneWhenOffline() {
        val http = http()
        http.get("a")
        online = false
        clock += 2_000_000
        assertEquals("a 1", http.get("a"))
        assertThrows(IOException::class.java) { http.get("b") }
    }

    @Test
    fun aBadAnswerIsAskedForAgainTheNextDayAndAGoodOneIsKept() {
        val month = CachedHttp.DAY * 30
        val http = CachedHttp(folder.root, month, { clock }, good = { it.decodeToString() == "picture" }) {
            if (++asked == 1) "error page".toByteArray() else "picture".toByteArray()
        }
        assertEquals("error page", http.get("a"))
        clock += CachedHttp.DAY / 2
        assertEquals("not asked for twice on one day", "error page", http.get("a"))
        clock += CachedHttp.DAY
        assertEquals("picture", http.get("a"))
        clock += CachedHttp.DAY * 20
        assertEquals("picture", http.get("a"))
        assertEquals(2, asked)
    }

    @Test
    fun onlyTheNewestFilesAreKept() {
        val http = http()
        listOf("a", "b", "c").forEach {
            http.get(it)
            clock += 10_000
        }
        http.tidy(2)
        assertEquals(2, folder.root.listFiles().orEmpty().size)
        assertEquals("c 3", http.get("c"))
    }
}
