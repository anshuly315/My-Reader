package com.flowfolio.core.reflow

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.LineBreakConfigSpan
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A line never ends inside "don’t". The laptop's text engine doesn't break there, so the marks are checked. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ApostropheBreakTest {
    @Test
    fun onlyApostrophesInsideWordsCount() {
        assertEquals(listOf(3), apostrophesInWords("don’t"))
        assertEquals(listOf(1), apostrophesInWords("o’clock"))
        assertEquals(emptyList<Int>(), apostrophesInWords("the boys’ books, ‘so’ he said’"))
        assertEquals(emptyList<Int>(), apostrophesInWords("’"))
        assertEquals(emptyList<Int>(), apostrophesInWords(""))
    }

    @Test
    fun aParagraphHoldsTheApostropheToTheNextLetter() {
        val paginator = Paginator(PageSpec(600, 900, 30f, Locale.ENGLISH)) { null }
        val block = Block.Text(0, SpannableStringBuilder("I don’t want it"), TextStyle())
        val text = paginator.layout(block).text as Spanned
        val held = text.getSpans(0, text.length, LineBreakConfigSpan::class.java)
        assertEquals(listOf(5 to 7), held.map { text.getSpanStart(it) to text.getSpanEnd(it) })
        // The book's own text is shared between layouts, so it isn't marked.
        assertEquals(0, (block.text as Spanned).getSpans(0, 5, LineBreakConfigSpan::class.java).size)
    }
}
