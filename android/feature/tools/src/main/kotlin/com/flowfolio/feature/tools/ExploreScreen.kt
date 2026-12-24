package com.flowfolio.feature.tools

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.catalog.CatalogBook
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioChip
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioSnackbarHost
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.OnTabTap
import com.flowfolio.core.designsystem.ScrollToTopOnTab
import com.flowfolio.core.designsystem.chromeStart
import com.flowfolio.core.designsystem.pressFeel
import com.flowfolio.core.designsystem.reveal

/** Explore, a tab of its own: free classics as rows of covers, with a search and a page for each book. */
@Composable
fun ExploreScreen(
    onOtherCatalogs: () -> Unit,
    onRead: (String) -> Unit,
    viewModel: ExploreViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val actions = remember(viewModel, onOtherCatalogs, onRead) { ExploreActions(viewModel, onOtherCatalogs, onRead) }
    BackHandler(state.pages.isNotEmpty(), viewModel::back)
    val first = rememberLazyListState()
    if (state.pages.isEmpty()) ScrollToTopOnTab(ROUTE, first)
    OnTabTap(ROUTE, viewModel::home)
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val bottom = insets.calculateBottomPadding() + LocalChromePadding.current.calculateBottomPadding()
    Box(Modifier.fillMaxSize().chromeStart()) {
        ExplorePages(
            state to lists,
            first,
            actions,
            PaddingValues(top = insets.calculateTopPadding(), bottom = bottom + 24.dp)
        )
        FlowFolioSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom))
    }
}

/** The page on top, sliding in over the one it was opened from, which keeps its place. */
@Composable
private fun ExplorePages(
    shown: Pair<ExploreState, Map<String, ListingBooks>>,
    first: LazyListState,
    actions: ExploreActions,
    padding: PaddingValues
) {
    val (state, lists) = shown
    val places = rememberSaveableStateHolder()
    AnimatedContent(
        state.pages,
        transitionSpec = {
            val way = if (targetState.size >= initialState.size) 1 else -1
            (
                fadeIn(tween(Motion.MEDIUM_MS)) +
                    slideInHorizontally(tween(Motion.MEDIUM_MS, easing = Motion.Emphasized)) { way * it / SLIDE }
                ) togetherWith (
                fadeOut(tween(Motion.FAST_MS)) +
                    slideOutHorizontally(tween(Motion.MEDIUM_MS, easing = Motion.Emphasized)) { -way * it / SLIDE }
                )
        },
        contentKey = { it.size to it.lastOrNull()?.name },
        label = "explore"
    ) { pages ->
        val page = pages.lastOrNull()
        places.SaveableStateProvider("${pages.size} ${page?.name}") {
            when (page) {
                null -> ExploreFirst(lists, first, actions, padding)
                is ExplorePage.Books -> ListingPage(page.listing, lists[page.listing.key], actions, padding)
                is ExplorePage.About -> BookPage(state.full[page.book.key] ?: page.book, state, actions, padding)
            }
        }
    }
}

/** Tells one page from another, for its transition and its saved place. */
private val ExplorePage.name: String get() = when (this) {
    is ExplorePage.Books -> listing.key
    is ExplorePage.About -> book.key
}

@Composable
private fun ExploreFirst(
    lists: Map<String, ListingBooks>,
    list: LazyListState,
    actions: ExploreActions,
    padding: PaddingValues
) {
    LazyColumn(state = list, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(key = "header") {
            Column(Modifier.padding(horizontal = GUTTER).reveal(0)) {
                ToolsHeader(stringResource(R.string.explore_title), stringResource(R.string.explore_sub), "", null)
                ExploreSearch("", { actions.onListing(it) })
            }
        }
        item(key = "kinds") {
            val names = Category.entries.associateWith { stringResource(it.label) }
            Box(Modifier.padding(horizontal = 12.dp).reveal(1)) {
                CategoryRow("") { actions.onListing(it.listing(names.getValue(it))) }
            }
        }
        items(ExploreShelf.rows, key = { it.name }) { shelf ->
            val listing = shelf.listing()
            LaunchedEffect(listing.key) { actions.onLoad(listing) }
            CoverRow(listing, lists[listing.key], actions, Modifier.reveal(2 + shelf.ordinal))
        }
        item(key = "shelves") { ShelfNames(actions.onListing) }
        item(key = "other") {
            Box(Modifier.padding(horizontal = GUTTER)) { OtherCatalogs(actions.onOther) }
        }
    }
}

