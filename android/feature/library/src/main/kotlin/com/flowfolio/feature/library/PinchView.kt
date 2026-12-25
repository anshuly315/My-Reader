package com.flowfolio.feature.library

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.flowfolio.core.designsystem.rememberTick
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sign

/** The views that show covers, where a pinch resizes them before it changes the view. */
internal val COVER_VIEWS =
    setOf(LibraryView.SHELF, LibraryView.GRID, LibraryView.COVERS, LibraryView.CARDS, LibraryView.BOOKCASE)

/**
 * The views made of shelves. A pinch resizes their books and leaves it at that: closed past the smallest size into the
 * list, the shelves were gone, and opening the fingers again gave Covers (owner, 2026-12-25).
 */
internal val SHELVED = setOf(LibraryView.BOOKCASE, LibraryView.SHELF)

/** The lists the library's covers close into past their smallest size, the nearest first. */
private val LISTS = listOf(LibraryView.LIST, LibraryView.CONDENSED)

/**
 * One step of a pinch: the fingers 18% further apart (or as much closer). Small enough that the page answers the hand
 * at once; a longer step left a stretch of the pinch in which nothing happened.
 */
private const val PINCH_STEP = 1.18f

/**
 * A step counts from a hair before its mark, so fingers that come back to exactly where they started undo the last
 * step too, whatever the rounding.
 */
private const val STEP_NEAR = 0.995f
internal const val MIN_COLUMNS = 2
internal const val MAX_COLUMNS = 6
private const val MAX_ACROSS = 8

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

/** What one step of a pinch does to the library. */
internal sealed interface PinchResult {
    data object None : PinchResult

    /** A change of view; into a cover view it comes with the smallest size ([sized]), the first step of the covers. */
    data class View(val view: LibraryView, val sized: Option? = null) : PinchResult

    /** A layout option to save: [Options.COVER_SIZE] (an index into [Options.coverSizes]) or [Options.COLUMNS]. */
    data class Option(val key: String, val value: String) : PinchResult
}

/**
 * Counts a pinch's steps while the fingers move. Each step is counted from where the last one was made, so closing the
 * fingers by as much as they opened always undoes it. A step that could not be made (the biggest or smallest size) is
 * not [taken], which leaves the reference where it was: spreading back from the end then changes nothing.
 */
internal class PinchSteps(start: Float) {
    private var reference = start

    /** 1 when the fingers, now [distance] apart, have opened a step, -1 when they have closed one, else 0. */
    fun due(distance: Float): Int = when {
        reference <= 0f -> 0
        distance >= reference * PINCH_STEP * STEP_NEAR -> 1
        distance * STEP_NEAR <= reference / PINCH_STEP -> -1
        else -> 0
    }

    /** The step in [direction] was made: the next is counted from here. */
    fun taken(direction: Int) {
        reference = if (direction > 0) reference * PINCH_STEP else reference / PINCH_STEP
    }
}

/**
 * Pinch to resize (owner, 2026-12-12), one step of it: [direction] is 1 for fingers parting, -1 for closing. The
 * sizes run in one line, as in Strata (owner, 2026-12-23): the condensed list, the list, then the covers from their
 * smallest to their biggest. So closing the fingers always undoes what parting them did. Past the smallest covers
 * comes the list; out of the list come the covers ([cover]: the cover view this pinch left, or Covers) at their
 * smallest. At either end nothing happens, and a view made of shelves ([SHELVED]) has no list at its end. [across] is
 * how many books a size index shows in a row: sizes that look the same are passed over, so every step shows. [lists]
 * are the lists the page has, the nearest to the covers first.
 */
