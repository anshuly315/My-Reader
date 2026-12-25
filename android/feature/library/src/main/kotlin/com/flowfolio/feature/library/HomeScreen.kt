@file:Suppress("MatchingDeclarationName") // Home, and where it leads

package com.flowfolio.feature.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.designsystem.CoverSpot
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioCard
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioSnackbarHost
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LocalBookOpener
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.ScrollToTopOnTab
import com.flowfolio.core.designsystem.chromeStart
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.Availability
import com.flowfolio.core.model.Book
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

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
 * Home: the book being read, the day at a glance, and what the reader owns, arranged as they like ([HomeLayout]). It
 * works on the Library's own [viewModel], so both tabs always agree.
 */
@Composable
fun HomeScreen(
    links: HomeLinks,
    viewModel: LibraryViewModel,
    home: HomeViewModel = hiltViewModel(),
    shelves: ShelvesViewModel = hiltViewModel(),
    statsViewModel: LibraryStatsViewModel = hiltViewModel(),
    readingViewModel: ReadingStatsViewModel = hiltViewModel(),
    lineViewModel: KeptLineViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val reading by readingViewModel.state.collectAsStateWithLifecycle()
    val layout by home.layout.collectAsStateWithLifecycle()
    val faces by home.faces.collectAsStateWithLifecycle()
    val line by lineViewModel.line.collectAsStateWithLifecycle()
    val stats = rememberLibraryStats(statsViewModel, state.continueReading?.book?.id)
    val opener = LocalBookOpener.current
    val heroSpot = remember { CoverSpot() }
    val locate = rememberLocate(viewModel)
    var shelving by remember { mutableStateOf<Book?>(null) }
    LaunchedEffect(state.authors, faces.allowed) { home.findFaces(state.authors) }
    HomeContent(
        HomeState(state, GoalStatus(stats.libraryGoal, stats.periodReadMillis), reading, line, faces),
        layout,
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
        HomeChanges(home::choose, home::usualLayout, home::allowPortraits)
    )
    LibraryDialogs(state.dialog, viewModel)
    shelving?.let { ShelveBookFlow(it, state.shelves, shelves) { shelving = null } }
}

/** What Home shows. */
internal class HomeState(
    val library: LibraryUiState,
    val goal: GoalStatus = GoalStatus(null, 0),
    val reading: ReadingStatsState = ReadingStatsState(),
    val line: KeptLine? = null,
    val portraits: Portraits = Portraits()
)

/** What the reader changes about Home itself. */
internal class HomeChanges(
    val choose: (Pair<String, String>) -> Unit = {},
    val onUsual: () -> Unit = {},
    val onPortraits: () -> Unit = {}
)

@Composable
internal fun HomeContent(
    state: HomeState,
    layout: HomeLayout?,
    snackbar: SnackbarHostState,
    links: HomeLinks,
    actions: LibraryActions,
    changes: HomeChanges
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val chrome = LocalChromePadding.current
    val gutter = libraryGutter()
    val wide = libraryWide()
    val list = rememberLazyListState()
    var arranging by rememberSaveable { mutableStateOf(false) }
    ScrollToTopOnTab("home", list)
    Box(Modifier.fillMaxSize().chromeStart()) {
        LazyColumn(
            Modifier.fillMaxSize().testTag(LibraryTestTags.HOME),
            state = list,
            contentPadding = PaddingValues(
                top = insets.calculateTopPadding(),
                bottom = insets.calculateBottomPadding() + chrome.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                val hour = LocalTime.now().hour
                HomeHeader(
                    title = stringResource(greeting(hour)),
                    line = stringResource(greetingLine(hour)),
                    slogan = state.reading.history?.today
                        ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(shownLocale()))
                        .orEmpty(),
                    onArrange = { arranging = true },
                    modifier = Modifier.padding(horizontal = gutter).reveal(0)
                )
            }
            if (!state.library.loading && layout != null) {
                item(key = "hero") { Hero(state, links, actions, wide, Modifier.padding(horizontal = gutter)) }
                homeParts(state, HomeFrame(layout, gutter, changes.choose), HomeDoors(links, actions, changes), wide)
            }
        }
        FlowFolioSnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = insets.calculateBottomPadding() + chrome.calculateBottomPadding())
        )
    }
    if (arranging && layout != null) {
        ArrangeHomeSheet(layout, changes.choose, changes.onUsual) { arranging = false }
    }
}

/** The book being read, or the way to one. */
@Composable
private fun Hero(state: HomeState, links: HomeLinks, actions: LibraryActions, wide: Boolean, modifier: Modifier) {
    val book = state.library.continueReading
    if (book != null) {
        ContinueReadingCard(book, actions, wide, state.goal, modifier.reveal(1))
    } else {
        StartReadingCard(state.library.libraryEmpty, { links.onLibrary(LibraryFilter.ALL) }, modifier.reveal(1))
    }
}

/**
 * The greeting and the date over the picture, a kingfisher on an open book: awake by day, asleep in dark themes. The
 * room left of the bird holds [line], a word for the hour.
 */
@Composable
private fun HomeHeader(title: String, line: String, slogan: String, onArrange: () -> Unit, modifier: Modifier) =
    Box(modifier.fillMaxWidth()) {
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
            ScreenHeader(title, slogan, actions = {
                val label = stringResource(R.string.home_arrange)
                FlowFolioIconButton(
                    onArrange,
                    Modifier.testTag(LibraryTestTags.HOME_ARRANGE),
                    ghost = true,
                    tooltip = label
                ) { FlowFolioGlyph(Glyph.Sliders, null, size = 22.dp) }
            })
            Text(
                line,
                style = FlowFolioType.subtitle.copy(lineHeight = 23.sp, color = FlowFolio.palette.ink2),
                modifier = Modifier.padding(start = 4.dp, top = 6.dp).width(LINE_WIDTH)
            )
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

private const val MORNING = 4
private const val NOON = 12
private const val EVENING = 18
private const val NIGHT = 23
private val ART_TOP = 52.dp
private val ART_WIDTH = 164.dp

/** What the picture leaves free on its left, on the narrowest phones. */
private val LINE_WIDTH = 156.dp
private const val ART_ASPECT = 900f / 711f
