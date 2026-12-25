package com.flowfolio.feature.reader.riffle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.Palette
import com.flowfolio.core.designsystem.UiFamily
import java.text.NumberFormat
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The page slider as one slim line (owner, 2026-12-25): how far through the book the reader is, the line itself with
 * its chapters and bookmarks, and the page, which opens go-to-page. It is the riffle scrubber (ADR-0022) without the
 * block of pages: the same state, the same drag, and the same page preview over it while a finger moves it.
 */
@Composable
fun SlimDock(
    state: RiffleScrubberState,
    modifier: Modifier = Modifier,
    events: RiffleEvents? = null,
    thumbnails: PageThumbnailProvider? = null
) {
    val p = FlowFolio.palette
    var lineLeft by remember { mutableFloatStateOf(0f) }
    var room by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxWidth().onSizeChanged { room = it.width }) {
        events?.let { GoToPageField(state, it) }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val read = state.mapping.fractionOf(state.previewUnit).let { if (state.book.rightToLeft) 1 - it else it }
            Text(
                stringResource(R.string.riffle_percent, (read * PERCENT).roundToInt()),
                Modifier.widthIn(min = PERCENT_WIDTH),
                color = p.ink2,
                style = slimStyle,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Box(Modifier.weight(1f).height(LINE_HEIGHT).onPlaced { lineLeft = it.positionInParent().x }) {
                SlimLine(state, events)
                events?.let { FlagStackPopover(state, it) }
            }
            PagesChip(state, events)
            events?.let { DetourMark(state, it) }
        }
        // Over the line, taking no room in the layout; it shows only while the line is dragged or travelling.
        Loupe(
            state,
            thumbnails,
            stripLeft = lineLeft,
            within = room.toFloat(),
            modifier = Modifier.layout { measurable, _ ->
                val placeable = measurable.measure(Constraints())
                layout(0, 0) { placeable.place(0, 0) }
            }
        )
    }
}

/** "116 / 397": the page and the book's length. A tap opens go-to-page; holding sets a return point here. */
@Composable
private fun PagesChip(state: RiffleScrubberState, events: RiffleEvents?) {
    val p = FlowFolio.palette
    val book = state.book
    val shape = RoundedCornerShape(50)
    val length = NumberFormat.getIntegerInstance().format(book.pageCount)
    val spoken = listOf(
        stringResource(R.string.riffle_state, book.label(book.pagesOf(state.previewUnit).first), book.pageCount),
        stringResource(R.string.riffle_open_go_to),
        stringResource(R.string.riffle_detour_mark)
    ).joinToString(". ")
    val touch = if (events == null) {
        Modifier
    } else {
        Modifier.combinedClickable(
            onLongClick = {
                events.onInteraction()
                state.markDetour(events)
            },
            onClick = {
                events.onInteraction()
                state.goToOpen = true
            }
        )
    }
    // The chip looks slim and is touched tall.
    Box(
        Modifier.clip(shape).then(touch).semantics { contentDescription = spoken }.heightIn(min = LINE_HEIGHT),
        contentAlignment = Alignment.Center
    ) {
        Text(
            stringResource(R.string.riffle_slim_pages, RiffleLabels.numbers(book, state.previewUnit), length),
            Modifier
                .background(p.surface2, shape)
                .border(1.dp, p.edge, shape)
                .padding(horizontal = 11.dp, vertical = 4.dp),
            color = p.ink,
            style = slimStyle,
            maxLines = 1
        )
    }
}

/** The line: its chapters as short breaks, the part already read in the accent, bookmarks above it, and the knob. */
@Composable
private fun SlimLine(state: RiffleScrubberState, events: RiffleEvents?) {
    val p = FlowFolio.palette
    val density = LocalDensity.current.density
    RiffleFrames(state)
    val painter = remember(state, p, density) { SlimPainter(state, p, density) }
    val touch = events?.let { Modifier.slimGestures(state, it).riffleAccess(state, it) } ?: Modifier
    Spacer(
        Modifier
            .fillMaxSize()
            .then(touch)
            .onSizeChanged {
                state.layout(it.width.toFloat(), it.height.toFloat(), density, StripShape.LINE)
            }
            .drawBehind {
                state.frame // redraw every frame the loop advances
                state.geometry?.let { with(painter) { paint(it) } }
            }
    )
}

