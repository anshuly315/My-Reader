package com.flowfolio

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.flowfolio.core.data.MarkKind
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.GlassStyle
import com.flowfolio.core.designsystem.LocalBookOpener
import com.flowfolio.core.designsystem.LocalCoverRadius
import com.flowfolio.core.designsystem.LocalCoverScale
import com.flowfolio.core.designsystem.LocalDestinationScope
import com.flowfolio.core.designsystem.LocalGlassStyle
import com.flowfolio.core.designsystem.LocalSharedTransition
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.ScreenEntrance
import com.flowfolio.core.designsystem.SpotlightHost
import com.flowfolio.core.designsystem.clearOfChrome
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.GlassMode
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.PaperStyle
import com.flowfolio.feature.library.AnnotationsScreen
import com.flowfolio.feature.library.AnnotationsViewModel
import com.flowfolio.feature.library.BookAnnotationsScreen
import com.flowfolio.feature.library.BookmarksScreen
import com.flowfolio.feature.library.BookmarksViewModel
import com.flowfolio.feature.library.DetailsScreen
import com.flowfolio.feature.library.DetailsViewModel
import com.flowfolio.feature.library.DictionaryScreen
import com.flowfolio.feature.library.DictionaryViewModel
import com.flowfolio.feature.library.EditDetailsScreen
import com.flowfolio.feature.library.LibraryFilter
import com.flowfolio.feature.library.LibraryScreen
import com.flowfolio.feature.library.LibraryViewModel
import com.flowfolio.feature.library.LicensesScreen
import com.flowfolio.feature.library.NotebookSection
import com.flowfolio.feature.library.SettingsScreen
import com.flowfolio.feature.library.ShelfPageScreen
import com.flowfolio.feature.library.ShelfPageViewModel
import com.flowfolio.feature.reader.AutoPaper
import com.flowfolio.feature.reader.ReaderScreen
import com.flowfolio.feature.tools.AiSettingsScreen
import com.flowfolio.feature.tools.DiscoverScreen
import com.flowfolio.feature.tools.ExploreScreen
import com.flowfolio.feature.tools.ListenScreen
import com.flowfolio.feature.tools.LocalOpenAiSettings
import com.flowfolio.feature.tools.LocalToolPrefs
import com.flowfolio.feature.tools.PdfToolsScreen
import com.flowfolio.feature.tools.ToolPrefs

