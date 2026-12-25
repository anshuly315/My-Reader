package com.flowfolio.core.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Pictures of authors, from the internet (ADR-0017): only asked for once the reader has allowed the online lookup. */
interface AuthorPortraits {
    /** The picture of [author], who wrote [titles]; null when there is none, or none could be fetched. */
    suspend fun find(author: String, titles: List<String>): File?
}

/** Fetches a picture; null when the address has none. Replaceable in tests. */
fun interface PictureGet {
    @Throws(IOException::class)
    fun get(url: String): ByteArray?
}

class UrlPictures @Inject constructor() : PictureGet {
    override fun get(url: String): ByteArray? {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "Pagewell (Android)")
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> connection.inputStream.use { it.readBytes() }
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000
    }
}

/**
 * Open Library's portraits. The author is found by one of their books, so that a namesake's face is not shown; only
 * when no book is known there (a file's name for a title) by the name alone, and then only an author of many books
 * whom nobody shares the name with. Pictures stay on the phone; that there is none is remembered for a month.
 */
class OpenLibraryPortraits(
    private val http: HttpGet,
    private val pictures: PictureGet,
    private val folder: File,
    private val io: CoroutineDispatcher,
    private val now: () -> Long = System::currentTimeMillis
) : AuthorPortraits {
    @Inject
    constructor(
        http: HttpGet,
        pictures: PictureGet,
        @ApplicationContext context: Context,
        @IoDispatcher io: CoroutineDispatcher
    ) : this(http, pictures, File(context.cacheDir, "authors"), io)

    override suspend fun find(author: String, titles: List<String>): File? = withContext(io) {
        val name = fileName(author)
        val kept = File(folder, "$name.jpg")
        val none = File(folder, "$name.none")
        when {
            kept.exists() -> kept
            none.exists() && now() - none.lastModified() < NONE_FOR_MS -> null
            else -> runCatching { fetch(author, titles, kept, none) }.getOrNull()
        }
    }

    /** Throws when the site could not be reached, so that nothing is remembered and the next visit asks again. */
    private fun fetch(author: String, titles: List<String>, kept: File, none: File): File? {
        folder.mkdirs()
        val key = titles.take(TITLES).firstNotNullOfOrNull { byBook(author, it) } ?: byName(author)
        val picture = key?.let { pictures.get("$COVERS/$it-L.jpg?default=false") }?.takeIf(::isPicture)
        if (picture == null) {
            none.writeText("")
            none.setLastModified(now())
            return null
        }
        // Written aside and then renamed, so that a half-written picture is never taken for one.
        val part = File(folder, kept.name + ".part")
        part.writeBytes(picture)
        return kept.takeIf { part.renameTo(it) }
    }

    private fun byBook(author: String, title: String): String? {
        val doc = docs("search.json?limit=1&fields=author_key,author_name&title=${enc(title)}&author=${enc(author)}")
            .firstOrNull()
        val names = doc?.optJSONArray("author_name")
        val at = (0 until (names?.length() ?: 0))
            .firstOrNull { AuthorNames.alike(author, names?.optString(it).orEmpty()) }
        return at?.let { doc?.optJSONArray("author_key")?.optString(it) }?.takeIf(KEY::matches)
    }

    private fun byName(author: String): String? {
        if (AuthorNames.words(author).size < 2) return null
        val same = docs("search/authors.json?limit=10&q=${enc(AuthorNames.shown(author))}")
            .filter { AuthorNames.words(it.optString("name")) == AuthorNames.words(author) }
            .sortedByDescending { it.optInt("work_count") }
        val best = same.firstOrNull()?.takeIf { it.optInt("work_count") >= KNOWN_WORKS }
        val works = best?.optInt("work_count") ?: 0
        val alone = same.drop(1).all { it.optInt("work_count") * NAMESAKE < works }
        return best?.optString("key")?.takeIf { alone && KEY.matches(it) }
    }

    private fun docs(path: String): List<JSONObject> {
        val list = http.get("$BASE/$path")?.let { JSONObject(it).optJSONArray("docs") } ?: return emptyList()
        return (0 until list.length()).mapNotNull(list::optJSONObject)
    }

    private fun isPicture(bytes: ByteArray) = bytes.size > SMALLEST && (bytes.startsWith(JPEG) || bytes.startsWith(PNG))

    private fun ByteArray.startsWith(mark: List<Int>) = mark.withIndex().all { (i, b) -> this[i] == b.toByte() }

    private fun fileName(author: String): String = MessageDigest.getInstance("SHA-256")
        .digest(AuthorNames.words(author).joinToString(" ").toByteArray())
        .take(NAME_BYTES).joinToString("") { "%02x".format(it) }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private companion object {
        const val BASE = "https://openlibrary.org"
        const val COVERS = "https://covers.openlibrary.org/a/olid"
        const val TITLES = 2
        const val KNOWN_WORKS = 10
        const val NAMESAKE = 4
        const val SMALLEST = 500
        const val NAME_BYTES = 12
        const val NONE_FOR_MS = 30L * 24 * 60 * 60 * 1000
        val KEY = Regex("OL\\d+A")
        val JPEG = listOf(0xFF, 0xD8)
        val PNG = listOf(0x89, 0x50)
    }
}

/** How authors are written: catalogs put the surname first and the full name in brackets. */
object AuthorNames {
    /** "Cooper, D. G. (David G.)" as it is said: "D. G. Cooper". Anything less certain is left as it is. */
    fun shown(name: String): String {
        val plain = name.replace(BRACKETS, " ").replace(Regex("\\s+"), " ").trim()
        val parts = plain.split(',').map { it.trim() }
        val turned = parts.size == 2 && ' ' !in parts[0] && parts[1].isNotEmpty() &&
            parts[1].split(' ').size <= FORENAMES
        return if (turned && parts[1].lowercase().trimEnd('.') !in SUFFIXES) "${parts[1]} ${parts[0]}" else plain
    }

    /** The words of a name in the order they are said, without case or stops. */
    fun words(name: String): List<String> =
        shown(name).lowercase().split(Regex("[^\\p{L}\\p{N}'’-]+")).filter { it.isNotEmpty() }

    /** Whether two spellings can be one person's: the same surname, and forenames starting with the same letter. */
    fun alike(a: String, b: String): Boolean {
        val one = words(a)
        val two = words(b)
        return one.isNotEmpty() && two.isNotEmpty() && one.last() == two.last() && one[0][0] == two[0][0]
    }

    private val BRACKETS = Regex("\\([^)]*\\)")
    private val SUFFIXES = setOf("jr", "sr", "md", "phd", "ii", "iii")
    private const val FORENAMES = 3
}
