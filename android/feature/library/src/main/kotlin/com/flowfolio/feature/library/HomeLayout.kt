package com.flowfolio.feature.library

import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.model.Options

/** A part of Home under the book being read. The reader folds it, puts it away or moves it; its name is its key. */
internal enum class HomePart(val label: Int, val glyph: Glyph) {
    TODAY(R.string.home_part_today, Glyph.Flame),
    BOOKS(R.string.home_books, Glyph.Library),
    AUTHORS(R.string.home_authors, Glyph.Edit),
    SHELVES(R.string.home_shelves, Glyph.Shelves),
    LINE(R.string.home_line, Glyph.Highlight),
    MORE(R.string.home_part_more, Glyph.Compass)
}

/** Which of the reader's books the one row of books shows. */
internal enum class HomeBooks(val label: Int, val all: LibraryFilter) {
    RECENT(R.string.home_recent, LibraryFilter.IN_PROGRESS),
    WANTED(R.string.intent_want_to_read, LibraryFilter.WANT_TO_READ),
    ADDED(R.string.home_added, LibraryFilter.ALL)
}

/** How the reader arranged Home. Each change gives the option to save, as its key and its value. */
internal data class HomeLayout(
    val order: List<HomePart> = HomePart.entries,
    val hidden: Set<HomePart> = emptySet(),
    val folded: Set<HomePart> = emptySet(),
    val books: HomeBooks = HomeBooks.RECENT
) {
    val shown: List<HomePart> get() = order.filter { it !in hidden }

    val usual: Boolean get() = order == HomePart.entries && hidden.isEmpty()

    fun show(part: HomePart, on: Boolean) =
        Options.HOME_HIDDEN to (if (on) hidden - part else hidden + part).joinToString(",") { it.name }

    fun fold(part: HomePart) =
        Options.HOME_FOLDED to (if (part in folded) folded - part else folded + part).joinToString(",") { it.name }

    /** [part] one place up ([by] -1) or down (1); at the end of the list it stays. */
    fun move(part: HomePart, by: Int): Pair<String, String> {
        val from = order.indexOf(part)
        val to = (from + by).coerceIn(order.indices)
        val next = order.toMutableList().apply { add(to, removeAt(from)) }
        return Options.HOME_ORDER to next.joinToString(",") { it.name }
    }

    companion object {
        /** Parts that did not exist when the order was saved come after the ones it names. */
        fun of(options: Map<String, String>): HomeLayout {
            fun parts(key: String) = Options.names(options, key)
                .mapNotNull { name -> HomePart.entries.firstOrNull { it.name == name } }
            return HomeLayout(
                order = (parts(Options.HOME_ORDER) + HomePart.entries).distinct(),
                hidden = parts(Options.HOME_HIDDEN).toSet(),
                folded = parts(Options.HOME_FOLDED).toSet(),
                books = HomeBooks.entries.firstOrNull { it.name == options[Options.HOME_BOOKS] } ?: HomeBooks.RECENT
            )
        }
    }
}
