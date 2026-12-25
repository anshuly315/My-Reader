@file:Suppress("TooManyFunctions")

package com.flowfolio.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.EdgeFade
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.ScreenEntrance
import com.flowfolio.core.model.FlowStatus
import com.flowfolio.core.model.PageTurn
import com.flowfolio.feature.reader.layout.ReaderLayout
import com.flowfolio.feature.reader.layout.Spreads
import com.flowfolio.feature.reader.riffle.R as RiffleR
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The reader's bars over the full-bleed pages (ADR-0063). A tap in the centre of the screen slides them in until the
 * chrome clock hides them: [TopBar] at the top, [BottomBar] with the page slider ([slider], ADR-0022), the tools and
 * whichever panel is open ([body]) at the foot. While they are hidden, the page number stays at the foot of the page
 * in print style.
 */
@Composable
internal fun BoxScope.ReaderChrome(
    state: ReaderState.Ready,
    navigation: BookNavigation,
    flow: FlowState,
    controlsVisible: Boolean,
    mark: ChromeMark,
    actions: ChromeActions,
    panel: Panel = Panel.NONE,
    slider: @Composable () -> Unit,
    body: @Composable ColumnScope.(Panel) -> Unit
) {
    val slide = tween<IntOffset>(Motion.SLOW_MS, easing = Motion.EaseOut)
    val shown = tween<Float>(Motion.MEDIUM_MS, easing = Motion.EaseOut)
    // A soft, blurred fade in the paper's colour behind the top bar while it shows, so the book's text does not run
    // along its edges (owner, 2026-10-23). It fades rather than slides.
    AnimatedVisibility(
        controlsVisible,
        Modifier.align(Alignment.TopCenter),
        enter = fadeIn(shown),
        exit = fadeOut(shown)
    ) {
        val status = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
        val solid = status + TOP_HEIGHT + BAR_MARGIN * 2
        val total = solid + TOP_FADE_TAIL
        EdgeFade(Modifier, total, state.tone.paper, fromTop = true, hold = solid / total)
    }
    AnimatedVisibility(
        controlsVisible,
        Modifier.align(Alignment.TopCenter),
        enter = slideInVertically(slide) { -it * 2 } + fadeIn(shown),
        exit = slideOutVertically(slide) { -it * 2 } + fadeOut(shown)
    ) {
        // Each time the bars show, their buttons fall into place one after another (ADR-0034).
        ScreenEntrance(holdForLandings = false) {
            TopBar(titleLine(state, navigation), mark, actions, panel)
        }
    }
    AnimatedVisibility(
        controlsVisible,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(slide) { it } + fadeIn(shown),
        exit = slideOutVertically(slide) { it } + fadeOut(shown)
    ) {
        ScreenEntrance(holdForLandings = false) {
            val tools = remember(state.reflowable) { barTools(state.reflowable) }
            BottomBar(panel, tools, actions, Modifier.pullDown(panel, actions), slider, body)
        }
    }
    // In Scroll the number would float over the text; the bars show the page there. Otherwise it stands in for the
    // slider while the bars are away, and carries the way back from a detour with it (owner, M5 round 3).
    if (!controlsVisible && state.turn != PageTurn.SCROLL) PageNumber(state, navigation, flow, actions)
}

/** The book, the chapter it is at, and how long the rest will take at this reader's pace. */
@Composable
private fun titleLine(state: ReaderState.Ready, navigation: BookNavigation): TitleLine {
    val left = ReadingEstimate.millisLeft(
        (state.pageCount - state.anchorPage - 1).coerceAtLeast(0),
        state.anchorPage + 1,
        LocalReadMillis.current
    )
    return TitleLine(
        state.title,
        // An outline entry named after the book itself is not a chapter (OpenStax adds one).
        PageLookup.chapterTitleAt(
            navigation.outline.filter { it.title.trim() != state.title.trim() },
            state.anchorPage
        ),
        left.takeIf { state.anchorPage < state.pageCount - 1 }
    )
}

