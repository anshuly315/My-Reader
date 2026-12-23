package com.flowfolio.core.catalog

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    private val gutenbergSearch = """
        <?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns="http://www.w3.org/2005/Atom">
          <title>Books: austen</title>
          <link rel="next" type="application/atom+xml;profile=opds-catalog"
                href="/ebooks/search.opds/?query=austen&amp;start_index=26"/>
          <entry>
            <id>https://www.gutenberg.org/ebooks/search.opds/?sort_order=title</id>
            <title>Sort Alphabetically</title>
            <link type="application/atom+xml;profile=opds-catalog" rel="subsection"
                  href="/ebooks/search.opds/?query=austen&amp;sort_order=title"/>
          </entry>
          <entry>
            <id>https://www.gutenberg.org/ebooks/1342.opds</id>
            <title>Pride and Prejudice</title>
            <content type="text">Jane Austen</content>
            <link type="application/atom+xml;profile=opds-catalog" rel="subsection" href="/ebooks/1342.opds"/>
            <link type="image/png" rel="http://opds-spec.org/image/thumbnail" href="data:image/png;base64,AAAA"/>
          </entry>
        </feed>
    """.trimIndent()

    /** As the site answers, cut down: the edition without pictures first, then the one with them. */
    private val gutenbergBook = """
        <feed xmlns="http://www.w3.org/2005/Atom" xmlns:dcterms="http://purl.org/dc/terms/">
          <title>Pride and Prejudice by Jane Austen</title>
          <entry>
            <id>urn:gutenberg:1342:2</id>
            <title>Pride and Prejudice</title>
            <content type="xhtml"><div xmlns="http://www.w3.org/1999/xhtml">
              <p>This edition had all images removed.</p>
              <p>
              Summary:
              "Pride and Prejudice" is a classic. (This is an automatically generated summary.)
              </p>
              <p>Author: Austen, Jane, 1775-1817</p></div></content>
            <author><name>Austen, Jane</name></author>
            <category scheme="http://purl.org/dc/terms/LCSH" term="Courtship -- Fiction"/>
            <category scheme="http://purl.org/dc/terms/LCC" term="PR" label="Language and Literatures"/>
            <category scheme="http://purl.org/dc/terms/DCMIType" term="Text"/>
            <dcterms:language>en</dcterms:language>
            <link type="application/epub+zip" rel="http://opds-spec.org/acquisition"
                  href="https://www.gutenberg.org/ebooks/1342.epub.noimages"/>
          </entry>
          <entry>
            <id>urn:gutenberg:1342:3</id>
            <title>Pride and Prejudice</title>
            <link type="application/epub+zip" rel="http://opds-spec.org/acquisition"
                  href="https://www.gutenberg.org/ebooks/1342.epub3.images"/>
          </entry>
        </feed>
    """.trimIndent()

    @Test
    fun gutenbergListsBooksAndReadsTheirFilesLater() {
        val asked = mutableListOf<String>()
        val source = GutenbergSource {
            asked += it
            if (it.endsWith("1342.opds")) gutenbergBook else gutenbergSearch
        }
        val page = source.search("jane austen")
        assertTrue(asked.single().endsWith("&query=jane+austen"))
        assertEquals("https://www.gutenberg.org/ebooks/search.opds/?query=austen&start_index=26", page.nextPage)
        val book = page.books.single()
        assertEquals("Pride and Prejudice", book.title)
        assertEquals(listOf("Jane Austen"), book.authors)
        assertEquals("https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg", book.coverUrl)
        assertTrue(book.available)

        val full = source.details(book)
        assertEquals("https://www.gutenberg.org/ebooks/1342.epub3.images", full.preferred?.url)
        assertEquals(listOf("Jane Austen"), full.authors)
        assertEquals(listOf("en"), full.languages)
        assertEquals(listOf("Courtship -- Fiction"), full.subjects)
        assertEquals("\"Pride and Prejudice\" is a classic.", full.summary)
    }

    @Test
    fun gutenbergReadsTheFactsAboutABook() {
        val facts = "Summary: A novel. (This is an automatically generated summary.) Reading Level: Reading ease " +
            "score: 64.4 (8th grade). Author: Austen, Jane Published: Jun 1, 1998 Downloads: 156370"
        val feed = """<feed xmlns="http://www.w3.org/2005/Atom"><entry><title>P</title><content>$facts</content>
            <link type="application/epub+zip" rel="http://opds-spec.org/acquisition" href="/ebooks/1.epub.images"/>
            </entry></feed>"""
        val url = "https://www.gutenberg.org/ebooks/1.opds"
        val book = GutenbergSource { feed }.details(CatalogBook("gutenberg", "1", "P", emptyList(), detailsUrl = url))
        assertEquals("A novel.", book.summary)
        assertEquals(156370, book.downloads)
        assertEquals("Jun 1, 1998", book.released)
        assertEquals(64, book.ease)
        assertEquals("s.Courtship s.Fiction", GutenbergSource.subject("Courtship -- Fiction"))
    }

    @Test
    fun gutenbergTakesADownloadCountForWhatItIs() {
        val feed = """<feed xmlns="http://www.w3.org/2005/Atom"><entry><title>Memorabilia</title>
            <content type="text">2427 downloads</content>
            <link type="application/atom+xml;profile=opds-catalog" href="/ebooks/44730.opds"/></entry></feed>"""
        val book = GutenbergSource { feed }.search("").books.single()
        assertEquals(emptyList<String>(), book.authors)
        assertEquals(2427, book.downloads)
    }

    @Test
    fun gutenbergOpensANextPageAsItIs() {
        var asked = ""
        val next = "https://www.gutenberg.org/ebooks/search.opds/?query=austen&start_index=26"
        GutenbergSource {
            asked = it
            gutenbergSearch
        }.search("ignored", next)
        assertEquals(next, asked)
    }

    private val archiveSearch = """
        {"response":{"numFound":50,"docs":[{"identifier":"moby00melv","title":"Moby Dick",
         "creator":["Herman Melville","A. Editor"],"downloads":12,"language":"eng"}]}}
    """.trimIndent()

    private val archiveItem = """
        {"files":[{"name":"moby.epub"},{"name":"scan files/page.jpg"},{"name":"moby book.pdf"},
                  {"name":"moby_encrypted.pdf"},{"name":"hidden.pdf","private":"true"}],
         "metadata":{"description":["<p>A whale.</p>","And a captain."]}}
    """.trimIndent()

    @Test
    fun archiveSearchAndDetails() {
        val source = ArchiveSource({ if ("advancedsearch" in it) archiveSearch else archiveItem })
        val page = source.search("moby")
        assertEquals("2", page.nextPage)
        val book = page.books.single()
        assertEquals(listOf("Herman Melville", "A. Editor"), book.authors)
        assertEquals("https://archive.org/services/img/moby00melv", book.coverUrl)
        val full = source.details(book)
        assertEquals(listOf("EPUB", "PDF"), full.files.map { it.format })
        assertTrue(full.files[1].url.endsWith("/moby%20book.pdf"))
        assertEquals("A whale. And a captain.", full.summary)
        assertNull(source.search("moby", "3").nextPage)
    }

    @Test
    fun archiveAsksOnlyForOldBooksAndInPlainWords() {
        var asked = ""
        ArchiveSource({
            asked = URLDecoder.decode(it, "UTF-8")
            archiveSearch
        }, thisYear = 2026).search("Alice: (a tale) OR \"not")
        assertTrue(asked, "q=(Alice a tale or not) AND mediatype:texts" in asked)
        assertTrue(asked, "date:[1000-01-01 TO 1930-12-31]" in asked)
    }

    @Test
    fun libraryNamesReadNaturally() {
        assertEquals("Lewis Carroll", plainName("Carroll, Lewis, 1832-1898"))
        assertEquals("Lewis Carroll", plainName("Carroll, Lewis"))
        assertEquals("Homer", plainName("Homer"))
        assertEquals("Smith, Elder, and Co.", plainName("Smith, Elder, and Co."))
    }

    @Test(expected = IllegalArgumentException::class)
    fun plainHttpIsRefused() {
        UrlHttp.get("http://example.com")
    }

    @Test
    fun aBookWithNothingToOpenIsNotAvailable() {
        assertFalse(CatalogBook("x", "1", "Kindle only", emptyList()).available)
    }
}
