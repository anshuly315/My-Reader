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
