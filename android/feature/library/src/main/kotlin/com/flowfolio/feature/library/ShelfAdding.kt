package com.flowfolio.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlatCover
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioAlertDialog
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioSheet
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Scene
import com.flowfolio.core.designsystem.SceneArt
import com.flowfolio.core.designsystem.rememberSearchKeyboard
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.Shelf

/** One entry of a press-and-hold menu; [warn] entries (removing) are in the warning colour. */
@Composable
internal fun HoldEntry(label: Int, warn: Boolean = false, glyph: Glyph? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label), style = if (warn) FlowFolio.subItem else FlowFolio.title) },
        // A glyph where one says the action plainer than the words do (owner, M5 round: the bin on Remove).
        leadingIcon = glyph?.let {
            {
                FlowFolioGlyph(
                    it,
                    contentDescription = null,
                    color = if (warn) FlowFolio.palette.danger else FlowFolio.palette.ink2,
                    size = 18.dp,
                    glow = false
                )
            }
        },
        onClick = onClick
    )
}

/**
 * "Add books" to [shelf] (owner, 2026-10-26): every book in the library, searchable, each with a tick; the books
 * already on the shelf are ticked and stay. The button puts the newly ticked ones on the shelf, first.
 */
@Composable
internal fun AddBooksSheet(shelf: Shelf, books: List<Book>, onConfirm: (List<String>) -> Unit, onDismiss: () -> Unit) {
    val p = FlowFolio.palette
    var chosen by rememberSaveable(shelf.id) { mutableStateOf(emptyList<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = books.filter { it.matches(query) }
    val searchable = books.size > SEARCH_FROM
    FlowFolioSheet(onDismissRequest = onDismiss, title = stringResource(R.string.add_books_title, shelf.name)) {
        if (searchable) BookSearch(query) { query = it }
        if (shown.isEmpty()) {
            Text(
                stringResource(if (books.isEmpty()) R.string.shelf_no_books else R.string.library_no_match),
                style = FlowFolioType.body.copy(color = p.ink2),
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        LazyColumn(
            Modifier
                .weight(1f, fill = false)
                // One height while a search narrows the list, so the sheet does not jump under the fingers.
                .then(if (searchable) Modifier.height(LIST_HEIGHT) else Modifier)
                .testTag(LibraryTestTags.ADD_BOOKS_LIST)
        ) {
            items(shown, key = { it.id }) { book ->
                val already = book.id in shelf.bookIds
                PickRow(book, ticked = already || book.id in chosen, enabled = !already) { on ->
                    chosen = if (on) chosen + book.id else chosen - book.id
                }
            }
        }
        FlowFolioButton(
            if (chosen.isEmpty()) {
                stringResource(R.string.action_done)
            } else {
                pluralStringResource(R.plurals.add_books_confirm, chosen.size, chosen.size)
            },
            { onConfirm(chosen) },
            Modifier.fillMaxWidth().padding(top = 14.dp).testTag(LibraryTestTags.ADD_BOOKS_DONE)
        )
    }
}

/** A shelf with nothing on it: a picture, what it is waiting for, and the button that fills it. */
@Composable
internal fun EmptyShelf(hasBooks: Boolean, onAddBooks: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    SceneArt(Scene.EMPTY_LIBRARY)
    Text(
        stringResource(if (hasBooks) R.string.shelf_empty_body else R.string.shelf_no_books),
        style = FlowFolioType.prose.copy(color = FlowFolio.palette.ink2),
        textAlign = TextAlign.Center
    )
    if (hasBooks) {
        FlowFolioButton(
            stringResource(R.string.action_add_books),
            onAddBooks,
            Modifier.padding(top = 18.dp).testTag(LibraryTestTags.EMPTY_ADD_BOOKS),
            icon = Glyph.Add
        )
    }
}

@Composable
private fun BookSearch(query: String, onQuery: (String) -> Unit) {
    val p = FlowFolio.palette
    val searchKeyboard = rememberSearchKeyboard()
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        keyboardOptions = searchKeyboard.options,
        keyboardActions = searchKeyboard.actions,
        placeholder = { Text(stringResource(R.string.add_books_search), style = FlowFolio.hint) },
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = p.accent,
            unfocusedBorderColor = p.edge,
            cursorColor = p.accent,
            focusedTextColor = p.text,
            unfocusedTextColor = p.text
        ),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    )
}

/** A book with its little cover, title and author, and a tick. */
@Composable
private fun PickRow(book: Book, ticked: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val p = FlowFolio.palette
    val cover by rememberCover(book)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .toggleable(ticked, enabled = enabled, role = Role.Checkbox, onValueChange = onToggle)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
        TickMark(ticked, enabled = enabled)
    }
}

/** With more books than this, the picker offers a search field. */
private const val SEARCH_FROM = 8
private val LIST_HEIGHT = 440.dp
