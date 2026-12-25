@file:Suppress("TooManyFunctions")

package com.flowfolio.feature.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.BookCover
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioProgressBar
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.ShelfPlank
import com.flowfolio.core.designsystem.WholeWords
import com.flowfolio.core.designsystem.bleed
import com.flowfolio.core.designsystem.conversionBar
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.designsystem.standsOnShelf
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.LibrarySort
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.shortTitle
import kotlin.math.roundToInt

/** Whether the library is laid out for the unfolded screen (six books a row) rather than the cover screen (three). */
@Composable
internal fun libraryWide(): Boolean = LocalWindowInfo.current.containerDpSize.width >= WIDE

/** Books a row: three on the cover screen, six unfolded (`.libgrid`). */
@Composable
internal fun booksPerRow(): Int = if (libraryWide()) WIDE_PER_ROW else NARROW_PER_ROW

/** The room between two books in a row of [perRow]. */
internal fun rowGap(perRow: Int): Dp = if (perRow > NARROW_PER_ROW) 18.dp else 14.dp

/** The page's side margin (`.scroll` padding): 22 dp folded, 30 dp unfolded. */
@Composable
internal fun libraryGutter(): Dp = if (libraryWide()) 30.dp else 22.dp

/**
 * A book in the library (`.bk`, ADR-0052): its cover at the one 2:3 size with its badges, its title under it, then a
 * thin progress bar, or "Finished" in the success colour, or "Not started". Tap opens its details, the cover flying
 * there; a long press opens the book's menu.
 */
@Composable
internal fun BookTile(
    item: LibraryItem,
    origin: String,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    /** The lines its title takes, whether or not it fills them, so a row of books ends level; 0 is no words at all. */
    lines: Int = 2,
    /** Whether it stands on a board ([OnBoard]), which its words then hang under. */
    onBoard: Boolean = false
) {
    val p = FlowFolio.palette
    val book = item.book
    StandingBook(item, origin, actions, modifier, coverLook = if (onBoard) Modifier.standsOnShelf() else Modifier) {
        if (onBoard) Spacer(Modifier.height(UNDER_BOARD))
        if (lines == 0) {
            if (book.started() && !book.finished) {
                FlowFolioProgressBar(book.progress.coerceAtLeast(MIN_SHOWN), Modifier.padding(top = 7.dp))
            }
            return@StandingBook
        }
        Text(
            shortTitle(book.title),
            style = FlowFolioType.tileTitle.copy(color = p.ink),
            autoSize = WholeWords(FlowFolioType.tileTitle.fontSize),
            minLines = lines,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp)
        )
        when {
            book.finished -> TileNote(stringResource(R.string.tile_finished), p.ok)
            book.started() -> FlowFolioProgressBar(book.progress.coerceAtLeast(MIN_SHOWN), Modifier.padding(top = 7.dp))
            else -> TileNote(stringResource(R.string.tile_not_started), p.ink3)
        }
    }
}

@Composable
private fun TileNote(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text,
        style = FlowFolioType.tileDetail.copy(color = color),
        maxLines = 1,
        modifier = Modifier.padding(top = 2.dp)
    )
}

/**
 * A shelf's head in the library (`.sec`): its name in Fraunces (in the shelf's own colour when it has one) and a
 * "N books ›" link to the whole shelf.
 */
