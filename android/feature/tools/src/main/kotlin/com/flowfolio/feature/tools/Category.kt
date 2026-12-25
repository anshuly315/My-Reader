package com.flowfolio.feature.tools

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.bleed

/**
 * A kind of book with a picture of its own. [search] is what a tap looks for: the catalogs file their books in
 * English, whatever language the app is in. [words] finds the kind in the name of a catalog's folder.
 */
internal enum class Category(
    @param:StringRes val label: Int,
    @param:DrawableRes val picture: Int,
    val search: String,
    words: String
) {
    FICTION(
        R.string.category_fiction,
        R.drawable.art_category_fiction,
        "fiction",
        "(?<!non[- ])\\bfiction|\\bnovels?\\b|\\bstories\\b"
    ),
    MYSTERY(
        R.string.category_mystery,
        R.drawable.art_category_mystery,
        "mystery",
        "\\bmyster|\\bdetective|\\bcrime\\b"
    ),
    ADVENTURE(R.string.category_adventure, R.drawable.art_category_adventure, "adventure", "\\badventure|\\btravel"),
    HISTORY(R.string.category_history, R.drawable.art_category_history, "history", "\\bhistor"),
    SCIENCE(R.string.category_science, R.drawable.art_category_science, "science", "\\bscien|\\btechnolog"),
    POETRY(R.string.category_poetry, R.drawable.art_category_poetry, "poetry", "\\bpoe(try|ms?)\\b"),
    PHILOSOPHY(R.string.category_philosophy, R.drawable.art_category_philosophy, "philosophy", "\\bphilosoph"),
    SPIRITUAL(R.string.category_spiritual, R.drawable.art_category_spiritual, "religion", "\\bspiritual|\\breligio");

    private val pattern = Regex(words, RegexOption.IGNORE_CASE)

    companion object {
        /** The narrower kinds first: "Crime fiction" is a mystery, while "Science fiction" is fiction. */
        private val order = listOf(MYSTERY, ADVENTURE, HISTORY, POETRY, FICTION, SCIENCE, PHILOSOPHY, SPIRITUAL)

        /** The kind a folder called [title] holds, or null when its name does not say. */
        fun of(title: String): Category? = order.firstOrNull { it.pattern.containsMatchIn(title) }
    }
}

/** The kinds of book as round pictures, scrolling sideways past the page's [side] margins; a tap picks one. */
@Composable
internal fun CategoryRow(query: String, side: Dp, onPick: (Category) -> Unit) {
    val p = FlowFolio.palette
    Row(
        Modifier.bleed(side).horizontalScroll(rememberScrollState()).padding(horizontal = side - PICTURE_IN),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Category.entries.forEach { c ->
            val chosen = query.trim().equals(c.search, ignoreCase = true)
            Column(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .selectable(chosen, role = Role.Button) { onPick(c) }
                    .padding(PICTURE_IN),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(
                    painterResource(c.picture),
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .then(if (chosen) Modifier.border(2.dp, p.accent, CircleShape) else Modifier)
                )
                Text(
                    stringResource(c.label),
                    style = FlowFolioType.body.copy(fontSize = 12.5.sp, color = if (chosen) p.ink else p.ink2),
                    maxLines = 1
                )
            }
        }
    }
}

private val PICTURE_IN = 6.dp
