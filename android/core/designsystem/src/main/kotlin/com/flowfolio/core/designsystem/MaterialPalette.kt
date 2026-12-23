// Material 3's tone table (0 black to 100 white) and the CIE colour-science constants (sRGB matrix, D65 white,
// L* curve) are read as tables, as they are published, rather than named one by one.
@file:Suppress("MagicNumber")

package com.flowfolio.core.designsystem

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.flowfolio.core.model.MaterialSeed
import com.flowfolio.core.model.SchemeStyle
import com.flowfolio.core.model.SchemeTuning
import com.flowfolio.core.model.ShelfColor
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Material You (ADR-0028): a Material 3 colour scheme, from the wallpaper (Android 12 and later) or generated from a
 * [MaterialSeed]'s hue, mapped onto FlowFolio's palette. Flat tonal surfaces, no glows, no grain.
 */
internal fun materialFamily(
    context: Context,
    seed: MaterialSeed,
    tuning: SchemeTuning = SchemeTuning()
): PaletteFamily {
    val wallpaper = seed == MaterialSeed.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    if (seed == MaterialSeed.WALLPAPER && !wallpaper) {
        return PaletteFamily(quietPalette(MaterialLightTokens, false), quietPalette(MaterialDarkTokens, true))
    }
    val hue = seed.hueWith(tuning)
    val light = if (wallpaper) dynamicLightColorScheme(context) else seedScheme(hue, dark = false, tuning)
    val dark = if (wallpaper) dynamicDarkColorScheme(context) else seedScheme(hue, dark = true, tuning)
    return PaletteFamily(light.toPalette(dark = false), dark.toPalette(dark = true))
}

/** A seed's hue; the wallpaper choice on phones older than Android 12 falls back to blue. */
private val MaterialSeed.hueOrDefault: Float get() = if (hue < 0) MaterialSeed.BLUE.hue else hue

/** A seed's hue, the reader's own for [MaterialSeed.CUSTOM]. */
private fun MaterialSeed.hueWith(tuning: SchemeTuning): Float =
    if (this == MaterialSeed.CUSTOM) tuning.customHue else hueOrDefault

/** The seed's swatch colour, for the theme picker ([customHue] for the reader's own colour). */
fun MaterialSeed.swatch(dark: Boolean, customHue: Float = MaterialSeed.BLUE.hue): Color = Tonal.color(
    if (this == MaterialSeed.CUSTOM) customHue else hueOrDefault,
    PRIMARY_CHROMA,
    if (dark) DARK_ACCENT_TONE else LIGHT_ACCENT_TONE
)

/** A colour at a hue, for the custom-colour slider's track and swatch. */
fun hueColour(hue: Float, dark: Boolean): Color =
    Tonal.color(hue, PRIMARY_CHROMA, if (dark) DARK_ACCENT_TONE else LIGHT_ACCENT_TONE)

/**
 * The chroma of each key colour, and the hue turns, for a [SchemeStyle]: close to Android's own variants, made with
 * the same tonal maths as the default, so no library is needed.
 */
private data class Keys(
    val p: Float,
    val s: Float,
    val t: Float,
    val n: Float,
    val nv: Float,
    val pShift: Float = 0f,
    val sShift: Float = 0f,
    val tShift: Float = TERTIARY_SHIFT
)

