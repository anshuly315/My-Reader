package com.flowfolio.core.data

import android.content.Context
import com.flowfolio.core.model.DictionaryWord
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A saved word as a card: the word on the front, what it means on the back. */
data class Flashcard(
    val key: String,
    val word: String,
    val translation: String?,
    val definition: String?,
    val partOfSpeech: String?,
    val bookId: String?
)

/** Where a card stands: its [box] (how often in a row it was known) and the day it is due, in epoch days. */
data class CardStanding(val box: Int, val dueDay: Long)

/**
 * The flashcards' rules. Each time a word is known it moves up a box and comes back later (1, 3, 7, 16, then 35 days);
 * a word not known goes back to the start and is asked again the same day.
 */
object Flashcards {
    private val DAYS = longArrayOf(0, 1, 3, 7, 16, 35)

    /** How many cards one round asks. */
    const val ROUND = 20

    /** A card in the last box is learnt; it still comes back now and then. */
    val lastBox = DAYS.lastIndex

    /** Longer passages were translated to be read, not learnt. */
    private const val MAX_WORDS = 3
    private const val MAX_CHARS = 40

    /** One card per word, however many books it was looked up in; words with nothing on the back make none. */
    fun cards(words: List<DictionaryWord>): List<Flashcard> = words
        .filter { it.word.length <= MAX_CHARS && it.word.trim().split(' ').size <= MAX_WORDS }
        .groupBy { keyOf(it.word) }
        .mapNotNull { (key, same) ->
            val translation = same.firstNotNullOfOrNull { w -> w.translation?.takeIf { it.isNotBlank() } }
            val defined = same.firstOrNull { !it.definition.isNullOrBlank() }
            if (key.isEmpty() || (translation == null && defined == null)) return@mapNotNull null
            Flashcard(
                key,
                same.first().word.trim(),
                translation,
                defined?.definition,
                defined?.partOfSpeech,
                same.firstNotNullOfOrNull { it.bookId }
            )
        }

    /** The cards to ask on [today]: those longest due first, then words never asked, in the order given. */
    fun due(cards: List<Flashcard>, standings: Map<String, CardStanding>, today: Long): List<Flashcard> {
        val (seen, fresh) = cards.partition { it.key in standings }
        return seen.filter { standings.getValue(it.key).dueDay <= today }
            .sortedBy { standings.getValue(it.key).dueDay } + fresh
    }

    fun answered(before: CardStanding?, known: Boolean, today: Long): CardStanding {
        val box = if (known) ((before?.box ?: 0) + 1).coerceAtMost(lastBox) else 0
        return CardStanding(box, today + DAYS[box])
    }

    fun keyOf(word: String): String = word.trim().lowercase()

    /** One line per card: box, due day, then the word (which may hold anything but a line break). */
    fun encode(standings: Map<String, CardStanding>): String = standings.entries.joinToString("\n") { (key, s) ->
        "${s.box}\t${s.dueDay}\t${key.replace('\n', ' ')}"
    }

    fun decode(text: String): Map<String, CardStanding> = text.lines().mapNotNull { line ->
        val f = line.split('\t', limit = 3)
        val box = f[0].toIntOrNull()?.takeIf { it in 0..lastBox }
        val day = f.getOrNull(1)?.toLongOrNull()
        val key = f.getOrNull(2)?.takeIf { it.isNotBlank() }
        if (box == null || day == null || key == null) null else key to CardStanding(box, day)
    }.toMap()
}

/** Keeps where each card stands, in a small file of the app's own. */
@Singleton
class FlashcardStore @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher
) {
    private val file get() = File(context.filesDir, "flashcards.txt")
    private val lock = Mutex()
    private val state = MutableStateFlow<Map<String, CardStanding>?>(null)

    val standings: Flow<Map<String, CardStanding>> = state.filterNotNull().onStart { load() }

    suspend fun answer(key: String, known: Boolean) = change {
        it + (key to Flashcards.answered(it[key], known, LocalDate.now().toEpochDay()))
    }

    suspend fun clear() = change { emptyMap() }

    private suspend fun load() = lock.withLock { current() }

    private suspend fun change(by: (Map<String, CardStanding>) -> Map<String, CardStanding>) = lock.withLock {
        val next = by(current())
        state.value = next
        withContext(io) {
            try {
                // Written beside the file, then put in its place: a phone switched off half way loses nothing.
                val part = File(file.path + ".part")
                part.writeText(Flashcards.encode(next))
                part.renameTo(file)
            } catch (e: IOException) {
                android.util.Log.w("Flashcards", "could not save", e)
            }
        }
        Unit
    }

    private suspend fun current(): Map<String, CardStanding> = state.value ?: withContext(io) {
        runCatching { Flashcards.decode(file.readText()) }.getOrDefault(emptyMap())
    }.also { state.value = it }
}
