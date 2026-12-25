package com.flowfolio

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.EdgeFades
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LivelyGlyph
import com.flowfolio.core.designsystem.LocalChromePadding
import com.flowfolio.core.designsystem.LocalGlassState
import com.flowfolio.core.designsystem.LocalScrollToTop
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.Palette
import com.flowfolio.core.designsystem.ScrollToTopSignals
import com.flowfolio.core.designsystem.appBackground
import com.flowfolio.core.designsystem.glass
import com.flowfolio.core.designsystem.glassSource
import com.flowfolio.core.designsystem.reducedMotion
import com.flowfolio.core.designsystem.softShadow
import com.flowfolio.feature.library.OnboardingHost
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.LocalHazePerformanceMode
import dev.chrisbanes.haze.rememberHazeState

/** Routes of the tabs the reader chose to hide on the Customise page (Settings never hides). */
val LocalHiddenTabs = androidx.compose.runtime.staticCompositionLocalOf<Set<String>> { emptySet() }

/** Routes in the order chosen on Customise; tabs it leaves out follow in their usual order. */
val LocalTabOrder = androidx.compose.runtime.staticCompositionLocalOf<List<String>> { emptyList() }

/** The tabs to show: not hidden, in the chosen order. */
@Composable
private fun shownTabs(skipSettings: Boolean): List<TopLevel> {
    val hidden = LocalHiddenTabs.current
    val order = LocalTabOrder.current
    return TopLevel.entries
        .filter { it.route !in hidden && !(skipSettings && it == TopLevel.Settings) }
        .sortedBy { order.indexOf(it.route).let { i -> if (i < 0) Int.MAX_VALUE else i } }
}

enum class TopLevel(val route: String, val glyph: Glyph, @StringRes val label: Int) {
    Home("home", Glyph.Home, R.string.tab_home),
    Library("library", Glyph.Library, R.string.tab_library),
    Explore("explore", Glyph.Compass, R.string.tab_explore),
    Listen("listen", Glyph.Ambience, R.string.tab_listen),
    Notebook("notebook", Glyph.Notebook, R.string.tab_notebook),
    Tools("tools", Glyph.Tools, R.string.tab_tools),
    Settings("settings", Glyph.Settings, R.string.tab_settings);

    companion object {
        /** The tab [route] belongs to, arguments and retired routes included ([Destinations.tabOf]). */
        fun of(route: String?): TopLevel? = Destinations.tabOf(route)
    }
}

object ShellTestTags {
    const val TAB_BAR = "shell.tabBar"
    const val RAIL = "shell.rail"
    fun tab(destination: TopLevel) = "shell.tab.${destination.route}"
}

/**
 * The app shell (ADR-0052): screens on the app background, with a floating glass tab bar over them when folded, or a
 * rail down the left edge when the window is at least [RAIL_MIN_WIDTH] wide (unfolded, tablets): the app's mark at
 * its top, the tabs, and Settings on its own at the bottom. The selected tab sits on an accent tile. The chrome
 * stays on every screen and slides away only for the reader. On a page under a tab (a book's details, a shelf) that
 * tab stays lit. Screens learn the space it takes from [LocalChromePadding]; the glass blurs them through
 * [LocalGlassState].
 */
