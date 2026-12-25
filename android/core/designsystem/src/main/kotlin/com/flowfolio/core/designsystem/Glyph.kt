package com.flowfolio.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * FlowFolio's glyphs on a 24-unit grid: the mock's own icons (ADR-0015) plus a few reader ones in the same style.
 * [stroke] is the mock's `stroke-width`; [filled] glyphs are drawn solid.
 */
enum class Glyph(internal val pathData: String, internal val stroke: Float = 2f, internal val filled: Boolean = false) {
    Back("M15 18l-6-6 6-6", stroke = 2.4f),
    Search("M18 11a7 7 0 1 1-14 0a7 7 0 1 1 14 0z M20 20l-3.5-3.5"),
    Add("M12 5v14 M5 12h14", stroke = 2.2f),
    Compass("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z M15.8 8.2l-2.2 5.4-5.4 2.2 2.2-5.4z"),
    More(
        "M7 12a2 2 0 1 1-4 0a2 2 0 1 1 4 0z M14 12a2 2 0 1 1-4 0a2 2 0 1 1 4 0z M21 12a2 2 0 1 1-4 0a2 2 0 1 1 4 0z",
        filled = true
    ),
    Bookmark("M6 3h12v18l-6-4-6 4V3z", stroke = 2.2f),
    Play("M7 4v16l13-8z", filled = true),

    /** The chapter after and the chapter before, in a player. */
    SkipNext("M5 5v14l10-7z M17 5h2.2v14H17z", filled = true),
    SkipPrevious("M19 5v14L9 12z M4.8 5H7v14H4.8z", filled = true),
    Library("M4 19V5a1 1 0 0 1 1-1h3v15 M8 19V4h4v15 M13.5 5.2l3.9-1 3.6 14.6-3.9 1z M3 20h18", stroke = 1.9f),

    /** Books standing on two shelves. */
    Shelves(
        "M3 11h18 M3 21h18 M6 11V4.5 M10 11V3.5 M14 11V5.5 M19 11l-2-6 " +
            "M6 21v-5.5 M10.5 21l2-5.5 M16 21v-6 M19.5 21v-4.5",
        stroke = 1.9f
    ),
    Settings(
        "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z " +
            "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21" +
            "a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1" +
            "a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8" +
            "l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1" +
            "a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9" +
            "a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
        stroke = 1.9f
    ),
    Bell("M6 16V11a6 6 0 1 1 12 0v5l2 2H4l2-2z M10 20a2 2 0 0 0 4 0 M12 3v2"),
    Contents("M9 6.5h11 M9 12h11 M9 17.5h11 M4.5 6.5h.01 M4.5 12h.01 M4.5 17.5h.01"),
    GoTo("M6 3.5h8l4.5 4.5v12.5H6z M14 3.5V8h4.5 M9 14h6 M12.5 11.5L15 14l-2.5 2.5"),
    Sort("M7 4.5v15 M4 16.5l3 3 3-3 M17 19.5v-15 M14 7.5l3-3 3 3"),
    Book("M4.5 5.5c2.5-1 5-1 7.5.8 2.5-1.8 5-1.8 7.5-.8v13c-2.5-1-5-1-7.5.8-2.5-1.8-5-1.8-7.5-.8z M12 6.3v13.5"),
    Lock("M6.5 11h11v9.5h-11z M8.5 11V8a3.5 3.5 0 0 1 7 0v3 M12 14.8v2"),
    MissingFile("M6 3h8.5L19 7.5V21H6z M14.5 3v4.5H19 M10 12l5 5 M15 12l-5 5"),
    Folder("M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z M3 10h18", stroke = 1.9f),
    Edit("M4 20h4L18.5 9.5a2.1 2.1 0 0 0-3-3L5 17v3z M13.5 8.5l2 2"),
    Trash("M4 7h16 M10 11v6 M14 11v6 M6 7l1 13h10l1-13 M9 7V4h6v3"),

    /** Headphones: Reading Atmosphere, the ambience under the page (ADR-0052; the smiley read as a mood). */
    Ambience("M4 15v-3a8 8 0 0 1 16 0v3 M4 15h3v6H5.5A1.5 1.5 0 0 1 4 19.5z M20 15h-3v6h1.5a1.5 1.5 0 0 0 1.5-1.5z"),

