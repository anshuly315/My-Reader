@file:Suppress("TooGenericExceptionCaught", "SwallowedException")

package com.flowfolio.feature.tools

import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.CatalogSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** What a page of shelves can do: Explore's and Listen's are built from the same parts. */
internal interface ShelfActions {
    val onLoad: (Listing) -> Unit
    val onRetry: (Listing) -> Unit
    val onMore: (Listing) -> Unit
    val onListing: (Listing) -> Unit
    val onBook: (CatalogBook) -> Unit
    val onBack: () -> Unit
}

/** Fetches the lists of a catalog page by page, and holds what has come of each so far, by [Listing.key]. */
internal class ListingLoader(private val scope: CoroutineScope, private val source: CatalogSource) {
    /** The sites are run by volunteers: lists are asked for two at a time. */
    private val gate = Semaphore(2)

    private val _lists = MutableStateFlow<Map<String, ListingBooks>>(emptyMap())
    val lists: StateFlow<Map<String, ListingBooks>> = _lists.asStateFlow()

    /** Loads [listing]'s first page unless it is here or on its way; [again] after a failure. */
    fun load(listing: Listing, again: Boolean = false) {
        val now = _lists.value[listing.key]
        if (now == null || (again && now.failed)) fetch(listing, null)
    }

    /** The next page of [listing], when there is one. */
    fun more(listing: Listing) {
        val now = _lists.value[listing.key] ?: return
        if (!now.loading) now.next?.let { fetch(listing, it) }
    }

    private fun fetch(listing: Listing, next: String?) {
        change(listing.key) { it.copy(loading = true, failed = false) }
        scope.launch {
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
        _lists.update { it + (key to by(it[key] ?: ListingBooks())) }
}
