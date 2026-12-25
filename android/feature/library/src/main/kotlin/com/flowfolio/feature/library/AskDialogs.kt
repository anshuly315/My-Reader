package com.flowfolio.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.DialogAction
import com.flowfolio.core.designsystem.FlowFolioDialog
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.BookStorage

/**
 * A question, its answers as buttons: Cancel and then [confirm], the one strong button, in the danger colour when it
 * [deletes] something. [more] is a third, quieter answer before them.
 */
@Composable
internal fun AskDialog(
    title: String,
    body: String,
    glyph: Glyph,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cancel: String = stringResource(R.string.action_cancel),
    deletes: Boolean = false,
    more: DialogAction? = null
) = FlowFolioDialog(
    onDismissRequest = onDismiss,
    title = title,
    body = body,
    glyph = glyph,
    destructive = deletes,
    actions = listOfNotNull(
        more,
        DialogAction(cancel, onClick = onDismiss),
        DialogAction(confirm, if (deletes) ButtonStyle.DANGER else ButtonStyle.PRIMARY, onClick = onConfirm)
    )
)

/** "Remove “…”?": the book leaves the library; what becomes of its file depends on where it is kept. */
@Composable
internal fun RemoveBookDialog(book: Book, onRemove: () -> Unit, onDismiss: () -> Unit) = AskDialog(
    title = stringResource(R.string.delete_title, book.title),
    body = stringResource(
        if (book.storage is BookStorage.Copied) R.string.delete_body_copy else R.string.delete_body_link
    ),
    glyph = Glyph.Trash,
    confirm = stringResource(R.string.action_remove),
    onConfirm = onRemove,
    onDismiss = onDismiss,
    deletes = true
)

/** "Delete … from this phone?": the book and its file, for good. */
@Composable
internal fun DeleteFileDialog(book: Book, onDelete: () -> Unit, onDismiss: () -> Unit) = AskDialog(
    title = stringResource(R.string.delete_file_title, book.title),
    body = stringResource(R.string.delete_file_body),
    glyph = Glyph.Trash,
    confirm = stringResource(R.string.delete_file_confirm),
    onConfirm = onDelete,
    onDismiss = onDismiss,
    deletes = true
)
