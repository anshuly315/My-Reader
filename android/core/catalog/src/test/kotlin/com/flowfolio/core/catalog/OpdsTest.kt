package com.flowfolio.core.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OpdsTest {
    private val root = "https://books.example.org/opds/"

    private val atom = """
        <feed xmlns="http://www.w3.org/2005/Atom" xmlns:dc="http://purl.org/dc/terms/">
          <title>My books</title>
          <link rel="search" type="application/opensearchdescription+xml" href="search.xml"/>
          <link rel="next" type="application/atom+xml" href="?page=2"/>
          <entry>
            <title>By author</title><id>a</id><content type="text">12 authors</content>
            <link type="application/atom+xml;profile=opds-catalog;kind=navigation" href="authors"/>
          </entry>
          <entry>
            <title>Free one</title><id>b1</id>
            <author><name>Ada Writer</name></author><author><name>Ben Writer</name></author>
            <dc:language>hi</dc:language>
            <summary type="html">&lt;b&gt;Short&lt;/b&gt; words</summary>
            <link rel="http://opds-spec.org/image/thumbnail" type="image/jpeg" href="t.jpg"/>
            <link rel="http://opds-spec.org/image" type="image/jpeg" href="c.jpg"/>
            <link rel="http://opds-spec.org/acquisition" type="application/pdf" href="b1.pdf"/>
            <link rel="http://opds-spec.org/acquisition/open-access" type="application/epub+zip"
                  href="http://books.example.org/b 1.epub"/>
          </entry>
          <entry>
            <title>For sale</title><id>b2</id>
            <link rel="http://opds-spec.org/acquisition/buy" type="application/epub+zip" href="b2.epub"/>
            <link rel="http://opds-spec.org/acquisition/sample" type="application/epub+zip" href="b2s.epub"/>
          </entry>
        </feed>
    """.trimIndent()

    private val description = """
        <OpenSearchDescription xmlns="http://a9.com/-/spec/opensearch/1.1/">
          <Url type="text/html" template="https://books.example.org/s?q={searchTerms}"/>
          <Url type="application/atom+xml" template="/opds/find?q={searchTerms}&amp;p={startPage?}"/>
        </OpenSearchDescription>
    """.trimIndent()

    @Test
    fun atomFeedGivesBooksAndFolders() {
        val feed = Opds.parse(atom, root, "mine")
        assertEquals("My books", feed.title)
        assertEquals(CatalogFolder("By author", "${root}authors", "12 authors"), feed.folders.single())
        assertEquals("$root?page=2", feed.next)
        val book = feed.books.first()
        assertEquals(listOf("Ada Writer", "Ben Writer"), book.authors)
        assertEquals(listOf("hi"), book.languages)
        assertEquals("Short words", book.summary)
        assertEquals("${root}c.jpg", book.coverUrl)
        // EPUB comes before PDF, and an old http address is asked for over https.
        assertEquals("https://books.example.org/b%201.epub", book.preferred?.url)
        assertFalse("a sale or a sample is not a download", feed.books[1].available)
    }

    @Test
    fun searchReadsTheDescriptionOnce() {
        val asked = mutableListOf<String>()
        val source = OpdsSource(SavedCatalog("Mine", root)) {
            asked += it
            if (it.endsWith("search.xml")) description else atom
        }
        assertTrue(source.search("").canSearch)
        asked.clear()
        source.search("two words")
        source.search("again")
        assertEquals(
            listOf(root, "${root}search.xml", "${root}find?q=two+words&p=", "${root}find?q=again&p="),
            asked
        )
    }

    @Test
    fun jsonFeedGivesBooksFoldersAndSearch() {
        val feed = Opds.parse(
            """
            {"metadata":{"title":{"en":"Shelf"}},
             "links":[{"rel":"search","href":"/find{?query,title}","templated":true,"type":"application/opds+json"},
                      {"rel":["next"],"href":"?page=2"}],
             "navigation":[{"title":"New","href":"new","type":"application/opds+json"}],
             "groups":[{"metadata":{"title":"Popular"},"publications":[
               {"metadata":{"title":"Emma","author":[{"name":"Jane Austen"},"Someone"],"language":"en",
                            "subject":["Fiction"],"description":"<i>Match</i>making","identifier":"urn:1"},
                "links":[{"rel":"http://opds-spec.org/acquisition/open-access","href":"/emma.epub",
                          "type":"application/epub+zip"}],
                "images":[{"href":"/emma.jpg","type":"image/jpeg"}]}]}]}
            """,
            root
        )
        assertEquals("Shelf", feed.title)
        assertEquals("${root}new", feed.folders.single().url)
        assertEquals("$root?page=2", feed.next)
        assertEquals("https://books.example.org/find?query=big+emma", Opds.fill(feed.searchTemplate!!, "big emma"))
        val book = feed.books.single()
        assertEquals(listOf("Jane Austen", "Someone"), book.authors)
        assertEquals("https://books.example.org/emma.epub", book.preferred?.url)
        assertEquals("https://books.example.org/emma.jpg", book.coverUrl)
        assertEquals("Match making", book.summary)
    }

    @Test
    fun aTypedAddressIsCheckedAndNamed() {
        val asked = mutableListOf<String>()
        val http = Http {
            asked += it
            atom
        }
        assertEquals(
            SavedCatalog("My books", "https://books.example.org/opds"),
            SavedCatalog.find(" books.example.org/opds ", http)
        )
        assertEquals("https://old.example.org/opds", SavedCatalog.find("http://old.example.org/opds", http).url)
        assertThrows(IllegalArgumentException::class.java) { SavedCatalog.find("ftp://example.org", http) }
        assertEquals(2, asked.size)
    }

    @Test
    fun pagesThatAreNotCatalogsAreRefused() {
        val page = Http { "<!DOCTYPE html><html><head><title>Hi</title></head></html>" }
        assertThrows(IllegalArgumentException::class.java) { SavedCatalog.find("example.org", page) }
        assertThrows(IllegalArgumentException::class.java) { SavedCatalog.find("example.org") { "<html/>" } }
        assertThrows(IllegalArgumentException::class.java) { SavedCatalog.find("example.org") { """{"a":1}""" } }
    }

    @Test
    fun savedCatalogsSurviveARoundTrip() {
        val all =
            listOf(SavedCatalog("A \"quoted\" name", "https://a.example/opds"), SavedCatalog("B", "https://b.example"))
        assertEquals(all, SavedCatalog.decode(SavedCatalog.encode(all)))
        assertEquals(emptyList<SavedCatalog>(), SavedCatalog.decode("not json"))
    }

    @Test
    fun linksThatAreNotWebAddressesAreDropped() {
        assertNull(Opds.resolve(root, "data:image/png;base64,AA"))
        assertNull(Opds.resolve(root, ""))
        assertEquals("https://books.example.org/x{?q}", Opds.resolve(root, "/x{?q}"))
    }
}
