package com.flowfolio.feature.library

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.designsystem.FlowFolioTheme
import com.flowfolio.core.designsystem.LocalCoverScale
import com.flowfolio.core.designsystem.LocalShelfMaterial
import com.flowfolio.core.designsystem.LocalShelfSpines
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.Shelf
import com.flowfolio.core.model.ShelfMaterial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The choices in Sort and view: what the shelves are made of, how their books stand and how big they are. */
@RunWith(AndroidJUnit4::class)
class ViewOptionsTest {
    @get:Rule
    val compose = createComposeRule()

    private val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
    private val options = mutableListOf<Pair<String, String>>()
    private val opened = mutableListOf<String>()
    private val items = listOf(LibraryItem(book("a", "Anatomy")), LibraryItem(book("b", "Biology")))

    private fun show(view: LibraryView, spines: Boolean = false, scale: Float = 1f) {
        val actions = LibraryActions(
            onOpen = { item, _ -> opened += item.book.id },
            onLayoutOption = { key, value -> options += key to value }
        )
        compose.setContent {
            CompositionLocalProvider(
                LocalShelfSpines provides spines,
                LocalCoverScale provides scale,
                LocalShelfMaterial provides ShelfMaterial.CABINET
            ) {
                FlowFolioTheme {
                    LibraryContent(
                        state = LibraryUiState(loading = false, items = items, totalCount = 2, view = view),
                        snackbar = SnackbarHostState(),
                        actions = actions
                    )
                }
            }
        }
    }

    private fun openMenu() = compose.onNodeWithTag(LibraryTestTags.SORT).performClick()

    @Test
    fun theBookcasesBooksCanBeTurnedOnTheirSide() {
        show(LibraryView.BOOKCASE)
        openMenu()
        compose.onNodeWithText(res.getString(R.string.books_spines)).performScrollTo().performClick()
        assertEquals(listOf(Options.SHELF_SPINES to "1"), options)
    }

    @Test
    fun onlyTheBookcaseOffersHowItsBooksStand() {
        show(LibraryView.GRID)
        openMenu()
        compose.onAllNodesWithText(res.getString(R.string.books_spines)).fetchSemanticsNodes()
            .let { assertEquals(0, it.size) }
        compose.onNodeWithTag(LibraryTestTags.VIEW_SIZE).performScrollTo().assertExists()
    }

    @Test
    fun theSizeButtonsStepAsAPinchDoes() {
        show(LibraryView.BOOKCASE)
        openMenu()
        val size = res.getString(R.string.view_size)
        compose.onNodeWithContentDescription("$size −").performScrollTo().performClick()
        compose.onNodeWithContentDescription("$size +").performScrollTo().performClick()
        assertEquals(Options.COVER_SIZE to "0", options.first())
        assertEquals(Options.COVER_SIZE, options.last().first)
        assertTrue(options.last().second.toInt() > 1)
    }

    @Test
    fun theSmallestSizeHasNoSmaller() {
        show(LibraryView.BOOKCASE, scale = Options.coverSizes.first())
        openMenu()
        compose.onNodeWithContentDescription("${res.getString(R.string.view_size)} −").performScrollTo()
            .assertIsNotEnabled()
    }

    @Test
    fun spinesHaveASizeButNoNumberToAShelf() {
        show(LibraryView.BOOKCASE, spines = true, scale = Options.coverSizes.first())
        openMenu()
        compose.onNodeWithText("1 of", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("across", substring = true).assertDoesNotExist()
    }

    @Test
    fun aBookOnItsSideOpensAndOffersItsMenu() {
        show(LibraryView.BOOKCASE, spines = true)
        compose.onNodeWithTag(LibraryTestTags.GRID).performScrollToNode(hasContentDescription("Biology"))
        compose.onNodeWithContentDescription("Biology").performClick()
        assertEquals(listOf("b"), opened)
        compose.onNodeWithContentDescription("Anatomy").performTouchInput { longClick() }
        compose.onNodeWithText(res.getString(R.string.action_remove_from_library)).assertExists()
        assertEquals(listOf("b"), opened)
    }

    @Test
    fun aShelfsPageHasTheSameSizeButtons() {
        val sizes = mutableListOf<Int>()
        compose.setContent {
            FlowFolioTheme {
                ShelfPageContent(
                    ShelfPageUiState(loading = false, shelf = Shelf(1, "Fall Term", listOf("a", "b")), items = items),
                    onBack = {},
                    actions = BookRowActions({}, {}, {}, {}, {}, onSize = { sizes += it })
                )
            }
        }
        compose.onNodeWithTag(LibraryTestTags.SHELF_SORT).performClick()
        compose.onNodeWithContentDescription("${res.getString(R.string.view_size)} +").performScrollTo().performClick()
        assertEquals(listOf(4), sizes)
    }
}
