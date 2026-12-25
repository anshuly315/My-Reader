package com.flowfolio.feature.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolioChip
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.Options

/** The lists the row of books can show, those that hold something. */
internal fun HomeState.books(): Map<HomeBooks, List<LibraryItem>> {
    val reading = library.continueReading?.book?.id
    return mapOf(
        HomeBooks.RECENT to library.recent.filter { it.book.id != reading },
        HomeBooks.WANTED to library.wanted.take(ROW_BOOKS),
        HomeBooks.ADDED to library.added.takeIf { it.size >= MIN_ROW }.orEmpty()
    ).filterValues { it.isNotEmpty() }
}

/** Whether [part] has anything to show yet. [goalAbove]: the goal is the ring in the book's own card. */
internal fun HomeState.has(part: HomePart, goalAbove: Boolean): Boolean = when (part) {
    HomePart.TODAY -> reading.history != null || !goalAbove
    HomePart.BOOKS -> books().isNotEmpty()
    HomePart.AUTHORS -> library.authors.size >= MIN_ROW
    HomePart.SHELVES -> library.shelves.isNotEmpty()
    HomePart.LINE -> line != null
    HomePart.MORE -> true
}

/** The parts under the book being read, in the reader's order; one with nothing to show takes no room. */
internal fun LazyListScope.homeParts(state: HomeState, frame: HomeFrame, doors: HomeDoors, wide: Boolean) {
    // Unfolded, the goal is the ring in the card above, unless there is no book to continue.
    val goalAbove = wide && state.library.continueReading != null
    frame.layout.shown.filter { state.has(it, goalAbove) }.forEachIndexed { i, part ->
        item(key = part.name) {
            val place = Modifier.animateItem().reveal(FIRST_PART + i)
            when (part) {
                HomePart.TODAY -> TodayCard(
                    state.reading.history,
                    state.goal.takeUnless { goalAbove },
                    doors.links.onStats,
                    doors.actions.onReadingGoal,
                    place.padding(horizontal = frame.gutter)
                )

                HomePart.BOOKS -> BooksPart(state.books(), frame, doors, place)

                HomePart.AUTHORS -> AuthorsPart(state, frame, doors, place)

                HomePart.SHELVES -> HomeSection(part, frame, place) {
                    ShelfCards(state.library.shelves, frame.gutter, doors.links.onShelf)
                }

                HomePart.LINE -> HomeSection(part, frame, place) {
                    state.line?.let {
                        KeptLineContent(it, doors.links.onAnnotations, Modifier.padding(horizontal = frame.gutter))
                    }
                }

                HomePart.MORE -> MorePart(
                    state.reading.cardsDue,
                    doors.links,
                    place.padding(horizontal = frame.gutter)
                )
            }
        }
    }
}

/** One row of books, and chips for which: read recently, wanted, or new. */
@Composable
private fun BooksPart(
    lists: Map<HomeBooks, List<LibraryItem>>,
    frame: HomeFrame,
    doors: HomeDoors,
    modifier: Modifier
) {
    val chosen = frame.layout.books.takeIf { it in lists } ?: lists.keys.first()
    val all = HomeAction(stringResource(R.string.home_all)) { doors.links.onLibrary(chosen.all) }
    HomeSection(HomePart.BOOKS, frame, modifier, all) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (lists.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = frame.gutter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    lists.keys.forEach { kind ->
                        FlowFolioChip(stringResource(kind.label), kind == chosen, {
                            frame.choose(Options.HOME_BOOKS to kind.name)
                        })
                    }
                }
            }
            AnimatedContent(
                chosen,
                transitionSpec = { fadeIn(tween(Motion.MEDIUM_MS)) togetherWith fadeOut(tween(Motion.FAST_MS)) },
                label = "homeBooks"
            ) { kind -> BookRow(lists[kind].orEmpty(), kind.name.lowercase(), frame.gutter, doors.actions) }
        }
    }
}

@Composable
private fun BookRow(books: List<LibraryItem>, origin: String, gutter: Dp, actions: LibraryActions) {
    val only = books.singleOrNull()
    if (only != null) {
        // One book in a row of upright cards leaves most of the page bare; on its side it fills the line.
        BookListCard(only, actions, Modifier.padding(horizontal = gutter))
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = gutter),
            horizontalArrangement = Arrangement.spacedBy(CARD_GAP)
        ) {
            items(books, key = { it.book.id }) {
                BookCard(it, origin, actions, Modifier.animateItem().width(ROW_BOOK_WIDTH))
            }
        }
    }
}

/** The authors; while the internet may not be asked for their portraits, the heading offers to. */
@Composable
private fun AuthorsPart(state: HomeState, frame: HomeFrame, doors: HomeDoors, modifier: Modifier) {
    var asking by remember { mutableStateOf(false) }
    val offer = HomeAction(stringResource(R.string.home_portraits)) { asking = true }
    HomeSection(HomePart.AUTHORS, frame, modifier, offer.takeUnless { state.portraits.allowed }) {
        AuthorRow(state.library.authors, state.portraits.files, frame.gutter, doors.links.onAuthor)
    }
    if (asking) {
        AskDialog(
            title = stringResource(R.string.home_portraits_title),
            body = stringResource(R.string.home_portraits_body),
            glyph = Glyph.Picture,
            confirm = stringResource(R.string.home_portraits_yes),
            onConfirm = {
                asking = false
                doors.changes.onPortraits()
            },
            onDismiss = { asking = false }
        )
    }
}

/** The words due for review beside the free books; without words to review, the free books alone. */
@Composable
private fun MorePart(cardsDue: Int, links: HomeLinks, modifier: Modifier) {
    val free = Modifier.testTag(LibraryTestTags.HOME_FREE)
    if (cardsDue == 0) {
        FreeBooksCard(links.onDiscover, modifier.then(free))
        return
    }
    Row(modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
        LinkTile(
            Glyph.Cards,
            stringResource(R.string.flashcards_title),
            pluralStringResource(R.plurals.flashcards_due, cardsDue, cardsDue),
            links.onFlashcards
        )
        LinkTile(
            Glyph.Compass,
            stringResource(R.string.discover_free_books),
            stringResource(R.string.home_free_detail),
            links.onDiscover,
            free
        )
    }
}

/** A row with fewer books or authors than this says too little to be worth its room. */
private const val MIN_ROW = 3
private const val ROW_BOOKS = 12

/** After the header and the book being read, in the page's entrance. */
private const val FIRST_PART = 2
private val ROW_BOOK_WIDTH = 124.dp