@Composable
internal fun ShelfHeading(
    name: String,
    count: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color? = null,
    tag: String? = null
) {
    val p = FlowFolio.palette
    Row(
        modifier.fillMaxWidth().padding(top = 26.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name,
            style = FlowFolioType.sectionTitle.copy(color = color ?: p.ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            pluralStringResource(R.plurals.shelf_count_link, count, count),
            style = FlowFolioType.body.copy(fontSize = 13.sp, color = p.ink2),
            modifier = Modifier
                .heightIn(min = 40.dp)
                .padding(start = 12.dp)
                .combinedClickable(onClick = onOpen)
                .padding(vertical = 10.dp)
                .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        )
    }
}

/**
 * Books laid out as rows of tiles (`.libgrid`), [perRow] to a row; with [planks], each row stands on a board, and
 * their titles and progress lines hang under it ([OnBoard]). Lazy row by row.
 */
@Suppress("LongParameterList")
internal fun LazyListScope.bookRows(
    keyPrefix: String,
    items: List<LibraryItem>,
    perRow: Int,
    gutter: Dp,
    origin: String,
    actions: LibraryActions,
    planks: Boolean,
    revealFrom: Int = 0,
    cards: Boolean = false
) {
    val rows = items.chunked(perRow)
    itemsIndexed(rows, key = { i, _ -> "$keyPrefix-$i" }) { i, row ->
        val morph = LocalGridMorph.current
        val lines = titleLines(perRow, libraryWide())
        Column(
            Modifier
                .padding(horizontal = gutter)
                .onSizeChanged {
                    morph?.width = it.width.toFloat()
                    morph?.rowMeasured(it.height.toFloat())
                }
                .reveal(revealFrom + i)
        ) {
            OnBoard(planks, { room -> (room - rowGap(perRow) * (perRow - 1)) / perRow }) {
                Row(horizontalArrangement = Arrangement.spacedBy(if (cards) CARD_GAP else rowGap(perRow))) {
                    row.forEachIndexed { at, book ->
                        val place = Modifier.weight(1f).gridMorph(i * perRow + at)
                        if (cards) {
                            BookCard(book, origin, actions, place)
                        } else {
                            BookTile(book, origin, actions, place, lines, onBoard = planks)
                        }
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.padding(bottom = if (cards) CARD_GAP else 16.dp))
        }
    }
}

/**
 * Books on a loose board, where [on]: the board runs behind their feet, at the height a cover stands, and a little past
 * them on either side. [book] is how wide one is in the room there is.
 */
@Composable
private fun OnBoard(on: Boolean, book: (Dp) -> Dp, side: Dp = 0.dp, content: @Composable () -> Unit) {
    if (!on) return content()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stands = book(maxWidth - side * 2) / COVER_SHAPE - ON_BOARD
        ShelfPlank(Modifier.bleed(PAST_BOOKS).padding(start = side, end = side, top = stands))
        content()
    }
}

/** The lines a tile's title takes, [perRow] to a row: books too narrow for a word go without. */
internal fun titleLines(perRow: Int, wide: Boolean): Int = when {
    perRow > (if (wide) WIDE_PER_ROW + 2 else NARROW_PER_ROW + 2) -> 0
    perRow > NARROW_PER_ROW + 1 -> 1
    else -> 2
}

/** How many books of a size stand across the page in [view], where [usual] of size 1 do. */
@Composable
internal fun rowsFor(view: LibraryView, usual: Int): (Float) -> Int {
    val room = LocalWindowInfo.current.containerDpSize.width
    return { scale -> booksAcross(usual, scale).let { if (view == LibraryView.CARDS) cardsAcross(it, room) else it } }
}

/** How many cards fit across a page [width] wide where [perRow] books would: a card needs room for its words. */
internal fun cardsAcross(perRow: Int, width: Dp): Int =
    perRow.coerceAtMost((width / CARD_LEAST).toInt()).coerceAtLeast(1)

/**
 * One shelf in the library's Shelf view: all its books in a row that slides sideways along the board (owner,
 * 2026-11-10: "like before"), each tile as wide as a grid tile so [perRow] show at once. The board stays put.
 */
@Suppress("LongParameterList")
internal fun LazyListScope.shelfRow(
    key: String,
    items: List<LibraryItem>,
    perRow: Int,
    gutter: Dp,
    origin: String,
    actions: LibraryActions,
    revealFrom: Int
) {
    item(key = key) {
        BoxWithConstraints(Modifier.morphSlide().fillMaxWidth().padding(bottom = 10.dp).reveal(revealFrom)) {
            val gap = rowGap(perRow)
            val tile = (maxWidth - gutter * 2 - gap * (perRow - 1)) / perRow
            LocalGridMorph.current?.width = with(LocalDensity.current) { (maxWidth - gutter * 2).toPx() }
            OnBoard(true, { tile }, side = gutter) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = gutter),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier.testTag(LibraryTestTags.shelfRow(key))
                ) {
                    itemsIndexed(items, key = { _, item -> item.book.id }) { at, item ->
                        val slides = Modifier.animateItem(placementSpec = morphSpec())
                        BookTile(item, origin, actions, slides.width(tile).gridMorph(at), onBoard = true)
                    }
                }
            }
        }
    }
}