@Suppress("LongMethod")
@Composable
fun AppShell(route: String?, onSelect: (TopLevel) -> Unit, content: @Composable () -> Unit) {
    val current = TopLevel.of(route)
    // A tab tap shows its page from the top, even when that page is the one already showing (owner, M4c).
    val scrollSignals = remember { ScrollToTopSignals() }
    val tick = com.flowfolio.core.designsystem.rememberTick()
    val select: (TopLevel) -> Unit = { destination ->
        if (destination != current) tick()
        scrollSignals.tapped(destination.route)
        onSelect(destination)
    }
    val reading = Routes.isReader(route)
    val p = FlowFolio.palette
    var lastTab by rememberSaveable { mutableStateOf(TopLevel.Home) }
    if (current != null) lastTab = current
    // Exposes Compose test tags as resource ids so UiAutomator (on-device gesture tests, benchmarks) can find them.
    BoxWithConstraints(Modifier.fillMaxSize().appBackground(p).semantics { testTagsAsResourceId = true }) {
        val wide = maxWidth >= RAIL_MIN_WIDTH
        val shown = !reading
        val haze = rememberHazeState()
        val backdrop = com.flowfolio.core.designsystem.rememberGlassBackdrop(p.background)
        // The space the bar or rail takes, whether or not it is showing: a top-level screen keeps its layout while
        // the rail slides away as a book opens, instead of shifting under it (owner, 2026-10-18: no "kick").
        val chrome = if (wide) {
            PaddingValues(start = RAIL_WIDTH)
        } else {
            PaddingValues(bottom = LocalTabBarLook.current.barHeight + BAR_BOTTOM)
        }
        CompositionLocalProvider(
            LocalGlassState provides haze,
            com.flowfolio.core.designsystem.LocalGlassBackdropSource provides backdrop,
            LocalChromePadding provides chrome,
            LocalScrollToTop provides scrollSignals,
            // Blurs a down-scaled copy of what is behind the glass: indistinguishable at these radii and far
            // lighter on GPU memory on the large unfolded screen (ADR-0013).
            LocalHazePerformanceMode provides HazePerformanceMode.Performance
        ) {
            // Every screen but the reader is recorded for the blur (the glass bar and the edge fades), so the reader
            // pays nothing for it. The background is drawn inside the recording too, so the fades blur it along with
            // the content instead of filling a flat band where the screen has nothing of its own.
            Box(
                Modifier.fillMaxSize().then(if (reading) Modifier else Modifier.glassSource().appBackground(p))
            ) { content() }
            // The status-bar fade (ADR-0052): content scrolling up never shows through under the clock. Folded, the
            // bottom fades behind the tab bar too; unfolded the rail leaves the bottom edge clear.
            val fades by animateFloatAsState(if (reading) 0f else 1f, tween(Motion.FAST_MS), label = "edgeFades")
            if (fades > 0f) EdgeFades(fades, Routes.topFadeOf(route), bottom = !wide)
            val selected = current ?: lastTab
            if (wide) {
                AnimatedVisibility(
                    visible = shown,
                    enter = slideInHorizontally(tween(HIDE_MS, easing = Motion.Emphasized)) { -it } +
                        fadeIn(tween(HIDE_MS / 2)),
                    exit = slideOutHorizontally(tween(HIDE_MS * 2 / 3, easing = Motion.EmphasizedExit)) { -it } +
                        fadeOut(tween(HIDE_MS / 2))
                ) {
                    CompositionLocalProvider(com.flowfolio.core.designsystem.LocalGlassBackdrop provides backdrop) {
                        Rail(selected, select)
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = shown,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(tween(HIDE_MS, easing = Motion.Emphasized)) { it * 3 / 2 },
                    exit = slideOutVertically(tween(HIDE_MS * 2 / 3, easing = Motion.EmphasizedExit)) { it * 3 / 2 }
                ) {
                    CompositionLocalProvider(com.flowfolio.core.designsystem.LocalGlassBackdrop provides backdrop) {
                        TabBar(selected, select)
                    }
                }
            }
        }
        // Over the bars and everything else: the app's own tour, the first time it opens (owner, M5 round 4).
        OnboardingHost()
    }
}

/**
 * How the tab bar looks (Settings → Library → Tab bar, ideas from Lede): [labels] 0 icons and names, 1 icons only,
 * 2 a name under the chosen tab only; [height] 0 compact, 1 standard, 2 tall; [sliding] the chosen tab's pill slides
 * and stretches between tabs and can be dragged; [glass] the bar's own glass (solid when its glass is off).
 */
data class TabBarLook(
    val labels: Int = 0,
    val height: Int = 1,
    val sliding: Boolean = true,
    val glass: com.flowfolio.core.designsystem.GlassStyle = com.flowfolio.core.designsystem.GlassStyle()
) {
    val barHeight: androidx.compose.ui.unit.Dp get() = BAR_HEIGHTS[height]
}

val LocalTabBarLook = compositionLocalOf { TabBarLook() }

/**
 * `.tabbar`: the tabs on glass, with rounded corners, floating above the bottom edge. With sliding tabs on, one soft
 * pill moves behind the chosen tab's glyph: its leading edge springs ahead and the trailing edge follows, so it
 * stretches as it travels, and a finger dragged along the bar carries it, choosing the tab where it is let go.
 */
@Composable
private fun TabBar(selected: TopLevel, onSelect: (TopLevel) -> Unit) {
    val tabs = shownTabs(false)
    val look = LocalTabBarLook.current
    val index = tabs.indexOf(selected).coerceAtLeast(0)
    var dragAt by remember { mutableStateOf<Float?>(null) }
    val target = dragAt ?: index.toFloat()
    val still = reducedMotion
    // Two springs: the edge in the direction of travel moves first, the other follows (the stretch).
    val lead by animateFloatAsState(target, pillSpec(still, LEAD_DAMPING, LEAD_STIFFNESS), label = "pillLead")
    val trail by animateFloatAsState(target, pillSpec(still, TRAIL_DAMPING, TRAIL_STIFFNESS), label = "pillTrail")
    val p = FlowFolio.palette
    val level = remember { PillLevel() }
    CompositionLocalProvider(com.flowfolio.core.designsystem.LocalGlassStyle provides look.glass) {
        Row(
            Modifier
                .navigationBarsPadding()
                .padding(start = BAR_SIDE, end = BAR_SIDE, bottom = BAR_BOTTOM)
                .fillMaxWidth()
                .height(look.barHeight)
                .glass(RoundedCornerShape(BAR_RADIUS))
                // The first and last tabs keep clear of the bar's round ends.
                .padding(horizontal = BAR_ENDS)
                .then(
                    if (look.sliding && tabs.size > 1) {
                        Modifier
                            .onPlaced { level.bar = it }
                            .drawBehind {
                                val cell = size.width / tabs.size
                                val half = minOf(PILL_WIDTH.toPx(), cell - PILL_GAP.toPx()) / 2f
                                val left = (minOf(lead, trail) + HALF) * cell - half
                                val right = (maxOf(lead, trail) + HALF) * cell + half
                                pill(p, Rect(left, level.top, right, level.top + PILL_HEIGHT.toPx()))
                            }
                            .pointerInput(tabs) {
                                fun at(x: Float) =
                                    (x / (size.width / tabs.size) - HALF).coerceIn(0f, tabs.lastIndex.toFloat())
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAt = at(it.x) },
                                    onDragEnd = {
                                        dragAt?.let { onSelect(tabs[kotlin.math.round(it).toInt()]) }
                                        dragAt = null
                                    },
                                    onDragCancel = { dragAt = null },
                                    onHorizontalDrag = { change, _ -> dragAt = at(change.position.x) }
                                )
                            }
                    } else {
                        Modifier
                    }
                )
                .testTag(ShellTestTags.TAB_BAR),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    TabItem(it, it == selected, onSelect, Modifier.fillMaxWidth(), look, level)
                }
            }
        }
    }
}

