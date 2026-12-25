@file:Suppress("MatchingDeclarationName") // Home, and where it leads

package com.flowfolio.feature.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.data.ReadingHistory
import com.flowfolio.core.designsystem.CoverSpot
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioSnackbarHost
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalBookOpener
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.Picture
import com.flowfolio.core.designsystem.PictureArt
import com.flowfolio.core.designsystem.ScrollToTopOnTab
import com.flowfolio.core.designsystem.SectionHeading
import com.flowfolio.core.designsystem.SoftTile
import com.flowfolio.core.designsystem.card
import com.flowfolio.core.designsystem.chromeStart
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.Availability
import com.flowfolio.core.model.Book
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.WeekFields

/** Where Home leads. */
data class HomeLinks(
    val onOpenDetails: (Book, String) -> Unit = { _, _ -> },
    val onRead: (Book) -> Unit = {},
    /** The Library, with one of its chips chosen. */
    val onLibrary: (LibraryFilter) -> Unit = {},
    val onStats: () -> Unit = {},
    val onFlashcards: () -> Unit = {},
    val onDiscover: () -> Unit = {},
    /** The Library, searched for one author's books. */
    val onAuthor: (String) -> Unit = {},
    val onShelf: (Long) -> Unit = {},
    val onBookmarks: (Book) -> Unit = {},
    val onAnnotations: (Book) -> Unit = {},
    val onDictionary: (Book) -> Unit = {}
)

/**
 * Home: the book being read, the week and its streak, today's goal, the "Want to read" list, the words due for review
 * and the free books. It works on the Library's own [viewModel], so both tabs always agree.
 */
@Composable
fun HomeScreen(
    links: HomeLinks,
    viewModel: LibraryViewModel,
    /** A row of free books picked for the reader, between the page's margins; the app gives it, or none. */
    recommended: (@Composable (Dp, Modifier) -> Unit)? = null,
    shelves: ShelvesViewModel = hiltViewModel(),
    statsViewModel: LibraryStatsViewModel = hiltViewModel(),
    readingViewModel: ReadingStatsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reading by readingViewModel.state.collectAsStateWithLifecycle()
    val stats = rememberLibraryStats(statsViewModel, state.continueReading?.book?.id)
    val opener = LocalBookOpener.current
    val heroSpot = remember { CoverSpot() }
    val locate = rememberLocate(viewModel)
    var shelving by remember { mutableStateOf<Book?>(null) }
    HomeContent(
        state,
        stats,
        reading,
        rememberMessages(viewModel.messages),
        links,
        LibraryActions(
            onOpen = { item, origin ->
                if (item.availability == Availability.MISSING) {
                    locate(item.book)
                } else {
                    links.onOpenDetails(item.book, origin)
                }
            },
            onResume = { item ->
                if (item.availability == Availability.MISSING) {
                    locate(item.book)
                } else {
                    viewModel.onBookOpened(item.book.id)
                    opener?.open(heroSpot) { links.onRead(item.book) } ?: links.onRead(item.book)
                }
            },
            onDelete = viewModel::onRequestDelete,
            onDeleteFile = viewModel::onRequestDeleteFile,
            onFindCover = viewModel::onFindCover,
            onLocate = locate,
            onAddToShelf = { shelving = it },
            onFlow = rememberDynamicFlowSwitch(viewModel),
            onFavorite = viewModel::toggleFavorite,
            onFinished = viewModel::toggleFinished,
            onWanted = viewModel::toggleWanted,
            onBookmarks = links.onBookmarks,
            onAnnotations = links.onAnnotations,
            onDictionary = links.onDictionary,
            onSetBookGoal = rememberLibraryBookGoalDialog(statsViewModel),
            onReadingGoal = rememberLibraryGoalDialog(statsViewModel, stats, state, links.onOpenDetails),
            heroSpot = heroSpot
        ),
        recommended
    ) { place -> KeptLineCard(links.onAnnotations, place) }
    LibraryDialogs(state.dialog, viewModel)
    shelving?.let { ShelveBookFlow(it, state.shelves, shelves) { shelving = null } }
}