/** Books as a list: a card for each, or with [dense] a single line. */
@Suppress("LongParameterList")
internal fun LazyListScope.bookList(
    keyPrefix: String,
    items: List<LibraryItem>,
    gutter: Dp,
    actions: LibraryActions,
    dense: Boolean = false,
    /** Names the group a book belongs to; a heading is drawn where it changes (author, first letter). */
    groupOf: ((Book) -> String)? = null
) {
    items.forEachIndexed { i, item ->
        val group = groupOf?.invoke(item.book)
        if (group != null && (i == 0 || groupOf(items[i - 1].book) != group)) {
            item(key = "$keyPrefix-group-$i-$group") { GroupHeading(group, Modifier.padding(horizontal = gutter)) }
        }
        item(key = "$keyPrefix-${item.book.id}") {
            val place = Modifier.padding(horizontal = gutter)
            if (dense) {
                BookLine(item, actions, place.reveal(i))
            } else {
                BookListCard(item, actions, place.padding(bottom = CARD_GAP).reveal(i))
            }
        }
    }
}

/** How the list names its groups for this sort: authors under AUTHOR, first letters under TITLE, none otherwise. */
internal fun LibrarySort.groupNamer(): ((Book) -> String)? = when (this) {
    LibrarySort.AUTHOR -> { b -> b.author?.takeIf { it.isNotBlank() } ?: "Unknown author" }
    LibrarySort.TITLE -> { b -> b.title.trim().take(1).uppercase().ifEmpty { "#" } }
    else -> null
}

@Composable
private fun GroupHeading(text: String, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text,
        style = FlowFolioType.rowDetail.copy(color = FlowFolio.palette.ink2),
        modifier = modifier.padding(top = 14.dp, bottom = 4.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookLine(item: LibraryItem, actions: LibraryActions, modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val book = item.book
    val cover by rememberCover(book)
    var menu by remember { mutableStateOf(false) }
    val selection = actions.selection
    Row(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = book.title }
            .testTag(LibraryTestTags.book(book.id))
            .combinedClickable(
                onClick = { selection.tickOr(book.id) { actions.onOpen(item, LIST_ORIGIN) } },
                onLongClick = { selection.tickOr(book.id) { menu = true } }
            )
            .drawBehind {
                val h = 1.dp.toPx()
                drawRect(p.line, Offset(0f, size.height - h), Size(size.width, h))
            }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            BookCover(book.face(cover), Modifier.width(30.dp).conversionBar(book.id))
            BookMenu(item, LIST_ORIGIN, menu, actions) { menu = false }
        }
        Column(Modifier.weight(1f)) {
            Text(
                book.title,
                style = FlowFolioType.tileTitle.copy(color = p.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(
                    book.author?.takeIf { it.isNotBlank() },
                    book.format.name,
                    // An EPUB not opened yet has no pages to count.
                    book.pageCount.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.page_count, it, it) }
                ).joinToString(" · "),
                style = FlowFolioType.tileDetail.copy(color = p.ink3),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        ListRowEnd(book, selection)
    }
}

/** A list row's end: where the book stands, or in select mode its tick. */
@Composable
private fun ListRowEnd(book: Book, selection: com.flowfolio.core.designsystem.Selection?) {
    val p = FlowFolio.palette
    if (selection?.active == true) {
        com.flowfolio.core.designsystem.SelectionCheck(selection.isChosen(book.id))
        return
    }
    Text(
        when {
            book.finished -> stringResource(R.string.tile_finished)
            book.started() -> stringResource(R.string.hero_percent, (book.progress * 100).roundToInt())
            else -> stringResource(R.string.tile_new)
        },
        style = FlowFolioType.tileDetail.copy(color = if (book.finished) p.ok else p.ink3)
    )
}

internal const val LIST_ORIGIN = "list"
private val WIDE = 600.dp
private val CARD_LEAST = 148.dp
private const val WIDE_PER_ROW = 6
private const val NARROW_PER_ROW = 3
private const val MIN_SHOWN = 0.03f

/** How far a book's foot is over the board it stands on, and the board past the first and last of them. */
private val ON_BOARD = 3.dp
private val PAST_BOOKS = 10.dp

/** The room a tile leaves for the board between its cover and its words. */
private val UNDER_BOARD = 12.dp

/** The room between two cards, and between two rows of them. */
internal val CARD_GAP = 12.dp
