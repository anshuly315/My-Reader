package com.flowfolio.core.designsystem

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * The screen content that glass surfaces blur (Haze, owner-approved 2026-10-17). The app shell provides it; a glass
 * surface outside any provider falls back to its tint alone.
 */
val LocalGlassState = staticCompositionLocalOf<HazeState?> { null }

/**
 * The same content recorded for liquid glass (Kyant's backdrop, as in SimpMusic and Lede): what glass surfaces bend,
 * boost and blur on Android 13+. Provided beside [LocalGlassState]; only one of the two records, by
 * [GlassStyle.liquid].
 */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** Liquid glass needs Android 13 (its lens is a runtime shader); older phones keep the blurred glass. */
val LiquidGlassSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** A [LayerBackdrop] that records [background] under the content, so glass never shows a hole where there is none. */
@Composable
fun rememberGlassBackdrop(background: Color): LayerBackdrop = rememberLayerBackdrop {
    drawRect(background)
    drawContent()
}

/**
 * Overrides the glass look below it: [tint] over the blur, the [edge] hairline and the [blur] radius (null keeps the
 * default). The reader
 * uses a lighter, frosted tint over dark pages, where the default dark tint would read as a hole rather than glass.
 */
@Immutable
data class GlassStyle(
    val tint: Color? = null,
    val edge: Color? = null,
    val blur: Dp? = null,
    /** Frosted grain, 0..1 (null keeps the default). */
    val grain: Float? = null,
    /** A light sheen from the top edge down, 0..1 (0 = none). */
    val shine: Float = 0f,
    /** False for the Off mode: a solid surface, nothing behind is blurred. */
    val see: Boolean = true,
    /** Liquid glass (Android 13+): bends, boosts and blurs what is behind instead of only blurring it. */
    val liquid: Boolean = false,
    /** The accent colour over the glass, 0..1. */
    val themeTint: Float = 0f,
    /** Colour boost of what is behind (liquid only), 1 = none. */
    val saturation: Float = 1f,
    /** Edges bend what is behind like a lens (liquid only). */
    val refraction: Boolean = false,
    /** The rim: a hairline, or on liquid glass a light highlight. */
    val outline: Boolean = true,
    /** Glass in the reader: 0 solid bars, 1 blurred glass, 2 liquid glass. */
    val reader: Int = 1,
    /** Over a book's page the reader's bars stay at least half solid, so their labels stay easy to read. */
    val readable: Boolean = true
)

/**
 * The glass as set in Settings, whatever an area chose: what screens record their content for (so a tab bar with
 * glass still has something to blur when the panels have theirs off), and what the reader's bars start from.
 */
val LocalAppGlass = staticCompositionLocalOf { GlassStyle() }

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle() }

/** The corner radius, in dp, of book covers: the reader's choice on the Customise page. */
val LocalCoverRadius = staticCompositionLocalOf { 8 }

/** Books across the library grid (0 = by screen width). */
val LocalLibraryColumns = staticCompositionLocalOf { 0 }

/** Scales the books in the grid and shelf views: 1 is the standard size. */
val LocalCoverScale = staticCompositionLocalOf { 1f }

/** Marks this content as what glass surfaces above it blur (the app's screens, the reader's pages). */
@Composable
fun Modifier.glassSource(): Modifier =
    glassSourceOf(LocalGlassState.current, LocalGlassBackdrop.current, LocalAppGlass.current)

/**
 * Records this content for glass: into [backdrop] when [style] is liquid, otherwise into [haze] for the blur. Pass
 * [style] when the glass drawn over this content has its own (the reader's bars), not the one around it.
 */
@Composable
fun Modifier.glassSourceOf(
    haze: HazeState?,
    backdrop: LayerBackdrop?,
    style: GlassStyle = LocalGlassStyle.current
): Modifier = when {
    !style.see -> this
    style.liquid && LiquidGlassSupported && backdrop != null -> layerBackdrop(backdrop)
    haze != null -> hazeSource(haze)
    else -> this
}

