@file:Suppress("MagicNumber") // the numbers are Project Gutenberg's own for its shelves

package com.flowfolio.feature.tools

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.flowfolio.core.catalog.GutenbergSource

/** One of Project Gutenberg's own shelves; [shelf] is its number there, null for the whole site. */
enum class ExploreShelf(@param:StringRes val label: Int, private val shelf: Int?) {
    POPULAR(R.string.explore_popular, null),
    ADVENTURE(R.string.explore_adventure, 644),
    MYSTERY(R.string.explore_mystery, 640),
    SCIFI(R.string.explore_scifi, 638),
    STORIES(R.string.explore_stories, 634),
    ROMANCE(R.string.explore_romance, 639),
    CHILDREN(R.string.explore_children, 636),
    POETRY(R.string.explore_poetry, 637),
    BIOGRAPHY(R.string.explore_biography, 643),
    PHILOSOPHY(R.string.explore_philosophy, 691),

    // Novels fill the most popular row already, so they are a name and not a second row of the same covers.
    NOVELS(R.string.explore_novels, 645),
    HUMOUR(R.string.explore_humour, 641),
    MYTHS(R.string.explore_myths, 646),
    PLAYS(R.string.explore_plays, 642),
    TRAVEL(R.string.explore_travel, 648),
    ESSAYS(R.string.explore_essays, 647),
    PSYCHOLOGY(R.string.explore_psychology, 688),
    ECONOMICS(R.string.explore_economics, 696),
    POLITICS(R.string.explore_politics, 694),
    RELIGION(R.string.explore_religion, 692),
    MUSIC(R.string.explore_music, 677),
    ART(R.string.explore_art, 675),
    NATURE(R.string.explore_nature, 683),
    COOKING(R.string.explore_cooking, 678),
    MEDICINE(R.string.explore_medicine, 681),
    MATHS(R.string.explore_maths, 672),
    ANCIENT(R.string.explore_ancient, 659),
    BRITISH(R.string.explore_british, 653),
    RUSSIAN(R.string.explore_russian, 650);

    @Composable
    fun listing(): Listing = plainListing().copy(title = stringResource(label))

    /** The shelf's list without its name, for whoever only wants the books. */
    fun plainListing(): Listing = Listing("", shelf?.let(GutenbergSource::shelf))

    companion object {
        /** The shelves with a row of covers of their own; the rest are names under "Browse the shelves". */
        val rows = entries.take(ROWS)
        val names = entries.drop(ROWS)
        private const val ROWS = 10
    }
}

/** Where a tap on the round pictures leads: a shelf where the site has one, a search of its subjects otherwise. */
internal fun Category.listing(title: String): Listing = when (this) {
    Category.FICTION -> Listing(title, GutenbergSource.shelf(645))
    Category.MYSTERY -> Listing(title, GutenbergSource.shelf(640))
    Category.ADVENTURE -> Listing(title, GutenbergSource.shelf(644))
    Category.POETRY -> Listing(title, GutenbergSource.shelf(637))
    Category.PHILOSOPHY -> Listing(title, GutenbergSource.shelf(691))
    Category.SPIRITUAL -> Listing(title, GutenbergSource.shelf(692))
    Category.HISTORY, Category.SCIENCE -> Listing(title, query = GutenbergSource.subject(search))
}
