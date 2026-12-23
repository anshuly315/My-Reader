package com.flowfolio.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.color
import com.flowfolio.core.designsystem.pressFeel
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.Shelf
import com.flowfolio.core.model.ShelfColor

/**
 * The authors with the most books in the library, most first and then by name; at most [max]. Names are matched
 * whatever their capitals or spaces, and shown as first written.
 */
internal fun topAuthors(books: List<Book>, max: Int): List<AuthorCount> =
    books.mapNotNull { it.author?.trim()?.takeIf(String::isNotEmpty) }
        .groupBy { it.lowercase().replace(Regex("\\s+"), " ") }
        .map { (_, names) -> AuthorCount(names.first(), names.size) }
        .sortedWith(compareByDescending<AuthorCount> { it.books }.thenBy { it.name.lowercase() })
        .take(max)

/** Two letters to stand for [name]: the first of its first and last words, or its first two letters. */
internal fun authorInitials(name: String): String {
    val words = name.split(Regex("[\\s,.]+")).filter { it.firstOrNull()?.isLetter() == true }
    val letters = when {
        words.size >= 2 -> "${words.first().first()}${words.last().first()}"
        words.size == 1 -> words.first().take(2)
        else -> name.trim().take(1)
    }
    return letters.uppercase()
}

/** The heading of a row on Home. */
@Composable
private fun RowHeading(title: String, gutter: Dp) {
    Text(
        title,
        style = FlowFolioType.sectionTitle.merge(FlowFolio.title),
        modifier = Modifier.fillMaxWidth().padding(horizontal = gutter).padding(top = 6.dp, bottom = 12.dp)
    )
}

/** The reader's authors as a row of round badges with their initials; a tap shows that author's books. */
@Composable
internal fun AuthorRow(
    title: String,
    authors: List<AuthorCount>,
    gutter: Dp,
    onAuthor: (String) -> Unit,
    modifier: Modifier
) {
    val p = FlowFolio.palette
    Column(modifier.fillMaxWidth()) {
        RowHeading(title, gutter)
        LazyRow(
            contentPadding = PaddingValues(horizontal = gutter),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(authors, key = { it.name }) { author ->
                val tint = BADGE_TINTS[(author.name.lowercase().hashCode() and Int.MAX_VALUE) % BADGE_TINTS.size].color
                Column(
                    Modifier
                        .width(AUTHOR_WIDTH)
                        .pressFeel()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(role = Role.Button, onClickLabel = author.name) { onAuthor(author.name) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(AUTHOR_BADGE).clip(CircleShape).background(tint.copy(alpha = BADGE_ALPHA)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(authorInitials(author.name), style = FlowFolioType.sectionTitle.copy(color = p.ink))
                    }
                    Text(
                        author.name,
                        style = FlowFolioType.body.copy(fontSize = 12.5.sp, color = p.ink),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        pluralStringResource(R.plurals.home_author_books, author.books, author.books),
                        style = FlowFolioType.rowDetail.copy(color = p.ink3),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** The reader's shelves as a row of coloured cards, each with its name and how many books it holds. */
@Composable
internal fun ShelfCards(title: String, shelves: List<Shelf>, gutter: Dp, onShelf: (Long) -> Unit, modifier: Modifier) {
    val p = FlowFolio.palette
    Column(modifier.fillMaxWidth()) {
        RowHeading(title, gutter)
        LazyRow(
            contentPadding = PaddingValues(horizontal = gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(shelves, key = { it.id }) { shelf ->
                val tint: Color = (shelf.color ?: BADGE_TINTS[(shelf.id % BADGE_TINTS.size).toInt()]).color
                Column(
                    Modifier
                        .width(SHELF_CARD_WIDTH)
                        .height(SHELF_CARD_HEIGHT)
                        .pressFeel()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tint.copy(alpha = CARD_ALPHA))
                        .clickable(role = Role.Button) { onShelf(shelf.id) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        shelf.name,
                        style = FlowFolioType.sectionTitle.copy(fontSize = 17.sp, color = p.ink),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        pluralStringResource(R.plurals.home_author_books, shelf.bookIds.size, shelf.bookIds.size),
                        style = FlowFolioType.rowDetail.copy(color = p.ink2)
                    )
                }
            }
        }
    }
}

private val BADGE_TINTS = ShelfColor.entries
private const val BADGE_ALPHA = 0.28f
private const val CARD_ALPHA = 0.22f
private val AUTHOR_WIDTH = 84.dp
private val AUTHOR_BADGE = 64.dp
private val SHELF_CARD_WIDTH = 148.dp
private val SHELF_CARD_HEIGHT = 92.dp

/** What the reader owns, under what they are reading: the newest books, their authors, their shelves. */
internal fun LazyListScope.homeShelves(state: LibraryUiState, links: HomeLinks, actions: LibraryActions, gutter: Dp) {
    if (state.added.size >= MIN_ROW) {
        item(key = "added") {
            BookRow(
                stringResource(R.string.home_added),
                state.added,
                "added",
                gutter,
                actions,
                onAll = { links.onLibrary(LibraryFilter.ALL) },
                modifier = Modifier.reveal(REVEAL_OWNED)
            )
        }
    }
    if (state.authors.size >= MIN_ROW) {
        item(key = "authors") {
            val title = stringResource(R.string.home_authors)
            AuthorRow(title, state.authors, gutter, links.onAuthor, Modifier.reveal(REVEAL_OWNED + 1))
        }
    }
    if (state.shelves.isNotEmpty()) {
        item(key = "shelves") {
            val title = stringResource(R.string.home_shelves)
            ShelfCards(title, state.shelves, gutter, links.onShelf, Modifier.reveal(REVEAL_OWNED + 2))
        }
    }
}

/** A row with fewer books or authors than this says too little to be worth its room. */
private const val MIN_ROW = 3
private const val REVEAL_OWNED = 6