@OptIn(ExperimentalSharedTransitionApi::class)
@Suppress("LongMethod")
@Composable
fun FlowFolioApp(appViewModel: AppViewModel) {
    val nav = rememberNavController()
    LaunchedEffect(nav) { appViewModel.directOpens.collect { (id, layout) -> nav.navigate(Routes.reader(id, layout)) } }
    LaunchedEffect(nav) {
        appViewModel.startRoutes.collect { route ->
            // The shelves were a tab of their own once; a start tab chosen then opens the Library they moved into.
            TopLevel.of(route)?.let(nav::switchTo)
        }
    }
    // One for Home and the Library, so both show the same books and an import carries on between them.
    val library: LibraryViewModel = hiltViewModel()
    LaunchedEffect(nav) { appViewModel.libraryNeeded.collect { nav.switchTo(TopLevel.Library) } }
    LaunchedEffect(nav) { appViewModel.updatesOpened.collect { nav.switchTo(TopLevel.Settings) } }
    val updatesFocus by appViewModel.updatesFocus.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    // A shelf tapped on the Shelves tab: the library scrolls to its row.
    var shelfToShow by rememberSaveable { mutableStateOf<Long?>(null) }
    val options by appViewModel.options.collectAsStateWithLifecycle()
    val glass = Options.glass(options)
    val look = Options.glassLook(options)
    SideEffect {
        AutoPaper.day = runCatching { PaperStyle.valueOf(Options.dayPapers[Options.dayPaperIndex(options)]) }
            .getOrDefault(PaperStyle.AUTO)
        AutoPaper.night = runCatching { PaperStyle.valueOf(Options.nightPapers[Options.nightPaperIndex(options)]) }
            .getOrDefault(PaperStyle.AUTO)
    }
    val palette = FlowFolio.palette
    // Every part of the glass as set in Settings → Appearance; an area with its glass switched off gets a solid bar.
    val fullGlass = GlassStyle(
        tint = palette.surface.copy(alpha = look.frost.coerceIn(0f, 1f)),
        edge = palette.edge.copy(alpha = look.rim.coerceIn(0f, 1f)),
        blur = look.blurDp.dp.takeIf { glass != GlassMode.OFF } ?: 1.dp,
        grain = look.grain,
        shine = look.shine,
        see = glass != GlassMode.OFF,
        liquid = glass != GlassMode.OFF,
        themeTint = look.themeTint,
        saturation = look.saturation,
        refraction = look.refraction,
        outline = look.outline,
        reader = Options.readerGlass(options),
        readable = Options.on(options, Options.GLASS_READABLE, true)
    )
    fun glassFor(on: Boolean) = if (on) fullGlass else fullGlass.copy(see = false, tint = palette.surface)
    CompositionLocalProvider(
        LocalCoverRadius provides Options.coverRadiusDp[Options.coverRadiusIndex(options)],
        com.flowfolio.core.designsystem.LocalLibraryColumns provides Options.columns(options),
        LocalCoverScale provides Options.coverSizes[Options.coverSizeIndex(options)],
        com.flowfolio.core.designsystem.LocalShelfMaterial provides Options.shelfMaterial(options),
        com.flowfolio.core.designsystem.LocalShelfSpines provides Options.on(options, Options.SHELF_SPINES, false),
        LocalHiddenTabs provides Options.hiddenTabs(options),
        LocalTabOrder provides Options.tabOrder(options),
        LocalToolPrefs provides ToolPrefs(
            hidden = Options.hiddenTools(options),
            onChange = { appViewModel.setOption(Options.HIDDEN_TOOLS, it.joinToString(",")) },
            order = Options.toolOrder(options),
            onOrder = { appViewModel.setOption(Options.TOOL_ORDER, it.joinToString(",")) },
            view = Options.toolView(options),
            onView = { appViewModel.setOption(Options.TOOL_VIEW, it.toString()) }
        ),
        LocalGlassStyle provides glassFor(Options.on(options, Options.GLASS_PANELS, true)),
        com.flowfolio.core.designsystem.LocalAppGlass provides fullGlass,
        com.flowfolio.core.designsystem.LocalPressFeel provides Options.on(options, Options.PRESS_FEEL, true),
        LocalTabBarLook provides TabBarLook(
            labels = Options.tabLabels(options),
            height = Options.tabHeight(options),
            sliding = Options.on(options, Options.SLIDING_TABS, true),
            glass = glassFor(Options.on(options, Options.GLASS_TAB_BAR, true))
        )
    ) {
        AppShell(entry?.destination?.route, onSelect = nav::switchTo) {
            SharedTransitionLayout {
                CompositionLocalProvider(
                    LocalSharedTransition provides this,
                    // "Set up AI" in the reader's Ask AI sheet lands on Settings → AI.
                    LocalOpenAiSettings provides { nav.navigate(Routes.AI) }
                ) {
                    NavHost(
                        navController = nav,
                        startDestination = TopLevel.Home.route,
                        // The app's motion (ADR-0033): fade through between tabs, shared axis into pages.
                        enterTransition = NavMotion.enter,
                        exitTransition = NavMotion.exit,
                        popEnterTransition = NavMotion.popEnter,
                        popExitTransition = NavMotion.popExit
                    ) {
                        homeDestination(nav, library)
                        destination(TopLevel.Library.route) { entry ->
                            LaunchedEffect(library) { appViewModel.sharedFiles.collect(library::onFileShared) }
                            // A chip asked for from elsewhere (the retired Favorites route): chosen once, then cleared.
                            LaunchedEffect(entry) {
                                entry.savedStateHandle.getStateFlow<String?>(LIBRARY_FILTER, null).collect { name ->
                                    LibraryFilter.entries.firstOrNull { it.name == name }?.let(library::onFilter)
                                    if (name != null) entry.savedStateHandle[LIBRARY_FILTER] = null
                                }
                            }
                            ScreenEntrance {
                                LibraryScreen(
                                    onOpenShelves = { nav.navigate(Destinations.SHELVES) },
                                    onOpenDiscover = { nav.switchTo(TopLevel.Explore) },
                                    onOpenDetails = { book, origin -> nav.navigate(Routes.details(book.id, origin)) },
                                    onRead = { book -> nav.navigate(Routes.reader(book.id)) },
                                    onOpenShelf = { id -> nav.navigate(Routes.shelf(id)) },
                                    onOpenFolder = { path -> nav.navigate(Routes.folder(path)) },
                                    onBookmarks = { book ->
                                        nav.navigate(Destinations.notebookBook(book.id, MarkKind.BOOKMARK))
                                    },
                                    onAnnotations = { book ->
                                        nav.navigate(Destinations.notebookBook(book.id, MarkKind.HIGHLIGHT))
                                    },
                                    onDictionary = { book ->
                                        nav.navigate(Destinations.notebookBook(book.id, MarkKind.WORD))
                                    },
                                    onOpenNotebook = { section ->
                                        nav.navigate(Destinations.notebook(section)) {
                                            popUpTo(nav.graph.findStartDestination().id)
                                            launchSingleTop = true
                                        }
                                    },
                                    scrollToShelf = shelfToShow,
                                    onScrolledToShelf = { shelfToShow = null },
                                    viewModel = library
                                )
                            }
                        }
                        shelvesDestination(nav)
                        notebookDestination(nav)
                        readingPages(nav)
                        notebookBookDestination(nav)
                        retiredDestinations(nav)
                        destination(TopLevel.Listen.route) { ScreenEntrance { ListenScreen() } }
                        destination(TopLevel.Explore.route) {
                            ScreenEntrance {
                                ExploreScreen(
                                    onOtherCatalogs = { nav.navigate(Routes.DISCOVER) },
                                    onRead = { id -> nav.navigate(Routes.reader(id)) }
                                )
                            }
                        }
                        destination(TopLevel.Tools.route) {
                            ScreenEntrance {
                                PdfToolsScreen(onOpenAi = { nav.navigate(Routes.AI) })
                            }
                        }
                        composable(Routes.DISCOVER) {
                            ScreenEntrance { DiscoverScreen(onBack = { nav.popBackStack() }) }
                        }
                        composable(Routes.AI) {
                            ScreenEntrance { AiSettingsScreen(onBack = { nav.popBackStack() }) }
                        }
                        destination(TopLevel.Settings.route) {
                            ScreenEntrance {
                                SettingsScreen(
                                    onOpenLicenses = { nav.navigate(Routes.LICENSES) },
                                    onOpenAi = { nav.navigate(Routes.AI) },
                                    scrollToUpdates = updatesFocus
                                )
                            }
                        }
                        detailsDestination(nav)
                        editDestination(nav)
                        bookBookmarksDestination(nav)
                        bookAnnotationsDestination(nav)
                        bookDictionaryDestination(nav)
                        shelfPages(nav)
                        licensesDestination(nav)
                        readerDestination(nav)
                    }
                }
            }
        }
    }
    SpotlightHost()
}

