package com.flowfolio.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.reveal
import com.flowfolio.core.model.Availability
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.pageLabel

/**
 * The actions under the title (`.acts`): Continue (or Start reading, Read again, Locate), Shelf, Goal and the star.
 * Unfolded they sit on one compact line; on a phone Continue takes the first line with the star, Shelf and Goal halve
 * the second.
 */
@Composable
internal fun DetailsActionsRow(state: DetailsUiState, book: Book, actions: DetailsActions, wide: Boolean) {
    // The button says where it lands (ADR-0052): "Continue · p. 55", "Start reading" or "Read again".
    val read = when {
        state.availability == Availability.MISSING -> stringResource(R.string.action_locate)
        book.finished -> stringResource(R.string.details_read_again)
        (book.lastPage ?: 0) > 0 -> stringResource(R.string.details_continue_at, book.pageLabel(book.lastPage ?: 0))
        else -> stringResource(R.string.details_start)
    }
    val place = Modifier.padding(top = 16.dp).reveal(4)
    if (wide) {
        FlowRow(
            place,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            ReadButton(read, actions, small = true)
            ShelfButton(actions, small = true)
            GoalButton(actions, small = true)
            FavouriteButton(book, actions)
        }
    } else {
        Column(place.widthIn(max = ACTIONS_WIDTH).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReadButton(read, actions, small = false, Modifier.weight(1f))
                FavouriteButton(book, actions)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShelfButton(actions, small = false, Modifier.weight(1f))
                GoalButton(actions, small = false, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ReadButton(text: String, actions: DetailsActions, small: Boolean, modifier: Modifier = Modifier) =
    FlowFolioButton(
        text,
        actions.onRead,
        modifier.testTag(LibraryTestTags.READ),
        small = small,
        icon = Glyph.Play
    )

@Composable
private fun ShelfButton(actions: DetailsActions, small: Boolean, modifier: Modifier = Modifier) = FlowFolioButton(
    stringResource(R.string.action_add_to_shelf_compact),
    actions.onShelves,
    modifier.testTag(LibraryTestTags.ADD_TO_SHELF),
    style = ButtonStyle.GHOST,
    small = small,
    icon = Glyph.Shelves
)

@Composable
private fun GoalButton(actions: DetailsActions, small: Boolean, modifier: Modifier = Modifier) = FlowFolioButton(
    stringResource(R.string.action_add_goal_short),
    actions.onGoal,
    modifier.testTag(LibraryTestTags.ADD_GOAL),
    style = ButtonStyle.GHOST,
    small = small,
    icon = Glyph.ReadingGoal
)

@Composable
private fun FavouriteButton(book: Book, actions: DetailsActions) = FlowFolioIconButton(
    onClick = actions.onFavorite,
    tooltip = stringResource(if (book.favorite) R.string.action_favorite_remove else R.string.action_favorite_add),
    modifier = Modifier.testTag(LibraryTestTags.DETAILS_FAVORITE)
) {
    FlowFolioGlyph(
        if (book.favorite) Glyph.StarFilled else Glyph.Star,
        null,
        color = if (book.favorite) FlowFolio.palette.accent else FlowFolio.palette.ink2,
        size = 20.dp,
        glow = false
    )
}

/** On a wide window that still shows one column, the buttons stop growing here. */
private val ACTIONS_WIDTH = 420.dp
