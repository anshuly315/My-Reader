package com.flowfolio.feature.reader

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.DarkPalette
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioPalette
import com.flowfolio.core.designsystem.GlassStyle
import com.flowfolio.core.designsystem.LightPalette
import com.flowfolio.core.designsystem.LocalAppGlass
import com.flowfolio.core.designsystem.LocalPalette
import com.flowfolio.core.designsystem.LocalPaletteFamily
import com.flowfolio.core.designsystem.Palette
import com.flowfolio.core.designsystem.Tokens
import com.flowfolio.core.designsystem.glass
import com.flowfolio.core.designsystem.quietPalette

/**
 * The reader's glass (ADR-0063, owner 2026-12-25): the page's own colour, nearly solid, over a wide blur. ADR-0056 had
 * it dark on every paper because light glass over a light page left the names of the tools too faint; here the tint is
 * thick enough that they never fall below 4.5:1, so a light page can have light bars. Call inside
 * [ReaderChromePalette], whose surface it takes.
 */
@Composable
internal fun readerChromeGlass(): GlassStyle {
    // The reader's chrome follows the reader's Glass mode (Customise): its blur and how see-through the tint is.
    val app = LocalAppGlass.current
    val p = FlowFolio.palette
    val usual = if (p.dark) DARK_TINT else LIGHT_TINT
    val least = if (p.dark) DARK_MIN_TINT else LIGHT_MIN_TINT
    return GlassStyle(
        tint = p.surface.copy(alpha = (app.tint?.alpha ?: usual).coerceAtLeast(if (app.readable) least else 0f)),
        edge = p.ink.copy(alpha = if (p.dark) DARK_EDGE else LIGHT_EDGE),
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

/** The palette for everything the reader lays over a page (ADR-0063): the app's theme, coloured after the [tone]. */
@Composable
internal fun ReaderChromePalette(tone: PageTone, content: @Composable () -> Unit) {
    val app = LocalPalette.current
    val family = LocalPaletteFamily.current
    val palette = remember(app, family, tone) {
        val same = if (app.dark == tone.dark) app else family.of(tone.dark)
        chromePalette(same, tone)
    }
    FlowFolioPalette(palette, content)
}

/**
 * [theme]'s colours laid on [tone]'s paper: the surface leans towards the page, and the hairlines and fills are mixed
 * from that surface, so they stay one family on cream, sepia and black alike. A theme with no light side (AMOLED)
 * borrows Paper's.
 */
internal fun chromePalette(theme: Palette, tone: PageTone): Palette {
    val own = theme.takeIf { it.dark == tone.dark } ?: if (tone.dark) DarkPalette else LightPalette
    return quietPalette(chromeTokens(own.tokens, tone), tone.dark).withoutGlow()
}

private fun chromeTokens(t: Tokens, tone: PageTone): Tokens {
    val dark = tone.dark
    val surface = lerp(t.surface, tone.paper, if (dark) DARK_LEAN else LIGHT_LEAN)
    val second = lerp(t.ink2, t.ink, if (dark) INK2_LIFT else INK2_DEEPER)
    val own = t.copy(
        surface = surface,
        surface2 = lerp(surface, t.ink, FILL),
        surface3 = lerp(surface, t.ink, FILL_STRONG),
        line = lerp(surface, t.ink, HAIRLINE),
        ink2 = second,
        ink3 = lerp(t.ink3, second, INK3_LIFT)
    )
    return when {
        // An e-reader has no colour to choose with: what is chosen is black, on grey.
        tone == PageTone.E_INK -> own.copy(accent = t.ink, accentInk = Color.White, accentSoft = own.surface3)

        dark -> own.copy(accentSoft = lerp(surface, t.accent, DARK_SOFT))

        // On light papers the theme's own warm fills, which mixing with ink would turn grey.
        else -> own.copy(
            surface2 = lerp(surface, t.surface2, WARM),
            surface3 = lerp(surface, t.surface3, WARM),
            line = lerp(surface, t.line, WARM)
        )
    }
}

/**
 * The card the reader's bars lie on: glass with a hairline, lifted off the page by a few widening, fading outlines.
 * They cost nothing to draw at any size, so the card can grow into a panel and back (a blurred shadow would need a new
 * picture for each frame of it, known issue 21).
 */
@Composable
internal fun Modifier.readerCard(radius: Dp): Modifier {
    val strength = if (FlowFolio.palette.dark) DARK_SHADOW else LIGHT_SHADOW
    return drawBehind {
        val drop = SHADOW_DROP.toPx()
        for (ring in SHADOW_RINGS downTo 1) {
            // Closer together near the card, so the shadow is deepest at its edge and trails off.
            val far = ring.toFloat() / SHADOW_RINGS
            val out = SHADOW_REACH.toPx() * far * far
            drawRoundRect(
                Color.Black,
                Offset(-out, drop - out),
                Size(size.width + out * 2, size.height + out * 2),
                CornerRadius(radius.toPx() + out),
                alpha = strength / SHADOW_RINGS
            )
        }
    }.glass(RoundedCornerShape(radius), shadow = false)
}

private const val LIGHT_LEAN = 0.5f
private const val DARK_LEAN = 0.4f
private const val INK2_LIFT = 0.35f
private const val INK2_DEEPER = 0.15f
private const val INK3_LIFT = 0.7f
private const val FILL = 0.05f
private const val FILL_STRONG = 0.11f
private const val HAIRLINE = 0.13f
private const val WARM = 0.85f
private const val DARK_SOFT = 0.2f

private const val LIGHT_EDGE = 0.1f
private const val DARK_EDGE = 0.13f
private const val LIGHT_TINT = 0.95f
private const val DARK_TINT = 0.88f
private const val LIGHT_MIN_TINT = 0.93f
private const val DARK_MIN_TINT = 0.84f
private val CHROME_BLUR = 28.dp
private val READER_MIN_BLUR = 12.dp

private const val SHADOW_RINGS = 10
private const val LIGHT_SHADOW = 0.12f
private const val DARK_SHADOW = 0.4f
private val SHADOW_REACH = 18.dp
private val SHADOW_DROP = 3.dp
