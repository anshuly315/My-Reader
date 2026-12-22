package com.flowfolio.core.data

import com.flowfolio.core.model.Shelf

/**
 * The sync folder's shelves file: one tab-separated line per shelf (`S`, name, colour), per book on a shelf (`M`, shelf
 * name, book) in shelf order, and per book with a reading intention such as "Want to read" (`W`, book, intention).
 *
 * Reading it back only adds. Something this phone wrote last time and no longer has was removed here, so it stays
 * away ([additions]); without that, every sync would bring a deleted shelf back.
 */
internal object ShelvesBackup {
    const val SHELF = "S"
    const val MEMBER = "M"
    const val INTENT = "W"

    /** This phone's shelves and [intents] (book id to intention name) as lines. */
    fun lines(shelves: List<Shelf>, intents: Map<String, String>): List<String> = buildList {
        for (shelf in shelves) {
            add(row(SHELF, shelf.name, shelf.color?.name.orEmpty()))
            shelf.bookIds.forEach { add(row(MEMBER, shelf.name, it)) }
        }
        intents.forEach { (book, intent) -> add(row(INTENT, book, intent)) }
    }

    /**
     * The lines of [file] this phone should take in: those it lacks ([mine]) and did not write itself last time
     * ([written]). A shelf counts by its name and an intention by its book, whatever colour or intention goes with it.
     */
    fun additions(file: List<String>, mine: List<String>, written: List<String>): List<String> {
        val skip = (mine + written).mapTo(HashSet(), ::keyOf)
        return file.filter { isRow(it) && skip.add(keyOf(it)) }
    }

    /** The lines of [file] about books this phone does not have, kept in the file for when it does. */
    fun waiting(file: List<String>, known: Set<String>): List<String> =
        file.filter { line -> isRow(line) && bookOf(line)?.let { it !in known } ?: false }

    fun fields(line: String): List<String> = line.split('\t').map(::unesc)

    fun bookOf(line: String): String? = fields(line).let { f ->
        when (f[0]) {
            MEMBER -> f[2]
            INTENT -> f[1]
            else -> null
        }
    }

    private fun isRow(line: String) = line.split('\t').let { it.size >= FIELDS && it[0] in KINDS && it[1].isNotBlank() }

    private fun keyOf(line: String): String {
        val f = line.split('\t')
        return if (f[0] == MEMBER) f.take(FIELDS).joinToString("\t") else f.take(2).joinToString("\t")
    }

    private fun row(vararg fields: String) = fields.joinToString("\t", transform = ::esc)

    private fun esc(t: String) = t.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n")

    private fun unesc(t: String) = ESCAPE.replace(t) { m ->
        when (val c = m.groupValues[1]) {
            "t" -> "\t"
            "n" -> "\n"
            else -> c
        }
    }

    private const val FIELDS = 3
    private val KINDS = setOf(SHELF, MEMBER, INTENT)
    private val ESCAPE = Regex("""\\(.)""")
}
