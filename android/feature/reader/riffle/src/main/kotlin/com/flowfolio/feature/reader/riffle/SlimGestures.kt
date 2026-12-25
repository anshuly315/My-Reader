package com.flowfolio.feature.reader.riffle

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The slim line's touches (owner, 2026-12-25). A drag from anywhere on it moves the knob by as much as the finger
 * moves, so the place never jumps to the finger; a tap goes to the place tapped (or the bookmark there), and leaves a
 * return point behind, so a tap by mistake costs nothing; holding still sets a return point. A pull down is left for
 * the bar, which it puts away.
 */
internal fun Modifier.slimGestures(state: RiffleScrubberState, events: RiffleEvents): Modifier =
    pointerInput(state, events) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            events.onInteraction()
            val g = state.geometry ?: return@awaitEachGesture
            when (withTimeoutOrNull(DETOUR_HOLD_MS) { firstMove(down) }) {
                null -> holdHere(down, state, events)
                SlimTouch.DRAG -> drag(down, state, g, events)
                SlimTouch.TAP -> state.tappedAt(down.position, g, events)
                SlimTouch.OTHER -> Unit
            }
        }
    }

private enum class SlimTouch { TAP, DRAG, OTHER }

/** What the touch turns out to be once it lifts or moves past the slop. */
private suspend fun AwaitPointerEventScope.firstMove(down: PointerInputChange): SlimTouch {
    var touch: SlimTouch? = null
    while (touch == null) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
        touch = when {
            change == null || change.isConsumed -> SlimTouch.OTHER
            !change.pressed -> SlimTouch.TAP
            abs(change.position.x - down.position.x) > viewConfiguration.touchSlop -> SlimTouch.DRAG
            abs(change.position.y - down.position.y) > viewConfiguration.touchSlop -> SlimTouch.OTHER
            else -> null
        }
        if (touch == SlimTouch.TAP || touch == SlimTouch.DRAG) change?.consume()
    }
    return touch
}

private fun RiffleScrubberState.tappedAt(at: Offset, g: StripGeometry, events: RiffleEvents) {
    val near = FlagStacking.HIT_HALF_WIDTH_DP * g.density
    val stack = stacks.map { it.stack }
        .minByOrNull { abs(mapping.xOf(book.unitOf(it.flags.first().page), g.x0, g.x1) - at.x) }
        ?.takeIf { at.y < g.top && abs(mapping.xOf(book.unitOf(it.flags.first().page), g.x0, g.x1) - at.x) <= near }
    val unit = mapping.unitAtX(at.x, g.x0, g.x1)
    when {
        stack != null && stack.count > 1 -> openStack = stack

        stack != null -> events.onFlag(stack.flags.first())

        unit != currentUnit -> {
            if (detourUnit == null) markDetour(events)
            events.onGoTo(unit)
        }
    }
}

/** Sets the return point (owner, M5) at the page being read. */
internal fun RiffleScrubberState.markDetour(events: RiffleEvents) {
    detourUnit = currentUnit
    events.onDetour(currentUnit)
}
