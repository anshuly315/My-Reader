package com.flowfolio.feature.library

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.designsystem.FlowFolioTheme
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.Shelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Two fingers on the Library: they resize the covers and never press the books under them. */
@RunWith(AndroidJUnit4::class)
class PinchGestureTest {
    @get:Rule
    val compose = createComposeRule()

    private val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
    private val options = mutableListOf<Pair<String, String>>()
    private val opened = mutableListOf<String>()

    private val views = mutableListOf<LibraryView>()
    private val items = listOf(LibraryItem(book("a", "Anatomy")), LibraryItem(book("b", "Biology")))

    private fun show(view: LibraryView = LibraryView.GRID) {
        val state = LibraryUiState(loading = false, items = items, totalCount = 2, view = view)
        val actions = LibraryActions(
            onOpen = { item, _ -> opened += item.book.id },
            onView = { views += it },
            onLayoutOption = { key, value -> options += key to value }
        )
        compose.setContent {
            FlowFolioTheme { LibraryContent(state = state, snackbar = SnackbarHostState(), actions = actions) }
        }
        compose.onNodeWithTag(LibraryTestTags.GRID).performScrollToNode(hasContentDescription("Biology"))
    }

    /** A sideways pinch inside one book's tile, from [from] to [to] of its width, taking [millis]. */
    private fun pinch(from: Float, to: Float, millis: Long) {
        compose.onNodeWithContentDescription("Anatomy").performTouchInput {
            val y = height * 0.3f
            fun at(spread: Float, side: Int) = Offset(width * (0.5f + side * spread / 2), y)
            down(0, at(from, -1))
            down(1, at(from, 1))
            repeat(STEPS) {
                val spread = from + (to - from) * (it + 1) / STEPS
                updatePointerTo(0, at(spread, -1))
                updatePointerTo(1, at(spread, 1))
                move(millis / STEPS)
            }
            up(0)
            up(1)
        }
        compose.waitForIdle()
    }

    @Test
    fun aSlowPinchResizesAndOpensNoMenu() {
        show()
        pinch(0.4f, 0.8f, 1500)
        // Steps are made as the fingers cross them, so a slow pinch this long makes more than one.
        assertEquals(true, options.isNotEmpty())
        assertEquals(setOf(Options.COVER_SIZE), options.map { it.first }.toSet())
        compose.onAllNodesWithText(res.getString(R.string.action_remove_from_library)).fetchSemanticsNodes()
            .let { assertEquals("book menus open", 0, it.size) }
    }

    @Test
    fun aQuickPinchOpensNoBook() {
        show()
        pinch(0.8f, 0.5f, 200)
        assertEquals(emptyList<String>(), opened)
        assertEquals(Options.COVER_SIZE to "0", options.single())
    }

    @Test
    fun aPinchInTheBookcaseResizesAndNeverLeavesIt() {
        show(LibraryView.BOOKCASE)
        pinch(0.4f, 0.8f, 600)
        assertEquals(setOf(Options.COVER_SIZE), options.map { it.first }.toSet())
        pinch(0.9f, 0.1f, 600)
        assertEquals("0", options.last().second)
        assertEquals(emptyList<LibraryView>(), views)
        assertEquals(emptyList<String>(), opened)
    }

    /** A shelf's own page, which keeps the size a pinch gives its books. */
    private fun showShelf(): MutableList<Int> {
        val sizes = mutableListOf<Int>()
        compose.setContent {
            var size by remember { mutableIntStateOf(ShelfPageUiState().size) }
            FlowFolioTheme {
                ShelfPageContent(
                    ShelfPageUiState(
                        loading = false,
                        shelf = Shelf(1, "Fall Term", listOf("a", "b")),
                        items = items,
                        size = size
                    ),
                    onBack = {},
                    actions = BookRowActions({ opened += it.book.id }, {}, {}, {}, {}, onSize = {
                        size = it
                        sizes += it
                    })
                )
            }
        }
        return sizes
    }

    @Test
    fun aPinchOnAShelfsPageResizesItsBooks() {
        val sizes = showShelf()
        val before = compose.onNodeWithContentDescription("Anatomy").fetchSemanticsNode().size.width
        pinch(0.5f, 0.62f, 400)
        assertEquals("one step out: the next size that looks different", listOf(4), sizes)
        val bigger = compose.onNodeWithContentDescription("Anatomy").fetchSemanticsNode().size.width
        assertTrue("$before, then $bigger", bigger > before * 1.8f)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun closingTheFingersOnAShelfsPageEndsInItsListAndOpeningThemBringsTheBooksBack() {
        val sizes = showShelf()
        pinch(0.9f, 0.2f, 600)
        assertEquals("0", 0, sizes.last())
        compose.onNodeWithTag(LibraryTestTags.SHELF_LIST).assertExists()
        compose.onNodeWithTag(LibraryTestTags.SHELF_LIST).performTouchInput { spread(this) }
        compose.waitForIdle()
        compose.onNodeWithTag(LibraryTestTags.SHELF_TILES).assertExists()
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun aPinchOnTheShelvesListResizesTheirCards() {
        val sizes = mutableListOf<Int>()
        compose.setContent {
            var size by remember { mutableIntStateOf(ShelvesUiState().size) }
            FlowFolioTheme {
                ShelvesContent(
                    state = ShelvesUiState(
                        loading = false,
                        cards = listOf(ShelfCard(Shelf(5, "Physics", listOf("a")), items.map { it.book })),
                        size = size
                    ),
                    onOpen = { opened += it.toString() },
                    onNew = {},
                    onRename = {},
                    onDelete = {},
                    onSize = {
                        size = it
                        sizes += it
                    }
                )
            }
        }
        val card = compose.onNodeWithTag(LibraryTestTags.shelf(5))
        val before = card.fetchSemanticsNode().size.width
        compose.onNodeWithTag(LibraryTestTags.SHELVES).performTouchInput { spread(this) }
        compose.waitForIdle()
        assertEquals("one shelf across", 2, sizes.last())
        assertTrue(card.fetchSemanticsNode().size.width > before * 1.8f)
        assertEquals(emptyList<String>(), opened)
    }

    /** Two fingers parting by a step in the middle of a page. */
    private fun spread(touch: TouchInjectionScope) = with(touch) {
        fun at(spread: Float, side: Int) = Offset(width * (0.5f + side * spread / 2), height * 0.6f)
        down(0, at(0.4f, -1))
        down(1, at(0.4f, 1))
        repeat(STEPS) {
            updatePointerTo(0, at(0.4f + 0.1f * (it + 1) / STEPS, -1))
            updatePointerTo(1, at(0.4f + 0.1f * (it + 1) / STEPS, 1))
            move(40)
        }
        up(0)
        up(1)
    }

    private companion object {
        const val STEPS = 10
    }
}
