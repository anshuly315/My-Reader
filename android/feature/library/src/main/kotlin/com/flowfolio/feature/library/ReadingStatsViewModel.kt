package com.flowfolio.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowfolio.core.data.DictionaryRepository
import com.flowfolio.core.data.FlashcardStore
import com.flowfolio.core.data.Flashcards
import com.flowfolio.core.data.LibraryRepository
import com.flowfolio.core.data.ReadingHistory
import com.flowfolio.core.data.ReadingRepository
import com.flowfolio.core.model.Book
import com.flowfolio.core.model.LibrarySort
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** What the statistics page and Home show; null [history] while it loads. */
data class ReadingStatsState(
    val history: ReadingHistory? = null,
    val books: Map<String, Book> = emptyMap(),
    /** Books finished this calendar year. */
    val finishedThisYear: Int = 0,
    /** Saved words with something on the back, and how many of them are due today. */
    val cards: Int = 0,
    val cardsDue: Int = 0
)

/** The reading history for the statistics page and Home, worked out again whenever they come back on screen. */
@HiltViewModel
class ReadingStatsViewModel @Inject constructor(
    reading: ReadingRepository,
    library: LibraryRepository,
    dictionary: DictionaryRepository,
    flashcards: FlashcardStore
) : ViewModel() {
    val state: StateFlow<ReadingStatsState> = combine(
        reading.observeSpans(),
        library.observeBooks(LibrarySort.RECENT),
        dictionary.observeWords(),
        flashcards.standings
    ) { spans, books, words, standings ->
        val history = ReadingHistory.of(spans, System.currentTimeMillis())
        val cards = Flashcards.cards(words)
        ReadingStatsState(
            history = history,
            books = books.associateBy { it.id },
            finishedThisYear = books.count { book ->
                book.finishedAtMillis?.let {
                    Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).year == history.today.year
                } == true
            },
            cards = cards.size,
            cardsDue = Flashcards.due(cards, standings, history.today.toEpochDay()).size
        )
    }.flowOn(Dispatchers.Default)
        // Counted afresh on return, so a day that turned meanwhile is seen.
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), ReadingStatsState())
}