    /** A ringed notebook with ruled lines: the Notebook tab, everything marked in every book (ADR-0052). */
    Notebook(
        "M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7z M7 3v18 M10.5 8h5 M10.5 12h5 M10.5 16h3 " +
            "M4.5 7.5h3 M4.5 12h3 M4.5 16.5h3"
    ),

    /** A highlighter over a line of text (annotations). */
    Highlight("M14.5 4.5l5 5L11 18H6v-5z M12.5 6.5l5 5 M4 21h16"),

    /** A large and a small letter A: text settings. */
    TextSize("M3 19L8 5l5 14 M4.8 14.5h6.4 M14 19l3.5-9 3.5 9 M15.2 16h4.6"),

    /** A sheet of paper with a folded corner: page settings. */
    Page("M6 3h8.5L19 7.5V21H6z M14.5 3v4.5H19 M9 12h7 M9 15.5h7"),

    /** Three sliders: controls and sound. */
    Sliders("M4 6h9 M17 6h3 M4 12h3 M11 12h9 M4 18h11 M19 18h1 M15 4v4 M9 10v4 M17 16v4"),

    /** A tick in a circle: select mode. */
    Select("M12 3a9 9 0 1 1 0 18a9 9 0 1 1 0-18z M8 12.4l2.8 2.8L16.2 9.6"),

    /** A tick: chosen. */
    Check("M5 12.5l4.5 4.5L19 7.5", stroke = 2.6f),
    Close("M6 6l12 12M18 6L6 18"),

    /** An hourglass: books in progress. */
    Hourglass(
        "M6 3h12 M6 21h12 M7.5 3v2.5c0 3 4.5 4.5 4.5 6.5s-4.5 3.5-4.5 6.5V21 " +
            "M16.5 3v2.5c0 3-4.5 4.5-4.5 6.5s4.5 3.5 4.5 6.5V21"
    ),

    /** Text wrapping onto the next line: "Fit text to screen", the book reflowed (ADR-0045, ADR-0062). */
    DynamicFlow("M4 5.5h16 M4 11.5h12.5a3.2 3.2 0 0 1 0 6.4H12 M14.5 15.4L12 17.9l2.5 2.5 M4 17.9h4"),

    /** A wrench: the Tools tab. */
    Tools(
        "M20.3 7.2a5 5 0 0 1-6.7 6.1L7.3 19.6a2 2 0 0 1-2.9-2.9l6.3-6.3a5 5 0 0 1 6.1-6.7L13.9 6.6l.7 2.8 2.8.7z",
        stroke = 1.9f
    ),

    /** A stopwatch: time spent reading. */
    Stopwatch("M19 14a7 7 0 1 1-14 0a7 7 0 1 1 14 0z M12 14v-4 M10 2.5h4 M12 2.5V7 M17.5 7.5l1.5-1.5"),

    /** A house: the Home tab. */
    Home("M4 11.2L12 4l8 7.2 M6 9.6V20h4.5v-5.5h3V20H18V9.6", stroke = 1.9f),

    /** A flame: days in a row with reading. */
    Flame(
        "M12.5 3c.6 3.6 5 5.6 5 10.4a5.5 5.6 0 0 1-11 0c0-2.2 1.1-3.7 2.4-5 .2 1.7.8 2.7 1.9 3.2" +
            "C10.4 8.6 10.7 5.5 12.5 3z"
    ),

    /** A bookcase with books on both its shelves. */
    Bookcase(
        "M4.5 3h15a1 1 0 0 1 1 1v17h-17V4a1 1 0 0 1 1-1z M3.5 12h17 " +
            "M7.5 12V7 M10.5 12V6 M13.5 12V7.5 M17 12l-1.2-4.5 M7.5 21v-5.5 M11 21l1.4-5 M16.5 21v-5",
        stroke = 1.8f
    ),

    /** A card with a book's cover and its lines of words. */
    BookCard(
        "M4.5 4h15a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-15a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z " +
            "M7 8h4.5v8H7z M14.5 9.5h3 M14.5 13h3"
    ),

    /** Two cards, one on the other: word flashcards. */
    Cards(
        "M9 8h9.5a1 1 0 0 1 1 1v10.5a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z " +
            "M4.5 16.5V5a1 1 0 0 1 1-1H15"
    ),

    /** Bars on a line: reading statistics. */
    Bars("M4 20h16 M7 16.5v-4 M12 16.5V5 M17 16.5V9", stroke = 2.2f),

