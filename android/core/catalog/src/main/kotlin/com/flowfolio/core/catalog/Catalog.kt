package com.flowfolio.core.catalog

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** A file a book can be downloaded as. */
data class BookFile(val url: String, val format: String)

/** A free book found in an online catalog, with whatever details the catalog gives. [source] is the catalog's id. */
data class CatalogBook(
    val source: String,
    val id: String,
    val title: String,
    val authors: List<String>,
    val authorYears: String = "",
    val languages: List<String> = emptyList(),
    val subjects: List<String> = emptyList(),
    val summary: String = "",
    val coverUrl: String? = null,
    val pageUrl: String? = null,
    val downloads: Int = 0,
    val files: List<BookFile> = emptyList(),
    /** Where [CatalogSource.details] finds the download links when [files] is empty. */
    val detailsUrl: String? = null,
    /** When the catalog brought the book out, as it writes it. */
    val released: String = "",
    /** The Flesch reading ease score, 0 to 100 and higher for easier, when the catalog gives one. */
    val ease: Int? = null
) {
    /** The best file for the reader: EPUB first, then PDF. */
    val preferred: BookFile? get() = files.firstOrNull { it.format == "EPUB" }
        ?: files.firstOrNull { it.format == "PDF" }

    /** False when the catalog offers the book only in formats the reader does not open. */
    val available: Boolean get() = preferred != null || detailsUrl != null
}

/** A section of a catalog, opened by passing [url] as the page to [CatalogSource.search]. */
data class CatalogFolder(val title: String, val url: String, val detail: String = "")

/** One page of a catalog. [nextPage] goes back to [CatalogSource.search] unchanged. */
data class CatalogPage(
    val books: List<CatalogBook>,
    val nextPage: String? = null,
    val folders: List<CatalogFolder> = emptyList(),
    val canSearch: Boolean = true
)

/** Something that returns text from a web address; replaced in tests. */
fun interface Http {
    fun get(url: String): String
}

/** Plain `HttpURLConnection`, https only. Android follows redirects within https, never down to http. */
object UrlHttp : Http {
    override fun get(url: String): String = bytes(url).toString(Charsets.UTF_8)

    /** A small file whole, such as a feed or a cover. Books go through [Downloader], which streams to disk. */
    fun bytes(url: String): ByteArray {
        val c = connect(url)
        try {
            check(c.responseCode in HTTP_OK) { "The catalog answered ${c.responseCode}." }
            val out = ByteArrayOutputStream()
            c.inputStream.forEachChunk { buffer, n ->
                out.write(buffer, 0, n)
                check(out.size() <= MAX_BYTES) { "The catalog's answer is too big." }
            }
            return out.toByteArray()
        } finally {
            c.disconnect()
        }
    }

    internal fun connect(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Only https addresses are used." }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT
        c.readTimeout = TIMEOUT
        c.setRequestProperty("User-Agent", "Pagewell/1.0 (free book catalogs)")
        return c
    }

    private const val TIMEOUT = 20_000
    private const val MAX_BYTES = 16 * 1024 * 1024
    private val HTTP_OK = 200..299
}

/** Reads to the end and closes, handing over each buffer with how many of its bytes are new. */
internal fun InputStream.forEachChunk(use: (ByteArray, Int) -> Unit) = use { input ->
    val buffer = ByteArray(BUFFER)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        use(buffer, n)
    }
}

private const val BUFFER = 64 * 1024

/** A website with books to download. [id] stays the same for good; [name] is what the reader sees. */
interface CatalogSource {
    val id: String
    val name: String
    val about: String

    /** The first page for [query] (blank: what the catalog opens with), or the page or folder at [page]. */
    fun search(query: String, page: String? = null): CatalogPage

    /** Fills in the download links of a book found by [search] when the catalog needs a second request. */
    fun details(book: CatalogBook): CatalogBook = book
}

internal val json = Json { ignoreUnknownKeys = true }

internal fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

internal fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

/** The values under [key], whether the catalog wrote one or a list. */
internal fun JsonObject.list(key: String): List<String> = when (val v = this[key]) {
    is JsonArray -> v.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    is JsonPrimitive -> listOfNotNull(v.contentOrNull)
    else -> emptyList()
}

/**
 * Project Gutenberg, through the OPDS feed it runs for reading apps (ADR-0060). A search lists books without their
 * files; [details] reads those from the book's own feed when it is added.
 */
class GutenbergSource(private val http: Http = UrlHttp) : CatalogSource {
    override val id = "gutenberg"
    override val name = "Project Gutenberg"
    override val about = "More than 70,000 free books, most of them classics."

