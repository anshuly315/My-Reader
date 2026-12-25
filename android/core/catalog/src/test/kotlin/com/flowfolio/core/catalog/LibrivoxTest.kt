package com.flowfolio.core.catalog

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrivoxTest {
    private val list = """{"response":{"numFound":61,"docs":[
        {"identifier":"alice_in_wonderland_librivox","title":"Alice's Adventures in Wonderland, by Lewis Carroll",
         "creator":"Lewis Carroll","downloads":24155317},
        {"identifier":"time_machine_v3","title":"The Time Machine (version 3)","creator":["H. G. Wells"]}]}}"""

    private val record = """{"metadata":{"title":"The Art of War","subject":"librivox; audiobook; war; Sun Tzu",
        "description":"<div><a href=\"http://librivox.org/x\">Librivox</a> recording of The Art of War.<br /></div><div>Read by Moira Fogarty.</div> For further information, including links to online text, go to LibriVox."},
        "files":[
        {"name":"art_02.mp3","format":"VBR MP3","title":"3 Attack By Stratagem","track":"2/7","length":"465.67"},
        {"name":"art_01.mp3","format":"VBR MP3","title":"1 Laying Plans","track":"1/7","length":"507.1"},
        {"name":"art_01_64kb.mp3","format":"64Kbps MP3","original":"art_01.mp3","length":"08:26"},
        {"name":"Art War_1107.jpg","format":"JPEG","size":"86335"},
        {"name":"__ia_thumb.jpg","format":"Item Tile","size":"12923"}]}"""

    @Test
    fun aListGivesTidyTitlesAndTheNextPage() {
        val asked = mutableListOf<String>()
        val page = LibrivoxSource {
            asked += it
            list
        }.search("")
        assertEquals(listOf("Alice's Adventures in Wonderland", "The Time Machine"), page.books.map { it.title })
        assertEquals(listOf("H. G. Wells"), page.books[1].authors)
        assertEquals("https://archive.org/services/img/alice_in_wonderland_librivox", page.books[0].coverUrl)
        assertEquals(24155317, page.books[0].downloads)
        assertTrue(asked.single().endsWith("&page=1"))
        assertEquals(asked.single().removeSuffix("1") + "2", page.nextPage)
    }

    @Test
    fun theLastPageHasNoNext() {
        val source = LibrivoxSource { list }
        val third = source.search("").nextPage!!.removeSuffix("2") + "3"
        assertNull(source.search("", third).nextPage)
    }

    @Test
    fun aSearchLooksInTitlesAndAuthorsAndDropsSyntax() {
        var asked = ""
        LibrivoxSource {
            asked = URLDecoder.decode(it, "UTF-8")
            list
        }.search("sherlock: (holmes) OR")
        assertTrue(asked, "(title:(sherlock holmes) OR creator:(sherlock holmes))" in asked)
        assertTrue(asked, "collection:librivoxaudio AND mediatype:audio" in asked)
    }

    @Test
    fun aShelfAsksForEnglishRecordingsOfOneSubject() {
        val url = URLDecoder.decode(LibrivoxSource.shelf("science fiction"), "UTF-8")
        assertTrue(url, "subject:(science fiction) AND language:(eng OR English)" in url)
    }

    @Test
    fun aBooksChaptersComeInOrderAsTheLightFiles() {
        val book = CatalogBook("librivox", "art_of_war_librivox", "The Art of War", listOf("Sun Tzu"))
        var asked = ""
        val audio = LibrivoxSource {
            asked = it
            record
        }.audio(book)
        assertEquals("https://archive.org/metadata/art_of_war_librivox", asked)
        assertEquals(listOf("1 Laying Plans", "3 Attack By Stratagem"), audio.tracks.map { it.title })
        assertEquals("https://archive.org/download/art_of_war_librivox/art_01_64kb.mp3", audio.tracks[0].url)
        assertEquals("https://archive.org/download/art_of_war_librivox/art_02.mp3", audio.tracks[1].url)
        assertEquals(listOf(507, 465), audio.tracks.map { it.seconds })
        assertEquals(972, audio.seconds)
        assertEquals("Librivox recording of The Art of War.\nRead by Moira Fogarty.", audio.book.summary)
        assertEquals(listOf("war", "Sun Tzu"), audio.book.subjects)
        assertEquals("https://archive.org/download/art_of_war_librivox/Art%20War_1107.jpg", audio.book.coverUrl)
    }

    @Test
    fun aChapterNamedAfterItsFileIsCalledByItsNumber() {
        val name = { title: String -> LibrivoxSource.chapterName(title, 4) }
        assertEquals("Chapter 1", name("wonderland_ch_01"))
        assertEquals("Chapter 12", name("dracula_chapter12"))
        assertEquals("Part 4", name("artofwar_64kb"))
        assertEquals("Part 4", name(" "))
        assertEquals("Bk1 Ch01 - The Period", name("Bk1 Ch01 - The Period"))
        assertEquals("Ch._01 of 9", name("Ch._01 of 9"))
    }

    @Test
    fun lengthsAreReadAsSecondsOrAsAClock() {
        assertEquals(507, LibrivoxSource.seconds("507.1"))
        assertEquals(506, LibrivoxSource.seconds("08:26"))
        assertEquals(3723, LibrivoxSource.seconds("1:02:03"))
        assertEquals(0, LibrivoxSource.seconds(""))
    }
}
