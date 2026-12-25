package com.flowfolio.feature.library

import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.flowfolio.core.designsystem.reducedMotion
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options

/**
 * The size of what a page shows, for the pages beside the library that have one of their own: a shelf's page and the
 * list of shelves. [index] is into [Options.coverSizes], [base] how many of size 1 fit across, and [onSize] keeps a
 * new one.
 */
internal class PageSize(val index: Int, private val base: Int, val onSize: (Int) -> Unit) {
    /** How many stand in a row now. */
    val per: Int get() = across(index)

    /** Whether more stand in a row than do at size 1. */
    val crowded: Boolean get() = per > base

    fun across(size: Int): Int = booksAcross(base, Options.coverSizes[size])

    /** The size a step of a pinch goes to, bigger ([direction] 1) or smaller (-1); null at the end. */
    fun next(direction: Int): Int? {
        val step = pinchTo(LibraryView.GRID, index, 0, direction, across = ::across, lists = emptyList())
        return (step as? PinchResult.Option)?.value?.toIntOrNull()
    }
}

/**
 * The library's pinch on a page with a [size] of its own: the same steps, the same tick. [lists] says whether the page
 * can also show its books as a list, which the smallest size closes into and the fingers open again ([onList]).
 */
internal fun Modifier.pinchToResize(
    size: PageSize,
    list: Boolean = false,
    lists: Boolean = false,
    onList: (Boolean) -> Unit = {}
): Modifier = pinchToResize(
    view = if (list) LibraryView.LIST else LibraryView.GRID,
    sizeIndex = size.index,
    columns = 0,
    across = size::across,
    onView = { onList(it == LibraryView.LIST) },
    onOption = { _, value -> value.toIntOrNull()?.let(size.onSize) },
    lists = if (lists) listOf(LibraryView.LIST) else emptyList()
)

/** The library's morph ([GridMorph]) for a page's grid; [resting] while no change of size is moving its tiles. */
internal class PageMorph(val grid: GridMorph, val resting: Boolean)

/**
 * Steps the morph as the tiles in a row ([per]) change. The grid's first item is the page's heading and the tiles
 * follow it; the row at the top of the page keeps its first tile and its place.
 */
@Composable
internal fun rememberPageMorph(state: LazyGridState, per: Int, gap: Dp): PageMorph {
    val morph = remember { GridMorph() }
    val still = reducedMotion
    val room = with(LocalDensity.current) { gap.toPx() }
    val shown = remember { intArrayOf(0) }
    var steps by remember { mutableIntStateOf(0) }
    // Before the new layout is first drawn, as in the library ([GridMorphSteps]).
    SideEffect {
        val before = shown[0]
        if (before == per) return@SideEffect
        shown[0] = per
        val look = GridLook(per, room)
        if (before == 0 || still) {
            morph.show(look)
        } else {
            val top = state.firstVisibleItemIndex - HEADING
            val row = top.coerceAtLeast(0) / before
            val newRow = row * before / per
            if (top >= 0) state.requestScrollToItem(HEADING + newRow * per, state.firstVisibleItemScrollOffset)
            morph.step(look, row, newRow)
            steps++
        }
    }
    LaunchedEffect(steps) { morph.settle() }
    val settled by remember { derivedStateOf { morph.t >= 1f } }
    return PageMorph(morph, settled && (shown[0] == per || shown[0] == 0))
}

/** Tells the morph how wide the rows are and how far apart, as soon as they are laid out and before they are drawn. */
internal fun Modifier.measuresRows(state: LazyGridState, morph: GridMorph, per: Int, gap: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        Snapshot.withoutReadObservation {
            val tiles = state.layoutInfo.visibleItemsInfo.filter { it.index >= HEADING }
            tiles.firstOrNull()?.let { first ->
                morph.width = first.size.width * per + gap.toPx() * (per - 1)
                val next = tiles.firstOrNull { it.row > first.row }
                morph.rowMeasured(
                    if (next != null) {
                        (next.offset.y - first.offset.y).toFloat()
                    } else {
                        (first.size.height + state.layoutInfo.mainAxisItemSpacing).toFloat()
                    }
                )
            }
        }
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/**
 * Tile number [at] of a page's grid: moved by [morph] while the size changes, and by the grid itself when tiles come,
 * go or change places. Never by both, or a tile would travel twice.
 */
internal fun LazyGridItemScope.pageTile(morph: PageMorph, at: Int, held: Boolean = false): Modifier = when {
    held -> Modifier
    morph.resting -> Modifier.animateItem()
    else -> Modifier.animateItem(placementSpec = null)
}.then(Modifier.gridMorph(at))

/** The heading takes the grid's first place. */
private const val HEADING = 1
