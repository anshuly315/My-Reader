@file:Suppress("TooGenericExceptionCaught", "SwallowedException")

package com.flowfolio.feature.tools

import android.content.Context
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.CatalogSource
import com.flowfolio.core.catalog.Downloader
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Downloads a free book and hands it to the library: what "Add to library" does wherever free books are listed. */
class BookAdder @Inject constructor(@ApplicationContext context: Context, private val importer: BookImporter) {
    private val downloads = Downloader(File(context.cacheDir, "discover"))

    suspend fun tidy() = withContext(Dispatchers.IO) { downloads.tidy() }

    /** [onPercent] hears how much has arrived, or null while the size is unknown. */
    suspend fun add(source: CatalogSource, book: CatalogBook, onPercent: (Int?) -> Unit): AddOutcome = try {
        withContext(Dispatchers.IO) { fetch(source, book, onPercent) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AddOutcome.FAILED
    }

    private suspend fun fetch(source: CatalogSource, book: CatalogBook, onPercent: (Int?) -> Unit): AddOutcome {
        val job = currentCoroutineContext()
        val full = if (book.files.isEmpty()) source.details(book) else book
        val file = downloads.download(full) { got, total ->
            // Leaving the screen stops the download here; the part stays for the next try.
            job.ensureActive()
            onPercent(if (total > 0) (got * PERCENT / total).toInt() else null)
        }
        return try {
            importer.import(file, full)
        } finally {
            file.delete()
        }
    }

    private companion object {
        const val PERCENT = 100
    }
}

/** The line that tells the reader how adding [title] went. */
internal fun AddOutcome.message(context: Context, title: String): String = context.getString(
    when (this) {
        AddOutcome.FAILED -> R.string.discover_failed
        AddOutcome.ALREADY_THERE -> R.string.discover_already
        AddOutcome.ADDED -> R.string.discover_added
    },
    title
)