/**
 * The mock's glass (`.glass`, ADR-0052): what is behind is blurred ([blur], `saturate` approximated by the tint), then
 * tinted with [tint] (default: the surface at 84%), with a hairline edge and a soft shadow. Real blur needs
 * Android 12+; older phones get the tint alone (Haze's fallback).
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    tint: Color = LocalGlassStyle.current.tint ?: FlowFolio.palette.surface.copy(alpha = GLASS_ALPHA),
    blur: Dp = LocalGlassStyle.current.blur ?: 18.dp
): Modifier {
    val p = FlowFolio.palette
    val edge = LocalGlassStyle.current.edge ?: p.edge.copy(alpha = EDGE_ALPHA)
    val style = LocalGlassStyle.current
    val state = LocalGlassState.current.takeIf { style.see }
    val shadowed =
        softShadow(shape, Color.Black.copy(alpha = SHADOW_ALPHA), blur = 28.dp, offsetY = 8.dp, spread = (-4).dp)
    val backdrop = LocalGlassBackdrop.current
    val liquid = style.see && style.liquid && LiquidGlassSupported
    if (liquid && backdrop != null) {
        return shadowed.liquidGlass(backdrop, shape, tint, blur, style)
    }
    val accent = p.accent.copy(alpha = style.themeTint)
    val blurred = if (state != null) {
        shadowed.clip(shape).hazeBlur(
            HazeInput.Sources(state),
            HazeBlurStyle {
                blurRadius(blur)
                backgroundColor(p.background)
                colorEffects(
                    listOfNotNull(
                        HazeColorEffect.tint(tint),
                        accent.takeIf {
                            it.alpha > 0f
                        }?.let(HazeColorEffect::tint)
                    )
                )
                fallbackColorEffect(HazeColorEffect.tint(tint.copy(alpha = FALLBACK_ALPHA)))
                noiseFactor(style.grain ?: NOISE)
            }
        )
    } else {
        shadowed.clip(shape).drawWithContent {
            drawRect(tint)
            drawContent()
        }
    }
    val shine = style.shine
    return blurred.drawWithContent {
        if (shine > 0f) {
            // The sheen sits under the content, so labels stay crisp on top of it.
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = shine),
                    SHINE_STOP to Color.White.copy(alpha = shine * SHINE_FADE),
                    1f to Color.Transparent
                )
            )
        }
        drawContent()
        if (style.outline) {
            drawOutline(
                shape.createOutline(size, layoutDirection, this),
                edge,
                style = Stroke(1.dp.toPx())
            )
        }
    }
}

/**
 * Liquid glass, ported from Lede (which took it from SimpMusic): what is behind is boosted ([GlassStyle.saturation]),
 * blurred, and bent at the edges like a lens ([GlassStyle.refraction]); then frosted with [frost] (the surface colour)
 * and tinted with the accent ([GlassStyle.themeTint]); the rim is a light highlight ([GlassStyle.outline]).
 */
@Composable
private fun Modifier.liquidGlass(
    backdrop: LayerBackdrop,
    shape: Shape,
    frost: Color,
    blur: Dp,
    style: GlassStyle
): Modifier {
    val accent = FlowFolio.palette.accent.copy(alpha = style.themeTint.coerceIn(0f, 1f))
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        highlight = { if (style.outline) Highlight.Default else null },
        effects = {
            vibrancy()
            colorControls(brightness = LIQUID_BRIGHTNESS, contrast = 1f, saturation = style.saturation)
            if (blur > 0.dp) blur(blur.toPx())
            if (style.refraction) lens(size.minDimension / LENS_HEIGHT, size.minDimension / LENS_AMOUNT, false)
        },
        onDrawBackdrop = { draw -> draw() },
        onDrawSurface = {
            drawRect(frost)
            if (accent.alpha > 0f) drawRect(accent)
        }
    )
}

/**
 * A small sample of the current glass over a colourful strip, for the Glass setting: the bar above shows a plain
 * page, where every mode can look alike, so the sample makes the choice visible as it is made.
 */
