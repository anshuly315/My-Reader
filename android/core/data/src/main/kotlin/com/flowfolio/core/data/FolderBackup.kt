package com.flowfolio.core.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.flowfolio.core.database.AnnotationDao
import com.flowfolio.core.database.AnnotationEntity
import com.flowfolio.core.database.BookmarkDao
import com.flowfolio.core.database.BookmarkEntity
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.LibrarySort
import com.flowfolio.core.model.ReadingIntent
import com.flowfolio.core.model.ShelfColor
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** What one run of the folder sync did: settings sent or fetched, and how many books' places were merged. */
data class FolderSyncSummary(val settingsFetched: Boolean, val booksMerged: Int, val marksMerged: Int = 0)

/**
 * Keeps a chosen folder on the phone in step with the app: the settings and where each book was left, favourites and
 * finished books, highlights and bookmarks, and shelves, in small text files. Point the folder at one a sync app
 * (Syncthing, Drive, Dropbox) watches and
 * other devices pick the files up from there. The newer settings file wins; reading places only ever move forward.
 */
@Suppress(
    "TooManyFunctions",
    "LongMethod",
    "CyclomaticComplexMethod",
    "NestedBlockDepth",
    "LongParameterList",
    "LoopWithTooManyJumpStatements"
)
class FolderBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val library: LibraryRepository,
    private val annotations: AnnotationDao,
    private val bookmarks: BookmarkDao,
    private val shelves: ShelfRepository
) {
    private val resolver: ContentResolver get() = context.contentResolver

    /** Keeps access to the picked folder across restarts. */
    fun hold(tree: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    /**
     * Syncs with the folder chosen in Settings, if one is, and notes when; null when no folder is chosen or the
     * folder can no longer be reached.
     */
    suspend fun syncSaved(): FolderSyncSummary? {
        val o = settings.settings.first().options
        val folder = o[com.flowfolio.core.model.Options.SYNC_FOLDER] ?: return null
        val last = o[com.flowfolio.core.model.Options.SYNC_LAST]?.toLongOrNull() ?: 0L
        return runCatching { sync(folder, last) }.getOrNull()
            ?.also {
                settings.setOption(com.flowfolio.core.model.Options.SYNC_LAST, System.currentTimeMillis().toString())
            }
    }

    /**
     * Syncs the files with the folder [treeUri]; [lastSync] is when this phone last did (millis, 0: never).
     *
     * Every file is read before any is written. One that is there and cannot be opened (a cloud folder without a
     * connection) stops the sync with an exception: writing over it would lose what only that file still holds.
     */
    suspend fun sync(treeUri: String, lastSync: Long): FolderSyncSummary = withContext(Dispatchers.IO) {
        val tree = Uri.parse(treeUri)
        val root = DocumentsContract.getTreeDocumentId(tree)
        val existing = children(tree, root)
        val files = existing.filterKeys { it in FILES }.mapValues { (_, file) -> read(tree, file.first) }
        fun put(name: String, text: String) {
            if (text != files[name]) write(tree, root, name, existing[name]?.first, text)
        }
        val newer = files[SETTINGS_FILE]?.takeIf { existing.getValue(SETTINGS_FILE).second > lastSync }
        val fetched = newer != null && settings.importSettings(newer) >= 0
        put(SETTINGS_FILE, settings.exportSettings())
        val books = library.observeBooks(LibrarySort.RECENT).first()
        val known = books.mapTo(HashSet()) { it.id }
        val merged = files[PROGRESS_FILE]?.let { mergeProgress(it) } ?: 0
        put(PROGRESS_FILE, joined(progressText(), linesOfOthers(files[PROGRESS_FILE], 0, known)))
        val marks = mergeMarks(files[MARKS_FILE].orEmpty(), treeUri, books)
        put(MARKS_FILE, joined(marksText(), linesOfOthers(files[MARKS_FILE], MarksBackup.BOOK, known)))
        put(SHELVES_FILE, syncShelves(files[SHELVES_FILE].orEmpty(), treeUri, known))
        FolderSyncSummary(fetched, merged, marks)
    }

    /** [text]'s lines about books this phone doesn't have (their id at [idAt]): kept, so a new phone loses nothing. */
    private fun linesOfOthers(text: String?, idAt: Int, known: Set<String>): List<String> =
        text?.lines().orEmpty().filter { line ->
            line.split('\t').getOrNull(idAt)?.let { it.isNotBlank() && it !in known } ?: false
        }

    private fun joined(mine: String, others: List<String>) =
        (listOf(mine).filter { it.isNotEmpty() } + others).joinToString("\n")

    /** Takes in the shelves and "Want to read" books [text] has and this phone doesn't; answers the file to write. */
    private suspend fun syncShelves(text: String, tree: String, known: Set<String>): String {
        val file = text.lines()
        val written = java.io.File(context.filesDir, WRITTEN_SHELVES)
        // Only what went to this same folder: a new folder's shelves are all news.
        val last = runCatching { written.readLines() }.getOrDefault(emptyList())
            .takeIf { it.firstOrNull() == tree }.orEmpty().drop(1)
        takeIn(ShelvesBackup.additions(file, shelfLines(), last), known)
        written.parentFile?.mkdirs()
        written.writeText((listOf(tree) + shelfLines()).joinToString("\n"))
        return (shelfLines() + ShelvesBackup.waiting(file, known)).joinToString("\n")
    }

    private suspend fun shelfLines(): List<String> = ShelvesBackup.lines(
        shelves.observeShelves().first(),
        library.observeBooks(LibrarySort.RECENT).first()
            .mapNotNull { b -> b.intent?.let { b.id to it.name } }
            .toMap()
    )

    private suspend fun takeIn(lines: List<String>, known: Set<String>) {
        val rows = lines.map(ShelvesBackup::fields)
        val ids = shelves.observeShelves().first().associateTo(HashMap()) { it.name to it.id }
        for (row in rows.filter { it[0] == ShelvesBackup.SHELF && it[1] !in ids }) {
            ids[row[1]] = shelves.create(row[1], ShelfColor.entries.firstOrNull { it.name == row[2] })
        }
        rows.filter { it[0] == ShelvesBackup.MEMBER && it[2] in known }
            .groupBy({ it[1] }, { it[2] })
            .forEach { (shelf, books) -> ids[shelf]?.let { shelves.addBooks(it, books) } }
        for (row in rows.filter { it[0] == ShelvesBackup.INTENT && it[1] in known }) {
            ReadingIntent.entries.firstOrNull { it.name == row[2] }?.let { library.setIntent(row[1], it) }
        }
    }

    private suspend fun progressText(): String = library.observeBooks(LibrarySort.RECENT).first().joinToString("\n") {
        listOf(
            it.id,
            it.lastPage ?: -1,
            if (it.favorite) 1 else 0,
            if (it.finishedAtMillis != null) 1 else 0,
            esc(it.lastLocator),
            esc(it.flowLocator),
            it.lastOpenedAtMillis ?: 0
        ).joinToString("\t")
    }

    private fun esc(t: String?): String = (t ?: "").replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

    private fun unesc(t: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < t.length) {
            val c = t[i]
            if (c == '\\' && i + 1 < t.length) {
                i++
                out.append(
                    when (t[i]) {
                        't' -> '\t'
                        'n' -> '\n'
                        else -> t[i]
                    }
                )
            } else {
                out.append(c)
            }
            i++
        }
        return out.toString()
    }

    /** One line per highlight (H) and ribbon (B): kind, book, page, locator, colour, then the rest. */
    private suspend fun marksText(): String = markLines().joinToString("\n")

    private suspend fun markLines(): List<String> = annotations.observeAll().first().map {
        listOf(
            "H", it.bookId, it.page, esc(it.locator), it.color, it.charStart, it.charEnd, esc(it.text),
            esc(it.rects), esc(it.note), esc(it.pageLabel), it.createdAt, it.updatedAt
        ).joinToString("\t")
    } + bookmarks.observeAll().first().map {
        listOf("B", it.bookId, it.page, esc(it.locator), it.color, it.createdAt).joinToString("\t")
    }

    /** Adds the marks in [text] this phone lacks and did not delete ([MarksBackup]); nothing is ever removed. */
    private suspend fun mergeMarks(text: String, tree: String, books: List<Book>): Int {
        val file = java.io.File(context.filesDir, SEEN_MARKS)
        // Only of this same folder: from a new one everything is news.
        val memory = runCatching { MarksBackup.Memory.of(file.readText()) }.getOrNull()?.takeIf { it.folder == tree }
        val known = books.mapTo(HashSet()) { it.id }
        val readded = books.filter { it.addedAtMillis >= (memory?.at ?: 0) }.mapTo(HashSet()) { it.id }
        val at = System.currentTimeMillis()
        val news = MarksBackup.news(text.lines(), markLines(), memory, known, readded)
        val added = news.count { line ->
            val f = line.split('\t')
            if (f[0] == MarksBackup.BOOKMARK) addBookmark(f) else addHighlight(f)
        }
        file.parentFile?.mkdirs()
        file.writeText(MarksBackup.remember(tree, at, markLines(), memory, known).text())
        return added
    }

    private suspend fun addBookmark(f: List<String>): Boolean {
        val page = f[MarksBackup.PAGE].toIntOrNull() ?: return false
        val created = f.getOrNull(MarksBackup.B_CREATED)?.toLongOrNull() ?: 0
        val locator = unesc(f[MarksBackup.LOCATOR]).ifEmpty { null }
        bookmarks.insert(BookmarkEntity(0, f[MarksBackup.BOOK], page, f[MarksBackup.COLOR], created, locator))
        return true
    }

    private suspend fun addHighlight(f: List<String>): Boolean {
        val page = f[MarksBackup.PAGE].toIntOrNull()
        val start = f[MarksBackup.H_START].toIntOrNull()
        val end = f[MarksBackup.H_END].toIntOrNull()
        if (page == null || start == null || end == null) return false
        annotations.insert(
            AnnotationEntity(
                bookId = f[MarksBackup.BOOK],
                page = page,
                pageLabel = unesc(f[MarksBackup.H_LABEL]).ifEmpty { null },
                charStart = start,
                charEnd = end,
                text = unesc(f[MarksBackup.H_TEXT]),
                rects = unesc(f[MarksBackup.H_RECTS]),
                color = f[MarksBackup.COLOR],
                note = unesc(f[MarksBackup.H_NOTE]).ifEmpty { null },
                createdAt = f[MarksBackup.H_CREATED].toLongOrNull() ?: 0,
                updatedAt = f[MarksBackup.H_UPDATED].toLongOrNull() ?: 0,
                locator = unesc(f[MarksBackup.LOCATOR]).ifEmpty { null }
            )
        )
        return true
    }

    private suspend fun mergeProgress(text: String): Int {
        val known = library.observeBooks(LibrarySort.RECENT).first().associateBy { it.id }
        var n = 0
        for (line in text.lines()) {
            val f = line.split('\t')
            val book = known[f.getOrNull(0)] ?: continue
            val page = f.getOrNull(1)?.toIntOrNull() ?: -1
            val openedThere = f.getOrNull(OPENED_AT)?.toLongOrNull() ?: 0L
            if (openedThere > (book.lastOpenedAtMillis ?: 0L) && page >= 0) {
                // Read more recently on the other device: its place wins, back as well as forward, EPUB places too.
                val locator = f.getOrNull(LOCATOR_AT)?.let(::unesc)?.ifBlank { null }
                val flow = f.getOrNull(FLOW_AT)?.let(::unesc)?.ifBlank { null }
                library.setSyncedPlace(book.id, page, locator, flow, openedThere)
                n++
            } else if (openedThere == 0L && page > (book.lastPage ?: -1)) {
                // A file from an older build carries no times: only move forward, as it used to.
                library.advanceTo(book.id, page)
                n++
            }
            if (f.getOrNull(FAVORITE_AT) == "1" && !book.favorite) library.setFavorite(book.id, true)
            if (f.getOrNull(FINISHED_AT) == "1" && book.finishedAtMillis == null) library.setFinished(book.id, true)
        }
        return n
    }

    /** The files directly in the folder: name to (document id, last modified). */
    private fun children(tree: Uri, id: String): Map<String, Pair<String, Long>> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val found = resolver.query(uri, columns, null, null, null) ?: throw IOException("The folder did not answer.")
        return found.use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(1), c.getString(0) to c.getLong(2)) }
        }
    }

    private fun read(tree: Uri, docId: String): String {
        val opened = resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, docId))
            ?: throw IOException("A file in the folder could not be opened.")
        return opened.use { String(it.readBytes()) }
    }

    private fun write(tree: Uri, root: String, name: String, docId: String?, text: String) {
        val target = docId?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it) }
            ?: DocumentsContract.createDocument(
                resolver,
                DocumentsContract.buildDocumentUriUsingTree(tree, root),
                "text/plain",
                name
            )
            ?: return
        resolver.openOutputStream(target, "wt")?.use { it.write(text.toByteArray()) }
    }

    private companion object {
        const val SETTINGS_FILE = "flowfolio-settings.txt"
        const val PROGRESS_FILE = "flowfolio-progress.txt"
        const val MARKS_FILE = "flowfolio-marks.txt"
        const val SHELVES_FILE = "flowfolio-shelves.txt"

        /** What this phone last wrote to the shelves file, under the folder it went to. */
        const val WRITTEN_SHELVES = "sync/shelves.txt"

        /** Every mark this phone has had, under the folder it syncs with ([MarksBackup.Memory]). */
        const val SEEN_MARKS = "sync/marks.txt"
        val FILES = setOf(SETTINGS_FILE, PROGRESS_FILE, MARKS_FILE, SHELVES_FILE)
        const val FAVORITE_AT = 2
        const val FINISHED_AT = 3
        const val LOCATOR_AT = 4
        const val FLOW_AT = 5
        const val OPENED_AT = 6
    }
}
