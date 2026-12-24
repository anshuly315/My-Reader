package com.flowfolio.feature.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.BookCover
import com.flowfolio.core.designsystem.CoverBadge
import com.flowfolio.core.designsystem.CoverSpot
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioMenu
import com.flowfolio.core.designsystem.FlowFolioMenuDivider
import com.flowfolio.core.designsystem.FlowFolioMenuHeader
import com.flowfolio.core.designsystem.FlowFolioMenuItem
import com.flowfolio.core.designsystem.FlowFolioPill
import com.flowfolio.core.designsystem.FlowFolioProgressBar
import com.flowfolio.core.designsystem.FlowFolioSheet
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalCoverFlights
import com.flowfolio.core.designsystem.SheetGroup
import com.flowfolio.core.designsystem.SheetRow
import com.flowfolio.core.designsystem.SheetTile
import com.flowfolio.core.designsystem.ShelfPlank
import com.flowfolio.core.designsystem.coverLanding
import com.flowfolio.core.designsystem.coverSpot
import com.flowfolio.core.designsystem.detailsCoverKey
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.designsystem.shelfCoverKey
import com.flowfolio.core.model.Availability
import com.flowfolio.core.model.BookFormat
import com.flowfolio.core.model.BookStorage
import com.flowfolio.core.model.LibrarySort
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.ReadingIntent
import kotlin.math.roundToInt

/**
 * The book's menu, from a long press or the Continue reading card's ⋯: a sheet headed by the book itself, the four
 * most used actions as tiles, then organising, its Notebook pages and editing, and removing it last, in red.
 */
@Composable
internal fun BookMenu(item: LibraryItem, origin: String, open: Boolean, actions: LibraryActions, onClose: () -> Unit) {
    if (!open) return
    val book = item.book
    fun run(action: () -> Unit): () -> Unit = {
        onClose()
        action()
    }
    FlowFolioSheet(onDismissRequest = onClose) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Column(Modifier.reveal(0)) { BookMenuHead(item) }
            Column(Modifier.reveal(1)) { BookMenuTiles(item, origin, actions, ::run) }
            Column(Modifier.reveal(2)) { BookMenuOrganise(item, actions, ::run) }
            Column(Modifier.reveal(3)) { BookMenuNotebook(item, actions, ::run) }
            Column(Modifier.reveal(4)) { BookMenuEdit(item, actions, ::run) }
            SheetGroup(Modifier.reveal(5)) {
                SheetRow(
                    stringResource(R.string.action_remove_from_library),
                    run { actions.onDelete(book) },
                    glyph = Glyph.Close,
                    destructive = true
                )
                SheetRow(
                    stringResource(R.string.action_delete_file),
                    run { actions.onDeleteFile(book) },
                    glyph = Glyph.Trash,
                    destructive = true
                )
            }
        }
    }
}