/** How far down the bar the chosen tab's glyph sits, so that the pill the bar draws is level with it. */
private class PillLevel {
    var bar: LayoutCoordinates? = null
    var top by mutableFloatStateOf(0f)

    fun placed(glyph: LayoutCoordinates) {
        val bar = bar?.takeIf { it.isAttached } ?: return
        top = bar.localPositionOf(glyph, Offset.Zero).y
    }
}

private fun pillSpec(still: Boolean, damping: Float, stiffness: Float): FiniteAnimationSpec<Float> =
    if (still) snap() else spring(damping, stiffness)

/** The chosen tab's pill: the soft accent with a hairline of the accent round it, as thin as an edge catching light. */
private fun DrawScope.pill(p: Palette, at: Rect, shown: Float = 1f) {
    val round = CornerRadius(at.height / 2f)
    val line = 1.dp.toPx()
    drawRoundRect(p.accentSoft, at.topLeft, at.size, round, alpha = shown)
    val edge = at.deflate(line / 2f)
    drawRoundRect(p.accent, edge.topLeft, edge.size, round, Stroke(line), PILL_EDGE * shown)
}

/**
 * `.rail`: a column down the left edge on a surface tint with a hairline at its right; the app's mark at the top,
 * the browsing tabs under it, and Settings at the bottom.
 */
@Composable
private fun Rail(selected: TopLevel, onSelect: (TopLevel) -> Unit) {
    val p = FlowFolio.palette
    Column(
        Modifier
            .width(RAIL_WIDTH)
            .fillMaxHeight()
            .drawBehind {
                drawRect(lerp(p.background, p.surface, RAIL_TINT))
                drawRect(p.edge, Offset(size.width - 1.dp.toPx(), 0f), size.copy(width = 1.dp.toPx()))
            }
            .safeDrawingPadding()
            .padding(top = 16.dp, bottom = 18.dp)
            .testTag(ShellTestTags.RAIL),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppMark(Modifier.padding(bottom = 18.dp))
        shownTabs(true).forEach {
            TabItem(it, it == selected, onSelect, Modifier.width(RAIL_ITEM))
        }
        Spacer(Modifier.weight(1f))
        TabItem(TopLevel.Settings, selected == TopLevel.Settings, onSelect, Modifier.width(RAIL_ITEM))
    }
}

