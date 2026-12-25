package com.flowfolio.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.data.AuthorNames
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.color
import com.flowfolio.core.designsystem.pressFeel
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.Shelf
import com.flowfolio.core.model.ShelfColor

/**
 * The authors with the most books in the library, most first and then by name; at most [max]. Names are matched
 * whatever their capitals or spaces, and kept as first written.
 */
internal fun topAuthors(books: List<Book>, max: Int): List<AuthorCount> =
    books.mapNotNull { book -> book.author?.trim()?.takeIf(String::isNotEmpty)?.let { it to book.title } }
        .groupBy { (name, _) -> name.lowercase().replace(Regex("\\s+"), " ") }
        .map { (_, own) -> AuthorCount(own.first().first, own.size, own.map { it.second }.take(TITLES_KEPT)) }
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

/** The reader's authors as a row of round portraits, or initials for want of one; a tap shows that author's books. */
@Composable
internal fun AuthorRow(authors: List<AuthorCount>, faces: Map<String, String>, gutter: Dp, onAuthor: (String) -> Unit) {
    val p = FlowFolio.palette
    LazyRow(
        contentPadding = PaddingValues(horizontal = gutter),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(authors, key = { it.name }) { author ->
            val name = AuthorNames.shown(author.name)
            Column(
                Modifier
                    .width(AUTHOR_WIDTH)
                    .pressFeel()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button, onClickLabel = name) { onAuthor(author.name) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AuthorFace(name, faces[author.name])
                Text(
                    name,
                    style = FlowFolioType.tileTitle.copy(fontWeight = FontWeight.Medium, color = p.ink),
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

/** An author's portrait in a round frame, fading in over the initials that stand there until it is found. */
@Composable
private fun AuthorFace(name: String, path: String?) {
    val p = FlowFolio.palette
    val tint = BADGE_TINTS[(name.lowercase().hashCode() and Int.MAX_VALUE) % BADGE_TINTS.size].color
    val face by rememberPicture(path)
    val seen by animateFloatAsState(if (face == null) 0f else 1f, tween(Motion.SLOW_MS), label = "face")
    Box(
        Modifier.size(AUTHOR_BADGE).clip(CircleShape).background(tint.copy(alpha = BADGE_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        Text(authorInitials(name), style = FlowFolioType.sectionTitle.copy(color = p.ink))
        face?.let {
            Image(
                it.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                // Portraits are taller than wide, with the face in their upper half.
                alignment = BiasAlignment(0f, FACE_HIGH),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = seen }
                    .border(1.dp, p.ink.copy(alpha = FRAME), CircleShape)
            )
        }
    }
}

/** The reader's shelves as a row of coloured cards, each with its name and how many books it holds. */
@Composable
internal fun ShelfCards(shelves: List<Shelf>, gutter: Dp, onShelf: (Long) -> Unit) {
    val p = FlowFolio.palette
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

private val BADGE_TINTS = ShelfColor.entries
private const val BADGE_ALPHA = 0.28f

/** How much of a shelf's colour is in the paper of its card. */
internal const val CARD_ALPHA = 0.22f
private val AUTHOR_WIDTH = 86.dp
private val AUTHOR_BADGE = 68.dp
private const val FACE_HIGH = -0.7f
private const val FRAME = 0.12f
private val SHELF_CARD_WIDTH = 148.dp
private val SHELF_CARD_HEIGHT = 84.dp

/** How many of an author's titles are kept to tell them from a namesake. */
private const val TITLES_KEPT = 3
