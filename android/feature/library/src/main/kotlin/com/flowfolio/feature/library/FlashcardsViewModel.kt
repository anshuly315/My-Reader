package com.flowfolio.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.data.DictionaryRepository
import com.flowfolio.core.data.Flashcard
import com.flowfolio.core.data.FlashcardStore
import com.flowfolio.core.data.Flashcards
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One round of cards: what is still to ask ([queue], the first now showing) and how it has gone. */
data class FlashcardRound(
    val loading: Boolean = true,
    val queue: List<Flashcard> = emptyList(),
    val size: Int = 0,
    val turned: Boolean = false,
    /** Cards due after this round. */
    val left: Int = 0,
    /** Whether there are any cards at all, due or not. */
    val any: Boolean = false
) {
    val card: Flashcard? get() = queue.firstOrNull()
    val done: Int get() = size - queue.size

    /** The round after an answer: a card not known goes to the back, to be asked again before the round ends. */
    fun answered(known: Boolean): FlashcardRound {
        val card = card ?: return this
        return copy(queue = if (known) queue.drop(1) else queue.drop(1) + card, turned = false)
    }
}

/** The word flashcards (Notebook): a round of up to [Flashcards.ROUND] due words at a time. */
@HiltViewModel
class FlashcardsViewModel @Inject constructor(
    private val dictionary: DictionaryRepository,
    private val store: FlashcardStore
) : ViewModel() {
    private val _round = MutableStateFlow(FlashcardRound())
    val round: StateFlow<FlashcardRound> = _round.asStateFlow()

    init {
        start()
    }

    fun start() {
        viewModelScope.launch {
            val cards = Flashcards.cards(dictionary.observeWords().first())
            val due = Flashcards.due(cards, store.standings.first(), LocalDate.now().toEpochDay())

            val queue = due.take(Flashcards.ROUND)
            _round.value =
                FlashcardRound(false, queue, queue.size, left = due.size - queue.size, any = cards.isNotEmpty())
        }
    }

    fun turn() = _round.update { it.copy(turned = !it.turned) }

    fun answer(known: Boolean) {
        val card = _round.value.card ?: return
        _round.update { it.answered(known) }
        viewModelScope.launch { store.answer(card.key, known) }
    }
}