    override fun search(query: String, page: String?): CatalogPage {
        val q = if (query.isBlank()) "" else "&query=${enc(query.trim())}"
        val url = page ?: "$BASE/ebooks/search.opds/?sort_order=downloads$q"
        val feed = Opds.parse(http.get(url), url)
        // The feed mixes books with links such as "Sort alphabetically"; only a book's address ends in its number.
        val books = feed.folders.mapNotNull { f ->
            val number = BOOK.find(f.url)?.groupValues?.get(1) ?: return@mapNotNull null
            // A book with no author on record has its download count where the author would be.
            val count = COUNT.matchEntire(f.detail)?.groupValues?.get(1)?.toIntOrNull()
            CatalogBook(
                source = id,
                id = number,
                title = f.title,
                authors = listOf(f.detail).filter { it.isNotEmpty() && count == null },
                coverUrl = "$BASE/cache/epub/$number/pg$number.cover.medium.jpg",
                pageUrl = "$BASE/ebooks/$number",
                downloads = count ?: 0,
                detailsUrl = f.url
            )
        }
        return CatalogPage(books, feed.next)
    }

    /** A book's feed has an edition without pictures as well, often first, and describes it in labelled paragraphs. */
    override fun details(book: CatalogBook): CatalogBook {
        val url = book.detailsUrl ?: return book
        val editions = Opds.parse(http.get(url), url, id).books
        val files = editions.flatMap { it.files }
        val best = files.firstOrNull { it.url.endsWith(".epub3.images") }
            ?: files.firstOrNull { it.url.endsWith(".epub.images") }
        val about = editions.firstOrNull()
        val facts = about?.summary.orEmpty()
        return book.copy(
            files = listOfNotNull(best) + (files - setOfNotNull(best)),
            languages = about?.languages.orEmpty(),
            subjects = about?.subjects.orEmpty(),
            summary = SUMMARY.find(facts)?.groupValues?.get(1).orEmpty().take(MAX_SUMMARY),
            downloads = DOWNLOADS.find(facts)?.groupValues?.get(1)?.toIntOrNull() ?: book.downloads,
            released = RELEASED.find(facts)?.groupValues?.get(1).orEmpty(),
            ease = EASE.find(facts)?.groupValues?.get(1)?.toDoubleOrNull()?.toInt()?.coerceIn(0, MAX_EASE)
        )
    }

    companion object {
        /** The most downloaded books of one of the site's own shelves, as a page for [search]. */
        fun shelf(number: Int) = "$BASE/ebooks/bookshelf/$number.opds?sort_order=downloads"

        /** A search for books filed under [subject], as words for [search]. */
        fun subject(subject: String) = subject.split(NOT_WORD).filter { it.isNotEmpty() }.joinToString(" ") { "s.$it" }

        private const val BASE = "https://www.gutenberg.org"
        private const val MAX_EASE = 100
        private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")
        private val DOWNLOADS = Regex("Downloads: (\\d+)")
        private val COUNT = Regex("(\\d+) downloads")
        private val RELEASED = Regex("Published: ([A-Z][a-z]{2} \\d{1,2}, \\d{4})")
        private val EASE = Regex("Reading ease score: ([\\d.]+)")
        private val SUMMARY =
            Regex("Summary: (.*?)(?: \\(This is an automatically generated summary|\\s+Reading Level:|\\s+Author:|$)")
        private val BOOK = Regex("/ebooks/(\\d+)\\.opds")
    }
}

/** This book with the files and details at its [CatalogBook.detailsUrl]; what it already has wins, bar the files. */
internal fun CatalogBook.withDetails(http: Http): CatalogBook {
    val full = detailsUrl?.let { url ->
        Opds.parse(http.get(url), url, source).books.firstOrNull { it.files.isNotEmpty() }
    } ?: return this
    return copy(
        files = full.files,
        authors = authors.ifEmpty { full.authors },
        languages = languages.ifEmpty { full.languages },
        subjects = subjects.ifEmpty { full.subjects },
        summary = summary.ifEmpty { full.summary }.take(MAX_SUMMARY),
        coverUrl = coverUrl ?: full.coverUrl
    )
}

/**
 * The Internet Archive's texts published more than 95 years ago, which are public domain in the US. Anyone can upload
 * there, and recent bestsellers are among the items marked public domain or Creative Commons, so those marks do not
 * count.
 */