/** The app's mark at the top of the rail (`.rail .logo`): the app icon itself, softly lifted (owner, 2026-11-10). */
@Composable
private fun AppMark(modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val shape = RoundedCornerShape(13.dp)
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(com.flowfolio.core.designsystem.R.drawable.flowfolio_icon),
        contentDescription = null,
        modifier = modifier
            .softShadow(shape, p.accent.copy(alpha = MARK_SHADOW), blur = 16.dp, offsetY = 6.dp)
            .size(MARK_SIZE)
            .clip(shape)
            .clearAndSetSemantics {}
    )
}

/**
 * `.nv`: the tab's glyph and its name under it. The chosen tab's glyph fills in, on a soft pill, and both take the
 * accent; each tap makes the glyph's own small movement ([LivelyGlyph]). TalkBack reads the name; a long press shows
 * it as a tooltip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabItem(
    destination: TopLevel,
    selected: Boolean,
    onSelect: (TopLevel) -> Unit,
    modifier: Modifier,
    look: TabBarLook = TabBarLook(sliding = false),
    level: PillLevel? = null
) {
    val p = FlowFolio.palette
    val ink by animateColorAsState(if (selected) p.accent else p.ink2, Motion.colorSpec(), label = "tabInk")
    val name = stringResource(destination.label)
    val touch = remember { MutableInteractionSource() }
    var plays by remember { mutableIntStateOf(0) }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(containerColor = p.ink, contentColor = p.bg) { Text(name, style = FlowFolioType.tab) }
        },
        state = rememberTooltipState(),
        modifier = modifier
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .selectable(selected, touch, indication = null, role = Role.Tab) {
                    plays++
                    onSelect(destination)
                }
                .semantics(mergeDescendants = true) { contentDescription = name }
                .padding(vertical = 6.dp)
                .testTag(ShellTestTags.tab(destination)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val pressed by touch.collectIsPressedAsState()
            // With sliding tabs the bar draws one pill that travels; each tab's own pill stays empty.
            TabGlyph(
                pillShown = selected && !look.sliding,
                Modifier.onPlaced { if (selected) level?.placed(it) }
            ) { LivelyGlyph(destination.glyph, selected, ink, size = TAB_GLYPH, pressed = pressed, plays = plays) }
            val labelShown = when (look.labels) {
                1 -> false
                2 -> selected
                else -> true
            }
            if (labelShown) {
                Text(
                    name,
                    style = FlowFolioType.tab.copy(
                        color = ink,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = TAB_MIN_SP,
                        maxFontSize = FlowFolioType.tab.fontSize
                    ),
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }
    }
}

/** The place a tab's glyph stands on; its own pill grows out from the centre while [pillShown] (the rail's tabs). */
@Composable
private fun TabGlyph(pillShown: Boolean, modifier: Modifier, glyph: @Composable () -> Unit) {
    val p = FlowFolio.palette
    val shown by animateFloatAsState(if (pillShown) 1f else 0f, Motion.bouncySpec(), label = "tabPill")
    Box(
        modifier
            .size(PILL_WIDTH, PILL_HEIGHT)
            .drawBehind {
                if (shown <= 0f) return@drawBehind
                val inset = size.width * (1f - shown) / 2f
                pill(p, Rect(inset, 0f, size.width - inset, size.height), shown.coerceIn(0f, 1f))
            },
        contentAlignment = Alignment.Center
    ) { glyph() }
}

private val RAIL_MIN_WIDTH = 600.dp
private val BAR_HEIGHTS = listOf(56.dp, 64.dp, 72.dp)
private val BAR_RADIUS = 24.dp
private val PILL_GAP = 4.dp
private val BAR_ENDS = 7.dp
private const val PILL_EDGE = 0.3f
private const val HALF = 0.5f
private const val LEAD_DAMPING = 0.78f
private const val LEAD_STIFFNESS = 620f
private const val TRAIL_DAMPING = 0.86f
private const val TRAIL_STIFFNESS = 260f
private val BAR_BOTTOM = 14.dp
private val BAR_SIDE = 12.dp
private val RAIL_WIDTH = 84.dp
private val RAIL_ITEM = 72.dp
private val PILL_WIDTH = 48.dp
private val PILL_HEIGHT = 30.dp
private val TAB_MIN_SP = 9.sp
private val TAB_GLYPH = 22.dp
private const val RAIL_TINT = 0.6f
private val MARK_SIZE = 44.dp
private const val MARK_SHADOW = 0.35f
private const val HIDE_MS = 420
