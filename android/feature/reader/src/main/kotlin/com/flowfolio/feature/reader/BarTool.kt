package com.flowfolio.feature.reader

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.LivelyGlyph
import com.flowfolio.core.designsystem.Motion
import com.flowfolio.core.designsystem.color
import com.flowfolio.core.designsystem.rememberTick
import com.flowfolio.core.designsystem.reveal

/** One of the bar's tools: the panel it opens and how it is shown. */
internal class BarTool(
    val panel: Panel,
    val glyph: Glyph,
    @param:StringRes val label: Int,
    val tag: String,
    val spot: CoachSpot? = null
)

/** The five tools, in the order a reader reaches for them. A PDF's look has no text to set, so it is named Page. */
internal fun barTools(reflowable: Boolean): List<BarTool> = listOf(
    BarTool(Panel.CONTENTS, Glyph.Contents, R.string.reader_contents, ReaderTestTags.CONTENTS),
    BarTool(Panel.LIGHT, Glyph.Sun, R.string.reader_tool_light, ReaderTestTags.LIGHT),
    BarTool(
        Panel.SETTINGS,
        if (reflowable) Glyph.TextSize else Glyph.Page,
        if (reflowable) R.string.reader_tab_text else R.string.reader_tab_page,
        ReaderTestTags.SETTINGS,
        CoachSpot.AA
    ),
    BarTool(Panel.NARRATOR, Glyph.Sound, R.string.reader_listen, ReaderTestTags.NARRATOR, CoachSpot.LISTEN),
    BarTool(Panel.ANNOTATIONS, Glyph.Notebook, R.string.reader_notebook, ReaderTestTags.ANNOTATIONS)
)

@Composable
internal fun RowScope.ToolItem(tool: BarTool, on: Boolean, order: Int, actions: ChromeActions) {
    val p = FlowFolio.palette
    val name = stringResource(tool.label)
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    var plays by remember { mutableIntStateOf(0) }
    val tick = rememberTick()
    val ink by animateColorAsState(if (on) p.accent else p.ink2, Motion.colorSpec(), label = "toolInk")
    val shown by animateFloatAsState(if (on) 1f else 0f, Motion.springSpec(), label = "toolPill")
    Column(
        Modifier
            .weight(1f)
            .then(tool.spot?.let { Modifier.coachSpot(it) } ?: Modifier)
            .reveal(FIRST_TOOL + order)
            .height(TOOL_HEIGHT)
            .selectable(on, touch, indication = null, role = Role.Tab) {
                plays++
                tick()
                actions.onPanel(tool.panel)
            }
            .semantics(mergeDescendants = true) { contentDescription = name }
            .testTag(tool.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Box(
            Modifier
                .size(TOOL_PILL_WIDTH, TOOL_PILL_HEIGHT)
                .background(p.accentSoft.copy(alpha = p.accentSoft.alpha * shown.coerceIn(0f, 1f)), CircleShape)
                .border(1.dp, p.accent.copy(alpha = PILL_EDGE * shown.coerceIn(0f, 1f)), CircleShape),
            contentAlignment = Alignment.Center
        ) { LivelyGlyph(tool.glyph, on, ink, size = 21.dp, pressed = pressed, plays = plays) }
        Text(
            name,
            style = FlowFolioType.tab.copy(
                color = ink,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

private val TOOL_PILL_WIDTH = 46.dp
private val TOOL_PILL_HEIGHT = 27.dp
private const val PILL_EDGE = 0.28f

/** The top bar's five parts fall into place first, then the tools, left to right. */
private const val FIRST_TOOL = 3