class ArchiveSource(
    private val http: Http = UrlHttp,
    private val thisYear: Int = Calendar.getInstance().get(Calendar.YEAR)
) : CatalogSource {
    override val id = "archive"
    override val name = "Internet Archive"
    override val about = "Books published more than 95 years ago, many of them scans."

    override fun search(query: String, page: String?): CatalogPage {
        val number = page?.toInt() ?: 1
        val words = searchWords(query)
        val subject = if (words.isEmpty()) "" else "($words) AND "
        val free = "date:[1000-01-01 TO ${thisYear - COPYRIGHT_YEARS - 1}-12-31]"
        val q = enc(
            "${subject}mediatype:texts AND NOT access-restricted-item:true AND (format:EPUB OR format:PDF) AND $free"
        )
        val url = "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier&fl[]=title&fl[]=creator" +
            "&fl[]=downloads&fl[]=language&sort[]=downloads+desc&rows=$ROWS&page=$number&output=json"
        val response = json.parseToJsonElement(http.get(url)).jsonObject["response"]?.jsonObject
            ?: error("The Internet Archive could not run this search.")
        val docs = response["docs"]?.jsonArray.orEmpty().map { it.jsonObject }
        val total = (response["numFound"] as? JsonPrimitive)?.intOrNull ?: docs.size
        val books = docs.map { d ->
            val item = d.text("identifier")
            CatalogBook(
                source = id,
                id = item,
                title = d.list("title").firstOrNull() ?: item,
                authors = d.list("creator").map(::plainName),
                languages = d.list("language"),
                coverUrl = "https://archive.org/services/img/$item",
                pageUrl = "https://archive.org/details/$item",
                downloads = (d["downloads"] as? JsonPrimitive)?.intOrNull ?: 0,
                detailsUrl = "https://archive.org/metadata/${enc(item)}"
            )
        }
        return CatalogPage(books, if (number * ROWS < total) "${number + 1}" else null)
    }

    /** The file list lives in a separate record. */
    override fun details(book: CatalogBook): CatalogBook {
        val meta = json.parseToJsonElement(http.get(book.detailsUrl ?: return book)).jsonObject
        val files = meta["files"]?.jsonArray.orEmpty().map { it.jsonObject }.mapNotNull { f ->
            val file = f.text("name")
            val format = when {
                f.text("private") == "true" || LOCKED.containsMatchIn(file) -> null
                file.endsWith(".epub", true) -> "EPUB"
                file.endsWith(".pdf", true) -> "PDF"
                else -> null
            } ?: return@mapNotNull null
            val path = file.split('/').joinToString("/") { enc(it).replace("+", "%20") }
            BookFile("https://archive.org/download/${enc(book.id)}/$path", format)
        }
        val about = (meta["metadata"] as? JsonObject)?.list("description")?.joinToString(" ").orEmpty()
        return book.copy(files = files, summary = plainText(about).take(MAX_SUMMARY))
    }

    /** The query as plain words: its search language gives `:`, brackets and AND/OR/NOT a meaning of their own. */
    private fun searchWords(query: String): String =
        query.replace(SYNTAX, " ").trim().split(SPACES).filter { it.isNotEmpty() }.joinToString(" ") {
            if (it in OPERATORS) it.lowercase() else it
        }

    private companion object {
        const val ROWS = 24
        const val COPYRIGHT_YEARS = 95
        val SYNTAX = Regex("[^\\p{L}\\p{M}\\p{N}'’.]+")
        val OPERATORS = setOf("AND", "OR", "NOT", "TO")
        val LOCKED = Regex("_(encrypted|lcp)\\.(pdf|epub)$", RegexOption.IGNORE_CASE)
    }
}

internal const val MAX_SUMMARY = 600
private val TAGS = Regex("<[^>]+>")
private val SPACES = Regex("\\s+")

/** [html] without its tags, on one line. */
internal fun plainText(html: String): String = html.replace(TAGS, " ").replace(SPACES, " ").trim()

private val LIBRARY_NAME = Regex("([^,]+), ([^,]+?)(?:, (?:b\\. |ca\\. )?\\d{3,4}\\??-?(?:\\d{3,4}\\??)?)?")

/** "Carroll, Lewis, 1832-1898", as libraries file it, is "Lewis Carroll"; any other name stays as it is. */
internal fun plainName(name: String): String =
    LIBRARY_NAME.matchEntire(name.trim())?.let { "${it.groupValues[2]} ${it.groupValues[1]}" } ?: name

/** The catalogs every reader has; their own come after these. */
fun defaultSources(): List<CatalogSource> = listOf(GutenbergSource(), ArchiveSource())
