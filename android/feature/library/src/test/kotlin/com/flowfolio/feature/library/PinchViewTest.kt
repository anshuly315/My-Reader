package com.flowfolio.feature.library

import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import org.junit.Assert.assertEquals
import org.junit.Test

class PinchViewTest {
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
        assertEquals(PinchResult.Option(Options.COVER_SIZE, "2"), pinchTo(LibraryView.GRID, 1, 0, 1))
        assertEquals(PinchResult.Option(Options.COVER_SIZE, "0"), pinchTo(LibraryView.SHELF, 1, 0, -2))
    }

    @Test
    fun fixedColumnsChangeInsteadOfTheSize() {
        assertEquals(PinchResult.Option(Options.COLUMNS, "3"), pinchTo(LibraryView.GRID, 1, 4, 1))
        assertEquals(PinchResult.Option(Options.COLUMNS, "6"), pinchTo(LibraryView.GRID, 1, 4, -3))
    }

    @Test
    fun pastTheEndsThePinchChangesTheView() {
        val biggest = Options.coverSizes.lastIndex
        assertEquals(PinchResult.View(LibraryView.COVERS), pinchTo(LibraryView.GRID, biggest, 0, 1))
        assertEquals(PinchResult.View(LibraryView.LIST), pinchTo(LibraryView.SHELF, 0, 0, -1))
        assertEquals(PinchResult.View(LibraryView.SHELF), pinchTo(LibraryView.LIST, 1, 0, 1))
        assertEquals(PinchResult.None, pinchTo(LibraryView.CONDENSED, 1, 0, -1))
        assertEquals(PinchResult.None, pinchTo(LibraryView.COVERS, biggest, 0, 1))
        assertEquals(PinchResult.None, pinchTo(LibraryView.GRID, 1, 0, 0))
    }
}