    /** A sun: the page's brightness and warmth. */
    Sun(
        "M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0z M12 3v2 M12 19v2 M3 12h2 M19 12h2 M5.6 5.6L7 7 M17 17l1.4 1.4 " +
            "M18.4 5.6L17 7 M7 17l-1.4 1.4"
    ),

    /** A clock face: read time. */
    Clock("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z M12 7v5l3.2 2"),

    /** An open book seen from the front, its pages fanned (the owner's "Progress" picture). */
    OpenBook(
        "M12 7.5c-2.8-2-6-2.3-9-1.2V18.5c3-1.1 6.2-.8 9 1.2 2.8-2 6-2.3 9-1.2V6.3c-3-1.1-6.2-.8-9 1.2z M12 7.5v12.2 " +
            "M1.5 8.5v12c3.5-1.1 7.3-.6 10.5 1 3.2-1.6 7-2.1 10.5-1v-12"
    ),

    /** Lines with arrows between them: line spacing. */
    LineSpacing("M10 6h10 M10 12h10 M10 18h10 M5 4v16 M3 6.5L5 4l2 2.5 M3 17.5L5 20l2-2.5"),

    /** A page's edges with text inside: margins. */
    Margins("M4 3v18 M20 3v18 M8 7h8 M8 11h8 M8 15h8 M8 19h5"),

    /** Lines of the same length: justified text. */
    Justify("M4 6h16 M4 10h16 M4 14h16 M4 18h16"),

    /** A word broken by a hyphen at a line's end: hyphenation. */
    Hyphenate("M3 6h18 M3 11h11 M17 11h3 M3 16h18 M3 21h9"),

    /** A painter's palette: the paper. */
    Paper(
        "M12 3a9 9 0 1 0 0 18c1.4 0 2-1 2-2s-.6-1.4-.6-2.2c0-1 .8-1.8 1.8-1.8H17a4 4 0 0 0 4-4c0-4.4-4-8-9-8z " +
            "M7.5 12h.01 M9.5 7.5h.01 M14.5 7.5h.01",
        stroke = 2.2f
    ),

    /** A page with its corner turning: how pages turn. */
    PageTurn("M5 3h9l5 5v13H5z M14 3c0 3 1 5 5 5 M9 17c2.5 0 4.5-1 5.5-3"),

    /** Arrows each way: which way the pages run. */
    Direction("M4 8.5h14 M15 5.5l3 3-3 3 M20 15.5H6 M9 12.5l-3 3 3 3"),

    /** Two pages side by side: spreads. */
    Spread("M3 5.5c3-1 6-1 9 .8v13c-3-1.8-6-1.8-9-.8z M21 5.5c-3-1-6-1-9 .8v13c3-1.8 6-1.8 9-.8z"),

    /** A closed book: the cover on its own. */
    Cover("M6 3h12a1 1 0 0 1 1 1v14H8a2 2 0 0 0-2 2V5a2 2 0 0 1 2-2 M6 20a2 2 0 0 0 2 2h11v-4 M10 7.5h5"),

    /** An eye struck through: the controls hide. */
    AutoHide("M3 12s3.5-6 9-6 9 6 9 6-3.5 6-9 6-9-6-9-6z M14.5 12a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0z M4 4l16 16"),

    /** A speaker: the page turn's sound. */
    Sound("M4 9.5h3.5L12 5.5v13l-4.5-4H4z M15.5 9a4 4 0 0 1 0 6 M18 6.5a7.5 7.5 0 0 1 0 11"),

    /** Pages fanning out: the riffle's sound. */
    Riffle("M4 20h16 M12 20L6 6 M12 20L9.5 5 M12 20l1-15.5 M12 20l3.5-14.5 M12 20l6-12"),

    /** A phone shaking: haptics. */
    Haptics("M8.5 4h7v16h-7z M5 8v8 M19 8v8 M2 10v4 M22 10v4 M11 17h2"),

    /** Two speech marks with letters, an "A" and a character: the dictionary and translation. */
    Translate(
        "M4 5h9 M8.5 3v2 M5.5 5c.8 3.2 3 5.8 6.5 7.3 M11.5 5c-.9 3.4-3.2 6-7 7.8 M12.5 20l4-10 4 10 M13.8 17h5.4"
    ),

    /** Two sparkles: AI. */
    Sparkle(
        "M10 3.5l1.9 5.6 5.6 1.9-5.6 1.9L10 18.5l-1.9-5.6L2.5 11l5.6-1.9z " +
            "M18.5 15l.9 2.6 2.6.9-2.6.9-.9 2.6-.9-2.6-2.6-.9 2.6-.9z",
        stroke = 1.8f
    ),

