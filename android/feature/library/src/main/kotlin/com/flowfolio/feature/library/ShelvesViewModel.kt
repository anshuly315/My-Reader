package com.flowfolio.feature.library

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.data.AnnotationRepository
import com.flowfolio.core.data.BookMarkCounts
import com.flowfolio.core.data.BookmarkRepository
import com.flowfolio.core.data.DictionaryRepository
import com.flowfolio.core.data.LibraryRepository
import com.flowfolio.core.data.MarkCounts
import com.flowfolio.core.data.ReadingRepository
import com.flowfolio.core.data.SettingsRepository
import com.flowfolio.core.data.ShelfRepository
import com.flowfolio.core.data.countByBook
import com.flowfolio.core.data.flow.DynamicFlow
import com.flowfolio.core.model.Annotation
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.BookFormat
import com.flowfolio.core.model.Bookmark
import com.flowfolio.core.model.BookmarkColor
import com.flowfolio.core.model.FlowNotice
import com.flowfolio.core.model.FlowStatus
import com.flowfolio.core.model.HighlightColor
import com.flowfolio.core.model.LibrarySort
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.Shelf
import com.flowfolio.core.model.ShelfColor
import com.flowfolio.core.model.ShelvesOrder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A shelf with its books resolved (most recently shelved first) and minimalist stats, for the Shelves screen. */
data class ShelfCard(
    val shelf: Shelf,
    val books: List<Book>,
    val annotationsCount: Int = 0,
    val bookmarksCount: Int = 0,
    val dictionaryCount: Int = 0,
    val readTimeMillis: Long = 0L,
    val flowActive: Boolean = false,
    val flowConverting: Boolean = false
) {
    val hasPdf: Boolean get() = books.any { it.format == BookFormat.PDF }
}

data class ShelvesUiState(
    val loading: Boolean = true,
    /** The shelves in [order]. */
    val cards: List<ShelfCard> = emptyList(),
    /** How the shelves are ordered (ADR-0052), remembered. */
    val order: ShelvesOrder = ShelvesOrder.CUSTOM,
    /** Every book in the library, for a shelf's "Add books". */
    val books: List<Book> = emptyList(),
    /** How big the shelves' cards are: an index into [Options.coverSizes]. */
    val size: Int = USUAL_SIZE
)

private const val USUAL_SIZE = 1

private object EmptyAnnotationRepository : AnnotationRepository {
    override fun observe(bookId: String): Flow<List<Annotation>> = flowOf(emptyList())
    override fun observeAll(): Flow<List<Annotation>> = flowOf(emptyList())
    override suspend fun add(
        bookId: String,
        passage: com.flowfolio.core.model.Passage,
        color: HighlightColor,
        note: String?
    ): Long = 0L
    override suspend fun setColor(id: Long, color: HighlightColor) = Unit
    override suspend fun setNote(id: Long, note: String?) = Unit
    override suspend fun remove(id: Long) = Unit
    override suspend fun setRightToLeft(bookId: String, on: Boolean) = Unit
}

private object EmptyBookmarkRepository : BookmarkRepository {
    override fun observe(bookId: String): Flow<List<Bookmark>> = flowOf(emptyList())
    override fun observeAll(): Flow<List<Bookmark>> = flowOf(emptyList())
    override suspend fun add(bookId: String, page: Int, color: BookmarkColor, locator: String?): Long = 0L
    override suspend fun setColor(bookmarkId: Long, color: BookmarkColor) = Unit
    override suspend fun remove(bookmarkId: Long) = Unit
}

private object EmptyShelfReadingRepository : ReadingRepository {
    override suspend fun record(bookId: String, startedAt: Long, endedAt: Long) = Unit
    override fun observeReadMillis(bookId: String): Flow<Long> = flowOf(0L)
    override fun observeLibraryReadMillis(): Flow<Long> = flowOf(0L)
}