/** Draws the slim line. Its shapes are made once; a frame draws a handful of rounded bars and a knob. */
private class SlimPainter(private val state: RiffleScrubberState, private val p: Palette, private val d: Float) {
    private val unread = p.ink.copy(alpha = UNREAD_ALPHA)
    private val starts = state.book.sections.map { state.mapping.fractionOf(state.book.unitOf(it.firstPage)) }
        .filter { it > 0f && it < 1f }.distinct().sorted()

    /** A bookmark: a narrow ribbon with a notched foot, its top at 0. */
    private val ribbon = Path().apply {
        val half = MARK_WIDTH * d / 2f
        val tall = MARK_HEIGHT * d
        moveTo(-half, 0f)
        lineTo(half, 0f)
        lineTo(half, tall)
        lineTo(0f, tall - half)
        lineTo(-half, tall)
        close()
    }

    fun DrawScope.paint(g: StripGeometry) {
        val y = size.height / 2f
        val thick = (THIN + (THICK - THIN) * state.grab) * d
        val span = g.x1 - g.x0
        // Chapters too close together to tell apart are left out rather than crumbling the line.
        val breaks = if (starts.isNotEmpty() && span / (starts.size + 1) >= MIN_CHAPTER * d) starts else emptyList()
        var from = g.x0
        for (i in 0..breaks.size) {
            val to = if (i < breaks.size) g.x0 + breaks[i] * span else g.x1
            val gap = if (i < breaks.size) BREAK * d / 2f else 0f
            stretch(from, to - gap, y, thick)
            from = to + gap
        }
        state.flags.forEach { flag ->
            val x = state.mapping.xOf(state.book.unitOf(flag.page), g.x0, g.x1)
            val tint = lerp(Color(flag.color), p.ink2, MARK_QUIET)
            translate(x, y - thick / 2f - (MARK_HEIGHT + MARK_GAP) * d) { drawPath(ribbon, tint) }
        }
        state.detourUnit?.let {
            val x = state.mapping.xOf(it, g.x0, g.x1)
            drawCircle(p.surface, RETURN_RADIUS * d, Offset(x, y))
            drawCircle(p.accent, RETURN_RADIUS * d, Offset(x, y), style = Stroke(RETURN_LINE * d))
        }
        knob(state.pinX, y)
    }

    /** One chapter's stretch of the line, the part of it already read in the accent. */
    private fun DrawScope.stretch(from: Float, to: Float, y: Float, thick: Float) {
        if (to <= from) return
        bar(from, to, y, thick, unread)
        val pin = state.pinX
        if (state.book.rightToLeft) {
            if (pin < to) bar(max(from, pin), to, y, thick, p.accent)
        } else if (pin > from) {
            bar(from, min(to, pin), y, thick, p.accent)
        }
    }

    private fun DrawScope.bar(from: Float, to: Float, y: Float, thick: Float, color: Color) = drawRoundRect(
        color,
        Offset(from, y - thick / 2f),
        Size(to - from, thick),
        CornerRadius(min(thick, to - from) / 2f)
    )

    /** The knob: a small bead lit from above, on a ring of the bar's own colour; it swells while it is held. */
    private fun DrawScope.knob(x: Float, y: Float) {
        val r = (KNOB + (KNOB_HELD - KNOB) * state.grab) * d
        val at = Offset(x, y)
        drawCircle(Color.Black, r + KNOB_SHADOW * d, at.copy(y = y + d), alpha = KNOB_SHADE)
        drawCircle(p.surface, r + KNOB_RING * d, at)
        drawCircle(Brush.verticalGradient(listOf(p.buttonTop, p.buttonBottom), y - r, y + r), r, at)
    }

    private companion object {
        const val UNREAD_ALPHA = 0.16f
        const val THIN = 4f
        const val THICK = 7f
        const val BREAK = 2.5f
        const val MIN_CHAPTER = 9f
        const val MARK_WIDTH = 5f
        const val MARK_HEIGHT = 9f
        const val MARK_GAP = 2f
        const val MARK_QUIET = 0.25f
        const val RETURN_RADIUS = 4.5f
        const val RETURN_LINE = 1.6f
        const val KNOB = 6.5f
        const val KNOB_HELD = 9.5f
        const val KNOB_RING = 1.8f
        const val KNOB_SHADE = 0.1f
        const val KNOB_SHADOW = 2.6f
    }
}

private val slimStyle = TextStyle(
    fontFamily = UiFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    fontFeatureSettings = "tnum"
)
private val PERCENT_WIDTH = 32.dp
private val LINE_HEIGHT = 40.dp
private const val PERCENT = 100
