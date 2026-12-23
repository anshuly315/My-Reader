@file:Suppress("MatchingDeclarationName")

package com.flowfolio.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioSheet
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph

/** One choice in a [ChoiceSheetRow]: its name and an optional line saying what it does. */
internal data class SheetChoice(val label: String, val detail: String? = null)

/**
 * A setting with many choices (idea from Lede): the row shows its name and the current choice in a pill; tapping it
 * opens a sheet listing every choice, each on its own line with what it does, the current one filled and ticked.
 * Used where a row of buttons would be too cramped to read.
 */
@Composable
internal fun ChoiceSheetRow(
    title: Int,
    detail: Int?,
    choices: List<SheetChoice>,
    selected: Int,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val p = FlowFolio.palette
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button) { open = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label(title, detail, Modifier.weight(1f).padding(end = 12.dp))
        choices.getOrNull(selected)?.let {
            Text(
                it.label,
                style = FlowFolioType.chip.copy(color = p.accent),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(p.accentSoft)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
    if (open) {
        FlowFolioSheet(onDismissRequest = { open = false }, title = stringResource(title)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                choices.forEachIndexed { i, c ->
                    val on = i == selected
                    val shape = RoundedCornerShape(
                        topStart = if (i == 0) 20.dp else 6.dp,
                        topEnd = if (i == 0) 20.dp else 6.dp,
                        bottomStart = if (i == choices.lastIndex) 20.dp else 6.dp,
                        bottomEnd = if (i == choices.lastIndex) 20.dp else 6.dp
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (on) p.accentSoft else p.surface2)
                            .clickable(role = Role.RadioButton) {
                                onSelect(i)
                                open = false
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(c.label, style = FlowFolioType.rowLabel.merge(FlowFolio.item))
                            c.detail?.let { Text(it, style = FlowFolioType.rowDetail.merge(FlowFolio.hint)) }
                        }
                        if (on) FlowFolioGlyph(Glyph.Check, null, color = p.accent, size = 20.dp)
                    }
                }
            }
        }
    }
}
