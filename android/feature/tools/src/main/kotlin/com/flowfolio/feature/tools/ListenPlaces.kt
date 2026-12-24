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

/** An audiobook that was listened to, and the place in it: chapter [index], [position] milliseconds in. */
data class Heard(val book: AudioBook, val index: Int, val position: Int) {
    /** How far through the whole book, 0 to 1, by the chapters' lengths. */
    val fraction: Float
        get() {
            val all = book.seconds
            if (all <= 0) return 0f
            val before = book.tracks.take(index).sumOf { it.seconds }
            return ((before + position / MILLIS.toFloat()) / all).coerceIn(0f, 1f)
        }

    private companion object {
        const val MILLIS = 1000
    }
}

/** Remembers the audiobooks listened to and the place in each, newest first, and the speed they are played at. */
@Singleton
class ListenPlaces @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("listen", Context.MODE_PRIVATE)
    private val _recent = MutableStateFlow(read())
    val recent: StateFlow<List<Heard>> = _recent.asStateFlow()

    var rate: Float
        get() = prefs.getFloat(RATE, 1f)
        set(value) = prefs.edit { putFloat(RATE, value) }

    fun keep(book: AudioBook, index: Int, position: Int) {
        val heard = Heard(book, index, position)
        val all = (listOf(heard) + _recent.value.filter { it.book.book.key != book.book.key }).take(KEPT)
        _recent.value = all
        prefs.edit { putString(BOOKS, JSONArray(all.map(::write)).toString()) }
    }

    fun forget(key: String) {
        val all = _recent.value.filter { it.book.book.key != key }
        _recent.value = all
        prefs.edit { putString(BOOKS, JSONArray(all.map(::write)).toString()) }
    }

    private fun read(): List<Heard> = runCatching {
        val all = JSONArray(prefs.getString(BOOKS, "[]"))
        (0 until all.length()).map { i ->
            val o = all.getJSONObject(i)
            val tracks = o.getJSONArray("tracks")
            Heard(
                AudioBook(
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
                ),
                o.optInt("index"),
                o.optInt("position")
            )
        }.filter { it.book.tracks.isNotEmpty() && it.index in it.book.tracks.indices }
    }.getOrDefault(emptyList())

    private fun write(heard: Heard): JSONObject = JSONObject().apply {
        val b = heard.book.book
        put("source", b.source)
        put("id", b.id)
        put("title", b.title)
        put("author", b.authors.joinToString("\n"))
        put("summary", b.summary)
        put("cover", b.coverUrl.orEmpty())
        put("details", b.detailsUrl.orEmpty())
        put("index", heard.index)
        put("position", heard.position)
        put(
            "tracks",
            JSONArray(heard.book.tracks.map { JSONObject().put("t", it.title).put("u", it.url).put("s", it.seconds) })
        )
    }

    private companion object {
        const val BOOKS = "books"
        const val RATE = "rate"
        const val KEPT = 12
    }
}
