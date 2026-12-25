package com.flowfolio.feature.tools

import android.content.Context
import androidx.core.content.edit
import com.flowfolio.core.catalog.AudioBook
import com.flowfolio.core.catalog.AudioTrack
import com.flowfolio.core.catalog.CatalogBook
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * An audiobook that was listened to, and the place in it: chapter [index], [position] milliseconds in, last heard at
 * [at] by the clock.
 */
data class Heard(val book: AudioBook, val index: Int, val position: Int, val at: Long = 0) {
    /** How far through the whole book, 0 to 1, by the chapters' lengths. */
    val fraction: Float
        get() {
            val all = book.seconds
            if (all <= 0) return 0f
            val before = book.tracks.take(index).sumOf { it.seconds }
            return ((before + position / MILLIS.toFloat()) / all).coerceIn(0f, 1f)
        }

    /** The place alone, as it is written down; [heardAt] reads it. */
    internal fun placeText() = "$index,$position,$at"

    private companion object {
        const val MILLIS = 1000
    }
}

/** This book at the place written in [text], or null when that is not a place in it. */
internal fun AudioBook.heardAt(text: String): Heard? {
    val parts = text.split(',').mapNotNull { it.toLongOrNull() }
    if (parts.size != PLACE_PARTS || parts[0] !in tracks.indices) return null
    return Heard(this, parts[0].toInt(), parts[1].toInt().coerceAtLeast(0), parts[2])
}

/** The list with [heard] first and its book's older place gone. No other book is dropped: each keeps its place. */
internal fun List<Heard>.heardNow(heard: Heard): List<Heard> =
    listOf(heard) + filter { it.book.book.key != heard.book.book.key }

private const val PLACE_PARTS = 3

/**
 * Remembers every audiobook listened to and the place in it, newest first, and the speed they are played at. A book's
 * chapters are written once; its place, which changes every few seconds, is a short line of its own.
 */
@Singleton
class ListenPlaces @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("listen", Context.MODE_PRIVATE)
    private val books = context.getSharedPreferences("listen_books", Context.MODE_PRIVATE)
    private val _recent = MutableStateFlow(read())
    val recent: StateFlow<List<Heard>> = _recent.asStateFlow()

    var rate: Float
        get() = prefs.getFloat(RATE, 1f)
        set(value) = prefs.edit { putFloat(RATE, value) }

    fun keep(book: AudioBook, index: Int, position: Int) {
        val key = book.book.key
        val heard = Heard(book, index, position, System.currentTimeMillis())
        val written = _recent.value.firstOrNull { it.book.book.key == key }?.book
        _recent.value = _recent.value.heardNow(heard)
        if (written != book) books.edit { putString(key, write(book).toString()) }
        prefs.edit { putString(PLACE + key, heard.placeText()) }
    }

    fun forget(key: String) {
        _recent.value = _recent.value.filter { it.book.book.key != key }
        prefs.edit { remove(PLACE + key) }
        books.edit { remove(key) }
    }

    private fun read(): List<Heard> {
        splitUp()
        return prefs.all.mapNotNull { (name, place) ->
            if (!name.startsWith(PLACE) || place !is String) return@mapNotNull null
            val book = books.getString(name.removePrefix(PLACE), null)
            runCatching { book?.let { readBook(JSONObject(it)) }?.heardAt(place) }.getOrNull()
        }.sortedByDescending { it.at }
    }

    /**
     * The first builds with Listen kept the last twelve books in one text. Each gets its own place, and that text goes
     * only once the books are safely written.
     */
    private fun splitUp() {
        val old = runCatching { JSONArray(prefs.getString(BOOKS, null) ?: return) }.getOrNull() ?: return
        val heard = (0 until old.length()).mapNotNull { i ->
            runCatching {
                val o = old.getJSONObject(i)
                // Newest first there, by the clock here.
                readBook(o).heardAt("${o.optInt("index")},${o.optInt("position")},${old.length() - i}")
            }.getOrNull()
        }
        books.edit(commit = true) { heard.forEach { putString(it.book.book.key, write(it.book).toString()) } }
        prefs.edit {
            heard.forEach { putString(PLACE + it.book.book.key, it.placeText()) }
            remove(BOOKS)
        }
    }

    private fun readBook(o: JSONObject): AudioBook {
        val tracks = o.getJSONArray("tracks")
        return AudioBook(
            CatalogBook(
                source = o.getString("source"),
                id = o.getString("id"),
                title = o.getString("title"),
                authors = o.optString("author").split('\n').filter { it.isNotEmpty() },
                summary = o.optString("summary"),
                coverUrl = o.optString("cover").ifEmpty { null },
                detailsUrl = o.optString("details").ifEmpty { null }
            ),
            (0 until tracks.length()).map { t ->
                val track = tracks.getJSONObject(t)
                AudioTrack(track.getString("t"), track.getString("u"), track.optInt("s"))
            }
        )
    }

    private fun write(book: AudioBook): JSONObject = JSONObject().apply {
        val b = book.book
        put("source", b.source)
        put("id", b.id)
        put("title", b.title)
        put("author", b.authors.joinToString("\n"))
        put("summary", b.summary)
        put("cover", b.coverUrl.orEmpty())
        put("details", b.detailsUrl.orEmpty())
        put(
            "tracks",
            JSONArray(book.tracks.map { JSONObject().put("t", it.title).put("u", it.url).put("s", it.seconds) })
        )
    }

    private companion object {
        /** Where the first builds kept every book in one text. */
        const val BOOKS = "books"
        const val PLACE = "place:"
        const val RATE = "rate"
    }
}
