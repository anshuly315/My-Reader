package com.flowfolio.feature.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.glass
import com.flowfolio.core.designsystem.reducedMotion
import com.flowfolio.core.model.ReaderText
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pinching an EPUB page changes the text size (owner decision, 2026-10-16): while the fingers move, the page grows and
 * shrinks under them and the size the pinch would set shows on it; letting go sets it, and the book is laid out again
 * at the reader's place. The page stays at the size the fingers left it until the new pages are drawn, so nothing
 * jumps back in between. Pinching on a PDF zooms instead.
 */
@Stable
internal class TextPinch(private val apply: (Int) -> Unit) {
    private var start = ReaderText.DEFAULT_SIZE_SP
    private var scale = 1f

    /** The size the pinch would set, while pinching; null otherwise. */
    var preview by mutableStateOf<Int?>(null)
        private set

    /** How much larger or smaller the page is drawn: under the fingers while pinching, 1 at rest. */
    var shown by mutableFloatStateOf(1f)
        private set

    /** The page is drawn larger or smaller than it is: what is printed over it (the page number) steps aside. */
    val resized: Boolean by derivedStateOf { shown != 1f }

    /** [shown] is followed at once (the fingers, or new pages arriving) rather than eased to. */
    var instant by mutableStateOf(true)
        private set

    /** The fingers have lifted on a new size and the book is being laid out: the page waits as they left it. */
    var holding by mutableStateOf(false)
        private set

    fun begin(sizeSp: Int) {
        if (preview != null) return
        start = sizeSp
        scale = 1f
        preview = sizeSp
        holding = false
        instant = true
        shown = 1f
    }

    fun pinch(zoom: Float) {
        scale *= zoom
        preview = sizeFor(start, scale)
        shown = scale.coerceIn(ReaderText.MIN_SIZE_SP / start.toFloat(), ReaderText.MAX_SIZE_SP / start.toFloat())
    }

    fun end() {
        val size = preview ?: return
        preview = null
        instant = false
        if (size != start) {
            // Ease to exactly the size chosen: the new pages will be that much larger or smaller.
            shown = size / start.toFloat()
            holding = true
            apply(size)
        } else {
            shown = 1f
        }
    }

    /** The new pages are drawn (or a moment has passed): the page is itself again. */
    fun settled() {
        if (!holding) return
        holding = false
        instant = true
        shown = 1f
    }

    companion object {
        /** The text size a pinch of [scale] makes of [startSp], kept within the allowed sizes. */
        fun sizeFor(startSp: Int, scale: Float): Int =
            (startSp * scale).roundToInt().coerceIn(ReaderText.MIN_SIZE_SP, ReaderText.MAX_SIZE_SP)
    }
}

@Composable
internal fun rememberTextPinch(viewModel: ReaderViewModel): TextPinch =
    remember(viewModel) { TextPinch(viewModel::setTextSize) }

/** True while a pinch has the page drawn larger or smaller than it is. */
internal val LocalPageResized = compositionLocalOf { false }

/**
 * Draws the pages as large as the pinch has them, from the top of the page, where the text will still start once it is
 * laid out again. No layer at rest.
 */
@Composable
internal fun Modifier.textPinchScale(pinch: TextPinch): Modifier {
    val scale by animateFloatAsState(
        pinch.shown,
        if (pinch.instant || reducedMotion) snap() else Motion.springSpec(),
        label = "textPinch"
    )
    if (scale == 1f) return this
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin(CENTRE, 0f)
    }
}

/** Lets the page go once the book has been laid out at the pinch's size and its pages are drawn. */
@Composable
internal fun TextPinchSettle(pinch: TextPinch, viewModel: ReaderViewModel) {
    LaunchedEffect(pinch.holding) {
        if (!pinch.holding) return@LaunchedEffect
        val before = viewModel.layoutRevision.value
        withTimeoutOrNull(HOLD_MS) {
            viewModel.layoutRevision.first { it != before }
            viewModel.relayingOut.first { !it }
        }
        pinch.settled()
    }
}

private const val CENTRE = 0.5f

/** Longer than a layout takes; a pinch that changed nothing after all lets go then. */
private const val HOLD_MS = 2_500L

/** The pinch's size, large on glass in the middle of the page, while pinching. */
@Composable
internal fun BoxScope.TextPinchBadge(pinch: TextPinch) {
    val size = pinch.preview ?: return
    Box(
        Modifier
            .align(Alignment.Center)
            .glass(RoundedCornerShape(20.dp))
            .padding(horizontal = 28.dp, vertical = 16.dp)
            .testTag(ReaderTestTags.TEXT_PINCH)
    ) {
        Text("Aa  $size", style = TextStyle(fontSize = 34.sp), color = FlowFolio.palette.ink)
    }
}
