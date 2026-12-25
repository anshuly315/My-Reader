package com.flowfolio.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Motion

/** Where Home's parts lead, and what can be done to a book in them. */
internal class HomeDoors(val links: HomeLinks, val actions: LibraryActions, val changes: HomeChanges)

/** What a part of Home needs from the page: how it is arranged, how to change that, and the page's margin. */
internal class HomeFrame(
    val layout: HomeLayout,
    val gutter: Dp,
    /** Saves a choice, as [HomeLayout] gives it. */
    val choose: (Pair<String, String>) -> Unit
)

/** Something a part's heading leads to, at its end: "See all". */
internal class HomeAction(val text: String, val onClick: () -> Unit)

/** A part of Home under its own heading: a tap on the heading folds it away to one line, and another opens it. */
@Composable
internal fun HomeSection(
    part: HomePart,
    frame: HomeFrame,
    modifier: Modifier = Modifier,
    action: HomeAction? = null,
    content: @Composable () -> Unit
) {
    val folded = part in frame.layout.folded
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = frame.gutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FoldingTitle(part, folded, Modifier.weight(1f, fill = false)) { frame.choose(frame.layout.fold(part)) }
            if (action != null && !folded) HeadingAction(part, action)
        }
        AnimatedVisibility(
            !folded,
            enter = expandVertically(tween(Motion.MEDIUM_MS, easing = Motion.Emphasized)) + fadeIn(),
            exit = shrinkVertically(tween(Motion.MEDIUM_MS, easing = Motion.Emphasized)) + fadeOut()
        ) { content() }
    }
}

@Composable
private fun FoldingTitle(part: HomePart, folded: Boolean, modifier: Modifier, onFold: () -> Unit) {
    val turn by animateFloatAsState(if (folded) FOLDED else OPEN, tween(Motion.MEDIUM_MS), label = "fold")
    val state = stringResource(if (folded) R.string.home_folded else R.string.home_open)
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onFold)
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = state
            }
            .heightIn(min = 44.dp)
            .padding(end = 10.dp)
            .testTag(LibraryTestTags.homePart(part.name)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            stringResource(part.label),
            style = FlowFolioType.sectionTitle.merge(FlowFolio.title),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        FlowFolioGlyph(
            Glyph.Back,
            null,
            color = FlowFolio.palette.ink3,
            size = 16.dp,
            glow = false,
            modifier = Modifier.rotate(turn)
        )
    }
}

@Composable
private fun HeadingAction(part: HomePart, action: HomeAction) {
    val p = FlowFolio.palette
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClickLabel = stringResource(part.label), onClick = action.onClick)
            .heightIn(min = 44.dp)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(action.text, style = FlowFolioType.sectionAction.copy(color = p.accent))
        FlowFolioGlyph(
            Glyph.Back,
            null,
            color = p.accent,
            size = 15.dp,
            glow = false,
            modifier = Modifier.rotate(HALF_TURN)
        )
    }
}

/** The back chevron pointing down for an open part, and to the side for a folded one. */
private const val OPEN = -90f
private const val FOLDED = -180f
private const val HALF_TURN = 180f
