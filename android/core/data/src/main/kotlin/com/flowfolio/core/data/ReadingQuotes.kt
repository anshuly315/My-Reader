package com.flowfolio.core.data

/** A line about reading, and who wrote it where. */
data class ReadingQuote(val quote: String, val author: String)

/**
 * Lines about reading for the goal's reminders (owner, M3T3) and for Home on a day without a highlight. Every one is
 * out of copyright and named with the work it comes from, so it can be looked up; one without a source stays out.
 */
object ReadingQuotes {
    val all: List<ReadingQuote> = listOf(
        ReadingQuote("There is no Frigate like a Book to take us Lands away.", "Emily Dickinson, Poems"),
        ReadingQuote(
            "He ate and drank the precious words, his spirit grew robust.",
            "Emily Dickinson, Poems"
        ),
        ReadingQuote(
            "Some books are to be tasted, others to be swallowed, and some few to be chewed and digested.",
            "Francis Bacon, Of Studies"
        ),
        ReadingQuote(
            "Reading maketh a full man; conference a ready man; and writing an exact man.",
            "Francis Bacon, Of Studies"
        ),
        ReadingQuote("A good book is the precious life-blood of a master spirit.", "John Milton, Areopagitica"),
        ReadingQuote("I cannot live without books.", "Thomas Jefferson, letter to John Adams"),
        ReadingQuote(
            "How many a man has dated a new era in his life from the reading of a book.",
            "Henry David Thoreau, Walden"
        ),
        ReadingQuote(
            "Books are the treasured wealth of the world and the fit inheritance of generations and nations.",
            "Henry David Thoreau, Walden"
        ),
        ReadingQuote(
            "Read the best books first, or you may not have a chance to read them at all.",
            "Henry David Thoreau, A Week on the Concord and Merrimack Rivers"
        ),
        ReadingQuote("’Tis the good reader that makes the good book.", "Ralph Waldo Emerson, Society and Solitude"),
        ReadingQuote("I declare after all there is no enjoyment like reading!", "Jane Austen, Pride and Prejudice"),
        ReadingQuote(
            "The person, be it gentleman or lady, who has not pleasure in a good novel, must be intolerably stupid.",
            "Jane Austen, Northanger Abbey"
        ),
        ReadingQuote(
            "And what is the use of a book, thought Alice, without pictures or conversations?",
            "Lewis Carroll, Alice’s Adventures in Wonderland"
        ),
        ReadingQuote(
            "All that mankind has done, thought, gained or been: it is lying as in magic preservation in the pages " +
                "of books.",
            "Thomas Carlyle, On Heroes"
        ),
        ReadingQuote(
            "The true University of these days is a Collection of Books.",
            "Thomas Carlyle, On Heroes"
        ),
        ReadingQuote(
            "Books are lighthouses erected in the great sea of time.",
            "Edwin Percy Whipple, Literature and Life"
        ),
        ReadingQuote(
            "Reading furnishes the mind only with materials of knowledge; it is thinking that makes what we read ours.",
            "John Locke, Of the Conduct of the Understanding"
        ),
        ReadingQuote("I love to lose myself in other men’s minds.", "Charles Lamb, The Last Essays of Elia"),
        ReadingQuote(
            "The love of learning, the sequestered nooks, and all the sweet serenity of books.",
            "Henry Wadsworth Longfellow, Morituri Salutamus"
        ),
        ReadingQuote(
            "No entertainment is so cheap as reading, nor any pleasure so lasting.",
            "Lady Mary Wortley Montagu, Letters"
        ),
        ReadingQuote(
            "The reading of all good books is like a conversation with the finest minds of past centuries.",
            "René Descartes, Discourse on the Method"
        ),
        ReadingQuote(
            "That is a good book which is opened with expectation and closed with profit.",
            "Amos Bronson Alcott, Table-Talk"
        ),
        ReadingQuote("Books, the children of the brain.", "Jonathan Swift, A Tale of a Tub"),
        ReadingQuote(
            "Dreams, books, are each a world; and books, we know, are a substantial world, both pure and good.",
            "William Wordsworth, Personal Talk"
        )
    )

    /** The line that [seed] falls on. */
    fun pick(seed: Int): ReadingQuote = all[seed.mod(all.size)]
}
