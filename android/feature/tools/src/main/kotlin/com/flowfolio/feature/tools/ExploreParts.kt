package com.flowfolio.feature.tools

import android.icu.text.CompactDecimalFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.catalog.GutenbergSource
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioChip
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Scene
import com.flowfolio.core.designsystem.SceneArt
import java.util.Locale

/** The search box: the keyboard's search key opens what was typed as a list of its own. */
@Composable
internal fun ExploreSearch(
    shown: String,
    onSearch: (Listing) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = stringResource(R.string.explore_search)
) {
    val p = FlowFolio.palette
    var text by rememberSaveable(shown) { mutableStateOf(shown) }
    val focus = LocalFocusManager.current
    val results = stringResource(R.string.explore_results)
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(p.surface)
            .border(1.dp, p.line, shape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FlowFolioGlyph(Glyph.Search, null, color = p.ink3)
        BasicTextField(
            text,
            { text = it },
            singleLine = true,
            textStyle = FlowFolioType.body.copy(color = p.ink),
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions {
                if (text.isNotBlank()) {
                    focus.clearFocus()
                    onSearch(Listing(results, query = text.trim()))
                }
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = hint }
        ) { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Text(hint, style = FlowFolioType.body.copy(color = p.ink3), maxLines = 1)
                field()
            }
        }
    }
}

/** Every book of a shelf or a search as a grid of covers; the next page loads as the end comes near. */
@Composable
internal fun ListingPage(
    listing: Listing,
    listed: ListingBooks?,
    actions: ShelfActions,
    padding: PaddingValues,
    square: Boolean = false,
    hint: String = stringResource(R.string.explore_search)
) {
    val found = listed ?: ListingBooks(loading = true)
    val grid = rememberLazyGridState()
    val nearEnd by remember(grid) {
        derivedStateOf {
            val info = grid.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - AHEAD
        }
    }
    LaunchedEffect(nearEnd, found.next) { if (nearEnd && found.next != null) actions.onMore(listing) }
    LazyVerticalGrid(
        GridCells.Adaptive(GRID_TILE),
        state = grid,
        contentPadding = PaddingValues(
            start = GUTTER,
            end = GUTTER,
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding()
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column {
                ToolsHeader(listing.title, "", stringResource(R.string.tools_back), actions.onBack)
                if (listing.query.isNotEmpty()) {
                    // Words the app made for a subject are not the reader's to see.
                    ExploreSearch(
                        listing.query.takeUnless { it.startsWith("s.") }.orEmpty(),
                        actions.onListing,
                        hint = hint
                    )
                }
            }
        }
        items(found.books, key = { it.key }) { CoverTile(it, actions.onBook, Modifier, square) }
        if (found.loading) {
            items(if (found.books.isEmpty()) FIRST_WAIT else MORE_WAIT) { WaitingTile(Modifier, square) }
        }
        if (found.failed || found.empty) {
            item(key = "nothing", span = { GridItemSpan(maxLineSpan) }) {
                NothingHere(found.failed, found.books.isEmpty()) { retry(listing, found, actions) }
            }
        }
    }
}

/** A first page that failed is asked for again; a later one is simply the next page still. */
private fun retry(listing: Listing, found: ListingBooks, actions: ShelfActions) =
    if (found.books.isEmpty()) actions.onRetry(listing) else actions.onMore(listing)

@Composable
private fun NothingHere(failed: Boolean, picture: Boolean, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (picture) SceneArt(if (failed) Scene.OFFLINE else Scene.NO_RESULTS)
        Text(
            stringResource(if (failed) R.string.discover_offline else R.string.discover_none),
            style = FlowFolioType.body.copy(color = FlowFolio.palette.ink2),
            textAlign = TextAlign.Center
        )
        if (failed) FlowFolioButton(stringResource(R.string.explore_retry), onRetry, style = ButtonStyle.SOFT)
    }
}

