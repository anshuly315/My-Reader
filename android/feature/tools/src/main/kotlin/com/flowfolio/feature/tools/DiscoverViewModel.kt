@file:Suppress("TooGenericExceptionCaught", "SwallowedException")

package com.flowfolio.feature.tools

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.CatalogFolder
import com.flowfolio.core.catalog.CatalogSource
import com.flowfolio.core.catalog.Downloader
import com.flowfolio.core.catalog.OpdsSource
import com.flowfolio.core.catalog.SavedCatalog
import com.flowfolio.core.catalog.defaultSources
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What happened to a book handed to the library. */
enum class AddOutcome { ADDED, ALREADY_THERE, FAILED }

/** Puts a downloaded book file in the library with the details the catalog gave. Implemented by the app. */
fun interface BookImporter {
    suspend fun import(file: File, book: CatalogBook): AddOutcome
}

data class DiscoverState(
    val sources: List<CatalogSource> = emptyList(),
    val sourceId: String = "",
    val query: String = "",
    /** The folders opened to get here, outermost first. */
    val path: List<CatalogFolder> = emptyList(),
    val folders: List<CatalogFolder> = emptyList(),
    val books: List<CatalogBook> = emptyList(),
    val canSearch: Boolean = true,
    val loading: Boolean = false,
    val nextPage: String? = null,
    val message: String? = null,
    /** The catalog could not be reached, which [message] says. */
    val offline: Boolean = false,
    /** Books on their way in, with how much has arrived in percent (null while that is unknown). */
    val busy: Map<String, Int?> = emptyMap(),
    val added: Set<String> = emptySet(),
    val adding: AddCatalog? = null
) {
    /** Nothing to list, and [message] says why: a picture goes with it. */
    val nothing: Boolean get() = message != null && !loading && books.isEmpty() && folders.isEmpty()

    val source: CatalogSource? get() = sources.firstOrNull { it.id == sourceId }

    /** Whether the open catalog is one the reader added, and so can remove. */
    val removable: Boolean get() = source is OpdsSource
}

/** The "Add a catalog" dialog. */
data class AddCatalog(val address: String = "", val checking: Boolean = false, val error: String? = null)

internal val CatalogBook.key: String get() = "$source $id"

/** The catalogs the reader added, kept on this phone. */
private class CatalogPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("catalogs", Context.MODE_PRIVATE)

    var saved: List<SavedCatalog> = SavedCatalog.decode(prefs.getString(KEY, "").orEmpty())
        set(value) {
            field = value
            prefs.edit().putString(KEY, SavedCatalog.encode(value)).apply()
        }

    fun sources(): List<CatalogSource> = defaultSources() + saved.map { OpdsSource(it) }

    private companion object {
        const val KEY = "saved"
    }
}