    /** A star: a favourite. */
    Star("M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.8l-5.2 2.8 1-5.8-4.3-4.1 5.9-.9z"),

    /** The same star, solid: a favourite that is on (owner, M4). */
    StarFilled("M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.8l-5.2 2.8 1-5.8-4.3-4.1 5.9-.9z", filled = true),

    /**
     * Reading Goal (owner, M4): three rings of a target. The M3T3 glyph drew an open book, a target and an arrow on
     * top of one another, which closed up into a blot at the 16-18 dp it is used at; rings stay legible that small.
     */
    ReadingGoal(
        "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z " +
            "M17 12a5 5 0 1 1-10 0a5 5 0 1 1 10 0z " +
            "M13.6 12a1.6 1.6 0 1 1-3.2 0a1.6 1.6 0 1 1 3.2 0z",
        stroke = 1.9f
    ),

    /** Reading glasses: the start of the reading-goal path in the library header (owner, M3T3). */
    Glasses(
        "M9.5 14.5a3.5 3.5 0 1 1-7 0a3.5 3.5 0 1 1 7 0z " +
            "M21.5 14.5a3.5 3.5 0 1 1-7 0a3.5 3.5 0 1 1 7 0z " +
            "M9.5 14c1-1.2 4-1.2 5 0 M2.5 14L4 8.5c.3-1 1.2-1.5 2.2-1.5 M21.5 14L20 8.5c-.3-1-1.2-1.5-2.2-1.5",
        stroke = 1.9f
    ),

    /** A sun with rays: screen brightness in the reader's controls. */
    Brightness(
        "M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0z M12 3v2 M12 19v2 M3 12h2 M19 12h2 " +
            "M5.6 5.6l1.4 1.4 M17 17l1.4 1.4 M5.6 18.4L7 17 M17 7l1.4-1.4"
    ),

    /** An open eye: keep screen on while reading. */
    KeepScreenOn("M3 12s3.5-6 9-6 9 6 9 6-3.5 6-9 6-9-6-9-6z M14.5 12a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0z"),

    /** A lit bulb: a tip about something the reader might walk past (owner, M5). */
    Hint(
        "M12 3a6 6 0 0 0-3.4 10.9c.5.4.9 1 .9 1.7v.4h5v-.4c0-.7.4-1.3.9-1.7A6 6 0 0 0 12 3z " +
            "M9.5 19h5 M10.5 21.5h3",
        stroke = 1.9f
    ),

    /** A question in a circle: the tutorial (owner, M5). */
    Help(
        "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z " +
            "M9.3 9.4a2.8 2.8 0 1 1 3.4 3.3c-.5.2-.8.6-.8 1.1v.6 M12 17.3h.01",
        stroke = 1.9f
    ),

    /**
     * A U-turn: the detour mark on the riffle bar, and the way back to the page it was left on (owner, M5).
     */
    Detour("M7 19.5V11a4.6 4.6 0 0 1 9.2 0v5.6 M12.4 13.8l3.8 3.8 3.8-3.8", stroke = 2.1f),

    /** An arrow leaving a box: share the passage (owner, M5 round). */
    Share("M12 3.5v11 M8.5 7l3.5-3.5L15.5 7 M5 13.5v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5", stroke = 1.95f),

    /** Two sheets, one over the other: copy (owner, M5 round). */
    Copy(
        "M9 9h9a1.5 1.5 0 0 1 1.5 1.5v9A1.5 1.5 0 0 1 18 21H9a1.5 1.5 0 0 1-1.5-1.5v-9A1.5 1.5 0 0 1 9 9z " +
            "M15 6.5V4.5A1.5 1.5 0 0 0 13.5 3H6a1.5 1.5 0 0 0-1.5 1.5V14a1.5 1.5 0 0 0 1.5 1.5h2",
        stroke = 1.9f
    ),

    /** A pencil in a square: edit something already made (owner, M5 round). */
    EditBox(
        "M20 13v5.5A2.5 2.5 0 0 1 17.5 21h-11A2.5 2.5 0 0 1 4 18.5v-11A2.5 2.5 0 0 1 6.5 5H12 " +
            "M9 15h2.5L20 6.5a1.8 1.8 0 0 0-2.5-2.5L9 12.5z",
        stroke = 1.9f
    ),

    /** A pause: a VoiceMark playing (owner, M5 round). */
    Pause("M9.5 5v14 M14.5 5v14", stroke = 2.6f),

