package com.flowfolio.feature.library

import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import org.junit.Assert.assertEquals
import org.junit.Test

class PinchViewTest {
    /** A phone's row, three books at size 1. */
    private fun pinch(view: LibraryView, sizeIndex: Int, columns: Int, steps: Int) =
        pinchTo(view, sizeIndex, columns, steps) { booksAcross(3, Options.coverSizes[it]) }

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
    fun stepsCountWholePinchesBothWays() {
        assertEquals(0, pinchSteps(1.1f))
        assertEquals(1, pinchSteps(1.3f))
        assertEquals(2, pinchSteps(1.6f))
        assertEquals(-1, pinchSteps(0.75f))
        assertEquals(3, pinchSteps(10f))
        assertEquals(-3, pinchSteps(0.05f))
        assertEquals(0, pinchSteps(0f))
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
