package com.flowfolio.core.designsystem

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WholeWordsTest {
    @get:Rule
    val compose = createComposeRule()

    private val style = FlowFolioType.tileTitle

    @Test
    fun aLineEndingInsideAWordSplitsIt() {
        assertTrue(splitsAWord("Introduction to", 11))
        assertFalse("after the space", splitsAWord("Introduction to", 13))
        assertFalse("at a hyphen", splitsAWord("Catch-22", 6))
        assertFalse("at the end", splitsAWord("Emma", 4))
    }

    @Test
    fun aWordALittleTooLongForItsLineIsSetSmallerAndStaysWhole() {
        val wide = laid("Introduction to Law", 400, null)
        val word = with(compose.density) { wide.getHorizontalPosition("Introduction".length, true).toDp() }
        val narrow = (word.value * 0.95f).toInt()

        assertTrue("it breaks as it is", breaks(laid("Introduction to Law", narrow, null)))
        val fitted = laid("Introduction to Law", narrow, WholeWords(style.fontSize))
        assertFalse("it stays whole", breaks(fitted))
        assertTrue("by being smaller", fitted.layoutInput.style.fontSize.value < style.fontSize.value)
    }

    @Test
    fun aTitleThatFitsKeepsItsSize() {
        assertEquals(style.fontSize, laid("Emma", 200, WholeWords(style.fontSize)).layoutInput.style.fontSize)
    }

    private fun breaks(laid: TextLayoutResult) =
        (0 until laid.lineCount - 1).any { splitsAWord(laid.layoutInput.text.text, laid.getLineEnd(it)) }

    private fun laid(text: String, width: Int, size: TextAutoSize?): TextLayoutResult {
        shown.value = Triple(text, width, size)
        if (!set) {
            set = true
            compose.setContent {
                val (words, room, fit) = shown.value
                // A text of its own each time: one already laid out does not ask again when only its sizing changes.
                key(shown.value) {
                    BasicText(
                        words,
                        Modifier.width(room.dp),
                        style = style,
                        onTextLayout = { result = it },
                        maxLines = 2,
                        minLines = 2,
                        autoSize = fit
                    )
                }
            }
        }
        compose.waitForIdle()
        return checkNotNull(result)
    }

    private val shown = mutableStateOf(Triple("", 0, null as TextAutoSize?))
    private var set = false
    private var result: TextLayoutResult? = null
}