/** One shelf: its name, "See all", and its most downloaded books, scrolling sideways. */
@Composable
internal fun CoverRow(
    listing: Listing,
    found: ListingBooks?,
    actions: ShelfActions,
    modifier: Modifier,
    square: Boolean = false
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = GUTTER), verticalAlignment = Alignment.CenterVertically) {
            Text(
                listing.title,
                style = FlowFolioType.sectionTitle.merge(FlowFolio.title),
                modifier = Modifier.weight(1f)
            )
            Text(
                stringResource(R.string.explore_all),
                style = FlowFolioType.pill.copy(color = FlowFolio.palette.ink2),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(role = Role.Button) { actions.onListing(listing) }
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            )
        }
        if (found?.failed == true && found.books.isEmpty()) {
            Row(Modifier.padding(horizontal = GUTTER), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.explore_row_failed),
                    style = FlowFolioType.rowDetail.copy(color = FlowFolio.palette.ink2),
                    modifier = Modifier.weight(1f)
                )
                FlowFolioButton(
                    stringResource(R.string.explore_retry),
                    { actions.onRetry(listing) },
                    style = ButtonStyle.SOFT,
                    small = true
                )
            }
            return@Column
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = GUTTER),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val books = found?.books.orEmpty()
            if (books.isEmpty()) items(PLACEHOLDERS) { WaitingTile(Modifier.width(TILE), square) }
            items(books, key = { it.key }) { CoverTile(it, actions.onBook, Modifier.width(TILE), square) }
        }
    }
}

/** A cover with its title and author under it, sitting level with its neighbours whatever their length. */
@Composable
internal fun CoverTile(book: CatalogBook, onOpen: (CatalogBook) -> Unit, modifier: Modifier, square: Boolean = false) {
    val p = FlowFolio.palette
    Column(
        modifier.pressFeel().clip(RoundedCornerShape(COVER_CORNER)).clickable(role = Role.Button) { onOpen(book) }
    ) {
        RemoteCover(book.coverUrl, if (square) Modifier.squareShape() else Modifier.coverShape(), book.title)
        Text(
            book.title,
            style = FlowFolioType.rowLabel.copy(fontSize = 13.5.sp, lineHeight = 17.sp, color = p.ink),
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
        Text(
            book.authors.firstOrNull().orEmpty(),
            style = FlowFolioType.rowDetail.copy(color = p.ink3),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Stands where a book will be, at the size it will have, so nothing moves when it arrives. */
@Composable
internal fun WaitingTile(modifier: Modifier, square: Boolean = false) = Column(modifier) {
    RemoteCover(null, if (square) Modifier.squareShape() else Modifier.coverShape())
    Text("", style = FlowFolioType.rowLabel.copy(fontSize = 13.5.sp, lineHeight = 17.sp), minLines = 2)
    Text("", style = FlowFolioType.rowDetail, modifier = Modifier.padding(top = 8.dp))
}

/** The shelves without a row of their own, by name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfNames(onListing: (Listing) -> Unit) {
    Column(Modifier.padding(horizontal = GUTTER)) {
        Text(
            stringResource(R.string.explore_shelves),
            style = FlowFolioType.sectionTitle.merge(FlowFolio.title),
            modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExploreShelf.names.forEach { shelf ->
                val listing = shelf.listing()
                FlowFolioChip(listing.title, false, { onListing(listing) })
            }
        }
    }
}

@Composable
private fun OtherCatalogs(onOpen: () -> Unit) {
    val p = FlowFolio.palette
    FlowFolioCard(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen),
        padding = PaddingValues(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowFolioGlyph(Glyph.Library, null, color = p.accent)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.explore_other), style = FlowFolioType.rowLabel.copy(color = p.ink))
                Text(
                    stringResource(R.string.explore_other_detail),
                    style = FlowFolioType.rowDetail.copy(color = p.ink2)
                )
            }
        }
    }
}

private const val ROUTE = "explore"
private const val SLIDE = 8
private const val PLACEHOLDERS = 5
internal val GUTTER: Dp = 18.dp
internal val COVER_CORNER: Dp = 10.dp
private val TILE = 112.dp