/** One book: its cover, adding it, the facts, what it is about and its subjects. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookPage(book: CatalogBook, state: ExploreState, actions: ExploreActions, padding: PaddingValues) {
    val p = FlowFolio.palette
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = GUTTER,
            end = GUTTER,
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "back") { ToolsHeader("", "", stringResource(R.string.tools_back), actions.onBack) }
        item(key = "book") { BookHead(book, state, actions) }
        item(key = "facts") { Facts(book) }
        if (book.summary.isNotEmpty()) {
            item(key = "about") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Heading(R.string.explore_about)
                    Text(book.summary, style = FlowFolioType.body.copy(color = p.ink2))
                }
            }
        }
        if (book.subjects.isNotEmpty()) {
            item(key = "subjects") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading(R.string.explore_subjects)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        book.subjects.take(SUBJECTS).forEach { s ->
                            val name = s.replace(" -- ", ", ")
                            FlowFolioChip(
                                name,
                                false,
                                { actions.onListing(Listing(name, query = GutenbergSource.subject(s))) }
                            )
                        }
                    }
                }
            }
        }
        item(key = "rights") {
            Text(stringResource(R.string.explore_rights), style = FlowFolioType.rowDetail.copy(color = p.ink3))
        }
    }
}

@Composable
private fun Heading(text: Int) = Text(stringResource(text), style = FlowFolioType.sectionTitle.merge(FlowFolio.title))

@Composable
private fun BookHead(book: CatalogBook, state: ExploreState, actions: ExploreActions) {
    val p = FlowFolio.palette
    val busy = book.key in state.busy
    val added = book.key in state.added
    val percent = state.busy[book.key]
    val inLibrary = state.added[book.key]
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RemoteCover(
            book.coverUrl,
            Modifier.width(BIG_COVER).shadow(14.dp, RoundedCornerShape(COVER_CORNER)).coverShape(),
            book.title
        )
        Text(
            book.title,
            style = FlowFolioType.screenTitle.merge(FlowFolio.title),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp)
        )
        Text(
            book.authors.joinToString(", ").ifEmpty { stringResource(R.string.discover_unknown_author) },
            style = FlowFolioType.body.copy(color = p.ink2),
            textAlign = TextAlign.Center
        )
        if (inLibrary != null) {
            // Added a moment ago: the next thing wanted is to read it.
            FlowFolioButton(
                stringResource(R.string.explore_read),
                { actions.onRead(inLibrary) },
                Modifier.padding(top = 10.dp).fillMaxWidth(),
                icon = Glyph.OpenBook
            )
        } else {
            FlowFolioButton(
                when {
                    added -> stringResource(R.string.discover_in_library)
                    busy && percent != null -> stringResource(R.string.discover_adding_percent, percent)
                    busy -> stringResource(R.string.discover_adding)
                    else -> stringResource(R.string.discover_add)
                },
                { actions.onAdd(book) },
                Modifier.padding(top = 10.dp).fillMaxWidth(),
                style = if (added) ButtonStyle.SOFT else ButtonStyle.PRIMARY,
                icon = if (added) Glyph.Check else Glyph.Add
            )
        }
    }
}

/** The facts the catalog gives, side by side; the ones it does not give leave no gap. */
@Composable
private fun Facts(book: CatalogBook) {
    val p = FlowFolio.palette
    val locale = Locale.getDefault()
    val facts = listOfNotNull(
        book.downloads.takeIf { it > 0 }?.let {
            R.string.explore_downloads to
                CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).format(it)
        },
        book.languages.firstOrNull()?.let { R.string.explore_language to Locale(it).getDisplayLanguage(locale) },
        book.ease?.let { R.string.explore_ease to stringResource(easeName(it)) },
        book.released.takeLast(YEAR).takeIf { it.isNotEmpty() }?.let { R.string.explore_released to it }
    )
    if (facts.isEmpty()) return
    FlowFolioCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 14.dp, horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            facts.forEach { (label, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, style = FlowFolioType.rowLabel.copy(color = p.ink), maxLines = 1)
                    Text(
                        stringResource(label),
                        style = FlowFolioType.rowDetail.copy(color = p.ink3),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** The Flesch scale in three words: 70 and up reads easily, under 50 takes work. */
internal fun easeName(score: Int): Int = when {
    score >= EASY -> R.string.explore_ease_easy
    score >= MIDDLE -> R.string.explore_ease_middle
    else -> R.string.explore_ease_hard
}

internal fun Modifier.coverShape(): Modifier =
    this.fillMaxWidth().aspectRatio(COVER_SHAPE).clip(RoundedCornerShape(COVER_CORNER))

private const val EASY = 70
private const val MIDDLE = 50
private const val YEAR = 4
private const val AHEAD = 9
private const val FIRST_WAIT = 12
private const val MORE_WAIT = 3
private const val SUBJECTS = 10
private const val COVER_SHAPE = 2f / 3f
private val GRID_TILE = 100.dp
internal val BIG_COVER = 170.dp
