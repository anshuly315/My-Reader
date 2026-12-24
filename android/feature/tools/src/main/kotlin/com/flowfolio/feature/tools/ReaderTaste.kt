package com.flowfolio.feature.tools

import com.flowfolio.core.catalog.CatalogBook
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow

/**
 * A book the reader has, as far as choosing others by it needs. [liking] counts what they have shown of it: 1 for
 * having it, more for reading, finishing or starring it. It never leaves the phone.
 */
data class OwnedBook(
    val title: String,
    val author: String = "",
    val subjects: List<String> = emptyList(),
    val liking: Int = 1
)

/** The reader's books, and whether they want others recommended; the app answers from the library and the settings. */
interface ReaderTaste {
    val books: Flow<List<OwnedBook>>

    /** The "Recommended books" switch in Settings. */
    val wanted: Flow<Boolean>
}

/**
 * The shelves to recommend from, best first: at most [max], and only ones the reader's books point to. The choice is
 * made here, from titles and subjects, so the site is only ever asked for a shelf by its number.
 */
internal fun shelvesFor(books: List<OwnedBook>, max: Int = SHELVES): List<ExploreShelf> {
    val scores = HashMap<ExploreShelf, Int>()
    books.forEach { book ->
        val subjects = book.subjects.joinToString(" / ").lowercase()
        val title = book.title.lowercase()
        TELLTALES.forEach { (shelf, words) ->
            val points = when {
                shelf in STUDY && (words.containsMatchIn(subjects) || words.containsMatchIn(title)) -> 1
                words.containsMatchIn(subjects) -> SUBJECT_POINTS
                words.containsMatchIn(title) -> 1
                else -> 0
            }
            if (points > 0) scores.merge(shelf, points * book.liking, Int::plus)
        }
    }
    return scores.entries
        .sortedWith(compareByDescending<Map.Entry<ExploreShelf, Int>> { it.value }.thenBy { it.key.ordinal })
        .take(max)
        .map { it.key }
}

/**
 * The day's books out of [shelves]' lists: one from each in turn, without the ones the reader [owned] already or that
 * two shelves share. Each day shuffles a shelf's best-loved books afresh, so the row is new every morning and the same
 * until the next.
 */
internal fun pick(shelves: List<List<CatalogBook>>, owned: List<OwnedBook>, day: Long, max: Int): List<CatalogBook> {
    val have = owned.mapTo(HashSet()) { plainTitle(it.title) }
    val decks = shelves.mapIndexed { i, books -> books.shuffled(Random(day * DECKS + i)) }
    val turns = (
        0 until (
            decks.maxOfOrNull {
                it.size
            } ?: 0
            )
        ).flatMap { turn -> decks.mapNotNull { it.getOrNull(turn) } }
    return turns
        .filter { it.available && plainTitle(it.title) !in have }
        .distinctBy { plainTitle(it.title) }
        .take(max)
}

/** A title without its subtitle, article, case and punctuation: how the same book is known under two spellings. */
internal fun plainTitle(title: String): String = title.lowercase()
    .substringBefore(';').substringBefore(':').substringBefore(" or, ")
    .replace(Regex("[^\\p{L}\\p{N} ]"), "")
    .trim()
    .replace(Regex("^(the|a|an) "), "")
    .replace(Regex("\\s+"), " ")

/** Finds any of [starts] at the start of a word; one ending in "!" has to be the whole word. */
private fun words(vararg starts: String) = Regex(
    starts.joinToString("|", "\\b(", ")") {
        if (it.endsWith('!')) Regex.escape(it.dropLast(1)) + "\\b" else Regex.escape(it)
    }
)

/** What a textbook is about says little of what its reader opens in the evening, so these count for less. */
private val STUDY = setOf(ExploreShelf.MEDICINE, ExploreShelf.MATHS, ExploreShelf.ECONOMICS)

/** Beginnings of words that tell what kind of book it is, for the shelves worth recommending from. */
private val TELLTALES: Map<ExploreShelf, Regex> = mapOf(
    ExploreShelf.ADVENTURE to words("adventure", "sea stories", "voyage", "pirate", "treasure", "whaling", "survival"),
    ExploreShelf.MYSTERY to words("detective", "mystery", "mysteries", "crime", "murder", "sherlock", "thriller"),
    ExploreShelf.SCIFI to words("science fiction", "time travel", "space!", "robot", "dystopia", "alien"),
    ExploreShelf.STORIES to words("short stories", "tales", "stories"),
    ExploreShelf.ROMANCE to words("love stories", "romance", "courtship", "marriage", "love!"),
    ExploreShelf.CHILDREN to words("children", "juvenile", "fairy tale", "nursery"),
    ExploreShelf.POETRY to words("poetry", "poems", "verse", "sonnet"),
    ExploreShelf.BIOGRAPHY to words("biography", "autobiography", "memoir", "diaries", "correspondence"),
    ExploreShelf.PHILOSOPHY to words("philosoph", "ethics", "stoic", "logic", "metaphysics", "meditations"),
    ExploreShelf.NOVELS to words("fiction", "novel", "social life and customs"),
    ExploreShelf.HUMOUR to words("humor", "humour", "satire", "wit and"),
    ExploreShelf.MYTHS to words("mythology", "myths", "folklore", "legends"),
    ExploreShelf.PLAYS to words("drama", "plays", "tragedies", "comedies"),
    ExploreShelf.TRAVEL to words("travel", "description and travel", "journeys"),
    ExploreShelf.ESSAYS to words("essays"),
    ExploreShelf.PSYCHOLOGY to words("psycholog", "psychiatr", "psychoanaly", "habit", "behavior", "behaviour"),
    ExploreShelf.ECONOMICS to words("economic", "finance", "money", "business", "management", "marketing", "invest"),
    ExploreShelf.POLITICS to words("politic", "government", "democracy"),
    ExploreShelf.RELIGION to words("religio", "spiritual", "bible", "gita", "hindu", "buddh", "yoga", "upanishad"),
    ExploreShelf.MUSIC to words("music", "piano", "guitar"),
    ExploreShelf.ART to words("painting", "drawing", "art history", "sculpture", "photograph"),
    ExploreShelf.NATURE to words("nature", "natural history", "birds!", "wildlife", "botany", "ecology"),
    ExploreShelf.COOKING to words("cooking", "cookery", "recipes", "cookbook"),
    ExploreShelf.MEDICINE to words(
        "medicine", "medical", "anatomy", "surgery", "surgical", "disease", "physiolog", "patholog", "pharmacolog",
        "clinical", "nursing", "health", "orthopaedic", "orthopedic", "paediatric", "pediatric", "radiolog"
    ),
    ExploreShelf.MATHS to words("mathematic", "algebra", "geometry", "calculus", "statistics"),
    ExploreShelf.ANCIENT to words("rome!", "romans", "roman empire", "ancient", "greek", "classical literature"),
    ExploreShelf.RUSSIAN to words("russia", "dostoev", "tolstoy")
)

private const val SHELVES = 3
private const val SUBJECT_POINTS = 3

/** More shelves than a day ever uses, so no two decks share a shuffle. */
private const val DECKS = 31L