@Suppress("LongParameterList")
@Composable
internal fun HomeContent(
    state: LibraryUiState,
    stats: LibraryStats,
    reading: ReadingStatsState,
    snackbar: SnackbarHostState,
    links: HomeLinks,
    actions: LibraryActions,
    recommended: (@Composable (Dp, Modifier) -> Unit)? = null,
    line: (@Composable (Modifier) -> Unit)? = null
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val chrome = LocalChromePadding.current
    val gutter = libraryGutter()
    val wide = libraryWide()
    val list = rememberLazyListState()
    ScrollToTopOnTab("home", list)
    Box(Modifier.fillMaxSize().chromeStart()) {
        LazyColumn(
            Modifier.fillMaxSize().testTag(LibraryTestTags.HOME),
            state = list,
            contentPadding = PaddingValues(
                top = insets.calculateTopPadding(),
                bottom = insets.calculateBottomPadding() + chrome.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                val hour = LocalTime.now().hour
                HomeHeader(
                    title = stringResource(greeting(hour)),
                    line = stringResource(greetingLine(hour)),
                    slogan = reading.history?.today
                        ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(shownLocale()))
                        .orEmpty(),
                    modifier = Modifier.padding(horizontal = gutter).reveal(0)
                )
            }
            if (!state.loading) homeBody(state, stats, reading, links, actions, wide, gutter, recommended, line)
        }
        FlowFolioSnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = insets.calculateBottomPadding() + chrome.calculateBottomPadding())
        )
    }
}

/**
 * The greeting and the date over the picture, a kingfisher on an open book: awake by day, asleep in dark themes. The
 * room left of the bird holds [line], a word for the hour.
 */
@Composable
private fun HomeHeader(title: String, line: String, slogan: String, modifier: Modifier) = Box(modifier.fillMaxWidth()) {
    Image(
        painterResource(if (FlowFolio.palette.dark) R.drawable.art_home_night else R.drawable.art_home_day),
        contentDescription = null,
        modifier = Modifier
            .align(Alignment.TopEnd)
            // Under the title's line, so a long greeting never runs into the bird.
            .padding(top = ART_TOP)
            .width(ART_WIDTH)
            .aspectRatio(ART_ASPECT)
    )
    Column {
        ScreenHeader(title, slogan)
        Text(
            line,
            style = FlowFolioType.subtitle.copy(lineHeight = 23.sp, color = FlowFolio.palette.ink2),
            modifier = Modifier.padding(start = 4.dp, top = 14.dp).width(LINE_WIDTH)
        )
    }
}

@Suppress("LongParameterList", "LongMethod", "MagicNumber") // one item per card, each a step later in the entrance
private fun LazyListScope.homeBody(
    state: LibraryUiState,
    stats: LibraryStats,
    reading: ReadingStatsState,
    links: HomeLinks,
    actions: LibraryActions,
    wide: Boolean,
    gutter: Dp,
    recommended: (@Composable (Dp, Modifier) -> Unit)?,
    line: (@Composable (Modifier) -> Unit)?
) {
    val goal = GoalStatus(stats.libraryGoal, stats.periodReadMillis)
    val side = Modifier.padding(horizontal = gutter)
    item(key = "hero") {
        val hero = state.continueReading
        if (hero != null) {
            ContinueReadingCard(hero, actions, wide, goal, side.reveal(1))
        } else {
            StartReadingCard(state.libraryEmpty, { links.onLibrary(LibraryFilter.ALL) }, side.reveal(1))
        }
    }
    reading.history?.let { history ->
        item(key = "week") { WeekCard(history, links.onStats, side.reveal(2)) }
    }
    // Unfolded, the goal is the ring in the card above, unless there is no book to continue.
    if (!wide || state.continueReading == null) {
        item(key = "goal") { GoalCard(goal, actions.onReadingGoal, side.reveal(3), art = R.drawable.art_goal_plant) }
    }
    recommended?.let { row -> item(key = "recommended") { row(gutter, Modifier.reveal(4)) } }
    val recent = state.recent.filter { it.book.id != state.continueReading?.book?.id }
    if (recent.isNotEmpty()) {
        item(key = "recent") {
            BookRow(
                stringResource(R.string.home_recent),
                recent,
                "recent",
                gutter,
                actions,
                onAll = { links.onLibrary(LibraryFilter.IN_PROGRESS) },
                modifier = Modifier.reveal(5)
            )
        }
    }
    if (state.wanted.isNotEmpty()) {
        item(key = "wanted") {
            BookRow(
                stringResource(R.string.intent_want_to_read),
                state.wanted.take(ROW_BOOKS),
                "wanted",
                gutter,
                actions,
                onAll = { links.onLibrary(LibraryFilter.WANT_TO_READ) },
                modifier = Modifier.reveal(5)
            )
        }
    }
    line?.let { card -> item(key = "line") { card(side.reveal(6)) } }
    homeShelves(state, links, actions, gutter)
    if (reading.cardsDue > 0) {
        item(key = "cards") {
            LinkCard(
                Glyph.Cards,
                stringResource(R.string.flashcards_title),
                pluralStringResource(R.plurals.flashcards_due, reading.cardsDue, reading.cardsDue),
                links.onFlashcards,
                side.reveal(6)
            )
        }
    }
    item(key = "free") {
        FreeBooksCard(links.onDiscover, side.reveal(7).testTag(LibraryTestTags.HOME_FREE))
    }
}

