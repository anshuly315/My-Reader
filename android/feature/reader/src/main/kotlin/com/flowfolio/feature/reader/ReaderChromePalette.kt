package com.flowfolio.feature.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolioPalette
import com.flowfolio.core.designsystem.GlassStyle

/**
 * The reader's chrome glass (ADR-0056, owner 2026-11-12): dark on every paper. Light glass over a light or sepia
 * page left the tools' text too faint to read. The dark surface at 74% over a wide blur is the scrim: dark enough to
 * read on, while the page still shows through as haze (owner, 2026-11-12: "not too transparent, not opaque"). A pale
 * hairline keeps the edge visible on dark papers, where dark glass over a dark page otherwise reads as a hole.
 * Call inside [ReaderChromePalette], whose surface it takes.
 */
@Composable
internal fun readerChromeGlass(): GlassStyle {
    // The reader's chrome follows the reader's Glass mode (Customise): its blur and how see-through the tint is.
    val app = com.flowfolio.core.designsystem.LocalAppGlass.current
    return GlassStyle(
        // Never clearer than 80% while "Stay readable" is on. At 55% over white paper the names under the buttons
        // measured 2.4:1 (emulator, 2026-12-23), well under the 4.5:1 ADR-0056 asks for.
        tint = com.flowfolio.core.designsystem.FlowFolio.palette.surface.copy(
            alpha = (app.tint?.alpha ?: CHROME_TINT).coerceAtLeast(if (app.readable) READER_MIN_TINT else 0f)
        ),
        edge = Color.White.copy(alpha = CHROME_EDGE),
        blur = (app.blur ?: CHROME_BLUR).coerceAtLeast(READER_MIN_BLUR),
        grain = app.grain,
        shine = app.shine / 2,
        // Settings → Appearance → Glass in the reader: off gives solid bars; liquid can flicker as pages turn.
        see = app.see && app.reader > 0,
        liquid = app.liquid && app.reader == 2,
        themeTint = app.themeTint,
        saturation = app.saturation,
        refraction = app.refraction,
        outline = app.outline,
        reader = app.reader,
        readable = app.readable
    )
}

/**
 * The dark palette for the reader's chrome (ADR-0056), its third ink lifted toward the second: the dark palette's
 * own third ink measured 2.8:1 on the panels, under WCAG's 4.5:1 for text; lifted 70% of the way it measures 4.7:1
 * and stays below the second ink (5.7:1), so the order of emphasis holds. Worked out from each theme's own inks.
 * The bars have been clearer than those measurements since the glass settings came, so the second ink is lifted too.
 */
@Composable
internal fun ReaderChromePalette(content: @Composable () -> Unit) {
    FlowFolioPalette(dark = true) {
        val p = com.flowfolio.core.designsystem.LocalPalette.current
        val secondary = androidx.compose.ui.graphics.lerp(p.ink2, p.ink, INK2_LIFT)
        val lifted = androidx.compose.ui.graphics.lerp(p.ink3, secondary, INK3_LIFT)
        androidx.compose.runtime.CompositionLocalProvider(
            com.flowfolio.core.designsystem.LocalPalette provides
                p.copy(tokens = p.tokens.copy(ink2 = secondary, ink3 = lifted)),
            content = content
        )
    }
}

private const val INK2_LIFT = 0.35f
private const val INK3_LIFT = 0.85f

private const val CHROME_EDGE = 0.16f
private const val CHROME_TINT = 0.74f
private val CHROME_BLUR = 28.dp

private const val READER_MIN_TINT = 0.8f
private val READER_MIN_BLUR = 12.dp