/** The top bar's words: the book, the chapter it is at, and how long is left. */
internal data class TitleLine(val title: String, val chapter: String?, val millisLeft: Long?)

/** The print-style page number at the foot of the page while the bars are hidden. */
@Suppress("LongMethod")
@Composable
private fun BoxScope.PageNumber(
    state: ReaderState.Ready,
    navigation: BookNavigation,
    flow: FlowState,
    actions: ChromeActions
) {
    // Not while a pinch has the page larger or smaller than it is: the number would sit on the enlarged text.
    if (LocalPageResized.current) return
    val spread = state.layout == ReaderLayout.SPREAD
    val pages = if (spread) Spreads.pagesOf(state.unit, state.pageCount, state.coverAlone) else listOf(state.anchorPage)
    // Two screen pages of one printed page (a reflowed book's page list) show its number once.
    val shown = pages.map { PageLookup.labelOf(it, navigation.labels) }.distinct().joinToString("–")
    // The book's own numbers stand alone ("48–49"); counting from the cover, "62–63 of 959".
    val printed = pages.any { navigation.labels.getOrNull(it) != null }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val half = maxWidth / 2
        Row(
            Modifier
                .align(if (spread) Alignment.BottomStart else Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = PAGE_MARGIN, vertical = FOOTER_MARGIN)
                .clickable { actions.onPanel(Panel.GO_TO) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (printed) shown else stringResource(R.string.reader_page_of, shown, state.pageCount),
                style = PrintStyle.copy(color = LocalTone.current.folioInk),
                modifier = Modifier.testTag(ReaderTestTags.INDICATOR)
            )
            DetourReturn()
            FlowProgressBar(flow)
        }
        // The chapter and its section, reflowed books only (a PDF already carries its own running heads). In a spread
        // the chapter heads the left page and the section the right page's foot, each kept to its own page's column
        // (the title ends at the left page's inner margin, the section ends at the right page's outer margin). Folded,
        // the section (else the chapter) sits at the top, shifted left of the text border and cut at the front camera
        // so the punch-hole never clips it (owner, 2026-11-07). Hidden while the chrome shows, so a running head never
        // sits under the top bar's buttons (owner, 2026-11-07). No status- or navigation-bar padding: those bars show
        // and hide with the chrome, so padding by them moved the heads for a moment each time (owner, 2026-11-12); they
        // sit where they rest while reading, with the bars away.
        if (state.reflowable) {
            val leftPage = pages.firstOrNull() ?: state.anchorPage
            val rightPage = pages.lastOrNull() ?: state.anchorPage
            val chapter = PageLookup.chapterTitleAt(navigation.outline, leftPage)
            val section = PageLookup.subtitleAt(navigation.outline, rightPage)
            if (spread) {
                chapter?.let {
                    ChapterLabel(
                        it,
                        Modifier.align(Alignment.TopStart)
                            .padding(horizontal = PAGE_MARGIN, vertical = FOOTER_MARGIN)
                            .widthIn(max = half - PAGE_MARGIN * 2),
                        actions
                    )
                }
                section?.let {
                    ChapterLabel(
                        it,
                        // Right-aligned to the right page's outer margin: it can grow left only to that page's inner
                        // margin, then truncates at the end of the line on the right (owner, 2026-11-07).
                        Modifier.align(Alignment.BottomEnd)
                            .padding(end = PAGE_MARGIN)
                            .padding(vertical = FOOTER_MARGIN)
                            .widthIn(max = half - PAGE_MARGIN * 2),
                        actions
                    )
                }
            } else {
                (section ?: chapter)?.let {
                    val camera = cameraEdgeDp(half)
                    ChapterLabel(
                        it,
                        Modifier.align(Alignment.TopStart)
                            .padding(start = FOLDED_HEAD_INSET, top = FOOTER_MARGIN)
                            .widthIn(max = (camera - FOLDED_HEAD_INSET - HEAD_GAP).coerceAtLeast(0.dp)),
                        actions
                    )
                }
            }
        }
    }
}

