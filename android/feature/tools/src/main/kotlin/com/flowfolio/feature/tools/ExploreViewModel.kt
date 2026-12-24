@file:Suppress("TooGenericExceptionCaught", "SwallowedException")

package com.flowfolio.feature.tools

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.catalog.CachedHttp
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.GutenbergSource
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A list of books in Explore: one of the site's shelves at [url], or a search for [query]. */
data class Listing(val title: String, val url: String? = null, val query: String = "") {
    val key: String get() = url ?: "search:$query"
}

/** What has come of a [Listing] so far. */
data class ListingBooks(
    val books: List<CatalogBook> = emptyList(),
    val next: String? = null,
    val loading: Boolean = false,
    val failed: Boolean = false
) {
    val empty: Boolean get() = books.isEmpty() && !loading && !failed
}

/** A page opened over Explore's first one. */
sealed interface ExplorePage {
    data class Books(val listing: Listing) : ExplorePage

    data class About(val book: CatalogBook) : ExplorePage
}

data class ExploreState(
    /** The pages open over the first one, outermost first. */
    val pages: List<ExplorePage> = emptyList(),
    /** Books whose own page has been read, by their key. */
    val full: Map<String, CatalogBook> = emptyMap(),
    val busy: Map<String, Int?> = emptyMap(),
    /** Books now in the library, by their key, with the library's id for each when it is known. */
    val added: Map<String, String?> = emptyMap(),
    val message: String? = null,
    /** The first page open was sent here from another part of the app, and Back from it leads there again. */
    val visiting: Boolean = false
)

/** Explore: Project Gutenberg's shelves as rows of covers, a search, and a page for each book. */
@HiltViewModel
class ExploreViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val adder: BookAdder,
    private val door: ExploreDoor
) : ViewModel() {
    private val pages = CachedHttp(File(context.cacheDir, "explore"))
    private val source = GutenbergSource(pages)

    private val loader = ListingLoader(viewModelScope, source)

    private val _state = MutableStateFlow(ExploreState())
    val state: StateFlow<ExploreState> = _state.asStateFlow()
    val lists: StateFlow<Map<String, ListingBooks>> = loader.lists

    init {
        viewModelScope.launch(Dispatchers.IO) {
            adder.tidy()
            pages.tidy(KEPT_PAGES)
            coverStore(context.cacheDir).tidy(KEPT_COVERS)
        }
        viewModelScope.launch {
            door.book.filterNotNull().collect { book ->
                _state.update { it.copy(pages = emptyList(), visiting = true) }
                open(book)
                door.taken()
            }
        }
    }

    fun load(listing: Listing, again: Boolean = false) = loader.load(listing, again)

    fun more(listing: Listing) = loader.more(listing)

    fun open(listing: Listing) {
        loader.load(listing, again = true)
        push(ExplorePage.Books(listing))
    }

    fun open(book: CatalogBook) {
        push(ExplorePage.About(book))
        if (book.key in _state.value.full) return
        viewModelScope.launch {
            val full = withContext(Dispatchers.IO) { runCatching { source.details(book) }.getOrNull() } ?: return@launch
            _state.update { it.copy(full = it.full + (book.key to full)) }
        }
    }

    private fun push(page: ExplorePage) =
        _state.update { if (it.pages.lastOrNull() == page) it else it.copy(pages = it.pages + page) }

    /** Closes the page on top; true when it was one sent from elsewhere, where Back now leads. */
    fun back(): Boolean {
        val left = _state.value.let { it.visiting && it.pages.size == 1 }
        _state.update { it.copy(pages = it.pages.dropLast(1), visiting = it.visiting && it.pages.size > 1) }
        return left
    }

    /** Back to the first page, when the tab is tapped again. */
    fun home() = _state.update { it.copy(pages = emptyList(), visiting = false) }

    fun add(book: CatalogBook) {
        val key = book.key
        if (key in _state.value.busy || key in _state.value.added) return
        _state.update { it.copy(busy = it.busy + (key to null)) }
        viewModelScope.launch {
            val result = adder.add(source, _state.value.full[key] ?: book) { percent ->
                if (_state.value.busy[key] != percent) _state.update { it.copy(busy = it.busy + (key to percent)) }
            }
            _state.update {
                it.copy(
                    busy = it.busy - key,
                    added = if (result.outcome == AddOutcome.FAILED) it.added else it.added + (key to result.bookId),
                    message = result.outcome.message(context, book.title)
                )
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    private companion object {
        const val KEPT_PAGES = 150
        const val KEPT_COVERS = 600
    }
}

/** What the pages of Explore can do. */
internal class ExploreActions(
    private val model: ExploreViewModel,
    val onOther: () -> Unit,
    val onRead: (String) -> Unit,
    private val onLeave: () -> Unit
) : ShelfActions {
    override val onLoad: (Listing) -> Unit = { model.load(it) }
    override val onRetry: (Listing) -> Unit = { model.load(it, again = true) }
    override val onMore: (Listing) -> Unit = model::more
    override val onListing: (Listing) -> Unit = model::open
    override val onBook: (CatalogBook) -> Unit = model::open
    override val onBack: () -> Unit = { if (model.back()) onLeave() }
    val onAdd: (CatalogBook) -> Unit = model::add
}