@Composable
fun GlassPreview(modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val haze = rememberHazeState()
    val backdrop = rememberGlassBackdrop(p.background)
    Box(modifier.height(PREVIEW_HEIGHT).clip(RoundedCornerShape(16.dp))) {
        Row(Modifier.matchParentSize().glassSourceOf(haze, backdrop)) {
            PREVIEW_COLOURS.forEach { c ->
                Box(Modifier.weight(1f).fillMaxHeight().background(c)) {
                    Text(
                        "Aa",
                        style = FlowFolioType.rowLabel.copy(color = Color.White),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
        CompositionLocalProvider(LocalGlassState provides haze, LocalGlassBackdrop provides backdrop) {
            Box(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp).fillMaxWidth().height(PREVIEW_BAR)
                    .glass(RoundedCornerShape(PREVIEW_BAR / 2)),
                contentAlignment = Alignment.Center
            ) {
                Text("Glass", style = FlowFolioType.rowLabel.copy(color = p.ink))
            }
        }
    }
}

private val PREVIEW_HEIGHT = 112.dp
private val PREVIEW_BAR = 56.dp
private val PREVIEW_COLOURS = listOf(
    Color(0xFFE76F51),
    Color(0xFFF4A261),
    Color(0xFF2A9D8F),
    Color(0xFF264653),
    Color(0xFF8E7DBE)
)
private const val SHINE_STOP = 0.45f
private const val LIQUID_BRIGHTNESS = 0.05f
private const val LENS_HEIGHT = 4f
private const val LENS_AMOUNT = 2f
private const val SHINE_FADE = 0.25f

private const val GLASS_ALPHA = 0.84f
private const val EDGE_ALPHA = 0.75f
private const val FALLBACK_ALPHA = 0.9f
private const val SHADOW_ALPHA = 0.14f
private const val NOISE = 0.05f

/**
 * A miniature of the app in the current theme (idea from Lede's Colour & style page): a title, a book card in the
 * accent, a row of chips and covers behind a glass tab bar with its pill, so colour, scheme, contrast and glass
 * changes all show in one place at the top of Appearance.
 */
@Suppress("LongMethod")
@Composable
fun AppPreview(modifier: Modifier = Modifier) {
    val p = FlowFolio.palette
    val haze = rememberHazeState()
    val backdrop = rememberGlassBackdrop(p.background)
    Box(modifier.height(APP_PREVIEW_HEIGHT).clip(RoundedCornerShape(24.dp)).background(p.background)) {
        androidx.compose.foundation.layout.Column(
            Modifier.matchParentSize().glassSourceOf(haze, backdrop).padding(14.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.ink))
                Box(
                    Modifier.padding(
                        start = 8.dp
                    ).height(8.dp).fillMaxWidth(0.4f).clip(RoundedCornerShape(4.dp)).background(p.ink)
                )
            }
            Box(
                Modifier.fillMaxWidth().height(
                    58.dp
                ).clip(RoundedCornerShape(16.dp)).background(p.accent).padding(12.dp)
            ) {
                androidx.compose.foundation.layout.Column(
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        Modifier.height(7.dp).fillMaxWidth(0.55f).clip(RoundedCornerShape(4.dp)).background(p.accentInk)
                    )
                    Box(
                        Modifier.height(
                            5.dp
                        ).fillMaxWidth(0.8f).clip(RoundedCornerShape(3.dp)).background(p.accentInk.copy(alpha = 0.6f))
                    )
                }
            }
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                listOf(p.accentSoft, p.surface2, p.surface3).forEach {
                    Box(Modifier.size(width = 44.dp, height = 18.dp).clip(RoundedCornerShape(50)).background(it))
                }
            }
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                PREVIEW_COLOURS.forEach {
                    Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(8.dp)).background(it))
                }
            }
        }
        CompositionLocalProvider(LocalGlassState provides haze, LocalGlassBackdrop provides backdrop) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp, vertical = 10.dp).fillMaxWidth()
                    .height(
                        PREVIEW_BAR_SMALL
                    ).glass(RoundedCornerShape(PREVIEW_BAR_SMALL / 2)).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
            ) {
                Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.ink3))
                Box(Modifier.size(width = 40.dp, height = 22.dp).clip(RoundedCornerShape(50)).background(p.accentSoft))
                Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.ink3))
            }
        }
    }
}

private val APP_PREVIEW_HEIGHT = 230.dp
private val PREVIEW_BAR_SMALL = 40.dp