/** A top-level destination whose content can take part in shared-element transitions. */
private fun NavGraphBuilder.destination(
    route: String,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) = composable(route) { entry ->
    CompositionLocalProvider(LocalDestinationScope provides this) { content(entry) }
}

/** A book's details; `from` names the library row it was opened from, for the cover flight. */
private fun NavGraphBuilder.detailsDestination(nav: NavHostController) = composable(
    Routes.DETAILS,
    arguments = listOf(
        navArgument(DetailsViewModel.ARG_BOOK_ID) { type = NavType.StringType },
        navArgument("from") {
            type = NavType.StringType
            defaultValue = ""
        }
    )
) { backStack ->
    CompositionLocalProvider(LocalDestinationScope provides this) {
        // The cover flies in while the page settles around it (ADR-0034).
        ScreenEntrance(holdForLandings = false, modifier = Modifier.clearOfChrome()) {
            DetailsScreen(
                origin = backStack.arguments?.getString("from").orEmpty(),
                onBack = { nav.popBackStack() },
                onRead = { book -> nav.navigate(Routes.reader(book.id)) },
                onEdit = { book -> nav.navigate(Routes.edit(book.id)) },
                onOpenBook = { book -> nav.navigate(Routes.details(book.id, "")) },
                onNotebook = { book -> nav.navigate(Destinations.notebookBook(book.id)) },
                onShelf = { id -> nav.navigate(Routes.shelf(id)) }
            )
        }
    }
}

