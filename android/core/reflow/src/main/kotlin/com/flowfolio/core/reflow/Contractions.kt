package com.flowfolio.core.reflow

import android.os.Build
import android.text.Spannable
import android.text.Spanned
import android.text.style.LineBreakConfigSpan

private const val APOSTROPHE = '\u2019'

/** Where a curly apostrophe sits inside a word ("don’t", "o’clock"), not where it closes a quotation. */
internal fun apostrophesInWords(text: CharSequence): List<Int> = (1 until text.length - 1).filter {
    text[it] == APOSTROPHE && text[it - 1].isLetter() && text[it + 1].isLetter()
}

/**
 * Keeps a line from ending inside "don’t": some phones' text engines (seen on Android 17) allow a break after any curly
 * apostrophe. Only the apostrophe and the letter after it are held together. Marking the whole word, or the letter
 * before as well, left breaks behind on that phone, and would stop long words being hyphenated.
 */
internal fun Spannable.keepContractionsWhole() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    for (at in apostrophesInWords(this)) {
        setSpan(LineBreakConfigSpan.createNoBreakSpan(), at, at + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}
