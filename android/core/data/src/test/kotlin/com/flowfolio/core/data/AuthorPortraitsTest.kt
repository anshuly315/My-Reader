package com.flowfolio.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/** Finding an author's picture, against made-up answers. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AuthorPortraitsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val picture = ByteArray(2_000).also {
        it[0] = 0xFF.toByte()
        it[1] = 0xD8.toByte()
    }
    private val asked = mutableListOf<String>()
    private var answers = mapOf<String, String>()
    private var pictures = mapOf<String, ByteArray>()
    private var offline = false
    private var clock = 1_000_000_000_000L

    private fun portraits() = OpenLibraryPortraits(
        { url -> answer(url) { answers.entries.firstOrNull { it.key in url }?.value } },
        { url -> answer(url) { pictures.entries.firstOrNull { it.key in url }?.value } },
        folder.root,
        UnconfinedTestDispatcher(),
        now = { clock }
    )

    private fun <T> answer(url: String, body: () -> T): T {
        asked += url
        if (offline) throw IOException("offline")
        return body()
    }

    @Test
    fun anAuthorIsFoundByOneOfTheirBooks() = runTest {
        answers = mapOf(
            "title=The+Time+Machine" to """{"docs":[{"author_key":["OL1A"],"author_name":["Herbert George Wells"]}]}"""
        )
        pictures = mapOf("OL1A-L.jpg" to picture)
        val found = portraits().find("H. G. Wells", listOf("The Time Machine"))
        assertNotNull(found)
        assertEquals(picture.size.toLong(), found!!.length())
        // The second time it is on the phone.
        asked.clear()
        assertEquals(found, portraits().find("H. G. Wells", listOf("The Time Machine")))
        assertTrue(asked.isEmpty())
    }

    @Test
    fun aBookBySomeoneElseGivesNoFace() = runTest {
        answers = mapOf("search.json" to """{"docs":[{"author_key":["OL2A"],"author_name":["Sarah Smith"]}]}""")
        pictures = mapOf("OL2A" to picture)
        assertNull(portraits().find("John Smith", listOf("Collected Papers")))
    }

    @Test
    fun aNameAloneMustBelongToOneWellKnownAuthor() = runTest {
        pictures = mapOf("OL3A" to picture, "OL4A" to picture)
        answers = mapOf(
            "authors.json" to """{"docs":[{"key":"OL3A","name":"Jane Austen","work_count":400},
                {"key":"OL9A","name":"Jane Austen Leigh","work_count":600}]}"""
        )
        assertNotNull(portraits().find("Austen, Jane", listOf("scan_0042")))
        answers = mapOf(
            "authors.json" to """{"docs":[{"key":"OL4A","name":"David Cooper","work_count":40},
                {"key":"OL5A","name":"David Cooper","work_count":35}]}"""
        )
        assertNull(portraits().find("David Cooper", listOf("scan_0042")))
        assertNull(portraits().find("anshul", listOf("scan_0042")))
    }

    @Test
    fun noPictureIsRememberedForAMonthButNoConnectionIsNot() = runTest {
        offline = true
        assertNull(portraits().find("Homer Jay", listOf("The Odyssey")))
        offline = false
        asked.clear()
        assertNull(portraits().find("Homer Jay", listOf("The Odyssey")))
        assertTrue(asked.isNotEmpty())
        asked.clear()
        assertNull(portraits().find("Homer Jay", listOf("The Odyssey")))
        assertTrue(asked.isEmpty())
        clock += 31L * 24 * 60 * 60 * 1000
        portraits().find("Homer Jay", listOf("The Odyssey"))
        assertTrue(asked.isNotEmpty())
    }

    @Test
    fun namesAreShownAsTheyAreSaid() {
        assertEquals("D. G. Cooper", AuthorNames.shown("Cooper, D. G. (David G.)"))
        assertEquals("Jane Austen", AuthorNames.shown("Austen, Jane"))
        assertEquals("King, Jr.", AuthorNames.shown("King, Jr."))
        assertEquals("Mary Shelley, Percy Shelley", AuthorNames.shown("Mary Shelley, Percy Shelley"))
        assertTrue(AuthorNames.alike("Mary Wollstonecraft Shelley", "Mary Shelley"))
        assertFalse(AuthorNames.alike("Mary Shelley", "Percy Shelley"))
    }
}
