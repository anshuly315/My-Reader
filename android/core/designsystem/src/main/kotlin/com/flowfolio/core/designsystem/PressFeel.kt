package com.flowfolio.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

/** Whether cards and tiles dip when pressed (Settings → Appearance → Press feel; on by default). */
val LocalPressFeel = compositionLocalOf { true }

/**
 * A press you can feel (idea from Lede): while a finger is down the card shrinks a little and springs back when let
 * go. It only watches the touch, so the card's own click, long press and scrolling behave exactly as before.
 */
@Composable
fun Modifier.pressFeel(): Modifier {
    if (!LocalPressFeel.current) return this
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (down) PRESSED else 1f,
        spring(dampingRatio = DAMPING, stiffness = STIFFNESS),
        label = "press"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                down = true
                waitForUpOrCancellation()
                down = false
            }
        }
}

private const val PRESSED = 0.97f
private const val DAMPING = 0.55f
private const val STIFFNESS = 600f
