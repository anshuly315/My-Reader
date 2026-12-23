@file:Suppress("MagicNumber") // the choices' own values, named by their entries

package com.flowfolio.core.model

/**
 * The reading fonts for EPUBs (owner's choice, ADR-0027; bundled in `:core:designsystem`), and [BOOK]: the fonts the
 * book itself ships (ADR-0030), or Literata when it ships none.
 */
enum class ReadingFont { BOOK, LITERATA, CHARTER, ATKINSON_HYPERLEGIBLE, EB_GARAMOND, SOURCE_SANS, LEXEND, ANDIKA }

/** The distance from one line's baseline to the next, as a multiple of the text size: the same in every font. */
enum class LineSpacing(val factor: Float) {
    TIGHT(1.35f),
    NORMAL(1.5f),
    RELAXED(1.7f),
    LOOSE(1.9f)
}

/** The space after a paragraph, as a multiple of the book's own. Headings, lists and code keep theirs. */
enum class ParagraphSpacing(val factor: Float) {
    CLOSE(0.35f),
    STANDARD(1f),
    OPEN(1.8f),
    AIRY(2.8f)
}

/** The white space at the sides of an EPUB page: at least [minDp], or [fraction] of the page's width if wider. */
enum class PageMargins(val minDp: Float, val fraction: Float) {
    NARROW(14f, 0.03f),
    NORMAL(28f, 0.06f),
    WIDE(44f, 0.1f)
}

/**
 * How an EPUB's text is set (M3, the "Aa" panel's text settings). Any change lays the book out again at the reader's
 * place. [sizeSp] is kept within [MIN_SIZE_SP] and [MAX_SIZE_SP].
 */
data class ReaderText(
    val font: ReadingFont = ReadingFont.LITERATA,
    val sizeSp: Int = DEFAULT_SIZE_SP,
    val lineSpacing: LineSpacing = LineSpacing.NORMAL,
    val margins: PageMargins = PageMargins.NORMAL,
    /** Paragraphs set flush on both sides, as the book asks; off sets every line ragged right. */
    val justify: Boolean = true,
    val hyphenate: Boolean = true,
    val paragraphs: ParagraphSpacing = ParagraphSpacing.STANDARD,
    /** The name of a font file the reader added, used in place of [font]; null for [font]. */
    val ownFont: String? = null
) {
    /**
     * How the font is stored: [font]'s name, or `file:` and the name of the reader's own file. Kept in the column and
     * the setting that always held the font, so no stored text has to change (see [withFont]).
     */
    val fontCode: String get() = ownFont?.let { OWN_FONT + it } ?: font.name

    /** How the spacing is stored: the lines', and the paragraphs' after a slash when they are not the book's own. */
    val spacingCode: String
        get() = if (paragraphs == ParagraphSpacing.STANDARD) lineSpacing.name else "$lineSpacing/$paragraphs"

    /** This text in the font a [fontCode] names; an unknown one gives the default. */
    fun withFont(code: String?): ReaderText {
        val own = code?.takeIf { it.startsWith(OWN_FONT) }?.removePrefix(OWN_FONT)?.ifEmpty { null }
        return copy(
            font = ReadingFont.entries.firstOrNull { it.name == code } ?: ReadingFont.LITERATA,
            ownFont = own
        )
    }

    /** This text with the spacing a [spacingCode] names; an unknown part gives the default. */
    fun withSpacing(code: String?): ReaderText {
        val parts = code.orEmpty().split('/')
        return copy(
            lineSpacing = LineSpacing.entries.firstOrNull { it.name == parts[0] } ?: LineSpacing.NORMAL,
            paragraphs = ParagraphSpacing.entries.firstOrNull { it.name == parts.getOrNull(1) }
                ?: ParagraphSpacing.STANDARD
        )
    }

    companion object {
        const val DEFAULT_SIZE_SP = 18
        const val MIN_SIZE_SP = 12
        const val MAX_SIZE_SP = 36
        private const val OWN_FONT = "file:"
    }
}
