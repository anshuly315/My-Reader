package com.flowfolio

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.flowfolio.core.data.MarkKind
import com.flowfolio.core.designsystem.LocalDestinationScope
import com.flowfolio.core.designsystem.ScreenEntrance
import com.flowfolio.core.designsystem.clearOfChrome
import com.flowfolio.feature.library.AnnotationsScreen
import com.flowfolio.feature.library.BookmarksScreen
import com.flowfolio.feature.library.DictionaryScreen
import com.flowfolio.feature.library.FlashcardsScreen
import com.flowfolio.feature.library.HomeLinks
import com.flowfolio.feature.library.HomeScreen
import com.flowfolio.feature.library.LibraryFilter
import com.flowfolio.feature.library.LibraryViewModel
import com.flowfolio.feature.library.NotebookBookScreen
import com.flowfolio.feature.library.NotebookHome
import com.flowfolio.feature.library.NotebookSection
import com.flowfolio.feature.library.ShelvesScreen
import com.flowfolio.feature.library.StatsScreen
import com.flowfolio.feature.tools.RecommendedRow

/**
 * The Notebook tab (ADR-0052): every book's marks, counted once ([com.flowfolio.core.data.MarkCounts]).
 * `notebook?section=` opens it on one kind (the stats tiles, the retired routes).
 */
internal fun NavGraphBuilder.notebookDestination(nav: NavHostController) = composable(
    Destinations.NOTEBOOK,
    arguments = listOf(
        navArgument("section") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }
    )
) {
    CompositionLocalProvider(LocalDestinationScope provides this) {
        ScreenEntrance {
            NotebookHome(
                onOpenBook = { book, kind -> nav.navigate(Destinations.notebookBook(book.id, kind)) },
                onStats = { nav.navigate(Destinations.STATS) },
                onFlashcards = { nav.navigate(Destinations.FLASHCARDS) }
            )
        }
    }
}

/** The reading statistics and the flashcards, from the Notebook and from Home. */
internal fun NavGraphBuilder.readingPages(nav: NavHostController) {
    composable(Destinations.STATS) { ScreenEntrance { StatsScreen(onBack = { nav.popBackStack() }) } }
    composable(Destinations.FLASHCARDS) { ScreenEntrance { FlashcardsScreen(onBack = { nav.popBackStack() }) } }
}

/** Home, on the Library's own view model. */
internal fun NavGraphBuilder.homeDestination(nav: NavHostController, library: LibraryViewModel) =
    composable(TopLevel.Home.route) {
        CompositionLocalProvider(LocalDestinationScope provides this) {
            ScreenEntrance {
                HomeScreen(
                    HomeLinks(
                        onOpenDetails = { book, origin -> nav.navigate(Routes.details(book.id, origin)) },
                        onRead = { book -> nav.navigate(Routes.reader(book.id)) },
                        onLibrary = { filter ->
                            library.onFilter(filter)
                            nav.switchTo(TopLevel.Library)
                        },
                        onStats = { nav.navigate(Destinations.STATS) },
                        onFlashcards = { nav.navigate(Destinations.FLASHCARDS) },
                        onDiscover = { nav.switchTo(TopLevel.Explore) },
                        onAuthor = { author ->
                            library.onFilter(LibraryFilter.ALL)
                            library.onQuery(author)
                            nav.switchTo(TopLevel.Library)
                        },
                        onShelf = { id -> nav.navigate(Routes.shelf(id)) },
                        onBookmarks = { nav.navigate(Destinations.notebookBook(it.id, MarkKind.BOOKMARK)) },
                        onAnnotations = { nav.navigate(Destinations.notebookBook(it.id, MarkKind.HIGHLIGHT)) },
                        onDictionary = { nav.navigate(Destinations.notebookBook(it.id, MarkKind.WORD)) }
                    ),
                    library,
                    recommended = { gutter, place ->
                        val explore = { nav.switchTo(TopLevel.Explore) }
                        RecommendedRow(gutter, onOpen = explore, onAll = explore, place)
                    }
                )
            }
        }
    }

/** The shelves, beside the books in the Library tab; Back and "Books" both lead back to them. */
internal fun NavGraphBuilder.shelvesDestination(nav: NavHostController) = composable(Destinations.SHELVES) {
    CompositionLocalProvider(LocalDestinationScope provides this) {
        ScreenEntrance {
            ShelvesScreen(
                onOpenShelf = { id -> nav.navigate(Routes.shelf(id)) },
                onOpenBooks = {
                    if (!nav.popBackStack(TopLevel.Library.route, inclusive = false)) nav.switchTo(TopLevel.Library)
                }
            )
        }
    }
}

/** One book's notebook: its marks by kind, each opening at its page (ADR-0052). */
internal fun NavGraphBuilder.notebookBookDestination(nav: NavHostController) = composable(
    Destinations.NOTEBOOK_BOOK,
    arguments = listOf(
        navArgument("bookId") { type = NavType.StringType },
        navArgument("kind") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }
    )
) { entry ->
    val bookId = entry.arguments?.getString("bookId").orEmpty()
    val kind = MarkKind.entries.firstOrNull { it.name == entry.arguments?.getString("kind") }
    ScreenEntrance(Modifier.clearOfChrome()) {
        NotebookBookScreen(
            bookId = bookId,
            initialKind = kind,
            onBack = { nav.popBackStack() },
            onRead = { book -> nav.navigate(Routes.reader(book.id)) }
        )
    }
}

/**
 * The routes of the tabs ADR-0052 retired. Each forwards to its new home and leaves the back stack as if it had
 * been opened there directly.
 */
internal fun NavGraphBuilder.retiredDestinations(nav: NavHostController) {
    listOf(Destinations.FAVORITES, Destinations.BOOKMARKS, Destinations.ANNOTATIONS, Destinations.DICTIONARY)
        .forEach { route ->
            composable(route) {
                LaunchedEffect(Unit) {
                    when (val to = Destinations.redirectFor(route)) {
                        Destinations.Redirect.LibraryFavorites -> {
                            nav.switchTo(TopLevel.Library)
                            nav.currentBackStackEntry?.savedStateHandle?.set(
                                LIBRARY_FILTER,
                                LibraryFilter.FAVORITES.name
                            )
                        }

                        is Destinations.Redirect.Notebook -> nav.navigate(Destinations.notebook(to.section)) {
                            popUpTo(nav.graph.findStartDestination().id)
                            launchSingleTop = true
                        }

                        null -> nav.switchTo(TopLevel.Library)
                    }
                }
            }
        }
}

/** The saved-state key the Library reads a requested chip from. */
internal const val LIBRARY_FILTER = "libraryFilter"
