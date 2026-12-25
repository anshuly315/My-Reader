package com.flowfolio.feature.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioMenu
import com.flowfolio.core.designsystem.FlowFolioMenuItem
import com.flowfolio.core.designsystem.FlowFolioTooltip
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LivelyGlyph
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.color
import com.flowfolio.core.designsystem.dragDownToDismiss
import com.flowfolio.core.designsystem.rememberTick
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.BookmarkColor

/**
 * The reader's top bar (ADR-0063): one card with Back, the book and where in it you are, then Search, the bookmark
 * and ⋯. What changes how the book reads is in the bar at the foot.
 */
@Composable
internal fun TopBar(
    title: TitleLine,
    mark: ChromeMark,
    actions: ChromeActions,
    panel: Panel,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = BAR_INSET, vertical = BAR_MARGIN)
            .readerCard(CARD_RADIUS)
            .padding(horizontal = 4.dp)
            .height(TOP_HEIGHT),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarIcon(Glyph.Back, stringResource(R.string.reader_back), actions.onBack, Modifier.reveal(0))
        Titles(title, Modifier.weight(1f).padding(horizontal = 4.dp).reveal(1))
        BarIcon(
            Glyph.Search,
            stringResource(R.string.reader_dock_search),
            { actions.onPanel(Panel.SEARCH) },
            Modifier.reveal(2).testTag(ReaderTestTags.SEARCH),
            on = panel == Panel.SEARCH
        )
        BookmarkIcon(mark, actions, Modifier.reveal(3).coachSpot(CoachSpot.RIBBON))
        MoreMenu(actions, Modifier.reveal(4))
    }
}

/** The book's title, and under it the chapter being read and how long the rest of the book will take. */
@Composable
private fun Titles(title: TitleLine, modifier: Modifier) {
    val p = FlowFolio.palette
    Column(modifier.testTag(ReaderTestTags.TITLE), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            title.title,
            style = FlowFolioType.body.copy(fontSize = 14.sp, color = p.ink, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val chapter = title.chapter?.takeIf { it.isNotBlank() && it != title.title }
        val left = title.millisLeft?.let { ReadingEstimate.parts(it) }?.let { (amount, hours) ->
            stringResource(if (hours) R.string.reader_hours_left else R.string.reader_minutes_left, amount)
        }
        if (chapter != null || left != null) {
            Row {
                val small = FlowFolioType.body.copy(fontSize = 12.sp, color = p.ink2)
                chapter?.let {
                    Text(
                        it,
                        Modifier.weight(1f, fill = false),
                        style = small,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                left?.let { Text(if (chapter == null) it else "  ·  $it", style = small, maxLines = 1) }
            }
        }
    }
}

/**
 * The bookmark: a tap marks the page in the usual red, or opens the colours when the page already has one; holding it
 * opens the colours either way.
 */
@Composable
private fun BookmarkIcon(mark: ChromeMark, actions: ChromeActions, modifier: Modifier) {
    val open = { actions.onPanel(Panel.MARK) }
    BarIcon(
        Glyph.Bookmark,
        stringResource(if (mark.color != null) R.string.reader_bookmarked else R.string.reader_bookmark),
        { if (mark.color == null) mark.onMark(BookmarkColor.SUB_ITEM) else open() },
        modifier.testTag(ReaderTestTags.BOOKMARK),
        on = mark.color != null,
        color = mark.color?.color,
        onHold = open
    )
}

/** The top bar's ⋯ (ADR-0052): Go to page and the bookmark's colour. */
@Composable
private fun MoreMenu(actions: ChromeActions, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        BarIcon(
            Glyph.More,
            stringResource(R.string.reader_more),
            { open = true },
            Modifier.testTag(ReaderTestTags.MORE)
        )
        FlowFolioMenu(expanded = open, onDismissRequest = { open = false }) {
            FlowFolioMenuItem(stringResource(R.string.reader_go_to), {
                open = false
                actions.onPanel(Panel.GO_TO)
            }, glyph = Glyph.GoTo)
            FlowFolioMenuItem(stringResource(R.string.reader_ribbon_colour), {
                open = false
                actions.onPanel(Panel.MARK)
            }, glyph = Glyph.Bookmark)
        }
    }
}

/** An icon on the bar: no ground of its own, filled in while it is [on], with its own small movement at each tap. */
@Composable
private fun BarIcon(
    glyph: Glyph,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    on: Boolean = false,
    color: Color? = null,
    onHold: (() -> Unit)? = null
) {
    val p = FlowFolio.palette
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    var plays by remember { mutableIntStateOf(0) }
    val ink by animateColorAsState(
        color ?: if (on) p.accent else p.ink,
        Motion.colorSpec(),
        label = "barIcon"
    )
    val tick = rememberTick()
    val button: @Composable () -> Unit = {
        Box(
            modifier
                .size(ICON_BOX)
                .clip(CircleShape)
                .combinedClickable(
                    touch,
                    indication = null,
                    role = Role.Button,
                    onLongClick = onHold?.let {
                        {
                            tick()
                            it()
                        }
                    }
                ) {
                    plays++
                    onClick()
                }
                .semantics { contentDescription = name },
            contentAlignment = Alignment.Center
        ) { LivelyGlyph(glyph, on, ink, size = 22.dp, pressed = pressed, plays = plays) }
    }
    // A tooltip answers a long press too, so an icon that does something when held goes without.
    if (onHold == null) FlowFolioTooltip(name) { button() } else button()
}

/**
 * The bar at the foot of the reader (ADR-0063): one card with the page slider over five tools. A tool's panel is the
 * same card grown upwards: the slider gives way, the tools stay under it, and the card shrinks back when it closes.
 * While the keyboard is up the card sits on it, and the tools make room.
 */
@Composable
internal fun BottomBar(
    panel: Panel,
    tools: List<BarTool>,
    actions: ChromeActions,
    modifier: Modifier = Modifier,
    slider: @Composable () -> Unit,
    body: @Composable ColumnScope.(Panel) -> Unit
) {
    val open = panel != Panel.NONE
    val density = LocalDensity.current
    val typing = open && WindowInsets.ime.getBottom(density) > 0
    Box(
        modifier
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = BAR_INSET)
            .padding(top = SLIDE_ROOM, bottom = BAR_MARGIN)
            .widthIn(max = READER_DOCK_WIDTH)
            .fillMaxWidth()
            .testTag(ReaderTestTags.DOCK)
    ) {
        // Behind the card rather than on it: glass clips, and the page preview rises above the slider.
        Box(Modifier.matchParentSize().readerCard(CARD_RADIUS))
        Column(Modifier.fillMaxWidth()) {
            PanelBody(panel, panelRoom(typing), body)
            AnimatedVisibility(
                !open,
                enter = expandVertically(tween(GROW_MS, easing = Motion.EaseOut)) + fadeIn(tween(GROW_MS)),
                exit = shrinkVertically(tween(GROW_MS, easing = Motion.EaseOut)) + fadeOut(tween(Motion.FAST_MS))
            ) {
                Box(Modifier.padding(horizontal = 10.dp).padding(top = 4.dp).coachSpot(CoachSpot.STRIP)) { slider() }
            }
            AnimatedVisibility(!typing) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).padding(bottom = 4.dp)) {
                    tools.forEachIndexed { i, tool -> ToolItem(tool, panel == tool.panel, i, actions) }
                }
            }
        }
    }
}

