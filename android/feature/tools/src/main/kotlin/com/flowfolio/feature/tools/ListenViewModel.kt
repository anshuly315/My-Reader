@file:Suppress("TooGenericExceptionCaught", "SwallowedException")

package com.flowfolio.feature.tools

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.catalog.AudioBook
import com.flowfolio.core.catalog.CachedHttp
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.LibrivoxSource
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A page opened over Listen's first one. */
sealed interface ListenPage {
    data class Books(val listing: Listing) : ListenPage

    data class About(val book: CatalogBook) : ListenPage
}

data class ListenState(
    /** The pages open over the first one, outermost first. */
    val pages: List<ListenPage> = emptyList(),
    /** Books whose chapters have been read from the catalog, by their key. */
    val full: Map<String, AudioBook> = emptyMap(),
    /** Books whose chapters could not be read. */
    val failed: Set<String> = emptySet()
)

/** Listen: free audiobooks as rows of covers, a search, a page for each book, and the player. */
@HiltViewModel
class ListenViewModel @Inject constructor(
    @ApplicationContext context: Context,
    val player: ListenPlayer,
    private val places: ListenPlaces
) : ViewModel() {
    private val pages = CachedHttp(File(context.cacheDir, "listen"))
    private val source = LibrivoxSource(pages)
    private val loader = ListingLoader(viewModelScope, source)

    private val _state = MutableStateFlow(ListenState())
    val state: StateFlow<ListenState> = _state.asStateFlow()
    val lists: StateFlow<Map<String, ListingBooks>> = loader.lists
    val playing: StateFlow<Listening?> = player.state
    val recent: StateFlow<List<Heard>> = places.recent

    init {
        viewModelScope.launch(Dispatchers.IO) { pages.tidy(KEPT_PAGES) }
    }

    fun load(listing: Listing, again: Boolean = false) = loader.load(listing, again)

    fun more(listing: Listing) = loader.more(listing)

    fun open(listing: Listing) {
        loader.load(listing, again = true)
        push(ListenPage.Books(listing))
    }

    /** Opens [book]'s page and reads its chapters, unless they are here: a book listened to before brings its own. */
    fun open(book: CatalogBook) {
        push(ListenPage.About(book))
        val key = book.key
        if (key in _state.value.full) return
        val known = player.state.value?.book?.takeIf { it.book.key == key }
            ?: places.recent.value.firstOrNull { it.book.book.key == key }?.book
        if (known != null) {
            _state.update { it.copy(full = it.full + (key to known)) }
            return
        }
        _state.update { it.copy(failed = it.failed - key) }
        viewModelScope.launch {
            try {
                val full = withContext(Dispatchers.IO) { source.audio(book) }
                check(full.tracks.isNotEmpty()) { "No recordings." }
                _state.update { it.copy(full = it.full + (key to full)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(failed = it.failed + key) }
            }
        }
    }

    private fun push(page: ListenPage) =
        _state.update { if (it.pages.lastOrNull() == page) it else it.copy(pages = it.pages + page) }

    fun back() = _state.update { it.copy(pages = it.pages.dropLast(1)) }

    /** Back to the first page, when the tab is tapped again. */
    fun home() = _state.update { it.copy(pages = emptyList()) }

    /** Plays [book] from chapter [index]; with none given, from where it was left, or its start. */
    fun play(book: AudioBook, index: Int? = null) {
        val left = places.recent.value.firstOrNull { it.book.book.key == book.book.key }
        when {
            index != null -> player.play(book, index)
            left != null -> player.play(book, left.index, left.position)
            else -> player.play(book)
        }
    }

    fun forget(heard: Heard) {
        if (player.state.value?.key == heard.book.book.key) player.close()
        places.forget(heard.book.book.key)
    }

    private companion object {
        const val KEPT_PAGES = 150
    }
}

/** What the pages of Listen can do, besides what every page of shelves can. */
internal class ListenActions(val model: ListenViewModel) : ShelfActions {
    override val onLoad: (Listing) -> Unit = { model.load(it) }
    override val onRetry: (Listing) -> Unit = { model.load(it, again = true) }
    override val onMore: (Listing) -> Unit = model::more
    override val onListing: (Listing) -> Unit = model::open
    override val onBook: (CatalogBook) -> Unit = model::open
    override val onBack: () -> Unit = model::back
}