/** Shelves: listing them, and making, renaming and removing them, and choosing a book's shelves. */
@Suppress("LongParameterList", "TooManyFunctions")
@HiltViewModel
class ShelvesViewModel @Inject constructor(
    private val shelves: ShelfRepository,
    library: LibraryRepository,
    annotationsRepo: AnnotationRepository = EmptyAnnotationRepository,
    bookmarksRepo: BookmarkRepository = EmptyBookmarkRepository,
    dictionaryRepo: DictionaryRepository = object : DictionaryRepository {},
    readingRepo: ReadingRepository = EmptyShelfReadingRepository,
    private val flow: DynamicFlow = DynamicFlow.None,
    @ApplicationContext private val appContext: Context? = null,
    private val settings: SettingsRepository? = null,
    /** The one count of marks every screen shares (ADR-0052); null in tests, which count the repositories. */
    markCounts: MarkCounts? = null,
    folders: com.flowfolio.core.data.FolderSync = com.flowfolio.core.data.FolderSync.None
) : ViewModel() {
    private val folderRefresh = FolderRefresh(library, folders, shelves)

    /** A pull-to-refresh is checking the imported folders (TM2). */
    private val _refreshing = kotlinx.coroutines.flow.MutableStateFlow(false)
    val refreshing: kotlinx.coroutines.flow.StateFlow<Boolean> = _refreshing

    /** Pull-to-refresh on Shelves: new books from imported folders, onto their folders' shelves (TM2). */
    fun refresh() {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            try {
                folderRefresh.run(inPlaceOnly = false)
            } finally {
                _refreshing.value = false
            }
        }
    }

    private val countsByBook: Flow<Map<String, BookMarkCounts>> = markCounts?.all?.map { it.byBook }
        ?: combine(annotationsRepo.observeAll(), bookmarksRepo.observeAll(), dictionaryRepo.observeWords()) { a, b, w ->
            countByBook(a, b, w)
        }

    private val order = settings?.settings?.map { it.shelvesOrder } ?: flowOf(ShelvesOrder.CUSTOM)

    /** Orders the shelves (ADR-0052), remembered. */
    fun setOrder(order: ShelvesOrder) = viewModelScope.launch { settings?.setShelvesOrder(order) }

    /** Keeps the size a pinch gave the shelves' cards. */
    fun setSize(size: Int) {
        viewModelScope.launch { settings?.setOption(Options.SHELVES_SIZE, size.toString()) }
    }

    private val size = settings?.settings
        ?.map { Options.sizeIndex(it.options, Options.SHELVES_SIZE, USUAL_SIZE) }
        ?.distinctUntilChanged() ?: flowOf(USUAL_SIZE)

    /** Makes a shelf and hands it back, for "Add books" in the snackbar that follows (ADR-0052). */
    fun createShelf(name: String, color: ShelfColor?, onMade: (Shelf) -> Unit) = viewModelScope.launch {
        val id = shelves.create(name.trim(), color)
        onMade(Shelf(id, name.trim(), emptyList(), color))
    }

    /** Deletes a shelf, keeping what Undo needs to put it back with its books, colour and order. */
    fun deleteForUndo(card: ShelfCard, onDeleted: (undo: () -> Unit) -> Unit) = viewModelScope.launch {
        val shelf = card.shelf
        shelves.delete(shelf.id)
        onDeleted { createWith(shelf.name, shelf.color, shelf.bookIds) }
    }

    private data class StatsBundle(
        val counts: Map<String, BookMarkCounts>,
        val readMillisByBook: Map<String, Long>,
        val flowStatuses: Map<String, FlowStatus>
    )

    private val pendingBatchShelves = LinkedHashSet<Long>()

    private val statsBundle = combine(
        countsByBook,
        readingRepo.observeReadMillisByBook(),
        flow.statuses
    ) { counts, readMillis, statuses ->
        StatsBundle(
            counts = counts,
            readMillisByBook = readMillis,
            flowStatuses = statuses
        )
    }

    val uiState: StateFlow<ShelvesUiState> =
        combine(
            shelves.observeShelves(),
            library.observeBooks(LibrarySort.RECENT),
            statsBundle,
            order
        ) { list, books, stats, chosen ->
            val byId = books.associateBy { it.id }
            val cards = list.map { s ->
                val shelfBooks = s.bookIds.mapNotNull(byId::get)
                val pdfs = shelfBooks.filter { it.format == BookFormat.PDF }
                val converting = pdfs.any { b ->
                    val st = stats.flowStatuses[b.id]
                    st is FlowStatus.Converting || st == FlowStatus.Queued
                }
                val active = pdfs.isNotEmpty() && pdfs.all { b ->
                    b.flowMode == true && (stats.flowStatuses[b.id] == FlowStatus.Ready || flow.bundle(b.id) != null)
                }
                if (s.id in pendingBatchShelves && active && !converting) {
                    pendingBatchShelves.remove(s.id)
                    notifyBatchFlowDone(s, pdfs.firstOrNull()?.id.orEmpty())
                }
                ShelfCard(
                    shelf = s,
                    books = shelfBooks,
                    annotationsCount = shelfBooks.sumOf { stats.counts[it.id]?.annotations ?: 0 },
                    bookmarksCount = shelfBooks.sumOf { stats.counts[it.id]?.bookmarks ?: 0 },
                    dictionaryCount = shelfBooks.sumOf { stats.counts[it.id]?.words ?: 0 },
                    readTimeMillis = shelfBooks.sumOf { stats.readMillisByBook[it.id] ?: 0L },
                    flowActive = active,
                    flowConverting = converting
                )
            }
            ShelvesUiState(false, orderShelves(cards, chosen), chosen, books)
        }.combine(size) { state, chosen ->
            state.copy(size = chosen)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ShelvesUiState())

    /** Starts batch Dynamic Flow conversion on all PDF books in [shelfId]. */
    fun startBatchFlow(shelfId: Long) = viewModelScope.launch {
        val card = uiState.value.cards.firstOrNull { it.shelf.id == shelfId } ?: return@launch
        val pdfs = card.books.filter { it.format == BookFormat.PDF }
        if (pdfs.isEmpty()) return@launch
        pendingBatchShelves.add(shelfId)
        for (book in pdfs) {
            flow.setFlowMode(book.id, on = true, carry = true)
        }
        val allReady = pdfs.all { flow.bundle(it.id) != null }
        if (allReady && pendingBatchShelves.remove(shelfId)) {
            notifyBatchFlowDone(card.shelf, pdfs.first().id)
        }
    }

    /** Toggles Dynamic Flow off on all books in [shelfId], or turns it on if already converted. */
    fun setShelfFlowOff(shelfId: Long) = viewModelScope.launch {
        val card = uiState.value.cards.firstOrNull { it.shelf.id == shelfId } ?: return@launch
        pendingBatchShelves.remove(shelfId)
        for (book in card.books.filter { it.format == BookFormat.PDF }) {
            flow.setFlowMode(book.id, on = false, carry = true)
        }
    }

    /** True if every PDF book in [shelfId] already has a converted Dynamic Flow bundle. */
    fun isShelfFlowReady(shelfId: Long): Boolean {
        val card = uiState.value.cards.firstOrNull { it.shelf.id == shelfId } ?: return false
        val pdfs = card.books.filter { it.format == BookFormat.PDF }
        return pdfs.isNotEmpty() && pdfs.all { flow.bundle(it.id) != null }
    }

    private fun notifyBatchFlowDone(shelf: Shelf, bookId: String) {
        flow.notify(FlowNotice.Done(bookId, shelf.name))
        val ctx = appContext ?: return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            BATCH_FLOW_CHANNEL_ID,
            "Fit text in all books",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        nm.createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(ctx, BATCH_FLOW_CHANNEL_ID)
            .setSmallIcon(com.flowfolio.core.data.R.drawable.ic_stat_flowfolio)
            .setContentTitle("Ready to read: ${shelf.name}")
            .setContentText("All books in “${shelf.name}” now fit your screen.")
            .setAutoCancel(true)
            .build()
        nm.notify(BATCH_FLOW_NOTIFICATION_BASE + (shelf.id.toInt() and NOTIFICATION_ID_MASK), notification)
    }

    /** Makes a shelf; when [bookId] is given the book goes on it straight away (the "New shelf" in the picker). */
    fun create(name: String, bookId: String? = null, color: ShelfColor? = null) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        val id = shelves.create(name, color)
        if (bookId != null) {
            val current = uiState.value.cards.filter { bookId in it.shelf.bookIds }.map { it.shelf.id }.toSet()
            shelves.setShelves(bookId, current + id)
        }
    }

    fun rename(shelfId: Long, name: String) = viewModelScope.launch {
        if (name.isNotBlank()) shelves.rename(shelfId, name)
    }

    fun setColor(shelfId: Long, color: ShelfColor?) = viewModelScope.launch { shelves.setColor(shelfId, color) }

    fun delete(shelfId: Long) = viewModelScope.launch { shelves.delete(shelfId) }

    fun setShelves(bookId: String, shelfIds: Set<Long>) = viewModelScope.launch { shelves.setShelves(bookId, shelfIds) }

    /** Puts [bookIds] on [shelfId] ("Add books"), in front of what is there. */
    fun addBooks(shelfId: Long, bookIds: List<String>) = viewModelScope.launch {
        if (bookIds.isNotEmpty()) shelves.addBooks(shelfId, bookIds)
    }

    /** Puts every one of [bookIds] on each of [shelfIds] (select mode's "Add to shelf"); takes none off a shelf. */
    fun addToShelves(bookIds: List<String>, shelfIds: Set<Long>) = viewModelScope.launch {
        shelfIds.forEach { shelves.addBooks(it, bookIds) }
    }

    /** Makes a shelf and puts [bookIds] on it. */
    fun createWith(name: String, color: ShelfColor?, bookIds: List<String>) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        shelves.addBooks(shelves.create(name, color), bookIds)
    }

    /** Stands [bookIds] on [shelfId] in this order (drag and drop). */
    fun setOrder(shelfId: Long, bookIds: List<String>) = viewModelScope.launch { shelves.setOrder(shelfId, bookIds) }

    /**
     * Makes a shelf per folder for [books], reusing any shelf already named after one (owner, 2026-11-03).
     *
     * This is the folder's own press-and-hold entry, so it acts at once rather than offering; the offer after a
     * folder import is [LibraryViewModel]'s. Books inside nested folders land on a shelf named after the folder
     * they actually sit in, so one call makes the whole tree.
     */
    fun foldersToShelves(books: List<Book>) = viewModelScope.launch {
        val plan = FoldersToShelves.plan(books)
        if (plan.isEmpty()) return@launch
        val existing = shelves.observeShelves().first().associate { it.name to it.id }
        FoldersToShelves.apply(plan, shelves, existing)
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val BATCH_FLOW_CHANNEL_ID = "flowfolio_batch_flow"
        const val BATCH_FLOW_NOTIFICATION_BASE = 5100
        const val NOTIFICATION_ID_MASK = 0xFFF
    }
}

/** The shelves in [order]; ties keep their own order (ADR-0052). */
internal fun orderShelves(cards: List<ShelfCard>, order: ShelvesOrder): List<ShelfCard> = when (order) {
    ShelvesOrder.CUSTOM -> cards
    ShelvesOrder.NAME -> cards.sortedBy { it.shelf.name.lowercase() }
    ShelvesOrder.MOST_BOOKS -> cards.sortedByDescending { it.books.size }
    ShelvesOrder.MOST_READ -> cards.sortedByDescending { it.readTimeMillis }
    ShelvesOrder.MOST_MARKS -> cards.sortedByDescending { it.annotationsCount + it.bookmarksCount + it.dictionaryCount }
}
