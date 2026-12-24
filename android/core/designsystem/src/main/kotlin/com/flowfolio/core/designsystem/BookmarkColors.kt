@file:Suppress("MagicNumber") // Each marker colour is its own value; naming them would only repeat them.

package com.flowfolio.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.flowfolio.core.model.BookmarkColor
import com.flowfolio.core.model.HighlightColor

/**
 * The colour of a ribbon: the original FlowFolio design's colour roles (plus a green) in light or dark, whatever the
 * app's theme (owner, 2026-10-22), so a ribbon keeps its colour when the theme changes. The hues are frozen here
 * since ADR-0052 retoned the palettes they were first borrowed from.
 */
val BookmarkColor.color: Color
    @Composable @ReadOnlyComposable
    get() {
        val dark = FlowFolio.palette.dark
        return when (this) {
            BookmarkColor.SUB_ITEM -> if (dark) Color(0xFFFF2D5A) else Color(0xFFC8102E)

            BookmarkColor.TITLE -> if (dark) Color(0xFFFF8A00) else Color(0xFF8B4D12)

            BookmarkColor.ITEM -> if (dark) Color(0xFF00F0FF) else Color(0xFF0F5F59)

            BookmarkColor.ACCENT -> if (dark) Color(0xFFC02F9A) else Color(0xFF4A2BB0)

            BookmarkColor.GREEN -> if (dark) Color(0xFF39F28F) else Color(0xFF2C7A2E)

            // The four added in M4b are fixed hues rather than palette roles: the five above are the design's own
            // colours, and there are no more roles to borrow without two ribbons coming out the same.
            BookmarkColor.TEAL -> Color(0xFF26C6DA)

            BookmarkColor.AMBER -> Color(0xFFFFB300)

            BookmarkColor.ROSE -> Color(0xFFFF4081)

            BookmarkColor.VIOLET -> Color(0xFF9575CD)
        }
    }

/** The highlighter colours: soft marker shades, the same in both themes (pages keep their own paper). */
val HighlightColor.marker: Color
    get() = when (this) {
        HighlightColor.YELLOW -> Color(0xFFFFD54F)
        HighlightColor.GREEN -> Color(0xFF81C784)
        HighlightColor.BLUE -> Color(0xFF64B5F6)
        HighlightColor.PINK -> Color(0xFFF48FB1)
        HighlightColor.PURPLE -> Color(0xFFB39DDB)
        HighlightColor.ORANGE -> Color(0xFFFFB74D)
        HighlightColor.TEAL -> Color(0xFF4DD0E1)
        HighlightColor.MINT -> Color(0xFFA5D6A7)
        HighlightColor.CORAL -> Color(0xFFFF8A65)
    }

/** What the colour is called, for TalkBack and wherever it is named in words (a string resource). */
val BookmarkColor.label: Int
    get() = when (this) {
        BookmarkColor.SUB_ITEM -> R.string.bookmark_colour_red
        BookmarkColor.TITLE -> R.string.bookmark_colour_orange
        BookmarkColor.ITEM -> R.string.bookmark_colour_cyan
        BookmarkColor.ACCENT -> R.string.bookmark_colour_magenta
        BookmarkColor.GREEN -> R.string.bookmark_colour_green
        BookmarkColor.TEAL -> R.string.bookmark_colour_teal
        BookmarkColor.AMBER -> R.string.bookmark_colour_amber
        BookmarkColor.ROSE -> R.string.bookmark_colour_rose
        BookmarkColor.VIOLET -> R.string.bookmark_colour_violet
    }
