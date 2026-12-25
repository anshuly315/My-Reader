package com.flowfolio.feature.reader

/** One in-book search result: where it is, what it says, and enough to jump to it and highlight it. */
internal data class SearchHit(
    /** The screen page to jump to. */
    val page: Int,
    /** An EPUB's `chapter:offset` for the match, or null for a PDF (whose highlights stay by page). */
    val locator: String?,
    /** Chapter offsets for an EPUB, character indices on the page for a PDF. */
    val start: Int,
    val end: Int,
    /** The matched text. */
    val text: String,
    /** A line or two around the match, for the results list. */
    val snippet: String,
    /** The chapter or section it is in, for the results list. */
    val chapter: String?
)

/** Occurrences of [query] in [text] (case-insensitive unless [matchCase]), as index ranges; empty for a blank query. */
internal fun findMatches(text: String, query: String, matchCase: Boolean = false): List<IntRange> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val out = ArrayList<IntRange>()
    var i = text.indexOf(q, 0, ignoreCase = !matchCase)
    while (i >= 0) {
        out += i until (i + q.length)
        i = text.indexOf(q, i + q.length, ignoreCase = !matchCase)
    }
    return out
}

/**
 * A short excerpt of [text] around [range]: whole words, one space between them, ellipses where it was cut. With
 * [offsets] (an EPUB chapter's), a space goes wherever two blocks meet with nothing between them, so "Brief
 * ContentsTitle Page" reads "Brief Contents Title Page" (ADR-0052).
 */
internal fun snippet(text: String, range: IntRange, offsets: IntArray? = null, radius: Int = SNIPPET_RADIUS): String {
    val start = text.wordStart((range.first - radius).coerceAtLeast(0), range.first)
    val end = text.wordEnd((range.last + radius + 1).coerceAtMost(text.length), range.last + 1)
    val raw = buildString {
        for (i in start until end) {
            val c = text[i]
            if (blocksMeet(text, offsets, i, start)) append(' ')
            append(c)
        }
    }.trim().replace(SPACES, " ")
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < text.length) "…" else ""
    return prefix + raw + suffix
}

/** [at], or the start of the next word where [at] is inside one; never past [match]. */
private fun String.wordStart(at: Int, match: Int): Int {
    if (at == 0 || this[at - 1].isWhitespace()) return at
    return (at until match).firstOrNull { this[it].isWhitespace() }?.plus(1) ?: at
}

/** [at], or the end of the word before where [at] is inside one; never before [match], the end of the match. */
private fun String.wordEnd(at: Int, match: Int): Int {
    if (at == length || this[at].isWhitespace()) return at
    return (at - 1 downTo match).firstOrNull { this[it].isWhitespace() } ?: at
}

private const val SNIPPET_RADIUS = 60
private val SPACES = Regex("\\s+")

/** Whether two blocks meet at [i] with no space between them: the chapter offsets jump there. */
private fun blocksMeet(text: String, offsets: IntArray?, i: Int, start: Int): Boolean {
    if (offsets == null || i <= start || i >= offsets.size) return false
    val jump = offsets[i] - offsets[i - 1] > 1
    return jump && !text[i].isWhitespace() && !text[i - 1].isWhitespace()
}