private fun SchemeStyle.keys(): Keys = when (this) {
    SchemeStyle.TONAL_SPOT -> Keys(
        PRIMARY_CHROMA,
        SECONDARY_CHROMA,
        TERTIARY_CHROMA,
        NEUTRAL_CHROMA,
        NEUTRAL_VARIANT_CHROMA
    )

    SchemeStyle.FIDELITY -> Keys(64f, 22f, 32f, 6f, 10f)

    SchemeStyle.CONTENT -> Keys(58f, 20f, 30f, 5f, 9f, tShift = 30f)

    SchemeStyle.NEUTRAL -> Keys(12f, 8f, 16f, 2f, 2f)

    SchemeStyle.VIBRANT -> Keys(80f, 24f, 32f, 10f, 12f, sShift = 15f)

    SchemeStyle.EXPRESSIVE -> Keys(40f, 24f, 32f, 8f, 12f, pShift = 240f, sShift = 15f)

    SchemeStyle.RAINBOW -> Keys(PRIMARY_CHROMA, SECONDARY_CHROMA, TERTIARY_CHROMA, 0f, 0f)

    SchemeStyle.FRUIT_SALAD -> Keys(48f, 36f, 36f, 10f, 16f, pShift = -50f, sShift = -50f, tShift = 0f)

    SchemeStyle.MONOCHROME -> Keys(0f, 0f, 0f, 0f, 0f)
}

/**
 * Tone pairs moved apart for medium and high contrast: [light] and [dark] are the standard tones; each step of
 * [contrast] moves them a further [step] toward black (light) or white (dark).
 */
private fun tone(light: Float, dark: Float, isDark: Boolean, contrast: Int, step: Float): Float =
    if (isDark) (dark + contrast * step).coerceAtMost(100f) else (light - contrast * step).coerceAtLeast(0f)

/**
 * Material 3's scheme roles from one hue, shaped by the [tuning]'s style (chroma and hue turns of each key colour) and
 * contrast (the accents and the second and third inks moved away from the surfaces).
 */
private fun seedScheme(hue: Float, dark: Boolean, tuning: SchemeTuning = SchemeTuning()): ColorScheme {
    val k = tuning.style.keys()
    val c = tuning.contrast
    fun p(t: Float) = Tonal.color(hue + k.pShift, k.p, t)
    fun s(t: Float) = Tonal.color(hue + k.sShift, k.s, t)
    fun t(t: Float) = Tonal.color(hue + k.tShift, k.t, t)
    fun n(t: Float) = Tonal.color(hue, k.n, t)
    fun nv(t: Float) = Tonal.color(hue, k.nv, t)
    val accent = tone(40f, 80f, dark, c, CONTRAST_STEP)
    val ink2 = tone(30f, 80f, dark, c, CONTRAST_STEP)
    val ink3 = tone(50f, 60f, dark, c, CONTRAST_STEP * 1.5f)
    return if (dark) {
        darkColorScheme(
            primary = p(accent), onPrimary = p(20f), primaryContainer = p(30f), onPrimaryContainer = p(90f),
            secondary = s(80f), onSecondary = s(20f), secondaryContainer = s(30f), onSecondaryContainer = s(90f),
            tertiary = t(80f), onTertiary = t(20f), tertiaryContainer = t(30f), onTertiaryContainer = t(90f),
            background = n(6f), onBackground = n(90f), surface = n(6f), onSurface = n(90f),
            surfaceVariant = nv(30f), onSurfaceVariant = nv(ink2), outline = nv(ink3), outlineVariant = nv(30f),
            surfaceContainerLowest = n(4f), surfaceContainerLow = n(10f), surfaceContainer = n(12f),
            surfaceContainerHigh = n(17f), surfaceContainerHighest = n(22f), surfaceDim = n(6f), surfaceBright = n(24f)
        )
    } else {
        lightColorScheme(
            primary = p(accent), onPrimary = p(100f), primaryContainer = p(90f), onPrimaryContainer = p(10f),
            secondary = s(40f), onSecondary = s(100f), secondaryContainer = s(90f), onSecondaryContainer = s(10f),
            tertiary = t(40f), onTertiary = t(100f), tertiaryContainer = t(90f), onTertiaryContainer = t(10f),
            background = n(98f), onBackground = n(10f), surface = n(98f), onSurface = n(10f),
            surfaceVariant = nv(90f), onSurfaceVariant = nv(ink2), outline = nv(ink3), outlineVariant = nv(80f),
            surfaceContainerLowest = n(100f), surfaceContainerLow = n(96f), surfaceContainer = n(94f),
            surfaceContainerHigh = n(92f), surfaceContainerHighest = n(90f), surfaceDim = n(87f), surfaceBright = n(98f)
        )
    }
}