@Suppress("LongParameterList")
internal fun pinchTo(
    view: LibraryView,
    sizeIndex: Int,
    columns: Int,
    direction: Int,
    cover: LibraryView = LibraryView.COVERS,
    across: (Int) -> Int,
    lists: List<LibraryView> = LISTS
): PinchResult {
    // Past the covers comes the first list (they stand at -1), and past a list the next.
    val at = lists.indexOf(view)
    val smaller = lists.getOrNull(at + 1).takeIf { direction < 0 && view !in SHELVED }
    val closed = smaller?.let { PinchResult.View(it) } ?: PinchResult.None
    return when {
        direction == 0 -> PinchResult.None
        view in COVER_VIEWS -> resize(sizeIndex, columns, direction.sign, across) ?: closed
        direction < 0 -> closed
        at > 0 -> PinchResult.View(lists[at - 1])
        else -> PinchResult.View(cover, smallest(columns))
    }
}

/** The smallest covers: the most columns where Settings fixes them, else the first cover size. */
private fun smallest(columns: Int): PinchResult.Option = if (columns > 0) {
    PinchResult.Option(Options.COLUMNS, MAX_COLUMNS.toString())
} else {
    PinchResult.Option(Options.COVER_SIZE, "0")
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

/**
 * Two fingers on the library resize its covers or change its view ([pinchTo]). One finger passes through untouched;
 * from the second finger on the touches are taken until both lift, so a pinch never opens a book or its menu, or
 * scrolls the page. Each step is made as the fingers cross it ([PinchSteps]), with a light tick; nothing happens
 * between steps and nothing is left to happen when they lift.
 */
@Suppress("LongParameterList")
internal fun Modifier.pinchToResize(
    view: LibraryView,
    sizeIndex: Int,
    columns: Int,
    across: (Int) -> Int,
    onView: (LibraryView) -> Unit,
    onOption: (String, String) -> Unit,
    lists: List<LibraryView> = LISTS
): Modifier = composed {
    val current = rememberUpdatedState(Triple(view, sizeIndex, columns))
    val fit = rememberUpdatedState(across)
    val changeView = rememberUpdatedState(onView)
    val changeOption = rememberUpdatedState(onOption)
    val tick = rememberTick()
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val pinch = LivePinch(current.value, fit.value, lists) { result ->
                if (result is PinchResult.View) {
                    changeView.value(result.view)
                    result.sized?.let { changeOption.value(it.key, it.value) }
                } else if (result is PinchResult.Option) {
                    changeOption.value(result.key, result.value)
                }
                tick()
            }
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val down = event.changes.filter { it.pressed }
                if (down.size >= 2) pinch.move(down[0].position, down[1].position)
                if (pinch.begun) event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}

/**
 * One pinch on the library, from the second finger down until both lift. It keeps its own count of where the library
 * [stands] (view, cover size, columns), moved on by each step it makes, so a step never waits for the screen to catch
 * up and none is dropped; [change] makes each one.
 */
private class LivePinch(
    private var stands: Triple<LibraryView, Int, Int>,
    private val across: (Int) -> Int,
    private val lists: List<LibraryView>,
    private val change: (PinchResult) -> Unit
) {
    private var steps: PinchSteps? = null

    /** The cover view this pinch closed into the list, to open again if the fingers part. */
    private var left: LibraryView? = null

    val begun: Boolean get() = steps != null

    fun move(a: Offset, b: Offset) {
        val apart = hypot(a.x - b.x, a.y - b.y)
        val counting = steps ?: PinchSteps(apart).also { steps = it }
        val direction = counting.due(apart)
        val (view, size, columns) = stands
        val result = pinchTo(view, size, columns, direction, left ?: LibraryView.COVERS, across, lists)
        if (result != PinchResult.None) {
            if (view in COVER_VIEWS && result is PinchResult.View) left = view
            stands = stands.after(result)
            counting.taken(direction)
            change(result)
        }
    }
}

/** Where the library stands (view, cover size, columns) once [result] has been made. */
internal fun Triple<LibraryView, Int, Int>.after(result: PinchResult): Triple<LibraryView, Int, Int> = when (result) {
    PinchResult.None -> this

    is PinchResult.View -> copy(first = result.view).let { if (result.sized != null) it.after(result.sized) else it }

    is PinchResult.Option -> {
        val value = result.value.toIntOrNull()
        when {
            value == null -> this
            result.key == Options.COVER_SIZE -> copy(second = value)
            else -> copy(third = value)
        }
    }
}
