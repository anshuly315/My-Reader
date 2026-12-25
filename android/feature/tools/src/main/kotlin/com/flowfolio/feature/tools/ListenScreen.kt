package com.flowfolio.feature.tools

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.catalog.LibrivoxSource
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.OnTabTap
import com.flowfolio.core.designsystem.Picture
import com.flowfolio.core.designsystem.ScrollToTopOnTab
import com.flowfolio.core.designsystem.SectionHeading
import com.flowfolio.core.designsystem.card
import com.flowfolio.core.designsystem.chromeStart
import com.flowfolio.core.designsystem.pressFeel
import com.flowfolio.core.designsystem.reveal

/** Everything the pages of Listen draw from. */
internal data class ListenShown(
    val state: ListenState,
    val lists: Map<String, ListingBooks>,
    val playing: Listening?,
    val recent: List<Heard>
)

/** Listen, a tab of its own: free audiobooks as rows of covers, a page for each with its chapters, and a player. */
@Composable
fun ListenScreen(viewModel: ListenViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val playing by viewModel.playing.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val actions = remember(viewModel) { ListenActions(viewModel) }
    BackHandler(state.pages.isNotEmpty(), viewModel::back)
    val first = rememberLazyListState()
    if (state.pages.isEmpty()) ScrollToTopOnTab(ROUTE, first)
    OnTabTap(ROUTE, viewModel::home)
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val bottom = insets.calculateBottomPadding() + LocalChromePadding.current.calculateBottomPadding()
    // The book's own page has the whole player; everywhere else in the tab a small one stays in reach.
    val open = (state.pages.lastOrNull() as? ListenPage.About)?.book?.key
    val mini = playing?.takeIf { it.key != open }
    var last by remember { mutableStateOf(mini) }
    if (mini != null) last = mini
    Box(Modifier.fillMaxSize().chromeStart()) {
        ListenPages(
            ListenShown(state, lists, playing, recent),
            first,
            actions,
            PaddingValues(
                top = insets.calculateTopPadding(),
                bottom = bottom + 24.dp + if (mini != null) MINI_ROOM else 0.dp
            )
        )
        AnimatedVisibility(
            mini != null,
            Modifier.align(Alignment.BottomCenter).padding(start = GUTTER, end = GUTTER, bottom = bottom + 8.dp),
            enter = fadeIn(tween(Motion.MEDIUM_MS)) + slideInVertically(tween(Motion.MEDIUM_MS)) { it / 2 },
            exit = fadeOut(tween(Motion.FAST_MS)) + slideOutVertically(tween(Motion.MEDIUM_MS)) { it / 2 }
        ) {
            last?.let { MiniPlayer(it, actions) }
        }
    }
}

/** The page on top, sliding in over the one it was opened from, which keeps its place. */
@Composable
private fun ListenPages(shown: ListenShown, first: LazyListState, actions: ListenActions, padding: PaddingValues) {
    val places = rememberSaveableStateHolder()
    AnimatedContent(
        shown.state.pages,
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
        label = "listen"
    ) { pages ->
        val page = pages.lastOrNull()
        places.SaveableStateProvider("${pages.size} ${page?.name}") {
            when (page) {
                null -> ListenFirst(shown, first, actions, padding)

                is ListenPage.Books ->
                    ListingPage(
                        page.listing,
                        shown.lists[page.listing.key],
                        actions,
                        padding,
                        square = true,
                        hint = stringResource(R.string.listen_search)
                    )

                is ListenPage.About -> AudioPage(page.book, shown, actions, padding)
            }
        }
    }
}

private val ListenPage.name: String get() = when (this) {
    is ListenPage.Books -> listing.key
    is ListenPage.About -> book.key
}

@Composable
private fun ListenFirst(shown: ListenShown, list: LazyListState, actions: ListenActions, padding: PaddingValues) {
    LazyColumn(state = list, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item(key = "header") {
            Column(Modifier.padding(horizontal = GUTTER).reveal(0)) {
                ToolsHeader(
                    stringResource(R.string.listen_title),
                    stringResource(R.string.listen_sub),
                    "",
                    null,
                    picture = Picture.GRAMOPHONE
                )
                ExploreSearch("", actions.onListing, hint = stringResource(R.string.listen_search))
            }
        }
        if (shown.recent.isNotEmpty()) {
            item(key = "heard") { HeardRow(shown.recent, actions, Modifier.reveal(1)) }
        }
        items(ListenRow.entries, key = { it.name }) { row ->
            val listing = row.listing()
            LaunchedEffect(listing.key) { actions.onLoad(listing) }
            CoverRow(listing, shown.lists[listing.key], actions, Modifier.reveal(2 + row.ordinal), square = true)
        }
        item(key = "rights") {
            Text(
                stringResource(R.string.listen_rights),
                style = FlowFolioType.rowDetail.copy(color = FlowFolio.palette.ink3),
                modifier = Modifier.padding(horizontal = GUTTER)
            )
        }
    }
}

