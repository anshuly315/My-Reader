package com.flowfolio.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.flowfolio.core.designsystem.BookcaseFoot
import com.flowfolio.core.designsystem.BookcaseTop
import com.flowfolio.core.designsystem.LocalCoverRadius
import com.flowfolio.core.designsystem.SHELF_BOARD
import com.flowfolio.core.designsystem.SHELF_FOOT
import com.flowfolio.core.designsystem.ShelfTicket
import com.flowfolio.core.designsystem.rememberShelfLook
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.designsystem.shelfBay
import com.flowfolio.core.designsystem.standsOnShelf
import com.flowfolio.core.model.shortTitle

/**
 * The library as a bookcase, from one side of the page to the other: [perRow] books to a shelf, each over a paper
 * ticket with its title. With [spines] they stand on their side instead, as many as fit. A library too small to fill
 * the case shows the shelves still to be filled. [label] is on the card at its foot.
 */
@Suppress("LongParameterList")
internal fun LazyListScope.bookcase(
    items: List<LibraryItem>,
    perRow: Int,
    actions: LibraryActions,
    revealFrom: Int,
    @StringRes label: Int,
    spines: SpineShelves? = null
) {
    item(key = "case-top") { BookcaseTop(rememberShelfLook()) }
    if (spines != null) spineShelves(spines, actions, revealFrom) else coverShelves(items, perRow, actions, revealFrom)
    item(key = "case-foot") { BookcaseFoot(rememberShelfLook(), stringResource(label)) }
}

private fun LazyListScope.spineShelves(spines: SpineShelves, actions: LibraryActions, revealFrom: Int) {
    itemsIndexed(spines.rows, key = { i, _ -> "$SPINE_ROW$i" }) { i, row ->
        SpineBay(i, spines.tall, Modifier.reveal(revealFrom + i)) {
            row.forEach { spine -> key(spine.item.book.id) { ShelvedBook(spine, actions, spines.morph) } }
        }
    }
    items(emptyShelves(spines.rows.size), key = {
        "case-empty-$it"
    }) { SpineBay(spines.rows.size + it, spines.tall) {} }
}

/** One shelf of books on their side, [tall] enough for any of them. */
@Composable
private fun SpineBay(bay: Int, tall: Dp, books: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val look = rememberShelfLook()
    CompositionLocalProvider(LocalCoverRadius provides BOOK_CORNER) {
        Row(
            Modifier
                .fillMaxWidth()
                .shelfBay(look, bay)
                .padding(start = look.side, end = look.side, top = look.above, bottom = SHELF_FOOT)
                .height(tall)
                .then(books),
            horizontalArrangement = Arrangement.spacedBy(BETWEEN),
            verticalAlignment = Alignment.Bottom,
            content = content
        )
    }
}

private fun LazyListScope.coverShelves(
    items: List<LibraryItem>,
    perRow: Int,
    actions: LibraryActions,
    revealFrom: Int
) {
    val rows = items.chunked(perRow)
    itemsIndexed(rows, key = { i, _ -> "$GRID_KEY-$i" }) { i, row ->
        Bay(i, perRow, Modifier.reveal(revealFrom + i), tickets = { at -> Ticket(row.getOrNull(at), perRow) }) { at ->
            row.getOrNull(at)?.let { item ->
                StandingBook(
                    item,
                    GRID_ORIGIN,
                    actions,
                    Modifier.weight(1f).gridMorph(i * perRow + at),
                    coverLook = Modifier.standsOnShelf()
                ) {}
            } ?: NoBook()
        }
    }
    items(emptyShelves(rows.size), key = { "case-empty-$it" }) { Bay(rows.size + it, perRow) { NoBook() } }
}

/** How many shelves to leave empty under [filled] ones, so that the case is as tall as a phone's page. */
internal fun emptyShelves(filled: Int): Int = (SHELVES - filled).coerceAtLeast(0)

/** One shelf: [book] for each of its [perRow] places, and [tickets] on the board under them. */
@Composable
private fun Bay(
    bay: Int,
    perRow: Int,
    books: Modifier = Modifier,
    tickets: (@Composable RowScope.(Int) -> Unit)? = null,
    book: @Composable RowScope.(Int) -> Unit
) {
    val morph = LocalGridMorph.current
    val gap = Arrangement.spacedBy(rowGap(perRow))
    val look = rememberShelfLook()
    Box(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { morph?.rowMeasured(it.height.toFloat()) }
            .shelfBay(look, bay)
            .padding(horizontal = look.side)
    ) {
        // Books on a shelf are cut square, whatever the covers' corners are elsewhere.
        CompositionLocalProvider(LocalCoverRadius provides BOOK_CORNER) {
            Row(
                Modifier
                    .padding(top = look.above, bottom = SHELF_FOOT)
                    .fillMaxWidth()
                    .onSizeChanged { morph?.width = it.width.toFloat() }
                    .then(books),
                horizontalArrangement = gap
            ) { repeat(perRow) { book(it) } }
        }
        if (tickets != null) {
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(SHELF_BOARD).then(books),
                horizontalArrangement = gap,
                verticalAlignment = Alignment.CenterVertically
            ) { repeat(perRow) { tickets(it) } }
        }
    }
}

/** A place on a shelf with no book in it, as tall as one. */
@Composable
private fun RowScope.NoBook() = Spacer(Modifier.weight(1f).aspectRatio(COVER_SHAPE))

/** The ticket under [item]; none where the books are too narrow for a word to fit. */
@Composable
private fun RowScope.Ticket(item: LibraryItem?, perRow: Int) {
    val book = item?.book
    if (book == null || perRow > TICKETS_UP_TO) {
        Spacer(Modifier.weight(1f))
    } else {
        ShelfTicket(shortTitle(book.title), book.progress, book.finished, Modifier.weight(1f))
    }
}

private const val SHELVES = 3
internal const val COVER_SHAPE = 2f / 3f
private const val BOOK_CORNER = 3
private const val TICKETS_UP_TO = 4
