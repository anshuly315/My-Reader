package com.flowfolio.feature.library

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.reducedMotion
import com.flowfolio.core.model.LibraryView
import kotlinx.coroutines.delay

/**
 * One way the books have been laid out: [per] to a row with [gap] between them. In a grid the books wrap, row after
 * row; on a shelf ([wraps] false) they stand in one row that slides sideways. Where a book stands is worked out from
 * its number alone, so a book's old place is known without the old layout still being there.
 */
internal class GridLook(val per: Int, val gap: Float, val wraps: Boolean = true) {
    /** The row whose top the page kept still when this look came, and where that top is among the looks. */
    var anchorRow = 0
    var shift = 0f
    var rowHeight = 0f

    fun pitch(width: Float): Float = (width + gap) / per

    fun tile(width: Float): Float = pitch(width) - gap

    /** Along a shelf the row itself slides its books ([morphSpec]); only a grid's books are moved here. */
    fun x(book: Int, width: Float): Float = if (wraps) book % per * pitch(width) else 0f

    fun y(book: Int): Float = if (wraps) (book / per - anchorRow) * rowHeight + shift else 0f
}

/**
 * The morph of a change of cover size, as Poweramp and Strata have it (owner, 2026-12-23): the books are laid out at
 * their new size at once, and each is only drawn at the size and place it had, growing or shrinking from its own
 * corner while it slides to where it now stands. Drawing only, so a frame of it costs no layout, and no book leaves
 * the grid's own space. A step that comes while the last still settles carries on from what is on screen.
 */
@Stable
internal class GridMorph {
    /** How far the morph has come: 0 the books as they were, 1 as they are. */
    var t by mutableFloatStateOf(1f)
        private set

    /** Counts the steps, for rows that slide up or down with them ([morphSlide]). */
    var steps = 0
        private set

    /** What was left of the step before when this one came. */
    var carry = 0f
        private set

    /** The room the books have across, between the page's margins. */
    var width = 0f
    private var live: GridLook? = null
    private var from: List<Pair<GridLook, Float>> = emptyList()

    /** The books are shown as [look] with nothing to morph from: the first time, or after a change of view. */
    fun show(look: GridLook) {
        live = look
        from = emptyList()
        t = 1f
    }

    /**
     * The books are now laid out as [look]. [oldRow] of the look before and [newRow] of this one hold the same book
     * and keep the same place on the page; the morph starts from what is on screen.
     */
    fun step(look: GridLook, oldRow: Int, newRow: Int) {
        val was = live ?: return show(look)
        val older = from.map { it.first to it.second * (1f - t) }.filter { it.second > FAINT }
        val shown = older + (was to t.coerceAtLeast(0f))
        val total = shown.sumOf { it.second.toDouble() }.toFloat().takeIf { it > 0f } ?: return show(look)
        // The looks share one measure of up and down; moving its origin to the new anchor moves every look alike.
        val moved = (oldRow - was.anchorRow) * was.rowHeight
        shown.forEach { if (it.first !== was) it.first.shift -= moved }
        was.anchorRow = oldRow
        look.anchorRow = newRow
        look.shift = was.shift
        look.rowHeight = was.rowHeight + (look.tile(width) - was.tile(width)) * COVER_SHAPE
        carry = 1f - t
        from = shown.map { it.first to it.second / total }
        live = look
        steps++
        t = 0f
    }

    /** A row of the look now shown is [height] tall. */
    fun rowMeasured(height: Float) {
        live?.rowHeight = height
    }

    suspend fun settle() {
        if (t < 1f) animate(t, 1f, animationSpec = morphSpec()) { value, _ -> t = value }
    }

    /** Draws book number [book] at the size and place the morph has it at now. */
    fun place(book: Int, layer: GraphicsLayerScope) {
        val left = 1f - t
        val now = live?.takeIf { width > 0f && it.rowHeight > 0f }
        if (left <= 0f || now == null) return
        var dx = 0f
        var dy = 0f
        var size = 0f
        from.forEach { (look, weight) ->
            dx += weight * (look.x(book, width) - now.x(book, width))
            dy += weight * (look.y(book) - now.y(book))
            size += weight * look.tile(width)
        }
        val scale = 1f + (size / now.tile(width) - 1f) * left
        layer.transformOrigin = TransformOrigin(0f, 0f)
        layer.scaleX = scale
        layer.scaleY = scale
        layer.translationX = dx * left
        layer.translationY = dy * left
    }

    private companion object {
        /** Too little of an old look left to draw. */
        const val FAINT = 0.02f

        /** A cover is half as tall again as it is wide, so a row grows by that much of what its books widen. */
        const val COVER_SHAPE = 1.5f
    }
}

private const val MORPH_MS = 320

/** The curve of the morph. A shelf's row slides its books on the same one, so size and place move together. */
internal fun <T> morphSpec(): FiniteAnimationSpec<T> = tween(MORPH_MS, easing = Motion.Emphasized)

