package com.flowfolio.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlatCover
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioSheet
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.SheetGroup
import com.flowfolio.core.designsystem.SheetRow
import com.flowfolio.core.designsystem.color
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.Shelf
import com.flowfolio.core.model.ShelfColor

/**
 * Which shelves something stands on: every shelf in its colour, with a tick for the [chosen] ones, and "New shelf"
 * under them. Nothing changes until [onDone].
 */
@Composable
internal fun ShelfPickerSheet(
    title: String,
    shelves: List<Shelf>,
    chosen: Set<Long>,
    onChosen: (Set<Long>) -> Unit,
    onNewShelf: () -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
    head: @Composable () -> Unit = {}
) {
    val p = FlowFolio.palette
    FlowFolioSheet(onDismissRequest = onDismiss, title = title) {
        head()
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            if (shelves.isEmpty()) {
                Text(stringResource(R.string.shelf_picker_empty), style = FlowFolioType.body.copy(color = p.ink2))
            }
            SheetGroup {
                shelves.forEach { shelf ->
                    ShelfTickRow(shelf, shelf.id in chosen) { on ->
                        onChosen(if (on) chosen + shelf.id else chosen - shelf.id)
                    }
                }
                SheetRow(
                    stringResource(R.string.shelf_new),
                    onNewShelf,
                    Modifier.testTag(LibraryTestTags.NEW_SHELF),
                    glyph = Glyph.Add
                )
            }
        }
        FlowFolioButton(
            stringResource(R.string.action_done),
            onDone,
            Modifier.fillMaxWidth().padding(top = 16.dp).testTag(LibraryTestTags.SHELVES_DONE)
        )
    }
}

/** A shelf by its colour, its name and how many books it holds, with a tick when the book stands on it. */
@Composable
private fun ShelfTickRow(shelf: Shelf, on: Boolean, onToggle: (Boolean) -> Unit) {
    val p = FlowFolio.palette
    val tint = shelf.color.color
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .toggleable(on, role = Role.Checkbox, onValueChange = onToggle)
            .heightIn(min = 54.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(34.dp).background(tint.copy(alpha = TILE_ALPHA), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            FlowFolioGlyph(Glyph.Shelves, null, color = tint, size = 19.dp, glow = false)
        }
        Column(Modifier.weight(1f)) {
            Text(
                shelf.name,
                style = FlowFolioType.rowLabel.copy(color = p.ink),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val books = shelf.bookIds.size
            Text(
                if (books == 0) {
                    stringResource(R.string.shelf_empty)
                } else {
                    pluralStringResource(R.plurals.book_count, books, books)
                },
                style = FlowFolioType.rowDetail.copy(color = p.ink2)
            )
        }
        TickMark(on)
    }
}

/** A round tick, filled with the accent when [on]; the row it ends says what it stands for. */
@Composable
internal fun TickMark(on: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val p = FlowFolio.palette
    Box(
        modifier
            .size(24.dp)
            .alpha(if (enabled) 1f else OFF_ALPHA)
            .then(
                if (on) Modifier.background(p.accent, CircleShape) else Modifier.border(1.5.dp, p.ink3, CircleShape)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (on) FlowFolioGlyph(Glyph.Check, null, color = p.accentInk, size = 15.dp, glow = false)
    }
}

/** The book a sheet is about, small: its cover, title and author. */
@Composable
private fun BookLine(book: Book) {
    val p = FlowFolio.palette
    val cover by rememberCover(book)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PickCover(book, cover)
        Column(Modifier.weight(1f)) {
            Text(
                book.title,
                style = FlowFolioType.rowLabel.copy(color = p.ink),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            book.author?.let {
                Text(
                    it,
                    style = FlowFolioType.rowDetail.copy(color = p.ink2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A cover at the size of a row in a sheet. */
@Composable
internal fun PickCover(book: Book, cover: CoverArt?) = Box(
    Modifier
        .size(PICK_COVER_WIDTH, PICK_COVER_HEIGHT)
        .clip(RoundedCornerShape(3.dp))
        .background(FlowFolio.palette.surface2)
) {
    FlatCover(book.face(cover), Modifier.size(PICK_COVER_WIDTH, PICK_COVER_HEIGHT))
}

/** Naming a new shelf, with its colour, from either picker. */
@Composable
private fun NewShelf(onMake: (String, ShelfColor?) -> Unit, onDismiss: () -> Unit) = ShelfNameColourDialog(
    title = stringResource(R.string.shelf_new),
    confirm = stringResource(R.string.action_create),
    initialName = "",
    initialColour = ShelfColor.entries.first(),
    onConfirm = onMake,
    onDismiss = onDismiss
)

/**
 * The shelves of [book]: the ones it is on are ticked, and Done sets them to the ticks. "New shelf" names one and puts
 * the book on it. Calls [onDone] when either closes.
 */
@Composable
internal fun ShelveBookFlow(book: Book, shelves: List<Shelf>, viewModel: ShelvesViewModel, onDone: () -> Unit) {
    var naming by rememberSaveable(book.id) { mutableStateOf(false) }
    var chosen by rememberSaveable(book.id) {
        mutableStateOf(shelves.filter { book.id in it.bookIds }.map { it.id }.toLongArray())
    }
    if (naming) {
        NewShelf(onMake = { name, colour ->
            viewModel.create(name, book.id, colour)
            onDone()
        }, onDismiss = onDone)
    } else {
        ShelfPickerSheet(
            title = stringResource(R.string.shelf_picker_title),
            shelves = shelves,
            chosen = chosen.toSet(),
            onChosen = { chosen = it.toLongArray() },
            onNewShelf = { naming = true },
            onDone = {
                viewModel.setShelves(book.id, chosen.toSet())
                onDone()
            },
            onDismiss = onDone
        ) { BookLine(book) }
    }
}

/**
 * "Add to shelf" for the books chosen in select mode (owner, 2026-10-26): tick shelves to put them all on; nothing is
 * taken off any shelf. "New shelf" names one and puts them on it. Calls [onDone] when either closes.
 */
@Composable
internal fun ShelveBooksFlow(
    bookIds: List<String>,
    shelves: List<Shelf>,
    viewModel: ShelvesViewModel,
    onDone: () -> Unit
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf(longArrayOf()) }
    if (naming) {
        NewShelf(onMake = { name, colour ->
            viewModel.createWith(name, colour, bookIds)
            onDone()
        }, onDismiss = onDone)
    } else {
        ShelfPickerSheet(
            title = pluralStringResource(R.plurals.shelve_books_title, bookIds.size, bookIds.size),
            shelves = shelves,
            chosen = chosen.toSet(),
            onChosen = { chosen = it.toLongArray() },
            onNewShelf = { naming = true },
            onDone = {
                viewModel.addToShelves(bookIds, chosen.toSet())
                onDone()
            },
            onDismiss = onDone
        )
    }
}

private const val TILE_ALPHA = 0.16f
private const val OFF_ALPHA = 0.45f
private val PICK_COVER_WIDTH = 32.dp
private val PICK_COVER_HEIGHT = 48.dp
