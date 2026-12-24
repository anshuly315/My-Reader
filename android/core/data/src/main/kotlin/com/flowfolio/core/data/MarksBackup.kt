package com.flowfolio.core.data

/**
 * Which lines of the sync folder's marks file (highlights `H`, bookmarks `B`) this phone should take in. Reading it
 * back only adds. A mark this phone once had and no longer has was deleted here, so it stays away; without that, every
 * sync would bring a deleted highlight back.
 */
internal object MarksBackup {
    /**
     * What this phone remembers of [folder] from its last sync [at] (millis): the [stamp] of every mark it has had, for
     * the books it still has.
     */
    data class Memory(val folder: String, val at: Long, val stamps: Set<String>) {
        fun text(): String = (listOf("$folder\t$at") + stamps).joinToString("\n")

        companion object {
            fun of(text: String): Memory? {
                val lines = text.lines()
                val head = lines.first().split('\t')
                val at = head.getOrNull(1)?.toLongOrNull() ?: return null
                return Memory(head[0], at, lines.drop(1).filterTo(HashSet()) { it.isNotEmpty() })
            }
        }
    }

    /**
     * The lines of [file] to add, for the books in [known]: marks this phone lacks ([mine] are its own) and did not
     * delete. For a book in [readded] (put back in the library since the last sync) everything is taken: its marks went
     * with the book and were not deleted one by one.
     */
    fun news(
        file: List<String>,
        mine: List<String>,
        memory: Memory?,
        known: Set<String>,
        readded: Set<String> = emptySet()
    ): List<String> {
        val have = mine.mapNotNullTo(HashSet(), ::key)
        return file.filter { line ->
            val key = key(line)
            val book = bookOf(line)
            val deleted = memory != null && book !in readded && stamp(line) in memory.stamps
            key != null && book in known && !deleted && have.add(key)
        }
    }

    /** What to remember after a sync, when this phone has the marks [mine]. */
    fun remember(folder: String, at: Long, mine: List<String>, memory: Memory?, known: Set<String>): Memory {
        val kept = memory?.stamps.orEmpty().filterTo(HashSet()) { bookOf(it) in known }
        return Memory(folder, at, mine.mapNotNullTo(kept, ::stamp))
    }

    /**
     * What makes two lines the same mark. An EPUB's mark is told by its place in the text and not by its page, which
     * moves with the size of the text.
     */
    private fun key(line: String): String? {
        val f = line.split('\t')
        if (f.size <= COLOR) return null
        val place = if (f[LOCATOR].isEmpty()) "p${f[PAGE]}" else "t${f[LOCATOR]}"
        return when (f[0]) {
            BOOKMARK -> listOf(f[0], f[BOOK], place).joinToString("\t")

            HIGHLIGHT -> if (f.size > H_UPDATED) {
                listOf(f[0], f[BOOK], place, f[H_START], f[H_END]).joinToString("\t")
            } else {
                null
            }

            else -> null
        }
    }

    /** A mark and when it was made, so one made again in the same place counts as new. */
    private fun stamp(line: String): String? {
        val created = line.split('\t').getOrNull(if (line.startsWith(HIGHLIGHT)) H_CREATED else B_CREATED)
        return key(line)?.let { "$it\t${created.orEmpty()}" }
    }

    fun bookOf(line: String): String? = line.split('\t').getOrNull(BOOK)

    const val HIGHLIGHT = "H"
    const val BOOKMARK = "B"
    const val BOOK = 1
    const val PAGE = 2
    const val LOCATOR = 3
    const val COLOR = 4
    const val B_CREATED = 5
    const val H_START = 5
    const val H_END = 6
    const val H_TEXT = 7
    const val H_RECTS = 8
    const val H_NOTE = 9
    const val H_LABEL = 10
    const val H_CREATED = 11
    const val H_UPDATED = 12
}
