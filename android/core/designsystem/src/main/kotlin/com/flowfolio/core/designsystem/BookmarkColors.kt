@file:Suppress("MagicNumber") // Each marker colour is its own value; naming them would only repeat them.

package com.flowfolio.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.flowfolio.core.model.BookmarkColor
import com.flowfolio.core.model.HighlightColor

/**
 * The colour of a ribbon: dyed silk rather than light (owner, 2026-12-25: the first set, neon in the dark, looked
 * painted on), a shade lighter on dark papers so it still shows. The hues are the same nine, and fixed, so a ribbon
 * keeps its colour when the theme changes (owner, 2026-10-22).
 */
val BookmarkColor.color: Color
    @Composable @ReadOnlyComposable
    get() {
        val dark = FlowFolio.palette.dark
        return when (this) {
            BookmarkColor.SUB_ITEM -> if (dark) Color(0xFFD6686C) else Color(0xFFAE2F38)
            BookmarkColor.TITLE -> if (dark) Color(0xFFD9965A) else Color(0xFF93541F)
            BookmarkColor.ITEM -> if (dark) Color(0xFF6FB9B2) else Color(0xFF1F635D)
            BookmarkColor.ACCENT -> if (dark) Color(0xFFB987BE) else Color(0xFF584590)
            BookmarkColor.GREEN -> if (dark) Color(0xFF84BD8B) else Color(0xFF3D7543)
            BookmarkColor.TEAL -> if (dark) Color(0xFF6BB3C0) else Color(0xFF3A8F9E)
            BookmarkColor.AMBER -> if (dark) Color(0xFFDDAE52) else Color(0xFFC98F1F)
            BookmarkColor.ROSE -> if (dark) Color(0xFFDC8AA2) else Color(0xFFC25A7C)
            BookmarkColor.VIOLET -> if (dark) Color(0xFFA797CC) else Color(0xFF8470B4)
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