/**
 * The left edge of the front-camera cutout in dp, so the folded running head can end just before it; [fallback] when
 * the window reports no cutout. The cutout is read from the window rather than hardcoded, so it tracks the real camera
 * on any phone (owner, 2026-11-07).
 */
@Composable
private fun cameraEdgeDp(fallback: Dp): Dp {
    val view = LocalView.current
    val density = LocalDensity.current
    val cutout = view.rootWindowInsets?.displayCutout
    val band = with(density) { CUTOUT_BAND.toPx() }
    val left = cutout?.boundingRects?.filter { it.top < band && it.width() > 0 }?.minOfOrNull { it.left }
    return left?.let { with(density) { it.toDp() } } ?: fallback
}

/** A chapter or section heading in folio ink; tapping it opens the contents, which jumps to the current entry. */
@Composable
private fun BoxScope.ChapterLabel(text: String, modifier: Modifier, actions: ChromeActions) {
    Text(
        text,
        style = PrintStyle.copy(color = LocalTone.current.folioInk),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clickable { actions.onPanel(Panel.CONTENTS) }
            .testTag(ReaderTestTags.CHAPTER_TITLE)
    )
}

/**
 * Beside the page number while the book's Dynamic Flow is being prepared (ADR-0045): a small glyph and a short bar
 * filling as the conversion goes, a moving glint while it waits. Folio-ink coloured, so it sits quietly on any paper.
 */
@Composable
private fun FlowProgressBar(flow: FlowState) {
    val status = flow.status
    val busy = flow.wanted && !flow.reading && (status is FlowStatus.Converting || status == FlowStatus.Queued)
    AnimatedVisibility(busy, enter = fadeIn(tween(Motion.MEDIUM_MS)), exit = fadeOut(tween(Motion.MEDIUM_MS))) {
        val ink = LocalTone.current.folioInk
        val accent = FlowFolio.palette.ink
        val fraction = (status as? FlowStatus.Converting)?.fraction ?: 0f
        val shown by animateFloatAsState(fraction, tween(Motion.MEDIUM_MS), label = "flowBar")
        val glint = rememberInfiniteTransition(label = "flowGlint")
        val sweep by glint.animateFloat(0f, 1f, infiniteRepeatable(tween(GLINT_MS)), label = "sweep")
        Row(
            Modifier.padding(start = 10.dp).testTag(ReaderTestTags.FLOW_PROGRESS),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowFolioGlyph(Glyph.DynamicFlow, contentDescription = null, color = ink, size = 13.dp)
            androidx.compose.foundation.Canvas(Modifier.padding(start = 6.dp).size(BAR_WIDTH, BAR_HEIGHT)) {
                val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2f)
                drawRoundRect(ink.copy(alpha = BAR_TRACK_ALPHA), cornerRadius = r)
                if (shown > 0f) {
                    drawRoundRect(accent, size = size.copy(width = size.width * shown), cornerRadius = r)
                } else {
                    // Waiting its turn or just starting: a short glint travels along the track.
                    val w = size.width * GLINT_SHARE
                    val x = (size.width + w) * sweep - w
                    drawRoundRect(
                        accent.copy(alpha = GLINT_ALPHA),
                        topLeft = androidx.compose.ui.geometry.Offset(x.coerceAtLeast(0f), 0f),
                        size = size.copy(width = (w + minOf(0f, x)).coerceIn(0f, size.width - x.coerceAtLeast(0f))),
                        cornerRadius = r
                    )
                }
            }
            // ADR-0052: the bar says what it is, "Preparing · 42%", so it doesn't read as a stray line.
            Text(
                if (fraction > 0f) {
                    stringResource(R.string.reader_flow_preparing_percent, (fraction * PERCENT).roundToInt())
                } else {
                    stringResource(R.string.reader_flow_preparing)
                },
                style = FlowFolioType.tab.copy(color = ink, fontSize = 11.sp),
                modifier = Modifier.padding(start = 6.dp),
                maxLines = 1
            )
        }
    }
}

