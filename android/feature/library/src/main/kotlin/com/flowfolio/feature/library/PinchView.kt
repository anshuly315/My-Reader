package com.flowfolio.feature.library

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.reducedMotion
import com.flowfolio.core.designsystem.rememberTick
import com.flowfolio.core.model.LibraryView
import com.flowfolio.core.model.Options
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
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
private const val MIN_COLUMNS = 2
private const val MAX_COLUMNS = 6
private const val MAX_ACROSS = 8

/** How far the page follows the fingers while they pinch, before it settles on the new size. */
private const val PREVIEW_MIN = 0.85f
private const val PREVIEW_MAX = 1.15f

/** A step's morph (Poweramp's is 0.3 to 0.6 s), and how far from its own size the new layout may start. */
private const val MORPH_MS = 320

/** How long the page waits for a step's layout before it follows the fingers again regardless. */
private const val HOLD_MS = 600L
private const val MORPH_MIN = 0.7f
private const val MORPH_MAX = 1.6f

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

    data class View(val view: LibraryView) : PinchResult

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

    /** How far the fingers have moved since the last step, as a scale for the page to follow. */
    fun scale(distance: Float): Float = if (reference > 0f) distance / reference else 1f
}

/**
 * Pinch to resize (owner, 2026-12-12). Where covers show, a pinch out makes them bigger and a pinch in smaller: the
 * cover size, or the number of columns when Settings fixes it. Past the biggest or smallest size, or in the lists, the
 * pinch moves one view along [ZOOM_ORDER] as it did before. [across] is how many books a size index shows in a row:
 * sizes that look the same are passed over, so every step shows.
 *
 * One pinch does one kind of thing, so that closing the fingers always undoes what opening them did: once it has
 * resized, [views] is false and the ends of the sizes do nothing; once it has changed the view, [views] is true and it
 * only moves along the views. Null is a pinch that has done nothing yet.
 */