    /** A square: stop (owner, M5 round). */
    Stop("M6.5 6.5h11v11h-11z", stroke = 2.2f),

    /** A microphone: a voice note on an annotation (owner, M5). */
    Mic(
        "M12 3a2.8 2.8 0 0 1 2.8 2.8v6a2.8 2.8 0 0 1-5.6 0v-6A2.8 2.8 0 0 1 12 3z " +
            "M5.8 11.5a6.2 6.2 0 0 0 12.4 0 M12 17.8V21 M9 21h6",
        stroke = 1.9f
    ),

    /** Two chasing arrows: checking for an update (owner, 2026-11-07). */
    Refresh("M21 12a9 9 0 1 1-2.6-6.4 M21 3v5h-5", stroke = 2f),

    /** A face with headphones: the reading atmosphere (owner, 2026-11-07). */
    Smile(
        "M12 5a8 8 0 1 1 0 16a8 8 0 1 1 0-16z M9 10h.01 M15 10h.01 " +
            "M8.5 13.5c.9 1.3 2.1 2 3.5 2s2.6-.7 3.5-2 " +
            "M2.5 12a9.5 9.5 0 0 1 19 0 M2.5 12v2.5a2 2 0 0 0 2 2h.5a2 2 0 0 0 2-2V12 " +
            "M21.5 12v2.5a2 2 0 0 1-2 2h-.5a2 2 0 0 1-2-2V12",
        stroke = 2f
    ),

    /** A stacked cylinder: storage (owner, 2026-11-07). */
    Storage(
        "M12 3c4.4 0 8 1.3 8 3s-3.6 3-8 3-8-1.3-8-3 3.6-3 8-3z " +
            "M4 6v12c0 1.7 3.6 3 8 3s8-1.3 8-3V6 M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3",
        stroke = 1.9f
    ),

    /** Two lines running into one: several files joined (the PDF tools, as are the glyphs below). */
    Merge("M6 3.5v4a5 5 0 0 0 5 5h1 M18 3.5v4a5 5 0 0 1-5 5h-1 M12 12.5v7.5 M8.8 16.8L12 20l3.2-3.2"),

    /** One line forking into two: a file cut into parts. */
    Fork("M12 3.5v6 M12 9.5a5 5 0 0 0-5 5v5 M12 9.5a5 5 0 0 1 5 5v5 M4.5 17L7 19.5 9.5 17 M14.5 17l2.5 2.5 2.5-2.5"),

    /** A page with an arrow leaving it: pages taken out to keep. */
    PageOut("M12 3.5H6V21h12v-8 M14.5 3.5H20.5v6 M20.5 3.5L12 12"),

    /** A page with a minus: pages deleted. */
    PageMinus("M6 3h8.5L19 7.5V21H6z M14.5 3v4.5H19 M9.5 14.5h6"),

    /** A page with an arrow curling round it: pages turned. */
    PageTurned("M20.5 12a8.5 8.5 0 1 1-2.5-6 M20.5 3.2v4.3h-4.3 M9.5 8.5h5v7h-5z"),

    /** A list with arrows up and down: a new order. */
    Reorder("M3.5 7h9 M3.5 12h9 M3.5 17h9 M18 4.5v15 M15.2 7.3L18 4.5l2.8 2.8 M15.2 16.7L18 19.5l2.8-2.8"),

    /** Arrows pressing in on a line: made smaller. */
    Squeeze("M12 2.5v6 M9 6l3 3 3-3 M12 21.5v-6 M9 18l3-3 3 3 M4 12h16"),

    /** A padlock with its shackle swung open. */
    Unlock("M6.5 11h11v9.5h-11z M8.5 11V8a3.5 3.5 0 0 1 6.7-1.4 M12 14.8v2"),

    /** Crop marks. */
    Crop("M7 2.5V17h14.5 M2.5 7H17v14.5"),

    /** Sheets pressed into one. */
    Layers("M12 3.5l9 4.5-9 4.5L3 8z M3 12.5l9 4.5 9-4.5 M3 16.5l9 4.5 9-4.5", stroke = 1.9f),

    /** A picture: hills and a sun in a frame. */
    Picture("M4 5h16v14H4z M4 16.5l5-5 4 4 2.5-2.5 4.5 4.5 M15.5 8.5a1 1 0 1 1-2 0a1 1 0 1 1 2 0z", stroke = 1.9f),

