package com.flowfolio.core.designsystem

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit

/**
 * A title's text size: [size], or a little smaller where a long word would not fit its line whole ("Introductio / n").
 * Under a small cover that was common, the more so once books could be pinched smaller.
 */
data class WholeWords(private val size: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        STEPS.map { size * it }.firstOrNull { step ->
            val laid = performLayout(constraints, text, step)
            (0 until laid.lineCount - 1).none { splitsAWord(text.text, laid.getLineEnd(it)) }
        } ?: (size * STEPS.last())
}

/** Whether a line that ends at [end] of [text] ends inside a word. */
internal fun splitsAWord(text: String, end: Int): Boolean =
    end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()

private val STEPS = listOf(1f, 0.92f, 0.85f, 0.78f)