/**
 * A Material scheme as FlowFolio's tokens (ADR-0052): the tonal surfaces for the neutrals, on-surface colours for the
 * three inks, primary for the one accent.
 */
private fun ColorScheme.toPalette(dark: Boolean): Palette {
    val tokens = if (dark) {
        Tokens(
            bg = surface, bg2 = surfaceContainerLowest, surface = surfaceContainer, surface2 = surfaceContainerHigh,
            surface3 = surfaceContainerHighest, line = outlineVariant, ink = onSurface, ink2 = onSurfaceVariant,
            ink3 = outline, accent = primary, accentInk = onPrimary, accentSoft = primaryContainer,
            ok = Tonal.color(GREEN_HUE, PRIMARY_CHROMA, DARK_ACCENT_TONE),
            okSoft = Tonal.color(GREEN_HUE, SECONDARY_CHROMA, DARK_SOFT_TONE),
            danger = error, dangerSoft = errorContainer, paper = surfaceContainerLow, paperInk = onSurface,
            scrim = DarkTokens.scrim
        )
    } else {
        Tokens(
            bg = surfaceContainerLow, bg2 = surfaceContainer, surface = surfaceContainerLowest,
            surface2 = surfaceContainerHigh, surface3 = surfaceContainerHighest, line = outlineVariant,
            ink = onSurface, ink2 = onSurfaceVariant, ink3 = outline, accent = primary, accentInk = onPrimary,
            accentSoft = primaryContainer,
            ok = Tonal.color(GREEN_HUE, PRIMARY_CHROMA, LIGHT_ACCENT_TONE),
            okSoft = Tonal.color(GREEN_HUE, SECONDARY_CHROMA, LIGHT_SOFT_TONE),
            danger = error, dangerSoft = errorContainer, paper = surfaceContainerLowest, paperInk = onSurface,
            scrim = LightTokens.scrim
        )
    }
    val selected = if (dark) surfaceContainerHighest else surfaceContainerLowest
    return quietPalette(tokens.withReadableMeta(), dark).copy(selected = selected)
}

/**
 * Material's outline role is made for lines, at 3:1; the third ink carries small text, so it moves toward the second
 * ink until it reads at 4.5:1 on every fill that holds text. Wallpaper colours can't be checked ahead of time.
 */
internal fun Tokens.withReadableMeta(): Tokens {
    val fills = listOf(bg, bg2, surface, surface2)
    val readable = (0..META_STEPS).asSequence()
        .map { lerp(ink3, ink2, it / META_STEPS.toFloat()) }
        .firstOrNull { ink -> fills.all { contrast(ink, it) >= AA_TEXT } }
    return copy(ink3 = readable ?: ink2)
}

private fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** The mock's `th-material` (indigo), for phones that offer no wallpaper colours. */
internal val MaterialLightTokens = LightTokens.copy(
    bg = Color(0xFFF3F3FA), bg2 = Color(0xFFE9EAF5), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFE9EAF5),
    surface3 = Color(0xFFDCDDEE), line = Color(0xFFDADBEA), ink = Color(0xFF1B1C26), ink2 = Color(0xFF4A4C63),
    ink3 = Color(0xFF666880), accent = Color(0xFF4C5BA8), accentSoft = Color(0xFFDFE3FA),
    paper = Color(0xFFFCFCFF), paperInk = Color(0xFF1D1E2A)
)

