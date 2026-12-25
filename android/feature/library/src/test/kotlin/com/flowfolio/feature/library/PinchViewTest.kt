package com.flowfolio.feature.library

import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import org.junit.Assert.assertEquals
import org.junit.Test

class PinchViewTest {
    private val across: (Int) -> Int = { booksAcross(3, Options.coverSizes[it]) }

    /** A phone's row, three books at size 1. */
    private fun pinch(
        view: LibraryView,
        sizeIndex: Int,
        columns: Int,
        direction: Int,
        cover: LibraryView = LibraryView.COVERS
    ) = pinchTo(view, sizeIndex, columns, direction, cover, across)

    private fun size(index: Int) = PinchResult.Option(Options.COVER_SIZE, index.toString())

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
        assertEquals(size(4), pinch(LibraryView.GRID, 2, 0, 1))
        assertEquals(size(3), pinch(LibraryView.GRID, 4, 0, -1))
        assertEquals(size(1), pinch(LibraryView.GRID, 3, 0, -1))
    }

    @Test
    fun cardsResizeLikeCoversAndClosePastTheSmallestIntoTheList() {
        assertEquals(size(2), pinch(LibraryView.CARDS, 1, 0, 1, LibraryView.CARDS))
        assertEquals(size(0), pinch(LibraryView.CARDS, 1, 0, -1, LibraryView.CARDS))
        assertEquals(PinchResult.View(LibraryView.LIST), pinch(LibraryView.CARDS, 0, 0, -1, LibraryView.CARDS))
        assertEquals(
            "a list the reader closed the cards into opens as cards again",
            PinchResult.View(LibraryView.CARDS, size(0)),
            pinch(LibraryView.LIST, 0, 0, 1, LibraryView.CARDS)
        )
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
    fun aStepThatCannotBeMadeLeavesTheReferenceWhereItWas() {
        // At the smallest size: the fingers close a step that changes nothing, then spread back to where they began.
        val steps = PinchSteps(300f)
        assertEquals(-1, steps.due(250f))
        assertEquals("not taken, so spreading back is no step out", 0, steps.due(300f))
        assertEquals(0, PinchSteps(0f).due(500f))
    }

    @Test
    fun aPinchKeepsItsOwnCountOfWhereTheLibraryStands() {
        val at = Triple(LibraryView.GRID, 1, 0)
        assertEquals(Triple(LibraryView.GRID, 2, 0), at.after(size(2)))
        assertEquals(Triple(LibraryView.GRID, 1, 4), at.after(PinchResult.Option(Options.COLUMNS, "4")))
        assertEquals(Triple(LibraryView.LIST, 1, 0), at.after(PinchResult.View(LibraryView.LIST)))
        assertEquals(Triple(LibraryView.COVERS, 0, 0), at.after(PinchResult.View(LibraryView.COVERS, size(0))))
        assertEquals(at, at.after(PinchResult.None))
    }

    @Test
    fun pinchOutOnCoversMakesThemBiggerOneStepAtATime() {
        assertEquals(size(2), pinch(LibraryView.GRID, 1, 0, 1))
        assertEquals(size(0), pinch(LibraryView.SHELF, 1, 0, -1))
    }

    @Test
    fun fixedColumnsChangeInsteadOfTheSize() {
        assertEquals(PinchResult.Option(Options.COLUMNS, "3"), pinch(LibraryView.GRID, 1, 4, 1))
        assertEquals(PinchResult.Option(Options.COLUMNS, "5"), pinch(LibraryView.GRID, 1, 4, -1))
    }

    @Test
    fun theSizesRunInOneLineFromTheCondensedListToTheBiggestCovers() {
        val biggest = Options.coverSizes.lastIndex
        assertEquals(PinchResult.None, pinch(LibraryView.CONDENSED, 1, 0, -1))
        assertEquals(PinchResult.View(LibraryView.LIST), pinch(LibraryView.CONDENSED, 1, 0, 1))
        assertEquals(
            "out of the list come the smallest covers",
            PinchResult.View(LibraryView.COVERS, size(0)),
            pinch(LibraryView.LIST, 3, 0, 1)
        )
        assertEquals(
            "past the smallest covers comes the list",
            PinchResult.View(LibraryView.LIST),
            pinch(LibraryView.GRID, 0, 0, -1)
        )
        assertEquals(PinchResult.View(LibraryView.CONDENSED), pinch(LibraryView.LIST, 1, 0, -1))
        assertEquals("the biggest covers are the end", PinchResult.None, pinch(LibraryView.GRID, biggest, 0, 1))
        assertEquals(PinchResult.None, pinch(LibraryView.GRID, 1, 0, 0))
    }

    @Test
    fun aPinchNeverTakesTheShelvesAway() {
        val biggest = Options.coverSizes.lastIndex
        for (view in listOf(LibraryView.SHELF, LibraryView.BOOKCASE)) {
            assertEquals(size(0), pinch(view, 1, 0, -1))
            assertEquals("$view at its smallest", PinchResult.None, pinch(view, 0, 0, -1))
            assertEquals("$view with the most columns", PinchResult.None, pinch(view, 1, 6, -1))
            assertEquals(size(1), pinch(view, 0, 0, 1))
            assertEquals("$view at its biggest", PinchResult.None, pinch(view, biggest, 0, 1))
        }
    }

    @Test
    fun aPageWithoutTheCondensedListEndsAtItsList() {
        fun onPage(view: LibraryView, size: Int, direction: Int, lists: List<LibraryView>) =
            pinchTo(view, size, 0, direction, LibraryView.COVERS, across, lists)
        val list = listOf(LibraryView.LIST)
        assertEquals(PinchResult.View(LibraryView.LIST), onPage(LibraryView.GRID, 0, -1, list))
        assertEquals(PinchResult.None, onPage(LibraryView.LIST, 0, -1, list))
        assertEquals(PinchResult.View(LibraryView.COVERS, size(0)), onPage(LibraryView.LIST, 0, 1, list))
        assertEquals("a page with no list", PinchResult.None, onPage(LibraryView.GRID, 0, -1, emptyList()))
    }

    @Test
    fun aPageStartsAtTheSizeItAlwaysHad() {
        assertEquals("a shelf's books on a phone", 2, PageSize(ShelfPageUiState().size, 3) {}.per)
        assertEquals("and on an open Fold", 5, PageSize(ShelfPageUiState().size, 6) {}.per)
        assertEquals("the shelves on a phone", 2, PageSize(ShelvesUiState().size, 2) {}.per)
        assertEquals("and on an open Fold", 3, PageSize(ShelvesUiState().size, 3) {}.per)
        assertEquals(listOf(3, 2, 1, 1, 1), Options.coverSizes.indices.map(PageSize(1, 2) {}::across))
    }

    @Test
    fun aPinchThatClosedACoverViewOpensTheSameOneAgain() {
        assertEquals(
            PinchResult.View(LibraryView.GRID, size(0)),
            pinch(LibraryView.LIST, 0, 0, 1, cover = LibraryView.GRID)
        )
        val columns = PinchResult.Option(Options.COLUMNS, "6")
        assertEquals(PinchResult.View(LibraryView.COVERS, columns), pinch(LibraryView.LIST, 1, 4, 1))
    }

    @Test
    fun everyStepOutIsUndoneByAStepIn() {
        var at = Triple(LibraryView.CONDENSED, 2, 0)
        val path = mutableListOf(at)
        while (true) {
            val next = at.after(pinchTo(at.first, at.second, at.third, 1, LibraryView.COVERS, across))
            if (next == at) break
            at = next
            path += at
        }
        assertEquals(LibraryView.COVERS to 4, at.first to at.second)
        // Sizes that look the same may differ by name on the way back; what is shown must not.
        fun shown(t: Triple<LibraryView, Int, Int>) =
            t.first to if (t.first == LibraryView.COVERS) across(t.second) else 0
        for (expected in path.dropLast(1).reversed()) {
            at = at.after(pinchTo(at.first, at.second, at.third, -1, LibraryView.COVERS, across))
            assertEquals(shown(expected), shown(at))
        }
    }

    @Test
    fun aBookMorphsFromWhereItStoodAndTheSizeItHad() {
        val morph = GridMorph()
        morph.width = 300f
        val three = GridLook(per = 3, gap = 0f).also { it.rowHeight = 150f }
        morph.show(three)
        assertEquals(1f, morph.t, 0f)
        val two = GridLook(per = 2, gap = 0f)
        morph.step(two, oldRow = 0, newRow = 0)
        assertEquals(0f, morph.t, 0f)
        assertEquals("a row grows by one and a half of what its books widen", 225f, two.rowHeight, 0.01f)
        // Book 3 stood first in the second row of three; it now stands second in the second row of two.
        assertEquals(0f, three.x(3, 300f), 0.01f)
        assertEquals(150f, three.y(3), 0.01f)
        assertEquals(150f, two.x(3, 300f), 0.01f)
        assertEquals(225f, two.y(3), 0.01f)
    }

    @Test
    fun theRowAtTheTopOfThePageKeepsItsPlaceThroughAStep() {
        val morph = GridMorph()
        morph.width = 300f
        val three = GridLook(per = 3, gap = 0f).also { it.rowHeight = 150f }
        morph.show(three)
        // Row 4 of three across is at the top; its first book, number 12, is in row 6 of two across.
        val two = GridLook(per = 2, gap = 0f)
        morph.step(two, oldRow = 4, newRow = 6)
        assertEquals(three.y(12), two.y(12), 0.01f)
        assertEquals(0f, two.y(12), 0.01f)
    }
}