/** The free-books section: search or browse a catalog and add a book to the library in one tap. */
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val importer: BookImporter
) : ViewModel() {
    private val catalogs = CatalogPrefs(context)
    private val downloads = Downloader(File(context.cacheDir, "discover"))
    private var loading: Job? = null
    private var checking: Job? = null

    private val _state = MutableStateFlow(DiscoverState(sources = catalogs.sources()))
    val state: StateFlow<DiscoverState> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) { downloads.tidy() }
        pick(_state.value.sources.first().id)
    }

    fun pick(id: String) {
        _state.update { it.copy(sourceId = id, path = emptyList(), canSearch = true) }
        // The words typed for one catalog may mean nothing to one that cannot search, so that opens its first page.
        if (_state.value.removable) query("")
        load(null)
    }

    fun query(text: String) = _state.update { it.copy(query = text) }

    fun search() {
        _state.update { it.copy(path = emptyList()) }
        load(null)
    }

    fun open(folder: CatalogFolder) {
        _state.update { it.copy(path = it.path + folder) }
        load(folder.url)
    }

    /** Up one folder; false at the catalog's first page. */
    fun up(): Boolean {
        val path = _state.value.path
        if (path.isEmpty()) return false
        _state.update { it.copy(path = path.dropLast(1)) }
        load(path.dropLast(1).lastOrNull()?.url)
        return true
    }

    fun more() {
        _state.value.nextPage?.let { load(it, append = true) }
    }

    private fun load(page: String?, append: Boolean = false) {
        val source = _state.value.source ?: return
        val query = _state.value.query
        if (append && _state.value.loading) return
        loading?.cancel()
        _state.update {
            val kept = if (append) it else it.copy(books = emptyList(), folders = emptyList(), nextPage = null)
            kept.copy(loading = true, message = null, offline = false)
        }
        loading = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { source.search(query, page) }
                _state.update {
                    // A catalog may repeat a book, across pages above all; the list needs each once.
                    val books = (it.books + result.books).distinctBy { b -> b.key }
                    val folders = (it.folders + result.folders).distinctBy { f -> f.url }
                    it.copy(
                        loading = false,
                        books = books,
                        folders = folders,
                        nextPage = result.nextPage,
                        canSearch = result.canSearch || (it.canSearch && page != null),
                        message = context.getString(R.string.discover_none)
                            .takeIf { books.isEmpty() && folders.isEmpty() }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(loading = false, offline = true, message = context.getString(R.string.discover_offline))
                }
            }
        }
    }

    fun add(book: CatalogBook) {
        val key = book.key
        val source = _state.value.source ?: return
        if (key in _state.value.busy || key in _state.value.added) return
        _state.update { it.copy(busy = it.busy + (key to null), message = null) }
        viewModelScope.launch {
            val outcome = try {
                withContext(Dispatchers.IO) { fetch(source, book) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AddOutcome.FAILED
            }
            _state.update {
                it.copy(
                    busy = it.busy - key,
                    added = if (outcome == AddOutcome.FAILED) it.added else it.added + key,
                    message = when (outcome) {
                        AddOutcome.FAILED -> context.getString(R.string.discover_failed, book.title)
                        AddOutcome.ALREADY_THERE -> context.getString(R.string.discover_already, book.title)
                        AddOutcome.ADDED -> context.getString(R.string.discover_added, book.title)
                    }
                )
            }
        }
    }

    private suspend fun fetch(source: CatalogSource, book: CatalogBook): AddOutcome {
        val job = currentCoroutineContext()
        val full = if (book.files.isEmpty()) source.details(book) else book
        val file = downloads.download(full) { got, total ->
            // Leaving the screen stops the download here; the part stays for the next try.
            job.ensureActive()
            val percent = if (total > 0) (got * PERCENT / total).toInt() else null
            if (_state.value.busy[book.key] != percent) {
                _state.update { it.copy(busy = it.busy + (book.key to percent)) }
            }
        }
        return try {
            importer.import(file, full)
        } finally {
            file.delete()
        }
    }

    fun startAdding() = _state.update { it.copy(adding = AddCatalog()) }

    fun address(text: String) = _state.update { it.copy(adding = it.adding?.copy(address = text, error = null)) }

    fun stopAdding() {
        checking?.cancel()
        _state.update { it.copy(adding = null) }
    }

    /** Checks the typed address is a catalog, keeps it and opens it. */
    fun saveCatalog() {
        val typed = _state.value.adding?.takeIf { !it.checking && it.address.isNotBlank() } ?: return
        _state.update { it.copy(adding = typed.copy(checking = true, error = null)) }
        checking = viewModelScope.launch {
            try {
                val found = withContext(Dispatchers.IO) { SavedCatalog.find(typed.address) }
                save(catalogs.saved.filter { it.url != found.url } + found)
                _state.update { it.copy(adding = null) }
                pick(found.url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val error = context.getString(R.string.discover_catalog_failed)
                _state.update { it.copy(adding = it.adding?.copy(checking = false, error = error)) }
            }
        }
    }

    /** Forgets the open catalog, if it is the reader's own. Books already added stay in the library. */
    fun removeCatalog() {
        val source = _state.value.source as? OpdsSource ?: return
        save(catalogs.saved.filter { it.url != source.id })
        pick(_state.value.sources.first().id)
    }

    private fun save(all: List<SavedCatalog>) {
        catalogs.saved = all
        _state.update { it.copy(sources = catalogs.sources()) }
    }

    private companion object {
        const val PERCENT = 100
    }
}