@Suppress("LongParameterList")
internal fun pinchTo(
    view: LibraryView,
    sizeIndex: Int,
    columns: Int,
    steps: Int,
    views: Boolean? = null,
    across: (Int) -> Int
): PinchResult {
    if (steps == 0) return PinchResult.None
    val resized = if (views != true && view in COVER_VIEWS) resize(sizeIndex, columns, steps, across) else null
    val next = ZOOM_ORDER.getOrNull(ZOOM_ORDER.indexOf(view) + steps.sign)?.takeIf { views != false && it != view }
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

/**
 * How many times wider a cover is in [now] than it was in [before]: the books across before over the books across
 * now. 1 when the view itself changed, or is a list: there is no size to carry over, and the swap is instant.
 */
internal fun coverGrowth(
    before: Triple<LibraryView, Int, Int>,
    now: Triple<LibraryView, Int, Int>,
    across: (Int) -> Int
): Float {
    if (before.first != now.first || now.first !in COVER_VIEWS) return 1f
    fun row(of: Triple<LibraryView, Int, Int>) = if (of.third > 0) of.third else across(of.second)
    val was = row(before)
    val isNow = row(now)
    return if (was > 0 && isNow > 0) was.toFloat() / isNow else 1f
}

/**
 * The layout a step asked for ([now]: view, size, columns) is on screen. The page lets go of the size it was held at,
 * and the covers morph from the size they were into the size they are: each row as a scaled picture, which costs a
 * frame nothing, where laying the page out again each frame would. With motion reduced the swap is instant.
 */
@Composable
private fun StepMorph(preview: PinchPreview, now: Triple<LibraryView, Int, Int>, across: (Int) -> Int) {
    val still = reducedMotion
    val shown = remember { arrayOf(now) }
    var morphs by remember { mutableIntStateOf(0) }
    // Before the new layout is first drawn, so that it is never seen at its own size and then at the old one.
    SideEffect {
        val before = shown[0]
        if (before != now) {
            shown[0] = now
            val was = preview.follows * preview.morph
            val stepped = preview.holding
            preview.landed()
            val grew = if (stepped && !still) coverGrowth(before, now, across) else 1f
            preview.morph = if (grew == 1f) 1f else (was / grew / preview.follows).coerceIn(MORPH_MIN, MORPH_MAX)
            morphs++
        }
    }
    LaunchedEffect(morphs) {
        if (preview.morph != 1f) {
            animate(preview.morph, 1f, animationSpec = tween(MORPH_MS, easing = Motion.Emphasized)) { value, _ ->
                preview.morph = value
            }
        }
    }
}

/**
 * The pinch under way, for the page to follow the fingers; [scale] is 1 when no pinch is. When a step is made the page
 * waits as it is ([hold]) until the new layout is on screen ([landed]) and then starts again from 1, so the old layout
 * is never shown snapping back first.
 */
@Stable
internal class PinchPreview {
    var scale by mutableFloatStateOf(1f)
        private set
    var centre by mutableStateOf(Offset.Unspecified)
    private var live = 1f

    /**
     * What is left of a step's morph: the new rows of books start drawn as large as the old covers were and grow or
     * shrink into their own size ([pinchMorph]), so a step reads as the covers changing size, not as one page swapped
     * for another. The title and search above them keep still.
     */
    var morph by mutableFloatStateOf(1f)

    /** How far the whole page follows the fingers now. */
    val follows: Float get() = scale.coerceIn(PREVIEW_MIN, PREVIEW_MAX)

    /** Whether a step has been made and its layout has not arrived yet. */
    var holding = false
        private set

    fun follow(to: Float) {
        live = to
        if (!holding) scale = to
    }

    fun hold() {
        holding = true
    }

    fun landed() {
        if (!holding) return
        holding = false
        scale = live
    }

    /** The fingers have lifted. A morph under way finishes on its own. */
    fun rest() {
        holding = false
        live = 1f
        scale = 1f
    }
}

/** Scales the page with a pinch under way ([PinchPreview]), on an offscreen layer (CLAUDE.md, GPU memory). */
internal fun Modifier.followPinch(preview: PinchPreview): Modifier = graphicsLayer {
    val s = preview.follows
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

/** The library's pinch, for its rows of books to morph with ([pinchMorph]); null outside the library's page. */
internal val LocalPinchPreview = staticCompositionLocalOf<PinchPreview?> { null }

/**
 * Draws a row of books at the size a pinch step is morphing from ([PinchPreview.morph]): scaled from its left edge, and
 * moved so that the rows keep their distance from the fingers, as if the grid itself were growing. Drawing only: the
 * row is laid out once, at its new size.
 */
internal fun Modifier.pinchMorph(): Modifier = composed {
    val preview = LocalPinchPreview.current ?: return@composed this
    val top = remember { floatArrayOf(0f) }
    onPlaced { top[0] = it.positionInParent().y }.graphicsLayer {
        val m = preview.morph
        if (m != 1f) {
            scaleX = m
            scaleY = m
            transformOrigin = TransformOrigin(0f, 0f)
            val anchor = if (preview.centre.isSpecified) preview.centre.y else 0f
            translationY = (top[0] - anchor) * (m - 1f)
        }
    }
}

/**
 * Two fingers on the library resize its covers or change its view ([pinchTo]). One finger passes through untouched;
 * from the second finger on the touches are taken until both lift, so a pinch never opens a book or its menu, or
 * scrolls the page. Each step is made as the fingers cross it ([PinchSteps]), with a light tick, and the page follows
 * the fingers a little in between ([preview]); nothing is left to happen when they lift.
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
    val tick = rememberTick()
    StepMorph(preview, Triple(view, sizeIndex, columns), fit.value)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val pinch = LivePinch(preview, current.value, fit.value) { result ->
                when (result) {
                    PinchResult.None -> Unit
                    is PinchResult.View -> changeView.value(result.view)
                    is PinchResult.Option -> changeOption.value(result.key, result.value)
                }
                tick()
            }
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val down = event.changes.filter { it.pressed }
                    if (down.size >= 2) pinch.move(down[0].position, down[1].position, down[0].uptimeMillis)
                    if (pinch.begun) event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            } finally {
                pinch.lift()
            }
        }
    }
}

/**
 * One pinch on the library, from the second finger down until both lift. It keeps its own count of where the library
 * [stands] (view, cover size, columns), moved on by each step it makes, so a step never waits for the screen to catch
 * up and none is dropped; [change] makes each one.
 */
private class LivePinch(
    private val preview: PinchPreview,
    private var stands: Triple<LibraryView, Int, Int>,
    private val across: (Int) -> Int,
    private val change: (PinchResult) -> Unit
) {
    private var steps: PinchSteps? = null
    private var views: Boolean? = null
    private var heldAt = 0L

    val begun: Boolean get() = steps != null

    fun move(a: Offset, b: Offset, time: Long) {
        val apart = hypot(a.x - b.x, a.y - b.y)
        val counting = steps ?: PinchSteps(apart).also { steps = it }
        // The page waits as it is for a step's layout, but not for ever.
        if (preview.holding && time - heldAt > HOLD_MS) preview.landed()
        val direction = counting.due(apart)
        val (view, size, columns) = stands
        val result = pinchTo(view, size, columns, direction, views, across)
        if (result != PinchResult.None) {
            if (views == null) views = result is PinchResult.View
            stands = stands.after(result)
            counting.taken(direction)
            preview.hold()
            heldAt = time
            change(result)
        }
        preview.centre = (a + b) / 2f
        preview.follow(counting.scale(apart))
    }

    fun lift() = preview.rest()
}

/** Where the library stands (view, cover size, columns) once [result] has been made. */
internal fun Triple<LibraryView, Int, Int>.after(result: PinchResult): Triple<LibraryView, Int, Int> = when (result) {
    PinchResult.None -> this

    is PinchResult.View -> copy(first = result.view)

    is PinchResult.Option -> {
        val value = result.value.toIntOrNull()
        when {
            value == null -> this
            result.key == Options.COVER_SIZE -> copy(second = value)
            else -> copy(third = value)
        }
    }
}
