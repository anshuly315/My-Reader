package com.flowfolio.core.catalog

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** One recording of an audiobook, a chapter as a rule; [seconds] is 0 when the catalog does not say. */
data class AudioTrack(val title: String, val url: String, val seconds: Int)

/** A book read aloud: what the catalog says of it, and its recordings in order. */
data class AudioBook(val book: CatalogBook, val tracks: List<AudioTrack>) {
    val seconds: Int get() = tracks.sumOf { it.seconds }
}

/**
 * LibriVox: public domain books read aloud by volunteers, through the Internet Archive, which keeps the recordings.
 * A search lists the books; [audio] reads a book's chapters from its own record.
 */
class LibrivoxSource(private val http: Http = UrlHttp) : CatalogSource {
    override val id = "librivox"
    override val name = "LibriVox"
    override val about = "Public domain books read aloud by volunteers."

    override fun search(query: String, page: String?): CatalogPage {
        val words = query.replace(SYNTAX, " ").trim().split(SPACES).filter { it.isNotEmpty() && it !in OPERATORS }
        val url =
            page ?: list(if (words.isEmpty()) "" else words.joinToString(" ").let { "(title:($it) OR creator:($it))" })
        val response = json.parseToJsonElement(http.get(url)).jsonObject["response"]?.jsonObject
            ?: error("The Internet Archive could not run this search.")
        val docs = response["docs"]?.jsonArray.orEmpty().map { it.jsonObject }
        val total = (response["numFound"] as? JsonPrimitive)?.intOrNull ?: docs.size
        val number = PAGE.find(url)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val books = docs.map { d ->
            val item = d.text("identifier")
            val authors = d.list("creator")
            CatalogBook(
                source = id,
                id = item,
                title = tidy(d.list("title").firstOrNull() ?: item, authors),
                authors = authors,
                coverUrl = "$SITE/services/img/${enc(item)}",
                pageUrl = "$SITE/details/${enc(item)}",
                downloads = (d["downloads"] as? JsonPrimitive)?.intOrNull ?: 0,
                detailsUrl = "$SITE/metadata/${enc(item)}"
            )
        }
        val next = if (number * ROWS < total) url.substringBeforeLast("&page=") + "&page=${number + 1}" else null
        return CatalogPage(books, next)
    }

    override fun details(book: CatalogBook): CatalogBook = audio(book).book

    /** [book] with its chapters, what it is about and its subjects. */
    fun audio(book: CatalogBook): AudioBook {
        val record = json.parseToJsonElement(http.get(book.detailsUrl ?: "$SITE/metadata/${enc(book.id)}")).jsonObject
        val files = record["files"]?.jsonArray.orEmpty().map { it.jsonObject }
        // The recordings as they were sent in carry the chapter's number and name; the lighter copies made from
        // them are the ones to play over a phone's connection.
        val light = files.filter { it.text("format") == LIGHT }.associateBy { it.text("original") }
        val tracks = files.filter { it.text("format") == FULL }
            .sortedWith(
                compareBy({
                    it.text("track").substringBefore('/').trim().toIntOrNull() ?: Int.MAX_VALUE
                }, { it.text("name") })
            )
            .mapIndexed { i, f ->
                val file = (light[f.text("name")] ?: f).text("name")
                AudioTrack(
                    title = chapterName(f.text("title"), i + 1),
                    url = "$SITE/download/${enc(book.id)}/${path(file)}",
                    seconds = seconds(f.text("length"))
                )
            }
        val about = record["metadata"]?.jsonObject ?: JsonObject(emptyMap())
        val cover = files.firstOrNull {
            it.text("format") == "JPEG" &&
                (it.text("size").toLongOrNull() ?: 0) in COVER_BYTES
        }
        return AudioBook(
            book.copy(
                summary = book.summary.ifEmpty { plain(about.text("description")) },
                subjects = book.subjects.ifEmpty {
                    about.list("subject").flatMap { it.split(';') }.map { it.trim() }
                        .filter { it.isNotEmpty() && it.lowercase() !in DULL }.distinctBy { it.lowercase() }
                },
                coverUrl = cover?.let { "$SITE/download/${enc(book.id)}/${path(it.text("name"))}" } ?: book.coverUrl
            ),
            tracks
        )
    }

    companion object {
        /** The most listened-to English recordings on [subject] (blank: of them all), as a page for [search]. */
        fun shelf(subject: String = ""): String = list(
            (if (subject.isBlank()) "" else "subject:($subject) AND ") +
                "language:(eng OR English) AND NOT title:(collection)"
        )

        private fun list(wanted: String): String {
            val q = enc("collection:librivoxaudio AND mediatype:audio" + if (wanted.isEmpty()) "" else " AND $wanted")
            return "$SITE/advancedsearch.php?q=$q&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=downloads" +
                "&sort[]=downloads+desc&rows=$ROWS&output=json&page=1"
        }

        /** A title without the "by its author" or "(version 2)" the catalog adds to some. */
        internal fun tidy(title: String, authors: List<String>): String {
            var t = title.replace(VERSION, "").trim()
            authors.forEach { a -> t = t.removeSuffix(", by $a").removeSuffix(" by $a") }
            return t.trim().trimEnd(',').ifEmpty { title }
        }

        /** A chapter's name. A few recordings give a file's name instead ("wonderland_ch_01"): only its number is kept. */
        internal fun chapterName(title: String, place: Int): String = when {
            title.isBlank() -> "Part $place"
            '_' !in title || title.any { it.isWhitespace() } -> title
            else -> FILE_CHAPTER.find(title)?.let { "Chapter ${it.groupValues[1]}" } ?: "Part $place"
        }

        /** A length as the catalog writes it: seconds ("507.1") or a clock ("08:26", "1:02:03"). */
        internal fun seconds(length: String): Int {
            if (':' !in length) return length.toDoubleOrNull()?.toInt() ?: 0
            return length.split(':').fold(0) { sum, part -> sum * MINUTE + (part.trim().toIntOrNull() ?: 0) }
        }

        /** The words of a description, without its markup or the notes every recording ends with. */
        internal fun plain(html: String): String = html
            .replace(BREAK, "\n").replace(TAG, "")
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
            .replace("&lt;", "<").replace("&gt;", ">")
            .substringBefore("For further information, including links")
            .lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
            .take(MAX_SUMMARY)

        private fun path(file: String) = file.split('/').joinToString("/") { enc(it).replace("+", "%20") }

        private const val SITE = "https://archive.org"
        private const val ROWS = 30
        private const val MINUTE = 60
        private const val LIGHT = "64Kbps MP3"
        private const val FULL = "VBR MP3"
        private val COVER_BYTES = 1L..600_000L
        private val PAGE = Regex("&page=(\\d+)$")
        private val VERSION = Regex("\\s*\\((?:[Vv]ersion|[Vv]er\\.?) ?\\d+[^)]*\\)")
        private val FILE_CHAPTER = Regex("_ch(?:apter)?_?0*(\\d+)", RegexOption.IGNORE_CASE)
        private val BREAK = Regex("(?i)<br\\s*/?>|</p>|</div>")
        private val TAG = Regex("<[^>]+>")
        private val SYNTAX = Regex("[^\\p{L}\\p{M}\\p{N}'’.]+")
        private val SPACES = Regex("\\s+")
        private val OPERATORS = setOf("AND", "OR", "NOT", "TO")
        private val DULL = setOf("librivox", "audiobook", "audiobooks", "audio book", "audio", "literature")
    }
}
