package com.flowfolio.core.data

import com.flowfolio.core.model.Shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelvesBackupTest {
    private val phone = ShelvesBackup.lines(
        listOf(Shelf(1, "Sci\tfi", listOf("b", "a")), Shelf(2, "Empty", emptyList())),
        mapOf("a" to "WANT_TO_READ")
    )

    @Test
    fun aNewPhoneTakesEverythingInShelfOrder() {
        val added = ShelvesBackup.additions(phone, mine = emptyList(), written = emptyList())
        assertEquals(phone, added)
        assertEquals(listOf("S", "Sci\tfi", ""), ShelvesBackup.fields(added[0]))
        assertEquals(listOf("b", "a"), added.filter { it.startsWith("M") }.map { ShelvesBackup.bookOf(it) })
    }

    @Test
    fun whatThisPhoneRemovedStaysAway() {
        val left = ShelvesBackup.lines(listOf(Shelf(1, "Sci\tfi", listOf("b"))), emptyMap())
        assertTrue(ShelvesBackup.additions(phone, left, written = phone).isEmpty())
    }

    @Test
    fun whatAnotherPhoneAddedComesIn() {
        val other = ShelvesBackup.lines(listOf(Shelf(9, "Empty", listOf("c"))), mapOf("a" to "PAUSED", "c" to "PAUSED"))
        // "Empty" is here already, and book a has an intention of its own here.
        assertEquals(listOf(other[1], other[3]), ShelvesBackup.additions(other, phone, phone))
    }

    @Test
    fun booksNotOnThisPhoneWaitInTheFile() {
        val waiting = ShelvesBackup.waiting(phone, known = setOf("b"))
        assertEquals(listOf("a", "a"), waiting.map { ShelvesBackup.bookOf(it) })
    }

    @Test
    fun brokenLinesAreIgnored() {
        assertTrue(ShelvesBackup.additions(listOf("", "S", "X\ta\tb", "M\t\tb"), emptyList(), emptyList()).isEmpty())
    }
}
