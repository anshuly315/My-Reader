package com.flowfolio.core.data

import java.io.Reader
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadUpToTest {
    @Test
    fun aShortAnswerIsReadWhole() = assertEquals("short", StringReader("short").readUpTo(100))

    @Test
    fun anAnswerWithoutEndIsReadOnlyToTheLimit() {
        var given = 0L
        val endless = object : Reader() {
            override fun read(into: CharArray, from: Int, most: Int): Int {
                into.fill('a', from, from + most)
                given += most
                return most
            }

            override fun close() = Unit
        }
        assertEquals(20_000, endless.readUpTo(20_000).length)
        assertTrue("nothing past the limit is asked for", given == 20_000L)
    }
}
