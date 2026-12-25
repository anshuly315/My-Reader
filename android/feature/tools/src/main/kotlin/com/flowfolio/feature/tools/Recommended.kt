package com.flowfolio.feature.tools

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.catalog.CachedHttp
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.GutenbergSource
import com.flowfolio.core.designsystem.SectionHeading
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the Recommended row shows: [books] picked from [shelves], or tiles waiting for them. */
data class Recommendations(
    val shelves: List<ExploreShelf> = emptyList(),
    val books: List<CatalogBook> = emptyList(),
    val waiting: Boolean = true,
    /** Whether the shelves were chosen by the reader's own books, or are the ones everybody likes. */
    val personal: Boolean = false
) {
    /** Offline with nothing kept, or switched off: the row steps aside rather than say so on Home. */
    val hidden: Boolean get() = books.isEmpty() && !waiting
}

/** Free books for the reader, chosen on the phone from the kinds of book in the library. */
@HiltViewModel
class RecommendedViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val taste: ReaderTaste,
    private val door: ExploreDoor
) : ViewModel() {
    private val loader = ListingLoader(viewModelScope, GutenbergSource(CachedHttp(File(context.cacheDir, "explore"))))

    /** Settled once a visit, so a book opened or starred meanwhile does not change the row under the finger. */
    private val chosen = MutableStateFlow<Pair<List<OwnedBook>, List<ExploreShelf>>?>(null)

    val state: StateFlow<Recommendations> = combine(chosen, loader.lists, taste.wanted) { choice, lists, wanted ->
        when {
            !wanted -> Recommendations(waiting = false)
            choice == null -> Recommendations()
            else -> recommend(choice.first, choice.second, lists)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), Recommendations())

    /**
     * Called whenever the row comes into view: nothing is asked of the site before that, or with the switch off. A list
     * that failed (no connection) is asked for again.
     */
    fun load() {
        viewModelScope.launch {
            if (!taste.wanted.first()) return@launch
            val shelves = chosen.value?.second ?: taste.books.first().let { owned ->
                shelvesFor(owned).also { chosen.value = owned to it }
            }
            shelves.ifEmpty { EVERYBODYS }.forEach { loader.load(it.plainListing(), again = true) }
        }
    }

    fun open(book: CatalogBook) = door.open(book)

    private fun recommend(
        owned: List<OwnedBook>,
        own: List<ExploreShelf>,
        lists: Map<String, ListingBooks>
    ): Recommendations {
        val shelves = own.ifEmpty { EVERYBODYS }
        val found = shelves.map { lists[it.plainListing().key] }
        // All at once, not shelf by shelf: books would move as each list came.
        if (found.any { it == null || it.loading }) return Recommendations(shelves, personal = own.isNotEmpty())
        val books = pick(found.map { it?.books.orEmpty() }, owned, LocalDate.now().toEpochDay(), ROW_BOOKS)
        return Recommendations(shelves, books, waiting = false, personal = own.isNotEmpty())
    }

    private companion object {
        val EVERYBODYS = listOf(ExploreShelf.POPULAR, ExploreShelf.STORIES, ExploreShelf.ADVENTURE)
        const val ROW_BOOKS = 12
        const val KEEP_MS = 5_000L
    }
}

/** Carries a book picked on another page to Explore, which opens it as soon as it is shown. */
@Singleton
class ExploreDoor @Inject constructor() {
    private val _book = MutableStateFlow<CatalogBook?>(null)
    internal val book: StateFlow<CatalogBook?> = _book

    fun open(book: CatalogBook) {
        _book.value = book
    }

    internal fun taken() {
        _book.value = null
    }
}

/** "Recommended for you" on Home: free books on cards, scrolling sideways, new every day. */
@Composable
fun RecommendedRow(
    gutter: Dp,
    onOpen: () -> Unit,
    onAll: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecommendedViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.load() }
    if (state.hidden) return
    RecommendedBooks(state, gutter, onAll, modifier) {
        viewModel.open(it)
        onOpen()
    }
}

@Composable
internal fun RecommendedBooks(
    state: Recommendations,
    gutter: Dp,
    onAll: () -> Unit,
    modifier: Modifier = Modifier,
    onBook: (CatalogBook) -> Unit
) {
    Column(modifier.fillMaxWidth()) {
        // Two kinds fit the line; a third only trailed off.
        val names = state.shelves.take(KINDS_NAMED).map { stringResource(it.label) }.joinToString(" · ")
        SectionHeading(
            stringResource(R.string.recommended_title),
            Modifier.padding(horizontal = gutter),
            sub = if (state.personal) stringResource(R.string.recommended_from, names) else names,
            action = stringResource(R.string.explore_all),
            onAction = onAll
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.waiting) items(WAITING) { WaitingTile(Modifier.width(TILE)) }
            items(state.books, key = { it.key }) { CoverTile(it, onBook, Modifier.width(TILE)) }
        }
    }
}

private const val WAITING = 4

private const val KINDS_NAMED = 2
