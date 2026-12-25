package com.flowfolio.feature.library

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.data.ReadingHistory
import com.flowfolio.core.designsystem.FlowFolioTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Home, with its choices kept in a map as the settings keep them. */
@RunWith(AndroidJUnit4::class)
class HomeUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
    private var options by mutableStateOf(emptyMap<String, String>())
    private var stats = 0
    private var goal = 0

    private fun show(portraits: Portraits = Portraits(), changes: () -> Unit = {}) {
        val old = LibraryItem(book("old", "Optics"))
        val wanted = LibraryItem(book("wish", "Botany"))
        val state = HomeState(
            LibraryUiState(
                loading = false,
                totalCount = 2,
                recent = listOf(old),
                wanted = listOf(wanted),
                authors = listOf("Hecht", "Hooke", "Huygens").map { AuthorCount(it, 1) }
            ),
            reading = ReadingStatsState(ReadingHistory(emptyMap(), LocalDate.of(2026, 12, 25))),
            portraits = portraits
        )
        compose.setContent {
            FlowFolioTheme {
                HomeContent(
                    state,
                    HomeLayout.of(options),
                    SnackbarHostState(),
                    HomeLinks(onStats = { stats++ }),
                    LibraryActions(onReadingGoal = { goal++ }),
                    HomeChanges({ options = options + it }, onPortraits = changes)
                )
            }
        }
    }

    private fun scrollTo(tag: String) = compose.onNodeWithTag(LibraryTestTags.HOME).performScrollToNode(hasTestTag(tag))

    @Test
    fun eachHalfOfTheTodayCardOpensItsOwnPage() {
        show()
        scrollTo(LibraryTestTags.HOME_WEEK)
        compose.onNodeWithTag(LibraryTestTags.HOME_WEEK).performClick()
        compose.onNodeWithTag(LibraryTestTags.GOAL_CARD).performClick()
        assertEquals(1 to 1, stats to goal)
    }

    @Test
    fun aChipChangesWhichBooksAreShown() {
        show()
        scrollTo(LibraryTestTags.homePart("BOOKS"))
        compose.onNodeWithText("Optics").assertIsDisplayed()
        compose.onNodeWithText(res.getString(R.string.intent_want_to_read)).performClick()
        compose.onNodeWithText("Botany").assertIsDisplayed()
        compose.onNodeWithText("Optics").assertDoesNotExist()
    }

    @Test
    fun aTapOnAHeadingFoldsItsPartAndAnotherOpensIt() {
        show()
        val heading = LibraryTestTags.homePart("BOOKS")
        scrollTo(heading)
        compose.onNodeWithTag(heading).performClick()
        compose.onNodeWithText("Optics").assertDoesNotExist()
        compose.onNodeWithTag(heading).performClick()
        compose.onNodeWithText("Optics").assertIsDisplayed()
    }

    @Test
    fun aPartSwitchedOffLeavesThePage() {
        show()
        scrollTo(LibraryTestTags.homePart("AUTHORS"))
        scrollTo(LibraryTestTags.HOME_ARRANGE)
        compose.onNodeWithTag(LibraryTestTags.HOME_ARRANGE).performClick()
        compose.onNodeWithTag(LibraryTestTags.homeShow("AUTHORS")).performClick()
        compose.waitForIdle()
        assertEquals(setOf(HomePart.AUTHORS), HomeLayout.of(options).hidden)
        compose.onNodeWithTag(LibraryTestTags.homePart("AUTHORS")).assertDoesNotExist()
    }

    @Test
    fun portraitsAreAskedForOnlyAfterAYes() {
        var allowed = 0
        show(Portraits(allowed = false)) { allowed++ }
        scrollTo(LibraryTestTags.homePart("AUTHORS"))
        compose.onNodeWithText(res.getString(R.string.home_portraits)).performClick()
        assertEquals(0, allowed)
        compose.onNodeWithText(res.getString(R.string.home_portraits_yes)).performClick()
        assertEquals(1, allowed)
    }
}
