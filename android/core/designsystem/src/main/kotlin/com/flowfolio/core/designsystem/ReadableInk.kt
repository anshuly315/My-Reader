package com.flowfolio.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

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

internal fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + FLARE) / (minOf(la, lb) + FLARE)
}

private const val META_STEPS = 20

/** WCAG 2.1 AA for normal text. */
private const val AA_TEXT = 4.5f

/** The light a screen reflects, in WCAG's contrast formula. */
private const val FLARE = 0.05f
