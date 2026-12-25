package com.flowfolio.feature.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.BookCover
import com.flowfolio.core.designsystem.CoverBadge
import com.flowfolio.core.designsystem.CoverSpot
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioProgressBar
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalCoverFlights
import com.flowfolio.core.designsystem.Selection
import com.flowfolio.core.designsystem.SelectionCheck
import com.flowfolio.core.designsystem.WholeWords
import com.flowfolio.core.designsystem.card
import com.flowfolio.core.designsystem.conversionBar
import com.flowfolio.core.designsystem.coverLanding
import com.flowfolio.core.designsystem.coverSpot
import com.flowfolio.core.designsystem.detailsCoverKey
import com.flowfolio.core.designsystem.shelfCoverKey
import com.flowfolio.core.model.Availability
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.shortTitle
import kotlin.math.roundToInt

/**
 * What every standing book does, however it is dressed: a tap opens its details with the cover flying there, a long
 * press opens its menu, and in select mode both tick it. [look] dresses the whole piece, [coverLook] places the cover
 * in it, and [words] stand under the cover.
 */
@Suppress("LongParameterList") // the piece, where it stands, and its three slots
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StandingBook(
    item: LibraryItem,
    origin: String,
    actions: LibraryActions,
    modifier: Modifier,
    look: Modifier = Modifier,
    coverLook: Modifier = Modifier,
    badges: Set<CoverBadge> = item.badges(),
    words: @Composable ColumnScope.() -> Unit
) {
    val book = item.book
    val cover by rememberCover(book)
    val flights = LocalCoverFlights.current
    val spot = remember { CoverSpot() }
    spot.face = book.face(cover)
    var menu by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val selection = actions.selection
    Column(
        modifier
            .semantics { contentDescription = book.title }
            .testTag(LibraryTestTags.book(book.id))
            .then(look)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = {
                    selection.tickOr(book.id) {
                        if (item.availability != Availability.MISSING) flights?.launch(spot, detailsCoverKey(book.id))
                        actions.onOpen(item, origin)
                    }
                },
                onLongClick = { selection.tickOr(book.id) { menu = true } }
            )
    ) {
        Box(coverLook) {
            BookCover(
                book.face(cover),
                Modifier
                    .fillMaxWidth()
                    .scale(if (pressed) PRESSED else 1f)
                    .coverSpot(spot)
                    .coverLanding(shelfCoverKey(book.id, origin), 0f)
                    .conversionBar(book.id),
                badges = badges
            )
            CoverStatus(item)
            selection?.let { SelectionMark(it, book.id) }
            BookMenu(item, origin, menu, actions) { menu = false }
        }
        words()
    }
}

/**
 * A book as a card: its cover, then its title over two lines, its author, where the reader stands, and a star to keep
 * it by. The words always take the same room, so cards in a row end level whatever their titles.
 */
