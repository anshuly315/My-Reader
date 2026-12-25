// The pieces' paths and poses are drawings: their numbers are places on the 24-unit grid, not named one by one.
@file:Suppress("MagicNumber")

package com.flowfolio.core.designsystem

import kotlin.math.PI
import kotlin.math.sin

/** How a piece of a lively glyph is drawn as the glyph fills in. */
internal enum class PieceKind {
    /** An outline that fills with the glyph's colour. */
    BODY,

    /** A line, which stays a line. */
    LINE,

    /** A line over a body: drawn while the body is an outline, cut out of it once it is filled. */
    DETAIL,

    /** A shape inside a body: an outline first, a hole once the body is filled. */
    HOLE
}

/** Where a piece is at one moment of its movement, in the glyph's 24 units; at rest everything is as drawn. */
internal class Pose {
    var dx = 0f
    var dy = 0f
    var turn = 0f
    var scaleX = 1f
    var scaleY = 1f

    fun rest() {
        dx = 0f
        dy = 0f
        turn = 0f
        scaleX = 1f
        scaleY = 1f
    }
}

/**
 * One piece of a lively glyph: its [path], how it is drawn, the point it turns and grows about, and its [move], given
 * how far through the movement it is (0 to 1; at both ends the piece is at rest).
 */
internal class GlyphPiece(
    val path: String,
    val kind: PieceKind,
    val pivotX: Float = 12f,
    val pivotY: Float = 12f,
    val move: Pose.(Float) -> Unit = {}
)

/** A swing that dies away: out, back past rest, and still at the end. */
private fun swing(t: Float, times: Float): Float = sin(t * times * PI.toFloat()) * (1f - t)

/** One smooth arc up and back down. */
private fun arc(t: Float): Float = sin(t.coerceIn(0f, 1f) * PI.toFloat())

/** Gone at once and drawn again from [from] to [to] of the movement; whole at both ends. */
private fun written(t: Float, from: Float, to: Float): Float = when {
    t <= 0f || t >= to -> 1f
    t <= from -> 0.12f
    else -> 0.12f + 0.88f * ((t - from) / (to - from)).let { it * (2f - it) }
}