private const val PERCENT = 100
private val BAR_WIDTH = 34.dp
private val BAR_HEIGHT = 4.dp
private const val BAR_TRACK_ALPHA = 0.22f
private const val GLINT_MS = 1_400
private const val GLINT_SHARE = 0.35f
private const val GLINT_ALPHA = 0.85f

/**
 * Offers each tap (a press released without moving, before long-press time) to [onTap] with its position and the
 * area's size. When [onTap] returns true the release is consumed in the initial pass, before the page handlers see it,
 * so the tap does not also turn a page. Drags are never intercepted.
 */
internal fun Modifier.interceptTaps(onTap: (Offset, IntSize) -> Boolean): Modifier = composed {
    val handler by rememberUpdatedState(onTap)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var tracking = true
            while (tracking) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                val moved =
                    change == null || (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                val released = !moved && !change.pressed
                val quick =
                    change != null && change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                if (released && quick && handler(change.position, size)) change.consume()
                tracking = !moved && change.pressed
            }
        }
    }
}

/**
 * Touch zones (owner, 2026-10-17): the outer 30% on each side turns pages (tap: left back, right forward; swipes
 * either way), the middle [CENTRE_ZONE] of the width, full height, is for taps that show or hide the controls.
 * Swipes that start in the middle still turn pages.
 */
internal fun isCentre(tap: Offset, size: IntSize): Boolean = abs(tap.x - size.width / 2f) < size.width * CENTRE_ZONE / 2

/** The page number in the page's own ink, softened like print, so it reads on every paper. */
private val PageTone.folioInk: Color get() = (ink ?: PRINT_INK).copy(alpha = FOLIO_ALPHA)

private val PRINT_INK = Color(0xFF3A3A3C)
private const val FOLIO_ALPHA = 0.72f

private val PrintStyle = TextStyle(
    fontSize = 13.sp,
    letterSpacing = 0.3.sp,
    shadow = Shadow(color = Color.Black.copy(alpha = 0.22f), offset = Offset(0f, 1.5f), blurRadius = 6f)
)

private const val CENTRE_ZONE = 0.4f
private val TOP_FADE_TAIL = 22.dp
private val PAGE_MARGIN = 32.dp
private val FOOTER_MARGIN = 14.dp

/** The folded running head sits left of the page text border, ending just before the camera (owner, 2026-11-07). */
private val FOLDED_HEAD_INSET = 8.dp
private val HEAD_GAP = 8.dp
private val CUTOUT_BAND = 200.dp

/**
 * The way back from a detour, beside the page number (owner, M5 round): it pulses until it is used, and does the
 * same as the notch on the riffle bar, so dismissing the bar does not take the way back with it.
 */
@Composable
private fun DetourReturn() {
    val detour = LocalDetour.current
    val marked = detour.unit ?: return
    val jump = LocalDetourJump.current
    val ink = LocalTone.current.folioInk
    val pulse = rememberInfiniteTransition(label = "detourFooter")
    val glow by pulse.animateFloat(
        initialValue = DETOUR_DIM,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(DETOUR_PULSE_MS, easing = Motion.EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "detourFooterPulse"
    )
    val back = stringResource(RiffleR.string.riffle_detour_back)
    Box(
        Modifier
            .padding(start = 8.dp)
            .clip(CircleShape)
            .clickable {
                detour.clear()
                jump(marked)
            }
            .semantics { contentDescription = back }
            .padding(3.dp)
            .testTag(ReaderTestTags.DETOUR_RETURN),
        contentAlignment = Alignment.Center
    ) {
        FlowFolioGlyph(
            Glyph.Detour,
            contentDescription = null,
            color = ink.copy(alpha = glow),
            size = DETOUR_GLYPH,
            glow = false
        )
    }
}

/** How the reader takes a detour back; set by the screen that knows how to land on a unit. */
val LocalDetourJump = staticCompositionLocalOf<(Int) -> Unit> { {} }

private val DETOUR_GLYPH = 15.dp
private const val DETOUR_DIM = 0.3f
private const val DETOUR_PULSE_MS = 900
