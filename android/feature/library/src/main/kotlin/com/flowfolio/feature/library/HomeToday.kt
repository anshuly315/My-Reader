package com.flowfolio.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowfolio.core.data.ReadingHistory
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioRing
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.card
import com.flowfolio.core.model.GoalPeriod
import java.time.temporal.WeekFields

/**
 * The day on one slim card: the streak with a dot for each day of the week, and the reading goal's ring beside it. Each
 * half opens its own page. [goal] is null where the goal is shown elsewhere.
 */
@Composable
internal fun TodayCard(
    history: ReadingHistory?,
    goal: GoalStatus?,
    onStats: () -> Unit,
    onGoal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).card(shape).clip(shape)) {
        if (history != null) Streak(history, onStats)
        if (history != null && goal != null) {
            Box(Modifier.padding(vertical = 14.dp).width(1.dp).fillMaxHeight().background(FlowFolio.palette.line))
        }
        if (goal != null) Goal(goal, onGoal)
    }
}

@Composable
private fun RowScope.Streak(history: ReadingHistory, onOpen: () -> Unit) {
    val p = FlowFolio.palette
    val first = history.today.with(WeekFields.of(shownLocale()).dayOfWeek(), 1)
    val streak = history.streak
    val said = if (streak == 0) {
        stringResource(R.string.home_streak_none)
    } else {
        pluralStringResource(R.plurals.home_streak, streak, streak)
    }
    val week = stringResource(R.string.home_week, readTime(history.millis(first, history.today)))
    Half(onOpen, "$said. $week", LibraryTestTags.HOME_WEEK, { FlowFolioGlyph(Glyph.Flame, null, size = 24.dp) }) {
        val short = if (streak == 0) {
            stringResource(R.string.home_streak_start)
        } else {
            pluralStringResource(R.plurals.home_streak_short, streak, streak)
        }
        HalfTitle(short)
        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(WEEK) { i ->
                val day = first.plusDays(i.toLong())
                val read = history.readOn(day)
                val edge = if (read || day == history.today) p.accent else p.ink3.copy(alpha = QUIET)
                Box(
                    Modifier
                        .size(9.dp)
                        .background(if (read) p.accent else Color.Transparent, CircleShape)
                        .border(1.5.dp, edge, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun RowScope.Goal(status: GoalStatus, onOpen: () -> Unit) {
    val p = FlowFolio.palette
    val goal = status.goal
    val title: String
    val detail: String
    if (goal == null) {
        title = stringResource(R.string.home_goal_none)
        detail = stringResource(R.string.home_goal_none_detail)
    } else {
        title = stringResource(R.string.home_goal_of, readTime(status.readMillis), readTime(goal.targetMillis))
        detail = stringResource(if (status.reached) R.string.home_goal_reached else goal.period.now)
    }
    val ring: @Composable () -> Unit = {
        FlowFolioRing(
            status.progress,
            diameter = 38.dp,
            color = if (status.reached) p.ok else null,
            celebrationId = goal?.let { "library-goal-${it.period}" }
        ) { GoalRingCentre(status.reached) }
    }
    Half(onOpen, "$title. $detail", LibraryTestTags.GOAL_CARD, ring) {
        HalfTitle(title)
        Text(
            detail,
            style = FlowFolioType.rowDetail.copy(color = if (status.reached) p.ok else p.ink2),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RowScope.Half(
    onOpen: () -> Unit,
    said: String,
    tag: String,
    mark: @Composable () -> Unit,
    words: @Composable () -> Unit
) = Row(
    Modifier
        .weight(1f)
        .fillMaxHeight()
        .clickable(role = Role.Button, onClick = onOpen)
        .testTag(tag)
        .semantics { contentDescription = said }
        .padding(horizontal = 14.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(11.dp)
) {
    // Said in one sentence above; the dots and the ring would only repeat it.
    Box(Modifier.clearAndSetSemantics {}) { mark() }
    Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(3.dp)) { words() }
}

@Composable
private fun HalfTitle(text: String) = Text(
    text,
    style = FlowFolioType.rowLabel.copy(color = FlowFolio.palette.ink),
    maxLines = 1,
    overflow = TextOverflow.Ellipsis
)

private val GoalPeriod.now: Int
    get() = when (this) {
        GoalPeriod.DAY -> R.string.home_goal_today
        GoalPeriod.WEEK -> R.string.home_goal_week
        GoalPeriod.MONTH -> R.string.home_goal_month
    }

private const val WEEK = 7
private const val QUIET = 0.55f
