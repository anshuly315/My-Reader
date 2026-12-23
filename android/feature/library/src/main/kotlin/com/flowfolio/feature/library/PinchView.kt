package com.flowfolio.feature.library

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.unit.dp
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sign

/**
 * Views from the smallest to the biggest books; a pinch out moves toward the grid, a pinch in toward the list. Covers
 * comes before Shelf and Grid: it fits two more books in a row.
 */
private val ZOOM_ORDER = listOf(
    LibraryView.CONDENSED,
    LibraryView.LIST,
    LibraryView.COVERS,
    LibraryView.SHELF,
    LibraryView.GRID
)

/** The views that show covers, where a pinch resizes them before it changes the view. */
private val COVER_VIEWS = setOf(LibraryView.SHELF, LibraryView.GRID, LibraryView.COVERS)

/** One step of a pinch: the fingers 25% further apart (or 20% closer). */
private const val PINCH_STEP = 1.25f
private const val MAX_STEPS = 3
private const val MIN_COLUMNS = 2
private const val MAX_COLUMNS = 6
private const val MAX_ACROSS = 8

/** How far the page follows the fingers while they pinch, before it settles on the new size. */
private const val PREVIEW_MIN = 0.85f
private const val PREVIEW_MAX = 1.15f

/**
 * How many books of size [scale] fit across where [base] of size 1 do. Rounded so that a size below 1 always fits more:
 * rounding down showed the same three across a phone at 0.8 as at 1.
 */
internal fun booksAcross(base: Int, scale: Float): Int {
    val fit = base / scale
    return (if (scale < 1f) ceil(fit) else floor(fit)).toInt().coerceIn(1, MAX_ACROSS)
}

/** The cover sizes worth offering where [base] books of size 1 fit across: the first of any that look the same. */
internal fun coverSizesFor(base: Int): List<Int> =
    Options.coverSizes.indices.distinctBy { booksAcross(base, Options.coverSizes[it]) }

/** What a pinch does to the library when the fingers lift. */
internal sealed interface PinchResult {
    data object None : PinchResult

    data class View(val view: LibraryView) : PinchResult

    /** A layout option to save: [Options.COVER_SIZE] (an index into [Options.coverSizes]) or [Options.COLUMNS]. */
    data class Option(val key: String, val value: String) : PinchResult
}

/** Whole pinch steps in [scale] (the fingers' end distance over their start), toward zero, at most three. */
internal fun pinchSteps(scale: Float): Int {
    if (scale <= 0f) return 0
    return (ln(scale) / ln(PINCH_STEP)).toInt().coerceIn(-MAX_STEPS, MAX_STEPS)
}

/**
 * Pinch to resize (owner, 2026-12-12). Where covers show, a pinch out makes them bigger and a pinch in smaller: the
 * cover size, or the number of columns when Settings fixes it. Past the biggest or smallest size, or in the lists, the
 * pinch moves one view along [ZOOM_ORDER] as it did before. [across] is how many books a size index shows in a row:
 * sizes that look the same are passed over, so every step shows.
 */
internal fun pinchTo(view: LibraryView, sizeIndex: Int, columns: Int, steps: Int, across: (Int) -> Int): PinchResult {
    val resized = if (steps != 0 && view in COVER_VIEWS) resize(sizeIndex, columns, steps, across) else null
    val next = ZOOM_ORDER.getOrNull(ZOOM_ORDER.indexOf(view) + steps.sign)?.takeIf { steps != 0 && it != view }
    return resized ?: next?.let { PinchResult.View(it) } ?: PinchResult.None
}

/** The cover size or column count [steps] pinches away, or null when it is already at its end. */
private fun resize(sizeIndex: Int, columns: Int, steps: Int, across: (Int) -> Int): PinchResult.Option? {
    if (columns > 0) {
        // More columns are smaller books, so a pinch out takes columns away.
        val to = (columns - steps).coerceIn(MIN_COLUMNS, MAX_COLUMNS)
        return if (to == columns) null else PinchResult.Option(Options.COLUMNS, to.toString())
    }
    val sizes = if (steps > 0) sizeIndex + 1..Options.coverSizes.lastIndex else sizeIndex - 1 downTo 0
    // The first size of each look that differs from the one before it, nearest first.
    val looks = sizes.filter { across(it) != across(it - steps.sign) }
    return looks.take(abs(steps)).lastOrNull()?.let { PinchResult.Option(Options.COVER_SIZE, it.toString()) }
}

