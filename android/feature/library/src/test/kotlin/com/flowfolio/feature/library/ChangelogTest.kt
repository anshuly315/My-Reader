package com.flowfolio.feature.library

import com.flowfolio.core.designsystem.Glyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogTest {
    private val md = """
        # Changelog

        ## [Unreleased]

        > A quote that is dropped.

        ### Added
        - **Search** in the book, with a [link](https://example.com)
          that wraps.
          - A nested `detail`.

        ### Fixed
        - A crash.

        ## [0.6.0-canary.1] - 2026-11-08

        ### Changed
        - Something.
    """.trimIndent()

    @Test
    fun readsVersionsSectionsAndBullets() {
        val all = Changelog.parse(md)
        assertEquals(listOf("Unreleased", "0.6.0-canary.1"), all.map { it.version })
        assertNull(all[0].date)
        assertEquals("2026-11-08", all[1].date)
        val added = all[0].sections[0]
        assertEquals("New", added.heading)
        assertEquals("**Search** in the book, with a link that wraps.", added.lines[0].text)
        assertEquals(1, added.lines[1].depth)
        assertEquals("A nested detail.", added.lines[1].text)
        assertEquals("Fixed", all[0].sections[1].heading)
    }

    @Test
    fun currentFallsBackToTheNewest() {
        val all = Changelog.parse(md)
        assertEquals("0.6.0-canary.1", Changelog.current(all, "0.6.0-canary.1")?.version)
        // A build ahead of the changelog shows the unreleased notes under its own version.
        assertEquals("9.9.9", Changelog.current(all, "9.9.9")?.version)
    }

    @Test
    fun aForReadersSectionIsShownOnItsOwn() {
        val all = Changelog.parse(
            "## [1.1.0] - 2026-11-12\n\n### For readers\n- Arabic books read.\n\n### Phase 7 M3\n- CER 16%.\n"
        )
        val notes = Changelog.current(all, "1.1.0")!!
        assertEquals(listOf("For readers"), notes.sections.map { it.heading })
        assertEquals("Arabic books read.", notes.sections.single().lines.single().text)
    }

    @Test
    fun skipsAnEmptyUnreleasedAndADebugSuffix() {
        val all = Changelog.parse("## [Unreleased]\n\n## [1.0.0] - 2026-11-10\n\n### Fixed\n- A bug.\n")
        assertEquals(listOf("1.0.0"), all.map { it.version })
        assertEquals("1.0.0", Changelog.current(all, "1.0.0-dev")?.version)
        assertEquals("1.0.0", Changelog.current(all, "0.9.0")?.version)
    }

    @Test
    fun onlyPagewellsOwnVersionsAreKept() {
        val all = Changelog.parse(
            "## [1.0] - 2026-12-25\n\n### For readers\n- **Home.** Shorter.\n\n" +
                "## [0.7.0-beta.8] - 2026-11-13\n\n### For readers\n- FlowFolio's.\n"
        )
        assertEquals(listOf("1.0"), all.filter(Changelog::ours).map { it.version })
    }

    @Test
    fun theBundledChangelogStartsWithTheInstalledVersionInWordsForReaders() {
        val file = generateSequence(java.io.File("").absoluteFile) { it.parentFile }
            .map { java.io.File(it, "CHANGELOG.md") }.first { it.exists() }
        val own = Changelog.parse(file.readText()).filter(Changelog::ours)
        val news = own.map(Changelog::forReaders).first().sections.flatMap { it.lines }.map(::news)
        assertEquals("1.0", own.first().version)
        assertTrue(news.any { it.fixed } && news.any { it.title == "A shorter Home" })
        assertTrue(news.all { "**" !in it.text || it.title == null })
    }

    @Test
    fun aLineOfNewsHasATitleItsTextAndAnIcon() {
        val home = news(NotesLine(0, "**Arrange Home your way.** Tap a heading."))
        assertEquals(News("Arrange Home your way", "Tap a heading."), home)
        assertEquals(Glyph.Sliders, home.glyph)
        // Bold words that run on into the sentence are not a title.
        assertNull(news(NotesLine(0, "**Recommended books are in Explore,** as the first row.")).title)
        val fixed = news(NotesLine(0, "**Fixed: a file the phone will not delete** keeps its book."))
        assertEquals(News(null, "A file the phone will not delete keeps its book.", fixed = true), fixed)
    }

    @Test
    fun theNotesOfAPublishedBuildAreItsBulletsAlone() {
        val notes = Changelog.published("1.1", "- **One.** First.\n- **Two.** Second.\n")!!
        assertEquals("1.1", notes.version)
        assertEquals(listOf("One", "Two"), notes.sections.single().lines.map { news(it).title })
        assertNull(Changelog.published("1.1", ""))
    }
}
