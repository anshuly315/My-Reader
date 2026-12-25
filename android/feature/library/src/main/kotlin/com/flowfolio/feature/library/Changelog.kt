package com.flowfolio.feature.library

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.flowfolio.core.designsystem.FlowFolio

/** One version's notes from `CHANGELOG.md`: its name ("0.6.0-canary.1", or "Unreleased"), date and sections. */
data class VersionNotes(val version: String, val date: String?, val sections: List<NotesSection>)

/** "New", "Changed" or "Fixed" (Keep a Changelog's Added, Changed, Fixed...), with its bullet lines. */
data class NotesSection(val heading: String, val lines: List<NotesLine>)

/** A bullet at [depth] (0 top level). */
data class NotesLine(val depth: Int, val text: String)

/**
 * Reads `CHANGELOG.md` (ADR-0052: What's new comes from the changelog bundled in the APK, so it works offline and says
 * exactly what this build is). Versions are `## [x]` headings, sections `### X`; block quotes and links are dropped.
 */
object Changelog {
    /** The file the build copies into the APK's assets (`app/build.gradle.kts`). */
    const val ASSET = "CHANGELOG.md"

    fun read(context: Context): List<VersionNotes> = runCatching {
        context.assets.open(ASSET).bufferedReader().use { parse(it.readText()) }.filter(::ours)
    }.getOrDefault(emptyList())

    /**
     * Whether [notes] are about Pagewell (ADR-0065). The file goes on into the versions of FlowFolio, the app this one
     * grew out of; its readers never had those.
     */
    internal fun ours(notes: VersionNotes): Boolean = notes.date == null || notes.date >= PAGEWELL_SINCE

    /** The notes of a build on the releases page, which are the bullets alone. */
    fun published(version: String, notes: String): VersionNotes? =
        parse("## [$version]\n### $FOR_READERS\n$notes").firstOrNull()

    fun parse(markdown: String): List<VersionNotes> {
        val builder = Builder()
        markdown.lineSequence().forEach { builder.line(it.trimEnd()) }
        return builder.finish().filter { it.sections.isNotEmpty() }
    }

    /** Collects versions, sections and bullets line by line. */
    private class Builder {
        val out = ArrayList<VersionNotes>()
        var version: String? = null
        var date: String? = null
        val sections = ArrayList<NotesSection>()
        var heading: String? = null
        val lines = ArrayList<NotesLine>()

        fun line(line: String) {
            when {
                line.startsWith("## ") -> startVersion(line)

                line.startsWith("### ") && version != null -> startSection(line)

                heading == null -> Unit

                BULLET.matches(line) -> bullet(line)

                // A bullet's wrapped continuation joins the bullet before it.
                line.isNotBlank() && !line.trimStart().startsWith(">") && lines.isNotEmpty() ->
                    lines[lines.lastIndex] = lines.last().let { it.copy(text = it.text + " " + clean(line.trim())) }
            }
        }

        fun finish(): List<VersionNotes> {
            closeVersion()
            return out
        }

        private fun startVersion(line: String) {
            closeVersion()
            val m = VERSION.find(line)
            version = m?.groupValues?.get(1) ?: line.removePrefix("## ").trim()
            date = m?.groupValues?.get(2)?.takeIf { it.isNotBlank() }
        }

        private fun startSection(line: String) {
            closeSection()
            heading = friendly(line.removePrefix("### ").trim())
        }

        private fun bullet(line: String) {
            val indent = line.indexOfFirst { !it.isWhitespace() }
            lines += NotesLine(indent / 2, clean(line.trimStart().drop(2)))
        }

        private fun closeSection() {
            heading?.let { if (lines.isNotEmpty()) sections += NotesSection(it, lines.toList()) }
            lines.clear()
        }

        private fun closeVersion() {
            closeSection()
            version?.let { out += VersionNotes(it, date, sections.toList()) }
            sections.clear()
            heading = null
        }
    }

    /**
     * The notes for [versionName] (a debug build's "-dev" ignored), else the newest version that has any, labelled as
     * the installed build when they are "Unreleased": a build ahead of its changelog heading is what the reader is
     * running (M4: such a build was headed "Unreleased" or with an older version). An empty "Unreleased" is skipped.
     *
     * A version with a `### For readers` section shows only that section: the rest of the changelog is written for
     * the people building the app (corpus numbers, module names), not for someone who just updated the app.
     */
    fun current(all: List<VersionNotes>, versionName: String): VersionNotes? {
        val installed = versionName.removeSuffix("-dev")
        val notes = all.firstOrNull { it.version == installed }
            ?: all.firstOrNull { it.sections.isNotEmpty() }
                ?.let { if (it.version.equals(UNRELEASED, ignoreCase = true)) it.copy(version = installed) else it }
            ?: return null
        return forReaders(notes)
    }

    /** [notes] without what is written for the people building the app, when there is a part for readers. */
    fun forReaders(notes: VersionNotes): VersionNotes {
        val own = notes.sections.filter { it.heading.equals(FOR_READERS, ignoreCase = true) }
        return if (own.isEmpty()) notes else notes.copy(sections = own)
    }

    private const val UNRELEASED = "Unreleased"

    /** The day the app took its name (ADR-0062). */
    private const val PAGEWELL_SINCE = "2026-12-22"

    /** The changelog section What's new shows on its own when a version has one. */
    const val FOR_READERS = "For readers"

    private fun friendly(heading: String): String = when {
        heading.startsWith("Added", ignoreCase = true) -> "New"
        else -> heading.substringBefore(" (")
    }

    private fun clean(s: String): String = LINK.replace(s) { it.groupValues[1] }.replace("`", "")

    private val VERSION = Regex("""^## \[([^\]]+)\](?:\s*-\s*(.+))?""")
    private val BULLET = Regex("""^\s*[-*] .*""")
    private val LINK = Regex("""\[([^\]]+)\]\([^)]*\)""")
}