/** The open panel's content, growing the card as it comes and cross-fading into the next tool's. */
@Composable
private fun PanelBody(panel: Panel, room: Dp, body: @Composable ColumnScope.(Panel) -> Unit) {
    AnimatedContent(
        panel,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = CARD_RADIUS, topEnd = CARD_RADIUS)),
        transitionSpec = {
            fadeIn(tween(GROW_MS, delayMillis = if (initialState == Panel.NONE) 0 else Motion.FAST_MS / 2))
                .togetherWith(fadeOut(tween(Motion.FAST_MS)))
                .using(SizeTransform(clip = true) { _, _ -> tween(GROW_MS, easing = Motion.EaseOut) })
        },
        contentAlignment = Alignment.TopCenter,
        label = "panel"
    ) { shown ->
        if (shown == Panel.NONE) {
            Spacer(Modifier.fillMaxWidth())
        } else {
            Column(Modifier.fillMaxWidth().heightIn(max = room).padding(top = GRIP_ROOM)) { body(shown) }
        }
    }
}

/** How tall a panel may be: a little over half the screen, so the page it changes stays in view, or up to the bar. */
@Composable
private fun panelRoom(typing: Boolean): Dp {
    val density = LocalDensity.current
    val screen = LocalWindowInfo.current.containerDpSize.height
    val foot = with(density) {
        WindowInsets.navigationBars.union(WindowInsets.ime).getBottom(this).toDp()
    }
    val status = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val free = screen - status - foot - TOP_HEIGHT - BAR_MARGIN * PANEL_GAPS - if (typing) 0.dp else TOOL_HEIGHT
    return if (typing) free.coerceAtLeast(MIN_PANEL) else minOf(free, screen * PANEL_SHARE).coerceAtLeast(MIN_PANEL)
}

/** Pulled down, the card closes its panel, or goes with the rest of the controls when none is open. */
@Composable
internal fun Modifier.pullDown(panel: Panel, actions: ChromeActions): Modifier {
    val open = panel != Panel.NONE
    return dragDownToDismiss(
        { if (open) actions.onPanel(panel) else actions.onDismissRiffle() },
        handle = false,
        stays = open
    )
}

internal val BAR_INSET = 10.dp
internal val BAR_MARGIN = 8.dp
internal val TOP_HEIGHT = 50.dp
private val CARD_RADIUS = 24.dp
private val ICON_BOX = 44.dp
internal val TOOL_HEIGHT = 52.dp

/** Room above the card, inside what slides, so its shadow is not cut as it comes and goes. */
private val SLIDE_ROOM = 20.dp
private val GRIP_ROOM = 14.dp
private val MIN_PANEL = 160.dp
private const val PANEL_SHARE = 0.56f
private const val PANEL_GAPS = 4
private const val GROW_MS = 280