internal fun greeting(hour: Int): Int = when (hour) {
    in MORNING until NOON -> R.string.home_morning
    in NOON until EVENING -> R.string.home_afternoon
    in EVENING until NIGHT -> R.string.home_evening
    else -> R.string.home_night
}

/** The word for the hour beside the picture. */
internal fun greetingLine(hour: Int): Int = when (hour) {
    in MORNING until NOON -> R.string.home_morning_line
    in NOON until EVENING -> R.string.home_afternoon_line
    in EVENING until NIGHT -> R.string.home_evening_line
    else -> R.string.home_night_line
}

/** No book in progress: into the Library, to pick one or to bring the first one in. */
@Composable
private fun StartReadingCard(empty: Boolean, onLibrary: () -> Unit, modifier: Modifier) {
    val p = FlowFolio.palette
    FlowFolioCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(if (empty) R.string.home_empty_title else R.string.home_pick_title),
                style = FlowFolioType.sectionTitle.merge(FlowFolio.title)
            )
            Text(
                stringResource(if (empty) R.string.home_empty_detail else R.string.home_pick_detail),
                style = FlowFolioType.body.copy(color = p.ink2)
            )
            FlowFolioButton(
                stringResource(if (empty) R.string.home_empty_action else R.string.home_pick_action),
                onLibrary,
                Modifier.padding(top = 10.dp).testTag(LibraryTestTags.HOME_START)
            )
        }
    }
}

/** The week at a glance: the streak, and a dot for each day, filled when something was read. */
@Composable
private fun WeekCard(history: ReadingHistory, onOpen: () -> Unit, modifier: Modifier) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(22.dp)
    val first = history.today.with(WeekFields.of(shownLocale()).dayOfWeek(), 1)
    Column(
        modifier
            .fillMaxWidth()
            .card(shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(LibraryTestTags.HOME_WEEK),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowFolioGlyph(Glyph.Flame, null, color = p.accent, size = 24.dp, glow = false)
            Column(Modifier.weight(1f)) {
                val streak = history.streak
                Text(
                    if (streak == 0) {
                        stringResource(R.string.home_streak_none)
                    } else {
                        pluralStringResource(R.plurals.home_streak, streak, streak)
                    },
                    style = FlowFolioType.rowLabel.copy(color = p.ink)
                )
                Text(
                    stringResource(R.string.home_week, readTime(history.millis(first, history.today))),
                    style = FlowFolioType.body.copy(fontSize = 12.5.sp, color = p.ink2)
                )
            }
            Chevron()
        }
        // The line above says it for TalkBack; seven dots would only repeat it.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(WEEK) { i ->
                val day = first.plusDays(i.toLong())
                val read = history.readOn(day)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        day.dayOfWeek.narrow(shownLocale()),
                        style = FlowFolioType.body.copy(fontSize = 12.sp, color = p.ink3)
                    )
                    Box(
                        Modifier
                            .size(26.dp)
                            .background(if (read) p.accent else Color.Transparent, CircleShape)
                            .border(1.5.dp, if (read || day == history.today) p.accent else p.line, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (read) FlowFolioGlyph(Glyph.Check, null, color = p.accentInk, size = 14.dp, glow = false)
                    }
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
internal fun BookRow(
    title: String,
    books: List<LibraryItem>,
    origin: String,
    gutter: Dp,
    actions: LibraryActions,
    onAll: () -> Unit,
    modifier: Modifier
) {
    Column(modifier.fillMaxWidth()) {
        SectionHeading(
            title,
            Modifier.padding(horizontal = gutter),
            action = stringResource(R.string.home_all),
            onAction = onAll
        )
        val only = books.singleOrNull()
        if (only != null) {
            // One book in a row of upright cards leaves most of the page bare; on its side it fills the line.
            BookListCard(only, actions, Modifier.padding(horizontal = gutter))
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = gutter),
                horizontalArrangement = Arrangement.spacedBy(CARD_GAP)
            ) {
                items(books, key = { it.book.id }) {
                    BookCard(it, origin, actions, Modifier.animateItem().width(ROW_BOOK_WIDTH))
                }
            }
        }
    }
}

private const val WEEK = 7
private const val ROW_BOOKS = 12
private const val MORNING = 4
private const val NOON = 12
private const val EVENING = 18
private const val NIGHT = 23
private val ART_TOP = 58.dp
private val ART_WIDTH = 236.dp

/** What the picture leaves free on its left, on the narrowest phones. */
private val LINE_WIDTH = 112.dp
private const val ART_ASPECT = 900f / 711f
private val ROW_BOOK_WIDTH = 128.dp
