package com.flowfolio.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioSheet
import com.flowfolio.core.designsystem.FlowFolioToggle
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.SheetGroup
import com.flowfolio.core.designsystem.SoftTile
import com.flowfolio.core.designsystem.rememberTick

/** "Arrange Home": every part with a switch to show it and arrows to move it. The page changes behind the sheet. */
@Composable
internal fun ArrangeHomeSheet(
    layout: HomeLayout,
    choose: (Pair<String, String>) -> Unit,
    onUsual: () -> Unit,
    onDismiss: () -> Unit
) {
    FlowFolioSheet(onDismiss, title = stringResource(R.string.home_arrange)) {
        Text(
            stringResource(R.string.home_arrange_hint),
            style = FlowFolioType.body.copy(color = FlowFolio.palette.ink2)
        )
        SheetGroup {
            layout.order.forEachIndexed { i, part ->
                PartRow(part, part !in layout.hidden, { choose(layout.show(part, it)) }) {
                    val name = stringResource(part.label)
                    Move(stringResource(R.string.home_move_up, name), UP, i > 0) { choose(layout.move(part, -1)) }
                    Move(stringResource(R.string.home_move_down, name), DOWN, i < layout.order.lastIndex) {
                        choose(layout.move(part, 1))
                    }
                }
            }
        }
        if (!layout.usual) {
            FlowFolioButton(
                stringResource(R.string.home_arrange_usual),
                onUsual,
                Modifier.padding(top = 14.dp),
                style = ButtonStyle.GHOST,
                small = true
            )
        }
    }
}

@Composable
private fun PartRow(part: HomePart, on: Boolean, onShow: (Boolean) -> Unit, moves: @Composable () -> Unit) {
    val tick = rememberTick()
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .toggleable(on, role = Role.Switch) {
                    tick()
                    onShow(it)
                }
                .testTag(LibraryTestTags.homeShow(part.name))
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SoftTile(part.glyph, size = 34.dp)
            Text(
                stringResource(part.label),
                style = FlowFolioType.rowLabel.copy(color = if (on) FlowFolio.palette.ink else FlowFolio.palette.ink3),
                modifier = Modifier.weight(1f)
            )
            FlowFolioToggle(on, null)
        }
        moves()
    }
}

@Composable
private fun Move(label: String, turned: Float, enabled: Boolean, onClick: () -> Unit) = FlowFolioIconButton(
    { if (enabled) onClick() },
    Modifier.alpha(if (enabled) 1f else GONE),
    size = 40.dp,
    ghost = true,
    tooltip = label
) { FlowFolioGlyph(Glyph.Back, null, Modifier.rotate(turned), color = FlowFolio.palette.ink2, size = 18.dp) }

/** The back chevron turned to point up or down. */
private const val UP = 90f
private const val DOWN = -90f

/** An arrow that leads nowhere is faint, and keeps its room so the others stay in line. */
private const val GONE = 0.25f