/** The library's morph, for its books to draw themselves by; null outside the library's page. */
internal val LocalGridMorph = staticCompositionLocalOf<GridMorph?> { null }

/** Draws book number [book] of a grid or a shelf row where the morph has it ([GridMorph.place]). */
internal fun Modifier.gridMorph(book: Int): Modifier = composed {
    val morph = LocalGridMorph.current ?: return@composed this
    graphicsLayer { morph.place(book, this) }
}

/**
 * Slides a shelf's heading or its row to where a change of size moved it, with the morph, instead of jumping there:
 * the rows above it have grown or shrunk.
 */
internal fun Modifier.morphSlide(): Modifier = composed {
    val morph = LocalGridMorph.current ?: return@composed this
    val mark = remember { SlideMark() }
    onPlaced {
        val top = it.positionInParent().y
        if (mark.step != morph.steps) {
            val before = if (mark.step == morph.steps - 1) mark.moved * morph.carry else 0f
            mark.moved = if (mark.placed) mark.top - top + before else 0f
            mark.step = morph.steps
        }
        mark.top = top
        mark.placed = true
    }.graphicsLayer {
        val left = 1f - morph.t
        if (left > 0f && mark.step == morph.steps) translationY = mark.moved * left
    }
}

private class SlideMark {
    var top = 0f
    var moved = 0f
    var step = 0
    var placed = false
}

/**
 * Starts the morph when the books' size changes within one view ([view], [per] to a row; [wraps] for a grid, not for
 * the shelves' rows). In a grid the row at the top of the page keeps its first book and its place, so the books under
 * the fingers stay under them. A change of view is a swap, with nothing to morph from; so is the size a pinch sets
 * with it, which arrives a moment later.
 */
@Composable
internal fun GridMorphSteps(morph: GridMorph, list: LazyListState, view: LibraryView, per: Int, wraps: Boolean) {
    val still = reducedMotion
    val gap = with(LocalDensity.current) { (if (view == LibraryView.CARDS) CARD_GAP else rowGap(per)).toPx() }
    val shown = remember { arrayOf<Triple<LibraryView, Int, Boolean>?>(null) }
    val fresh = remember { booleanArrayOf(false) }
    var morphs by remember { mutableIntStateOf(0) }
    // Before the new layout is first drawn, so that it is never seen at its own size and then at the old one.
    SideEffect {
        val before = shown[0]
        val now = Triple(view, per, wraps)
        if (before == now) return@SideEffect
        shown[0] = now
        val look = GridLook(per, gap, wraps)
        val swapped = before == null || before.first != view || before.third != wraps
        if (swapped) fresh[0] = true
        if (before == null || fresh[0] || still) {
            morph.show(look)
        } else {
            morph.stepKeepingTheTop(look, list, before.second)
            morphs++
        }
    }
    LaunchedEffect(view, wraps) {
        delay(ENTER_MS)
        fresh[0] = false
    }
    LaunchedEffect(morphs) { morph.settle() }
}

/**
 * Steps to [look] from [perBefore] books a row. In a grid the row at the top of the page keeps its first book: the
 * page is scrolled to the row that book now stands in, by as much as it was scrolled into the old one.
 */
private fun GridMorph.stepKeepingTheTop(look: GridLook, list: LazyListState, perBefore: Int) {
    val row = if (look.wraps) list.topGridRow() else null
    val newRow = if (row != null) row.second * perBefore / look.per else 0
    if (row != null && row.second != newRow) {
        list.requestScrollToItem(row.first - row.second + newRow, list.firstVisibleItemScrollOffset)
    }
    step(look, row?.second ?: 0, newRow)
}

/** How long after a change of view a change of size still belongs to it. */
private const val ENTER_MS = 250L

/** The list index and the row number of the grid row at the top of the page; null when the grid starts lower down. */
private fun LazyListState.topGridRow(): Pair<Int, Int>? {
    val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return null
    val row = (first.key as? String)?.takeIf { it.startsWith(GRID_ROW) }?.removePrefix(GRID_ROW)?.toIntOrNull()
    return row?.let { first.index to it }
}

/** The key of the library grid's rows, before each row's number. */
internal const val GRID_KEY = "grid"
private const val GRID_ROW = "$GRID_KEY-"

/** The library page's morph: steps it as [state]'s view and the books per row ([perRow]) change. */
@Composable
internal fun rememberLibraryMorph(state: LibraryUiState, list: LazyListState, perRow: Int): GridMorph {
    val morph = remember { GridMorph() }
    val shelves = state.view == LibraryView.SHELF && state.filter == LibraryFilter.ALL
    GridMorphSteps(morph, list, state.view, if (state.view == LibraryView.COVERS) perRow + 2 else perRow, !shelves)
    return morph
}