/** Which book the sheet is about: its cover, title, author and how far it has been read. */
@Composable
private fun BookMenuHead(item: LibraryItem) {
    val p = FlowFolio.palette
    val book = item.book
    val cover by rememberCover(book)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BookCover(book.face(cover), Modifier.width(MENU_COVER))
        Column(Modifier.weight(1f)) {
            Text(
                book.title,
                style = FlowFolioType.dialogTitle.copy(color = p.ink, lineHeight = 25.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            book.author?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = FlowFolioType.sub.copy(color = p.ink2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            if (book.started() && !book.finished) {
                FlowFolioProgressBar(book.progress, Modifier.padding(top = 9.dp))
            }
        }
    }
}

@Composable
private fun BookMenuTiles(item: LibraryItem, origin: String, actions: LibraryActions, run: (() -> Unit) -> () -> Unit) {
    val book = item.book
    TileRow {
        SheetTile(stringResource(R.string.action_open), Glyph.OpenBook, run { actions.onResume(item) }, cell())
        SheetTile(stringResource(R.string.action_details), Glyph.Page, run { actions.onOpen(item, origin) }, cell())
        actions.onFavorite?.let { fav ->
            SheetTile(
                stringResource(R.string.menu_favourite),
                if (book.favorite) Glyph.StarFilled else Glyph.Star,
                run { fav(book) },
                cell(),
                on = book.favorite
            )
        }
        actions.onFinished?.let { fin ->
            SheetTile(
                stringResource(R.string.menu_finished),
                Glyph.Check,
                run { fin(book) },
                cell(),
                on = book.finished
            )
        }
    }
}

@Composable
private fun BookMenuOrganise(item: LibraryItem, actions: LibraryActions, run: (() -> Unit) -> () -> Unit) {
    val book = item.book
    SheetGroup {
        actions.onWanted?.let { want ->
            val wanted = book.intent == ReadingIntent.WANT_TO_READ
            SheetRow(
                stringResource(R.string.intent_want_to_read),
                run { want(book) },
                glyph = Glyph.Bookmark,
                checked = wanted
            )
        }
        SheetRow(
            stringResource(R.string.action_add_to_shelf),
            run { actions.onAddToShelf(book) },
            glyph = Glyph.Shelves
        )
        actions.onSetBookGoal?.let {
            SheetRow(stringResource(R.string.action_set_read_goal), run { it(book) }, glyph = Glyph.ReadingGoal)
        }
        actions.selection?.let { sel ->
            SheetRow(stringResource(R.string.action_select), run { sel.startWith(book.id) }, glyph = Glyph.Select)
        }
    }
}

@Composable
private fun BookMenuNotebook(item: LibraryItem, actions: LibraryActions, run: (() -> Unit) -> () -> Unit) {
    val pages = listOf(
        Triple(R.string.menu_highlights, Glyph.Highlight, actions.onAnnotations),
        Triple(R.string.action_bookmarks, Glyph.Bookmark, actions.onBookmarks),
        Triple(R.string.menu_words, Glyph.Translate, actions.onDictionary)
    ).filter { it.third != null }
    if (pages.isEmpty()) return
    Text(
        stringResource(R.string.menu_notebook).uppercase(),
        style = FlowFolioType.eyebrow.copy(color = FlowFolio.palette.ink3),
        modifier = Modifier.padding(start = 6.dp, top = 16.dp, bottom = 8.dp)
    )
    TileRow {
        pages.forEach { (name, glyph, show) ->
            SheetTile(stringResource(name), glyph, run { show?.invoke(item.book) }, cell())
        }
    }
}

@Composable
private fun BookMenuEdit(item: LibraryItem, actions: LibraryActions, run: (() -> Unit) -> () -> Unit) {
    val book = item.book
    SheetGroup(title = stringResource(R.string.menu_edit)) {
        actions.onFlow?.takeIf { book.format == BookFormat.PDF }?.let { flow ->
            SheetRow(
                stringResource(if (book.flowMode == true) R.string.action_flow_off else R.string.action_flow_on),
                run { flow(book) },
                glyph = Glyph.DynamicFlow
            )
        }
        actions.onRename?.let {
            SheetRow(stringResource(R.string.action_rename), run { it(book) }, glyph = Glyph.Edit)
        }
        SheetRow(
            stringResource(R.string.action_find_cover),
            run { actions.onFindCover(book) },
            glyph = Glyph.Cover
        )
        if (book.storage is BookStorage.Linked) {
            SheetRow(stringResource(R.string.action_locate), run { actions.onLocate(book) }, glyph = Glyph.Folder)
        }
    }
}

/** Equal tiles side by side, all as tall as the tallest. */
@Composable
private fun TileRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

private fun RowScope.cell(): Modifier = Modifier.weight(1f).fillMaxHeight()

private val MENU_COVER = 58.dp

/** Sort and view: how the books are laid out, as tiles, then the orders; both remembered. */
@Composable
internal fun SortViewMenu(sort: LibrarySort, view: LibraryView, actions: LibraryActions, canSelect: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    FlowFolioIconButton(
        onClick = { open = true },
        tooltip = stringResource(R.string.library_sort_view),
        modifier = Modifier.testTag(LibraryTestTags.SORT)
    ) {
        FlowFolioGlyph(Glyph.Sort, null, size = 20.dp)
    }
    if (!open) return
    FlowFolioSheet(onDismissRequest = { open = false }, title = stringResource(R.string.library_sort_view)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Column(Modifier.reveal(0), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VIEWS.chunked(VIEWS_ACROSS).forEach { some ->
                    TileRow {
                        some.forEach { v ->
                            SheetTile(stringResource(v.label), v.glyph, {
                                open = false
                                actions.onView(v)
                            }, cell(), on = v == view)
                        }
                    }
                }
            }
            SheetGroup(Modifier.reveal(1), title = stringResource(R.string.library_sort_by)) {
                LibrarySort.entries.forEach { s ->
                    SheetRow(stringResource(s.label), {
                        open = false
                        actions.onSort(s)
                    }, checked = s == sort)
                }
            }
            // Select mode for the books shown (owner, 2026-12-12); the bar under the title then offers Select all.
            actions.selection?.takeIf { canSelect }?.let { sel ->
                SheetGroup {
                    SheetRow(stringResource(R.string.action_select), {
                        open = false
                        sel.start()
                    }, Modifier.testTag(LibraryTestTags.SELECT), glyph = Glyph.Select)
                }
            }
        }
    }
}

/** Adding books: files, a folder, a folder made straight into shelves, or free books. */
@Composable
internal fun ImportMenu(actions: LibraryActions) {
    var open by remember { mutableStateOf(false) }
    FlowFolioIconButton(
        onClick = { open = true },
        tooltip = stringResource(R.string.action_import),
        modifier = Modifier.testTag(LibraryTestTags.IMPORT)
    ) {
        FlowFolioGlyph(Glyph.Add, null, size = 20.dp)
    }
    if (!open) return
    FlowFolioSheet(onDismissRequest = { open = false }, title = stringResource(R.string.import_title)) {
        SheetGroup(Modifier.reveal(0)) {
            SheetRow(stringResource(R.string.import_files_menu), {
                open = false
                actions.onImport()
            }, glyph = Glyph.Page, detail = stringResource(R.string.import_files_detail))
            SheetRow(stringResource(R.string.import_folder_menu), {
                open = false
                actions.onImportFolder()
            }, glyph = Glyph.Folder, detail = stringResource(R.string.import_folder_detail))
            SheetRow(stringResource(R.string.import_make_shelves), {
                open = false
                actions.onImportFolderAsShelves()
            }, glyph = Glyph.Shelves, detail = stringResource(R.string.import_make_shelves_detail))
        }
        SheetGroup(Modifier.reveal(1)) {
            SheetRow(stringResource(R.string.discover_free_books), {
                open = false
                actions.onDiscover()
            }, glyph = Glyph.OpenBook, detail = stringResource(R.string.discover_free_books_detail))
        }
    }
}

internal val LibrarySort.label: Int
    get() = when (this) {
        LibrarySort.RECENT -> R.string.sort_recently_opened
        LibrarySort.TITLE -> R.string.sort_title
        LibrarySort.AUTHOR -> R.string.sort_author
        LibrarySort.DATE_ADDED -> R.string.sort_date_added
        LibrarySort.PROGRESS -> R.string.sort_progress
        LibrarySort.READ_TIME -> R.string.sort_read_time
        LibrarySort.TITLE_NO_ARTICLES -> R.string.sort_title_no_articles
        LibrarySort.FILE_SIZE -> R.string.sort_file_size
        LibrarySort.PAGE_COUNT -> R.string.sort_page_count
        LibrarySort.OLDEST_ADDED -> R.string.sort_oldest_added
    }

/** The views in the order the sheet offers them: from the most cover to the least. */
private val VIEWS = listOf(
    LibraryView.CARDS,
    LibraryView.GRID,
    LibraryView.COVERS,
    LibraryView.SHELF,
    LibraryView.LIST,
    LibraryView.CONDENSED
)
private const val VIEWS_ACROSS = 3

private val LibraryView.label: Int
    get() = when (this) {
        LibraryView.SHELF -> R.string.view_shelf
        LibraryView.GRID -> R.string.view_grid
        LibraryView.LIST -> R.string.view_list
        LibraryView.CONDENSED -> R.string.view_condensed
        LibraryView.COVERS -> R.string.view_covers
        LibraryView.CARDS -> R.string.view_cards
    }

private val LibraryView.glyph: Glyph
    get() = when (this) {
        LibraryView.SHELF -> Glyph.Shelves
        LibraryView.GRID -> Glyph.Library
        LibraryView.LIST -> Glyph.Contents
        LibraryView.CONDENSED -> Glyph.Justify
        LibraryView.COVERS -> Glyph.Cover
        LibraryView.CARDS -> Glyph.Cards
    }