internal val MaterialDarkTokens = DarkTokens.copy(
    bg = Color(0xFF121318), bg2 = Color(0xFF0D0E12), surface = Color(0xFF1D1F27), surface2 = Color(0xFF262833),
    surface3 = Color(0xFF30333F), line = Color(0xFF363948), ink = Color(0xFFE4E5F2), ink2 = Color(0xFFB3B5CC),
    ink3 = Color(0xFF8C8EA6), accent = Color(0xFFB7C3FF), accentInk = Color(0xFF141A3B),
    accentSoft = Color(0xFF2D3354), paper = Color(0xFF1A1B22), paperInk = Color(0xFFE1E2EE)
)

/**
 * Colours at a hue, chroma and tone, with CIE L* as the tone and LCh(ab) chroma: close to Material's HCT for picking
 * tonal palettes, without a library. Chroma is reduced until the colour fits in sRGB.
 */
internal object Tonal {
    fun color(hue: Float, chroma: Float, tone: Float): Color {
        var c = chroma
        while (c > 0f) {
            lch(tone, c, hue)?.let { return it }
            c -= CHROMA_STEP
        }
        return lch(tone, 0f, hue) ?: Color.Gray
    }

    private fun lch(l: Float, c: Float, hueDegrees: Float): Color? {
        val h = Math.toRadians(hueDegrees.toDouble())
        val a = c * cos(h)
        val b = c * sin(h)
        val fy = (l + 16.0) / 116.0
        val fx = fy + a / 500.0
        val fz = fy - b / 200.0
        val x = WHITE_X * inverse(fx)
        val y = if (l > KAPPA_EPSILON) fy * fy * fy else l / KAPPA
        val z = WHITE_Z * inverse(fz)
        val r = gamma(3.2404542 * x - 1.5371385 * y - 0.4985314 * z)
        val g = gamma(-0.9692660 * x + 1.8760108 * y + 0.0415560 * z)
        val bl = gamma(0.0556434 * x - 0.2040259 * y + 1.0572252 * z)
        val fits = listOf(r, g, bl).all { it in -GAMUT_SLACK..1.0 + GAMUT_SLACK }
        return if (fits) {
            Color(
                r.toFloat().coerceIn(0f, 1f),
                g.toFloat().coerceIn(0f, 1f),
                bl.toFloat().coerceIn(0f, 1f)
            )
        } else {
            null
        }
    }

    private fun inverse(t: Double): Double = if (t * t * t > EPSILON) t * t * t else (116.0 * t - 16.0) / KAPPA

    private fun gamma(v: Double): Double = if (v <= LINEAR_LIMIT) 12.92 * v else 1.055 * v.pow(1.0 / 2.4) - 0.055
}

private const val META_STEPS = 20
private const val AA_TEXT = 4.5f
private const val PRIMARY_CHROMA = 48f
private const val CONTRAST_STEP = 8f
private const val SECONDARY_CHROMA = 16f
private const val TERTIARY_CHROMA = 24f
private const val TERTIARY_SHIFT = 60f
private const val NEUTRAL_CHROMA = 4f
private const val NEUTRAL_VARIANT_CHROMA = 8f
private const val DARK_ACCENT_TONE = 80f
private const val LIGHT_ACCENT_TONE = 40f
private const val GREEN_HUE = 140f
private const val DARK_SOFT_TONE = 25f
private const val LIGHT_SOFT_TONE = 92f
private const val CHROMA_STEP = 1f
private const val WHITE_X = 0.95047
private const val WHITE_Z = 1.08883
private const val EPSILON = 216.0 / 24389.0
private const val KAPPA = 24389.0 / 27.0
private const val KAPPA_EPSILON = 8.0
private const val LINEAR_LIMIT = 0.0031308
private const val GAMUT_SLACK = 0.0005

/** A shelf's colour (owner, 2026-10-22) at the tone of Material You's accents in light or dark. */
fun ShelfColor.tint(dark: Boolean): Color = MaterialSeed.valueOf(name).swatch(dark)

/** A shelf's colour in the current light or dark; null (no colour chosen) is the theme's accent. */
val ShelfColor?.color: Color
    @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable
    get() = this?.tint(FlowFolio.palette.dark) ?: FlowFolio.palette.accent
