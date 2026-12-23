package com.flowfolio.feature.library

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.geometry.Offset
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
import org.junit.Assert.assertEquals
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

    private fun show() {
        val items = listOf(LibraryItem(book("a", "Anatomy")), LibraryItem(book("b", "Biology")))
        val state = LibraryUiState(loading = false, items = items, totalCount = 2, view = LibraryView.GRID)
        val actions = LibraryActions(
            onOpen = { item, _ -> opened += item.book.id },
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

    private companion object {
        const val STEPS = 10
    }
}