    /** An empty page, struck out: blank pages removed. */
    PageBlank("M6 3h8.5L19 7.5V21H6z M14.5 3v4.5H19 M15 14.5a3 3 0 1 1-6 0a3 3 0 1 1 6 0z M9.9 16.6l4.2-4.2"),

    /** Four pages on one sheet. */
    Grid("M4 4h7v7H4z M13 4h7v7h-7z M4 13h7v7H4z M13 13h7v7h-7z", stroke = 1.9f),

    /** A sheet with arrows to its corners: fitted to a paper size. */
    FitPage("M5 3h14v18H5z M9.5 14.5l5-5 M11.5 9.5h3v3 M9.5 11.5v3h3", stroke = 1.9f),

    /** Folded sheets, stapled down the middle. */
    Booklet("M12 6.5L4 4.5v13l8 2 8-2v-13z M12 6.5v13 M12 10.5h.01 M12 15.5h.01", stroke = 1.9f),

    /** Two blocks with a cut line between: split where the chapters start. */
    CutLine("M6 3.5h12v5H6z M6 15.5h12v5H6z M2.5 12H5 M8 12h2.5 M13.5 12H16 M19 12h2.5", stroke = 1.9f),

    /** A rubber: notes and highlights wiped off. */
    Eraser(
        "M9 20l-5.2-5.2a1.5 1.5 0 0 1 0-2.1l9.3-9.3a1.5 1.5 0 0 1 2.1 0l5.4 5.4a1.5 1.5 0 0 1 0 2.1L12 20z " +
            "M8.5 8.5l7 7 M6 20.5h14"
    ),

    /** Two pages side by side with a mark on one: what differs. */
    Compare("M3.5 5h7v14h-7z M13.5 5h7v14h-7z M6 9.5h2 M6 13h2 M16 9.5h2 M15.5 14h3", stroke = 1.9f),

    /** A label on a string: the title, author and other details. */
    Tag("M3.5 12.5V4.5a1 1 0 0 1 1-1h8l8.3 8.3a1 1 0 0 1 0 1.4l-7.6 7.6a1 1 0 0 1-1.4 0z M8 8h.01", stroke = 1.9f)
}

/**
 * Draws [glyph] in [color] (default: the theme's accent) with the mock's effect: `drop-shadow(0 0 7px)` in its own
 * colour in dark mode, `drop-shadow(0 3px 3px)` in light mode.
 */
@Composable
fun FlowFolioGlyph(
    glyph: Glyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    color: Color = FlowFolio.palette.ink2,
    size: Dp = 24.dp,
    glow: Boolean = true
) {
    val p = FlowFolio.palette
    val effectGlow = if (glow) p.glyphGlow else Glow.None
    val path = remember(glyph) { PathParser().parsePathString(glyph.pathData).toPath() }
    val described = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(modifier.then(described).size(size)) {
        val unit = this.size.minDimension / GRID
        val scaled = android.graphics.Path(path.asAndroidPath()).apply {
            transform(android.graphics.Matrix().apply { setScale(unit, unit) })
        }
        val width = glyph.stroke * unit
        if (effectGlow.color.alpha > 0f) {
            // Dark: a glow in the glyph's own colour; light: the palette's soft shadow colour, dropped.
            val effect = if (p.dark) color.copy(alpha = effectGlow.color.alpha) else effectGlow.color
            blurred(effect, effectGlow.blur.toPx() * 2f) { paint ->
                paint.style =
                    if (glyph.filled) android.graphics.Paint.Style.FILL else android.graphics.Paint.Style.STROKE
                paint.strokeWidth = width
                paint.strokeCap = android.graphics.Paint.Cap.ROUND
                paint.strokeJoin = android.graphics.Paint.Join.ROUND
                save()
                translate(0f, effectGlow.offsetY.toPx())
                drawPath(scaled, paint)
                restore()
            }
        }
        val style = if (glyph.filled) Fill else Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(scaled.asComposePath(), color, style = style)
    }
}

private const val GRID = 24f

/** The glyph as an Android [android.graphics.Path] in its 24-unit box, for drawing outside Compose (the widgets). */
fun Glyph.androidPath(): android.graphics.Path = PathParser().parsePathString(pathData).toPath().asAndroidPath()

/** The glyph's stroke width in its 24-unit box, and whether it is filled rather than stroked. */
val Glyph.strokeUnits: Float get() = stroke
val Glyph.isFilled: Boolean get() = filled