/** One book's ribbons (from a shelf row, a tile's menu or a library book's menu). */
private fun NavGraphBuilder.bookBookmarksDestination(nav: NavHostController) = composable(
    Routes.BOOK_BOOKMARKS,
    arguments = listOf(navArgument(BookmarksViewModel.ARG_BOOK_ID) { type = NavType.StringType })
) {
    // The bar or rail stays here too (owner, M3T1); the screen keeps clear of it itself.
    ScreenEntrance {
        BookmarksScreen(onRead = { book -> nav.navigate(Routes.reader(book.id)) }, onBack = { nav.popBackStack() })
    }
}

/** One book's highlights and notes (from the Annotations tab). */
private fun NavGraphBuilder.bookAnnotationsDestination(nav: NavHostController) = composable(
    Routes.BOOK_ANNOTATIONS,
    arguments = listOf(navArgument(AnnotationsViewModel.ARG_BOOK_ID) { type = NavType.StringType })
) {
    ScreenEntrance(Modifier.clearOfChrome()) {
        BookAnnotationsScreen(
            onBack = { nav.popBackStack() },
            onRead = { book -> nav.navigate(Routes.reader(book.id)) }
        )
    }
}

/** One book's dictionary words (from a book's menu). */
private fun NavGraphBuilder.bookDictionaryDestination(nav: NavHostController) = composable(
    Routes.BOOK_DICTIONARY,
    arguments = listOf(navArgument(DictionaryViewModel.ARG_BOOK_ID) { type = NavType.StringType })
) {
    ScreenEntrance {
        DictionaryScreen(onRead = { book -> nav.navigate(Routes.reader(book.id)) }, onBack = { nav.popBackStack() })
    }
}

/** Edit details for a book (from the details page's menu). */
private fun NavGraphBuilder.editDestination(nav: NavHostController) = composable(
    Routes.EDIT,
    arguments = listOf(navArgument(DetailsViewModel.ARG_BOOK_ID) { type = NavType.StringType })
) {
    ScreenEntrance(Modifier.clearOfChrome()) { EditDetailsScreen(onDone = { nav.popBackStack() }) }
}

/** The open-source licences for what ships in the app, from Settings (known issue 8). */
private fun NavGraphBuilder.licensesDestination(nav: NavHostController) = composable(Routes.LICENSES) {
    ScreenEntrance { LicensesScreen(onBack = { nav.popBackStack() }) }
}

/** The reader; `layout` (single or spread) is a debug override used by the measurement scripts. */
private fun NavGraphBuilder.readerDestination(nav: NavHostController) = composable(
    Routes.READER,
    arguments = listOf(
        navArgument("bookId") { type = NavType.StringType },
        navArgument("layout") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }
    )
) {
    // Back closes the book: the opening plays in reverse, back to the shelf or page it was opened from.
    val opener = LocalBookOpener.current
    ReaderScreen(onBack = { opener?.close { nav.popBackStack() } ?: nav.popBackStack() })
}

/**
 * Switches tabs: one copy of each top-level screen, and Back returns to Home. A tab opens on its own main page
 * (owner, M3T1): a shelf left open under Shelves is closed, not brought back, when the reader comes back to the tab.
 */
internal fun NavHostController.switchTo(destination: TopLevel) {
    navigate(if (destination == TopLevel.Notebook) Destinations.notebook() else destination.route) {
        popUpTo(graph.findStartDestination().id)
        launchSingleTop = true
    }
}
