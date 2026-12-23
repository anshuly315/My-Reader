package com.flowfolio.feature.library

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.unit.dp
import kotlin.math.abs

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