@Composable
internal fun BookCard(item: LibraryItem, origin: String, actions: LibraryActions, modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val book = item.book
    StandingBook(
        item,
        origin,
        actions,
        modifier,
        look = Modifier.card(CARD_SHAPE).clip(CARD_SHAPE),
        coverLook = Modifier.padding(start = COVER_IN, end = COVER_IN + PAGES, top = COVER_IN),
        // The star has its own place in the card.
        badges = item.badges() - CoverBadge.FAVORITE
    ) {
        Column(Modifier.padding(start = TEXT_IN, end = TEXT_IN, top = 11.dp)) {
            Text(
                shortTitle(book.title),
                style = FlowFolioType.tileTitle.copy(color = p.ink),
                autoSize = WholeWords(FlowFolioType.tileTitle.fontSize),
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                book.author.orEmpty(),
                style = FlowFolioType.tileDetail.copy(color = p.ink2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().height(CARD_FOOT).padding(start = TEXT_IN),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Standing(book, Modifier.weight(1f))
            CardStar(item, actions)
        }
    }
}

/** Where the reader stands in [book]: a bar and a figure once begun, else the word for it. */
@Composable
private fun Standing(book: Book, modifier: Modifier) {
    val p = FlowFolio.palette
    if (book.started() && !book.finished) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            FlowFolioProgressBar(book.progress.coerceAtLeast(MIN_SHOWN), Modifier.weight(1f))
            Text(
                stringResource(R.string.hero_percent, (book.progress * PERCENT).roundToInt()),
                style = FlowFolioType.tileDetail.copy(color = p.ink2),
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    } else {
        Text(
            stringResource(if (book.finished) R.string.tile_finished else R.string.tile_new),
            style = FlowFolioType.tileDetail.copy(color = if (book.finished) p.ok else p.ink3),
            maxLines = 1,
            modifier = modifier
        )
    }
}

/** The star in a card's corner: filled for a favourite. It steps aside in select mode, where a tap means a tick. */
@Composable
private fun CardStar(item: LibraryItem, actions: LibraryActions) {
    val p = FlowFolio.palette
    val favorite = actions.onFavorite
    if (favorite == null || actions.selection?.active == true) {
        Spacer(Modifier.width(TEXT_IN))
        return
    }
    val name = stringResource(R.string.filter_favorites)
    val tint by animateColorAsState(if (item.isFavorite) p.accent else p.ink3, label = "star")
    Box(
        Modifier
            .size(CARD_FOOT)
            .clip(CircleShape)
            .toggleable(item.isFavorite, role = Role.Switch) { favorite(item.book) }
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        FlowFolioGlyph(
            if (item.isFavorite) Glyph.StarFilled else Glyph.Star,
            null,
            color = tint,
            size = 17.dp,
            glow = false
        )
    }
}

/**
 * A book as a card lying on its side, for the list and for a row with a single book in it: a small cover, the title,
 * the author, its kind and length, and how far the reader is.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookListCard(item: LibraryItem, actions: LibraryActions, modifier: Modifier = Modifier) {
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
            .card(LIST_SHAPE)
            .clip(LIST_SHAPE)
            .combinedClickable(
                onClick = { selection.tickOr(book.id) { actions.onOpen(item, LIST_ORIGIN) } },
                onLongClick = { selection.tickOr(book.id) { menu = true } }
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box {
            BookCover(book.face(cover), Modifier.width(LIST_COVER).conversionBar(book.id))
            BookMenu(item, LIST_ORIGIN, menu, actions) { menu = false }
        }
        Column(Modifier.weight(1f)) {
            Text(
                book.title,
                style = FlowFolioType.rowLabel.copy(lineHeight = FlowFolioType.body.lineHeight, color = p.ink),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            book.author?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = FlowFolioType.sub.copy(color = p.ink2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
            ListFacts(item, Modifier.padding(top = 7.dp))
            if (book.started() && !book.finished) {
                Standing(book, Modifier.padding(top = 9.dp).fillMaxWidth())
            }
        }
        if (selection?.active == true) SelectionCheck(selection.isChosen(book.id))
    }
}

/** The kind of file on a small tag, then its length, and "New" or "Finished" where there is no bar to say it. */
@Composable
private fun ListFacts(item: LibraryItem, modifier: Modifier) {
    val p = FlowFolio.palette
    val book = item.book
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            book.format.name,
            style = FlowFolioType.pill.copy(color = p.accent),
            modifier = Modifier
                .background(p.accentSoft, RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 1.dp)
        )
        val length = if (book.pageCount > 0) {
            pluralStringResource(R.plurals.page_count, book.pageCount, book.pageCount)
        } else {
            ""
        }
        val stands: Pair<Int, Color>? = when {
            item.availability == Availability.MISSING -> item.statusLabel()?.let { it to p.danger }
            book.finished -> R.string.tile_finished to p.ok
            book.started() -> null
            else -> R.string.tile_new to p.ink3
        }
        if (length.isNotEmpty()) Text(length, style = FlowFolioType.tileDetail.copy(color = p.ink2), maxLines = 1)
        stands?.let { (word, color) ->
            Text(stringResource(word), style = FlowFolioType.tileDetail.copy(color = color), maxLines = 1)
        }
        if (item.isFavorite) FlowFolioGlyph(Glyph.StarFilled, null, color = p.accent, size = 13.dp, glow = false)
    }
}

/** In select mode a tap or a press and hold ticks the book [id]; otherwise it does [otherwise]. */
internal inline fun Selection?.tickOr(id: String, otherwise: () -> Unit) {
    if (this?.active == true) toggle(id) else otherwise()
}

private val CARD_SHAPE = RoundedCornerShape(16.dp)
private val LIST_SHAPE = RoundedCornerShape(18.dp)
private val COVER_IN = 8.dp

/** The page block shows a sliver past the cover on its right; this keeps the book in the middle of its card. */
private val PAGES = 2.dp
private val TEXT_IN = 10.dp
private val CARD_FOOT = 38.dp
private val LIST_COVER = 64.dp
private const val PRESSED = 0.97f
private const val MIN_SHOWN = 0.03f
private const val PERCENT = 100
