package com.flowfolio.core.data

import com.flowfolio.core.model.DictionaryWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardsTest {
    private fun word(word: String, book: String? = "a", translation: String? = null, definition: String? = null) =
        DictionaryWord("$book:$word", word, book, translation = translation, definition = definition)

    @Test
    fun aWordInTwoBooksIsOneCardWithBothSidesOfWhatIsKnown() {
        val cards = Flashcards.cards(
            listOf(word("Umbra", "a", definition = "a shadow"), word("umbra ", "b", translation = "Schatten"))
        )
        assertEquals(1, cards.size)
        assertEquals("a shadow", cards[0].definition)
        assertEquals("Schatten", cards[0].translation)
    }

    @Test
    fun sentencesAndEmptyWordsMakeNoCards() {
        val sentence = "He went out into the rain without a word"
        assertTrue(Flashcards.cards(listOf(word(sentence, translation = "x"), word("umbra"))).isEmpty())
    }

    @Test
    fun aKnownWordComesBackLaterEachTime() {
        var standing: CardStanding? = null
        val gaps = List(7) {
            Flashcards.answered(standing, known = true, today = 100).also { standing = it }.dueDay - 100
        }
        assertEquals(listOf(1L, 3L, 7L, 16L, 35L, 35L, 35L), gaps)
        assertEquals(CardStanding(0, 100), Flashcards.answered(standing, known = false, today = 100))
    }

    @Test
    fun overdueCardsComeBeforeNewOnesAndLaterOnesWait() {
        val cards = Flashcards.cards(listOf("new", "later", "due", "overdue").map { word(it, definition = "d") })
        val standings = mapOf(
            "later" to CardStanding(2, 11),
            "due" to CardStanding(1, 10),
            "overdue" to CardStanding(1, 4)
        )
        assertEquals(listOf("overdue", "due", "new"), Flashcards.due(cards, standings, today = 10).map { it.key })
    }

    @Test
    fun standingsAreKeptAndBrokenLinesSkipped() {
        val standings = mapOf("über\tall" to CardStanding(3, 20_000), "umbra" to CardStanding(0, 5))
        assertEquals(standings, Flashcards.decode(Flashcards.encode(standings)))
        assertTrue(Flashcards.decode("\n9\t1\tx\n1\tsoon\ty\n1\t2").isEmpty())
    }
}