/** The audiobooks begun, newest first, each with how far through it the listener is. */
@Composable
private fun HeardRow(recent: List<Heard>, actions: ListenActions, modifier: Modifier) {
    val p = FlowFolio.palette
    Column(modifier.fillMaxWidth()) {
        SectionHeading(stringResource(R.string.listen_continue), Modifier.padding(horizontal = GUTTER))
        LazyRow(
            contentPadding = PaddingValues(horizontal = GUTTER),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(recent, key = { it.book.book.key }) { heard ->
                val book = heard.book.book
                Column(
                    Modifier
                        .width(HEARD_TILE)
                        .pressFeel()
                        .card(HEARD_CARD)
                        .clip(HEARD_CARD)
                        .clickable(role = Role.Button) { actions.onBook(book) }
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 11.dp)
                ) {
                    Box(Modifier.clip(RoundedCornerShape(COVER_CORNER))) {
                        RemoteCover(book.coverUrl, Modifier.squareShape(), book.title)
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(p.scrim))
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(heard.fraction.coerceAtLeast(MIN_SHOWN))
                                .height(4.dp)
                                .background(p.accent)
                        )
                    }
                    Text(
                        book.title,
                        style = FlowFolioType.rowLabel.copy(fontSize = 13.5.sp, lineHeight = 17.sp, color = p.ink),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        heard.book.tracks[heard.index].title,
                        style = FlowFolioType.rowDetail.copy(color = p.ink3),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** What is playing, small: the chapter and the book, play or pause, and putting it away. A tap opens its page. */
@Composable
private fun MiniPlayer(now: Listening, actions: ListenActions) {
    val p = FlowFolio.palette
    FlowFolioCard(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.onBook(now.book.book) },
        radius = 18.dp,
        padding = PaddingValues(start = 10.dp, top = 8.dp, end = 4.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RemoteCover(now.book.book.coverUrl, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f)) {
                Text(
                    now.track.title,
                    style = FlowFolioType.rowLabel.copy(color = p.ink),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    now.book.book.title,
                    style = FlowFolioType.rowDetail.copy(color = p.ink2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PlayButton(now, actions.model.player::toggle, 44.dp)
            FlowFolioIconButton(
                actions.model.player::close,
                ghost = true,
                tooltip = stringResource(R.string.listen_close)
            ) {
                FlowFolioGlyph(Glyph.Close, null, size = 20.dp)
            }
        }
    }
}

/** The rows of Listen: the most listened-to recordings of all, then by the subject they are filed under. */
internal enum class ListenRow(@param:StringRes val label: Int, private val subject: String) {
    POPULAR(R.string.listen_popular, ""),
    ADVENTURE(R.string.listen_adventure, "adventure"),
    MYSTERY(R.string.listen_mystery, "mystery"),
    SCIFI(R.string.listen_scifi, "science fiction"),
    CHILDREN(R.string.listen_children, "children"),
    FANTASY(R.string.listen_fantasy, "fantasy"),
    HORROR(R.string.listen_horror, "horror"),
    ROMANCE(R.string.listen_romance, "romance"),
    HUMOUR(R.string.listen_humour, "humor"),
    POETRY(R.string.listen_poetry, "poetry"),
    PHILOSOPHY(R.string.listen_philosophy, "philosophy"),
    HISTORY(R.string.listen_history, "history"),
    BIOGRAPHY(R.string.listen_biography, "biography");

    @Composable
    fun listing(): Listing = Listing(stringResource(label), LibrivoxSource.shelf(subject))
}

private const val ROUTE = "listen"
private const val SLIDE = 8
private const val MIN_SHOWN = 0.03f
private val MINI_ROOM = 72.dp
private val HEARD_TILE = 146.dp
private val HEARD_CARD = RoundedCornerShape(16.dp)
