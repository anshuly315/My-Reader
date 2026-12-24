package com.flowfolio.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.LocalIconButtonSize
import com.flowfolio.core.designsystem.PageHeader
import com.flowfolio.core.designsystem.Picture

/**
 * The head of a top-level page: its name on the same line as its buttons, the line under it saying what the page is
 * for (owner, M4b, moved up 2026-11-07). The Shelves page had this shape already; every other page now wears it, so
 * the pages read alike and a page's select mode has somewhere to open under.
 */
@Composable
internal fun ScreenHeader(
    title: String,
    slogan: String,
    modifier: Modifier = Modifier,
    picture: Picture? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null
) {
    val narrow = LocalWindowInfo.current.containerDpSize.width < HEADER_WIDE
    PageHeader(
        title,
        slogan,
        modifier,
        picture,
        leading,
        actions = actions?.let { buttons ->
            {
                // Folded, the buttons draw at 40 dp and their invisible touch margins overlap a little, so four of
                // them leave the title its whole word ("Shelves" truncated to "Shel..."; owner, 2026-11-10).
                CompositionLocalProvider(
                    LocalIconButtonSize provides if (narrow) NARROW_BUTTON else 42.dp,
                    LocalHeaderGap provides if (narrow) NARROW_GAP else HEADER_GAP
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (narrow) NARROW_GAP else 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        buttons()
                    }
                }
            }
        }
    )
}

/** Wide enough for the full-size title beside the page's buttons (the app's two-pane breakpoint). */
private val HEADER_WIDE = 600.dp
private val NARROW_BUTTON = 40.dp
private val NARROW_GAP = (-4).dp

/** The gap between a header's buttons, for rows of buttons inside it (`SelectControls`). */
internal val LocalHeaderGap = androidx.compose.runtime.staticCompositionLocalOf { HEADER_GAP }

private val HEADER_GAP = 10.dp
