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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
    val lists: Map<String, ListingBooks> = emptyMap(),
    /** Books whose own page has been read, by their key. */
    val full: Map<String, CatalogBook> = emptyMap(),
    val busy: Map<String, Int?> = emptyMap(),
    val added: Set<String> = emptySet(),
    val message: String? = null
)

/** Explore: Project Gutenberg's shelves as rows of covers, a search, and a page for each book. */
@HiltViewModel
class ExploreViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val adder: BookAdder
) : ViewModel() {
    private val pages = CachedHttp(File(context.cacheDir, "explore"))
    private val source = GutenbergSource(pages)

    /** The site is run by volunteers: rows are asked for two at a time. */
    private val gate = Semaphore(2)

    private val _state = MutableStateFlow(ExploreState())
    val state: StateFlow<ExploreState> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            adder.tidy()
            pages.tidy(KEPT_PAGES)
            coverStore(context.cacheDir).tidy(KEPT_COVERS)
        }
    }

    /** Loads [listing]'s first page unless it is here or on its way; [again] after a failure. */
    fun load(listing: Listing, again: Boolean = false) {
        val now = _state.value.lists[listing.key]
        if (now == null || (again && now.failed)) fetch(listing, null)
    }

    /** The next page of [listing], when there is one. */
    fun more(listing: Listing) {
        val now = _state.value.lists[listing.key] ?: return
        if (!now.loading) now.next?.let { fetch(listing, it) }
    }

    private fun fetch(listing: Listing, next: String?) {
        change(listing.key) { it.copy(loading = true, failed = false) }
        viewModelScope.launch {
            try {
                val page = gate.withPermit {
                    withContext(Dispatchers.IO) { source.search(listing.query, next ?: listing.url) }
                }
                change(listing.key) {
                    ListingBooks((it.books + page.books).distinctBy { b -> b.key }, page.nextPage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                change(listing.key) { it.copy(loading = false, failed = true) }
            }
        }
    }

    private fun change(key: String, by: (ListingBooks) -> ListingBooks) =
        _state.update { it.copy(lists = it.lists + (key to by(it.lists[key] ?: ListingBooks()))) }

    fun open(listing: Listing) {
        load(listing, again = true)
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

    fun back() = _state.update { it.copy(pages = it.pages.dropLast(1)) }

    /** Back to the first page, when the tab is tapped again. */
    fun home() = _state.update { it.copy(pages = emptyList()) }

    fun add(book: CatalogBook) {
        val key = book.key
        if (key in _state.value.busy || key in _state.value.added) return
        _state.update { it.copy(busy = it.busy + (key to null)) }
        viewModelScope.launch {
            val outcome = adder.add(source, _state.value.full[key] ?: book) { percent ->
                if (_state.value.busy[key] != percent) _state.update { it.copy(busy = it.busy + (key to percent)) }
            }
            _state.update {
                it.copy(
                    busy = it.busy - key,
                    added = if (outcome == AddOutcome.FAILED) it.added else it.added + key,
                    message = outcome.message(context, book.title)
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
internal class ExploreActions(private val model: ExploreViewModel, val onOther: () -> Unit) {
    val onLoad: (Listing) -> Unit = model::load
    val onRetry: (Listing) -> Unit = { model.load(it, again = true) }
    val onMore: (Listing) -> Unit = model::more
    val onListing: (Listing) -> Unit = model::open
    val onBook: (CatalogBook) -> Unit = model::open
    val onAdd: (CatalogBook) -> Unit = model::add
    val onBack: () -> Unit = model::back
}
