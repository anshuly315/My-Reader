package com.flowfolio.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioAlertDialog
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.ScreenEntrance
import com.flowfolio.core.designsystem.cascade
import com.flowfolio.core.model.OutlineEntry

/** The book's table of contents; the current chapter is lit and scrolled into view. */
@Composable
internal fun ContentsList(outline: List<OutlineEntry>, labels: List<String?>, currentPage: Int, onPick: (Int) -> Unit) {
    if (outline.isEmpty()) {
        Text(
            stringResource(R.string.reader_contents_empty),
            style = MaterialTheme.typography.bodyMedium.merge(FlowFolio.hint),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp)
        )
        return
    }
    val current = PageLookup.chapterAt(outline, currentPage)
    val first = (current - CONTEXT_ROWS).coerceAtLeast(0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = first)
    // The rows on show when the panel opens pour in from the top, one after another.
    ScreenEntrance(holdForLandings = false) {
        LazyColumn(state = list, modifier = Modifier.testTag(ReaderTestTags.CONTENTS_LIST)) {
            itemsIndexed(outline) { index, entry ->
                ContentsRow(entry, labels, index == current, onPick, Modifier.cascade(index - first))
            }
        }
    }
}

@Composable
private fun ContentsRow(
    entry: OutlineEntry,
    labels: List<String?>,
    current: Boolean,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val target = entry.pageIndex
    val p = FlowFolio.palette
    // `.toc .tr.cur` (ADR-0052): the chapter being read, in the accent on its soft ground.
    val ground = if (current) Modifier.background(p.accentSoft, RoundedCornerShape(12.dp)) else Modifier
    val top = entry.depth == 0
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .then(ground)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = target >= 0) { onPick(target) }
            .heightIn(min = ROW_HEIGHT)
            .padding(start = 10.dp + INDENT * entry.depth.coerceAtMost(MAX_INDENT_LEVELS), end = 10.dp)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val ink = if (current) p.accent else p.ink
        Text(
            entry.title,
            style = FlowFolioType.body.copy(
                fontSize = if (top) 15.sp else 14.sp,
                lineHeight = 20.sp,
                color = if (top || current) ink else p.ink2,
                fontWeight = if (current) {
                    FontWeight.SemiBold
                } else if (top) {
                    FontWeight.Medium
                } else {
                    FontWeight.Normal
                }
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (target >= 0) {
            Text(
                PageLookup.labelOf(target, labels),
                style = FlowFolioType.rowDetail.copy(color = if (current) p.accent else p.ink3),
                modifier = Modifier.padding(start = 16.dp)
            )
        }
    }
}

/** Go to a page by its printed number (e.g. "214", "xiv") or its position in the file. */
@Composable
internal fun GoToForm(labels: List<String?>, pageCount: Int, onGo: (Int) -> Unit, onCancel: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var notFound by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val submit = {
        val page = PageLookup.resolve(text, labels, pageCount)
        if (page != null) onGo(page) else notFound = true
    }
    Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)) {
        Text(
            stringResource(R.string.reader_go_to_title),
            style = MaterialTheme.typography.titleLarge.merge(FlowFolio.title)
        )
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                notFound = false
            },
            singleLine = true,
            isError = notFound,
            label = { Text(stringResource(R.string.reader_go_to_label)) },
            supportingText = {
                Text(
                    if (notFound) {
                        stringResource(R.string.reader_go_to_not_found, pageCount)
                    } else {
                        stringResource(R.string.reader_go_to_hint, pageCount)
                    }
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { submit() }),
            modifier = Modifier
                .padding(top = 12.dp, end = 8.dp)
                .fillMaxWidth()
                .focusRequester(focus)
                .testTag(ReaderTestTags.GO_TO_FIELD)
        )
        Row(Modifier.align(Alignment.End)) {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.reader_cancel)) }
            TextButton(onClick = submit) { Text(stringResource(R.string.reader_go_to_confirm)) }
        }
    }
}

private val INDENT = 16.dp
private val ROW_HEIGHT = 44.dp
private const val MAX_INDENT_LEVELS = 4
private const val CONTEXT_ROWS = 3

/** PDFs can carry any address, so web links are confirmed before leaving the book. */
@Composable
internal fun WebLinkDialog(uri: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    FlowFolioAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reader_link_title)) },
        text = { Text(uri) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onOpen() // a missing browser just means nothing opens
            }) { Text(stringResource(R.string.reader_link_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.reader_cancel)) } }
    )
}