/** The pinch under way, for the page to follow the fingers; [scale] is 1 when no pinch is. */
@Stable
internal class PinchPreview {
    var scale by mutableFloatStateOf(1f)
    var centre by mutableStateOf(Offset.Unspecified)
}

/** Scales the page with a pinch under way ([PinchPreview]), on an offscreen layer (CLAUDE.md, GPU memory). */
internal fun Modifier.followPinch(preview: PinchPreview): Modifier = graphicsLayer {
    val s = preview.scale.coerceIn(PREVIEW_MIN, PREVIEW_MAX)
    scaleX = s
    scaleY = s
    if (s != 1f) {
        compositingStrategy = CompositingStrategy.Offscreen
        val c = preview.centre
        if (c.isSpecified && size.width > 0f && size.height > 0f) {
            transformOrigin = TransformOrigin(c.x / size.width, c.y / size.height)
        }
    }
}

/**
 * Two fingers on the library resize its covers or change its view ([pinchTo]). One finger passes through untouched;
 * from the second finger on the touches are taken, so a pinch never opens a book or its menu, or scrolls the page. The
 * page follows the fingers a little ([preview]) and the change is made once, when they lift.
 */
@Suppress("LongParameterList")
internal fun Modifier.pinchToResize(
    view: LibraryView,
    sizeIndex: Int,
    columns: Int,
    across: (Int) -> Int,
    onView: (LibraryView) -> Unit,
    onOption: (String, String) -> Unit,
    preview: PinchPreview
): Modifier = composed {
    val current = rememberUpdatedState(Triple(view, sizeIndex, columns))
    val fit = rememberUpdatedState(across)
    val changeView = rememberUpdatedState(onView)
    val changeOption = rememberUpdatedState(onOption)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var start = 0f
            var last = 0f
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val down = event.changes.filter { it.pressed }
                    if (down.size >= 2) {
                        val a = down[0].position
                        val b = down[1].position
                        last = hypot(a.x - b.x, a.y - b.y)
                        if (start == 0f) start = last
                        if (start > 0f) {
                            preview.centre = (a + b) / 2f
                            preview.scale = last / start
                        }
                    }
                    if (start > 0f) event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            } finally {
                preview.scale = 1f
            }
            if (start > 0f) {
                val (v, size, cols) = current.value
                when (val result = pinchTo(v, size, cols, pinchSteps(last / start), fit.value)) {
                    PinchResult.None -> Unit
                    is PinchResult.View -> changeView.value(result.view)
                    is PinchResult.Option -> changeOption.value(result.key, result.value)
                }
            }
        }
    }
}

/** How far one finger travels sideways for a swipe to change the chip. */
private val SWIPE_DISTANCE = 72.dp

/** A swipe must go at least this many times further sideways than up or down. */
private const val SWIPE_SLANT = 2f

/**
 * A swipe left or right across the library moves to the next or previous chip (owner, 2026-12-12). A swipe along a
 * shelf row or the chips still scrolls them, a vertical drag scrolls the page, and two fingers are a pinch.
 */
internal fun Modifier.swipeBetweenFilters(
    filters: List<LibraryFilter>,
    current: LibraryFilter,
    enabled: Boolean,
    onFilter: (LibraryFilter) -> Unit
): Modifier = composed {
    val state = rememberUpdatedState(Triple(filters, current, enabled))
    val change = rememberUpdatedState(onFilter)
    pointerInput(Unit) {
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            var travel = Offset.Zero
            var taken = false
            var claimed = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
                if (event.changes.count { it.pressed } > 1) taken = true
                val finger = event.changes.firstOrNull { it.id == first.id }
                if (finger == null) {
                    taken = true
                } else {
                    travel += finger.positionChangeIgnoreConsumed()
                    // A child that takes a sideways move (a shelf row's or the chips' scroll, a book's drag) keeps it.
                    // The page's own scroll may take a slightly slanted swipe too; the slant test below decides that.
                    if (finger.pressed && finger.isConsumed && !claimed) {
                        claimed = true
                        if (abs(travel.x) > abs(travel.y)) taken = true
                    }
                }
            } while (event.changes.any { it.pressed })
            val (list, at, on) = state.value
            val sideways = abs(travel.x) >= SWIPE_DISTANCE.toPx() && abs(travel.x) >= abs(travel.y) * SWIPE_SLANT
            if (on && !taken && sideways) {
                val next = list.indexOf(at) + if (travel.x < 0f) 1 else -1
                list.getOrNull(next)?.let(change.value)
            }
        }
    }
}
