package com.flowfolio.feature.library

import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import org.junit.Assert.assertEquals
import org.junit.Test

class PinchViewTest {
    /** A phone's row, three books at size 1. */
    private fun pinch(view: LibraryView, sizeIndex: Int, columns: Int, steps: Int, views: Boolean? = null) =
        pinchTo(view, sizeIndex, columns, steps, views) { booksAcross(3, Options.coverSizes[it]) }

    @Test
    fun onePinchResizesOrChangesTheViewNeverBoth() {
        val biggest = Options.coverSizes.lastIndex
        // A pinch that has resized stops at the biggest size; it does not run on into the next view.
        assertEquals(PinchResult.None, pinch(LibraryView.SHELF, biggest, 0, 1, views = false))
        assertEquals(
            PinchResult.Option(Options.COVER_SIZE, "3"),
            pinch(LibraryView.SHELF, biggest, 0, -1, views = false)
        )
        // A pinch that changed the view goes back the way it came, without resizing on the way.
        assertEquals(PinchResult.View(LibraryView.GRID), pinch(LibraryView.SHELF, biggest, 0, 1))
        assertEquals(PinchResult.View(LibraryView.SHELF), pinch(LibraryView.GRID, biggest, 0, -1, views = true))
    }

    @Test
    fun aSmallerSizeFitsMoreBooksAcross() {
        assertEquals(listOf(4, 3, 2, 2, 1), Options.coverSizes.map { booksAcross(3, it) })
        assertEquals(listOf(8, 6, 5, 4, 3), Options.coverSizes.map { booksAcross(6, it) })
    }

    @Test
    fun settingsOffersOnlySizesThatLookDifferent() {
        assertEquals(listOf(0, 1, 2, 4), coverSizesFor(3))
        assertEquals(listOf(0, 1, 2, 3, 4), coverSizesFor(6))
    }

    @Test
    fun aPinchPassesOverASizeThatLooksTheSame() {
        // 1.2 and 1.5 both show two across a phone, so one step out from 1.2 is 1.8, and back is 1.5.
        assertEquals(PinchResult.Option(Options.COVER_SIZE, "4"), pinch(LibraryView.GRID, 2, 0, 1))
        assertEquals(PinchResult.Option(Options.COVER_SIZE, "3"), pinch(LibraryView.GRID, 4, 0, -1))
        assertEquals(PinchResult.Option(Options.COVER_SIZE, "1"), pinch(LibraryView.GRID, 3, 0, -1))
    }

    @Test
    fun aStepIsDueAsTheFingersCrossItAndClosingAsMuchUndoesIt() {
        val steps = PinchSteps(200f)
        assertEquals(0, steps.due(230f))
        assertEquals(1, steps.due(236f))
        steps.taken(1)
        assertEquals("counted from where the step was made", 0, steps.due(270f))
        assertEquals(1, steps.due(278f))
        assertEquals("back where the fingers started", -1, steps.due(200f))
        steps.taken(-1)
        assertEquals(0, steps.due(200f))
        assertEquals(1f, steps.scale(200f), 0.001f)
    }

    @Test
    fun comingBackToTheStartUndoesEveryStep() {
        val steps = PinchSteps(150f)
        var made = 0
        for (apart in generateSequence(150f) { it + 1f }.takeWhile { it <= 300f }) {
            if (steps.due(apart) == 1 && made < 3) {
                steps.taken(1)
                made++
            }
        }
        assertEquals("three sizes, and the fourth step had nothing to do", 3, made)
        for (apart in generateSequence(300f) { it - 1f }.takeWhile { it >= 150f }) {
            if (steps.due(apart) == -1) {
                steps.taken(-1)
                made--
            }
        }
        assertEquals(0, made)
    }

    @Test
    fun aPinchKeepsItsOwnCountOfWhereTheLibraryStands() {
        val at = Triple(LibraryView.GRID, 1, 0)
        assertEquals(Triple(LibraryView.GRID, 2, 0), at.after(PinchResult.Option(Options.COVER_SIZE, "2")))
        assertEquals(Triple(LibraryView.GRID, 1, 4), at.after(PinchResult.Option(Options.COLUMNS, "4")))
        assertEquals(Triple(LibraryView.SHELF, 1, 0), at.after(PinchResult.View(LibraryView.SHELF)))
        assertEquals(at, at.after(PinchResult.None))
    }

    @Test
    fun aStepThatCannotBeMadeLeavesTheReferenceWhereItWas() {
        // At the smallest size: the fingers close a step that changes nothing, then spread back to where they began.
        val steps = PinchSteps(300f)
        assertEquals(-1, steps.due(250f))
        assertEquals("not taken, so spreading back is no step out", 0, steps.due(300f))
        assertEquals(0, PinchSteps(0f).due(500f))
    }

    @Test
    fun aStepMorphsFromTheSizeTheCoversWere() {
        val across: (Int) -> Int = { booksAcross(3, Options.coverSizes[it]) }
        // Three across to two: each cover is half as wide again.
        assertEquals(1.5f, coverGrowth(Triple(LibraryView.GRID, 1, 0), Triple(LibraryView.GRID, 2, 0), across), 0.001f)
        // Fixed columns, three to four: three quarters as wide.
        assertEquals(0.75f, coverGrowth(Triple(LibraryView.GRID, 1, 3), Triple(LibraryView.GRID, 1, 4), across), 0.001f)
        // A change of view, or a list, is swapped at once.
        assertEquals(1f, coverGrowth(Triple(LibraryView.SHELF, 1, 0), Triple(LibraryView.GRID, 1, 0), across), 0f)
        assertEquals(1f, coverGrowth(Triple(LibraryView.LIST, 1, 0), Triple(LibraryView.LIST, 2, 0), across), 0f)
    }

    @Test
    fun pinchOutOnCoversMakesThemBigger() {
        assertEquals(PinchResult.Option(Options.COVER_SIZE, "2"), pinch(LibraryView.GRID, 1, 0, 1))
        assertEquals(PinchResult.Option(Options.COVER_SIZE, "0"), pinch(LibraryView.SHELF, 1, 0, -2))
    }

    @Test
    fun fixedColumnsChangeInsteadOfTheSize() {
        assertEquals(PinchResult.Option(Options.COLUMNS, "3"), pinch(LibraryView.GRID, 1, 4, 1))
        assertEquals(PinchResult.Option(Options.COLUMNS, "6"), pinch(LibraryView.GRID, 1, 4, -3))
    }

    @Test
    fun pastTheEndsThePinchChangesTheView() {
        val biggest = Options.coverSizes.lastIndex
        assertEquals(PinchResult.None, pinch(LibraryView.GRID, biggest, 0, 1))
        assertEquals(PinchResult.View(LibraryView.COVERS), pinch(LibraryView.SHELF, 0, 0, -1))
        assertEquals(PinchResult.View(LibraryView.COVERS), pinch(LibraryView.LIST, 1, 0, 1))
        assertEquals(PinchResult.None, pinch(LibraryView.CONDENSED, 1, 0, -1))
        assertEquals(PinchResult.View(LibraryView.SHELF), pinch(LibraryView.COVERS, biggest, 0, 1))
        assertEquals(PinchResult.None, pinch(LibraryView.GRID, 1, 0, 0))
    }
}