/** The glyphs that move, piece by piece. A glyph that is not here swells a little instead. */
internal val LIVELY: Map<Glyph, List<GlyphPiece>> = mapOf(
    // The door swings open.
    Glyph.Home to listOf(
        GlyphPiece("M6 9.6V20h12V9.6L12 4.3z", PieceKind.BODY) { t -> dy = -1.3f * arc(t * 1.6f) },
        GlyphPiece("M4 11.2L12 4l8 7.2", PieceKind.LINE) { t -> dy = -1.9f * arc(t * 1.6f) },
        GlyphPiece("M10.4 20v-5.6h3.2V20z", PieceKind.HOLE, pivotX = 10.4f, pivotY = 20f) { t ->
            dy = -1.3f * arc(t * 1.6f)
            scaleX = 1f - 0.62f * arc(t)
        }
    ),
    // The leaning book is stood up and falls back against the others.
    Glyph.Library to listOf(
        GlyphPiece("M4 19V5a1 1 0 0 1 1-1h3v15z", PieceKind.BODY) { t -> dy = -1.4f * arc(t * 2f) },
        GlyphPiece("M8 19V4h4v15z", PieceKind.BODY) { t -> dy = -1.4f * arc((t - 0.12f) * 2f) },
        GlyphPiece("M8 5v13.5", PieceKind.DETAIL),
        GlyphPiece("M13.5 5.2l3.9-1 3.6 14.6-3.9 1z", PieceKind.BODY, pivotX = 20f, pivotY = 19.4f) { t ->
            turn = 13f * swing(t, 3f)
        },
        GlyphPiece("M3 20h18", PieceKind.LINE)
    ),
    // The needle spins and finds north again.
    Glyph.Compass to listOf(
        GlyphPiece("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0z", PieceKind.BODY),
        GlyphPiece("M15.8 8.2l-2.2 5.4-5.4 2.2 2.2-5.4z", PieceKind.HOLE) { t -> turn = 150f * swing(t, 3f) }
    ),
    // The cups beat in time.
    Glyph.Ambience to listOf(
        GlyphPiece("M4 15v-3a8 8 0 0 1 16 0v3", PieceKind.LINE) { t -> dy = -0.9f * arc(t * 2f) },
        GlyphPiece("M4 15h3v6H5.5A1.5 1.5 0 0 1 4 19.5z", PieceKind.BODY, pivotX = 7f, pivotY = 18f) { t ->
            scaleX = 1f + 0.42f * swing(t, 4f)
            scaleY = 1f + 0.2f * swing(t, 4f)
        },
        GlyphPiece("M20 15h-3v6h1.5a1.5 1.5 0 0 0 1.5-1.5z", PieceKind.BODY, pivotX = 17f, pivotY = 18f) { t ->
            scaleX = 1f + 0.42f * swing(t, 4f)
            scaleY = 1f + 0.2f * swing(t, 4f)
        }
    ),
    // Three lines are written, one after another.
    Glyph.Notebook to listOf(
        GlyphPiece("M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7z", PieceKind.BODY),
        GlyphPiece("M10.5 8h5", PieceKind.DETAIL, pivotX = 10.5f, pivotY = 8f) { t ->
            scaleX = written(t, 0.05f, 0.4f)
        },
        GlyphPiece("M10.5 12h5", PieceKind.DETAIL, pivotX = 10.5f) { t -> scaleX = written(t, 0.35f, 0.7f) },
        GlyphPiece("M10.5 16h3", PieceKind.DETAIL, pivotX = 10.5f, pivotY = 16f) { t ->
            scaleX =
                written(t, 0.65f, 0.98f)
        },
        GlyphPiece("M4.5 7.5h3 M4.5 12h3 M4.5 16.5h3", PieceKind.LINE)
    ),
    // The wrench gives the nut a turn.
    Glyph.Tools to listOf(
        GlyphPiece(
            "M20.3 7.2a5 5 0 0 1-6.7 6.1L7.3 19.6a2 2 0 0 1-2.9-2.9l6.3-6.3a5 5 0 0 1 6.1-6.7L13.9 6.6l.7 2.8 2.8.7z",
            PieceKind.BODY,
            pivotX = 15.5f,
            pivotY = 8.5f
        ) { t -> turn = -34f * swing(t, 3f) }
    ),
    // A quarter turn: the wheel looks the same at the end of it.
    Glyph.Settings to listOf(
        GlyphPiece(GEAR, PieceKind.BODY) { t -> turn = 90f * (1f - (1f - t) * (1f - t) * (1f - t)) },
        GlyphPiece("M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0z", PieceKind.HOLE)
    ),
    Glyph.Contents to listOf(
        GlyphPiece("M9 6.5h11", PieceKind.LINE, pivotX = 9f, pivotY = 6.5f) { t -> scaleX = written(t, 0.02f, 0.4f) },
        GlyphPiece("M9 12h11", PieceKind.LINE, pivotX = 9f) { t -> scaleX = written(t, 0.25f, 0.65f) },
        GlyphPiece("M9 17.5h11", PieceKind.LINE, pivotX = 9f, pivotY = 17.5f) { t -> scaleX = written(t, 0.5f, 0.95f) },
        GlyphPiece("M4.5 6.5h.01 M4.5 12h.01 M4.5 17.5h.01", PieceKind.LINE)
    ),
    // The lens looks about.
    Glyph.Search to listOf(
        GlyphPiece("M18 11a7 7 0 1 1-14 0a7 7 0 1 1 14 0z M20 20l-3.5-3.5", PieceKind.LINE) { t ->
            dx = 2.2f * swing(t, 3f)
            dy = -1.6f * arc(t)
            turn = -14f * swing(t, 2f)
        }
    ),
    // The large letter gives its size to the small one, and takes it back.
    Glyph.TextSize to listOf(
        GlyphPiece("M3 19L8 5l5 14 M4.8 14.5h6.4", PieceKind.LINE, pivotX = 8f, pivotY = 19f) { t ->
            scaleX = 1f - 0.26f * arc(t)
            scaleY = scaleX
        },
        GlyphPiece("M14 19l3.5-9 3.5 9 M15.2 16h4.6", PieceKind.LINE, pivotX = 17.5f, pivotY = 19f) { t ->
            scaleX = 1f + 0.42f * arc(t)
            scaleY = scaleX
        }
    ),
    // The rays turn and reach out.
    Glyph.Sun to listOf(
        GlyphPiece("M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0z", PieceKind.BODY) { t ->
            scaleX = 1f - 0.18f * arc(t)
            scaleY = scaleX
        },
        GlyphPiece(
            "M12 3v2 M12 19v2 M3 12h2 M19 12h2 M5.6 5.6L7 7 M17 17l1.4 1.4 M18.4 5.6L17 7 M7 17l-1.4 1.4",
            PieceKind.LINE
        ) { t ->
            turn = 45f * (1f - (1f - t) * (1f - t))
            scaleX = 1f + 0.14f * arc(t)
            scaleY = scaleX
        }
    ),
    // The sound leaves the speaker, one wave after the other.
    Glyph.Sound to listOf(
        GlyphPiece("M4 9.5h3.5L12 5.5v13l-4.5-4H4z", PieceKind.BODY, pivotX = 12f) { t ->
            scaleX = 1f - 0.12f * arc(t * 2f)
            scaleY = scaleX
        },
        GlyphPiece("M15.5 9a4 4 0 0 1 0 6", PieceKind.LINE, pivotX = 11f) { t ->
            scaleX = written(t, 0.05f, 0.5f)
            scaleY = scaleX
        },
        GlyphPiece("M18 6.5a7.5 7.5 0 0 1 0 11", PieceKind.LINE, pivotX = 11f) { t ->
            scaleX = written(t, 0.35f, 0.95f)
            scaleY = scaleX
        }
    ),
    // The ribbon is dropped into place.
    Glyph.Bookmark to listOf(
        GlyphPiece("M6.5 3h11v17.5l-5.5-3.8-5.5 3.8z", PieceKind.BODY, pivotY = 3f) { t ->
            dy = -2.6f * swing(t, 3f)
            scaleY = 1f + 0.1f * swing(t, 3f)
        }
    ),
    Glyph.Star to listOf(
        GlyphPiece("M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.8l-5.2 2.8 1-5.8-4.3-4.1 5.9-.9z", PieceKind.BODY) { t ->
            turn = 72f * (1f - (1f - t) * (1f - t))
            scaleX = 1f + 0.24f * arc(t)
            scaleY = scaleX
        }
    )
)

private const val GEAR =
    "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21" +
        "a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1" +
        "a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8" +
        "l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1" +
        "a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9" +
        "a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"
