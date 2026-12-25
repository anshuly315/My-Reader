package com.flowfolio.feature.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.flowfolio.core.designsystem.AmoledPalette
import com.flowfolio.core.designsystem.DarkPalette
import com.flowfolio.core.designsystem.LightPalette
import com.flowfolio.core.designsystem.RusticDarkPalette
import com.flowfolio.core.designsystem.RusticLightPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The reader's bars take the page's colour (ADR-0063), and their words stay readable on every paper and theme. */
class ChromePaletteTest {
    private val themes = listOf(LightPalette, DarkPalette, RusticLightPalette, RusticDarkPalette, AmoledPalette)

    @Test
    fun theBarsAreLightOnLightPaperAndDarkOnDark() = eachPaper { _, tone, p ->
        assertEquals("$tone", tone.dark, p.dark)
        assertEquals("$tone", tone.dark, p.surface.luminance() < HALF)
    }

    @Test
    fun everyWordOnABarReachesFourAndAHalf() = eachPaper { theme, tone, p ->
        val inks = mapOf("ink" to p.ink, "ink2" to p.ink2, "ink3" to p.ink3, "accent" to p.accent)
        inks.forEach { (name, ink) -> readable("$name on $tone, $theme", ink, p.surface) }
        readable("chosen on $tone, $theme", p.accent, p.accentSoft)
        readable("button on $tone, $theme", p.accentInk, p.accent)
    }

    /** The glass at its thinnest, over the page's own ink: the worst a bar can lie on. */
    @Test
    fun wordsStayReadableOverTheDarkestLineBehindTheGlass() = eachPaper { theme, tone, p ->
        val behind = if (tone.dark) tone.ink ?: Color.White else tone.ink ?: Color.Black
        // The blur spreads a line of text over its gaps: about a third of it is ink.
        val haze = behind.copy(alpha = INK_SHARE).compositeOver(tone.paper)
        val bar = p.surface.copy(alpha = if (tone.dark) DARKEST_GLASS else LIGHTEST_GLASS).compositeOver(haze)
        readable("names on $tone, $theme", p.ink2, bar)
    }

    private fun readable(what: String, ink: Color, ground: Color) {
        val found = contrast(ink, ground)
        assertTrue("$what: $found", found >= AA)
    }

    private fun eachPaper(check: (Int, PageTone, com.flowfolio.core.designsystem.Palette) -> Unit) =
        themes.forEachIndexed { i, theme ->
            // The theme as the reader hands it over: its light or dark side, whichever the paper is.
            PageTone.entries.filter { theme.dark == it.dark || theme == AmoledPalette }
                .forEach { check(i, it, chromePalette(theme, it)) }
        }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + FLARE) / (dark + FLARE)
    }

    private companion object {
        const val AA = 4.5f
        const val HALF = 0.5f
        const val FLARE = 0.05f
        const val INK_SHARE = 0.33f
        const val LIGHTEST_GLASS = 0.93f
        const val DARKEST_GLASS = 0.84f
    }
}
