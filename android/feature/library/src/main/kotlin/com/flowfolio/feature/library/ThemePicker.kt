// The miniature's proportions (offsets in pads and lines) are drawn by eye, as fractions of its size.
@file:Suppress("MagicNumber")

package com.flowfolio.feature.library

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGhostButton
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioSlider
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.Palette
import com.flowfolio.core.designsystem.paletteFamily
import com.flowfolio.core.designsystem.swatch
import com.flowfolio.core.model.AppStyle
import com.flowfolio.core.model.MaterialSeed
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.SchemeStyle
import kotlin.math.roundToInt

/**
 * The app's themes as small previews (ADR-0028), each drawn in its own palette at the current light or dark
 * mode: background, a card with a title and lines of text, a button. The chosen one is ringed.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ThemeCards(selected: AppStyle, seed: MaterialSeed, onSelect: (AppStyle) -> Unit) {
    val dark = FlowFolio.palette.dark
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Since AMOLED joined them (M4) the four previews no longer fit across a folded screen: there they go two by
        // two, and on the unfolded Fold they stay on one line.
        val perRow = if (maxWidth >= THEMES_ACROSS) AppStyle.entries.size else 2
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = perRow
        ) {
            AppStyle.entries.forEach { style ->
                val palette = paletteFamily(style, seed).of(dark)
                val on = style == selected
                val shape = RoundedCornerShape(18.dp)
                Column(
                    Modifier
                        .widthIn(max = THEME_MAX_WIDTH)
                        .weight(1f)
                        .selectable(on, role = Role.RadioButton) { onSelect(style) }
                        .testTag(LibraryTestTags.THEME_PREFIX + style.name),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(PREVIEW_ASPECT)
                            .clip(shape)
                            .border(
                                if (on) 2.5.dp else 1.dp,
                                if (on) FlowFolio.palette.accent else FlowFolio.palette.edge,
                                shape
                            )
                    ) {
                        Canvas(Modifier.matchParentSize()) { preview(palette) }
                    }
                    Text(
                        stringResource(style.label),
                        style = FlowFolioType.pill.merge(if (on) FlowFolio.title else FlowFolio.hint),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Material You's colours (idea from Lede): a grid of named swatches, the wallpaper's first and the reader's own last
 * (with a hue slider when chosen), then the scheme style and contrast, which shape whichever colour is chosen.
 */
@Composable
internal fun MaterialColours(
    selected: MaterialSeed,
    options: Map<String, String>,
    onSelect: (MaterialSeed) -> Unit,
    onOption: (String, String) -> Unit
) {
    val dark = FlowFolio.palette.dark
    val tuning = Options.schemeTuning(options)
    val all = MaterialSeed.entries.filter {
        it != MaterialSeed.WALLPAPER || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
    // A few colours at a time (owner, 2026-11-30): the first three and the chosen one; "More" shows the rest, the
    // reader's own colour, the scheme style and contrast.
    var more by rememberSaveable { mutableStateOf(false) }
    val seeds = if (more) all else (all.take(SWATCHES_SHOWN) + selected).distinct()
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
        seeds.chunked(SWATCHES_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { seed ->
                    val color = when (seed) {
                        MaterialSeed.WALLPAPER -> paletteFamily(AppStyle.MATERIAL, seed).of(dark).accent
                        else -> seed.swatch(dark, tuning.customHue)
                    }
                    SeedTile(seed, color, seed == selected, Modifier.weight(1f)) { onSelect(seed) }
                }
                repeat(SWATCHES_PER_ROW - row.size) { Box(Modifier.weight(1f)) }
            }
            Box(Modifier.height(6.dp))
        }
        FlowFolioGhostButton(
            text = stringResource(if (more) R.string.seed_less else R.string.seed_more_detail),
            onClick = { more = !more },
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        if (selected == MaterialSeed.CUSTOM) {
            FlowFolioSlider(
                tuning.customHue / FULL_TURN,
                onValueChangeFinished = { onOption(Options.CUSTOM_HUE, (it * FULL_TURN).toString()) },
                label = stringResource(R.string.seed_custom_hue),
                readout = { "${(it * FULL_TURN).roundToInt()}°" },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }
    if (more && selected != MaterialSeed.WALLPAPER) {
        Divider()
        ChoiceSheetRow(
            R.string.scheme_style,
            R.string.scheme_style_detail,
            SchemeStyle.entries.map { SheetChoice(stringResource(it.label), stringResource(it.detail)) },
            SchemeStyle.entries.indexOf(tuning.style)
        ) { onOption(Options.SCHEME_STYLE, SchemeStyle.entries[it].name) }
        Divider()
        ChoiceRow(
            R.string.scheme_contrast,
            R.string.scheme_contrast_detail,
            listOf(R.string.contrast_standard, R.string.contrast_medium, R.string.contrast_high),
            tuning.contrast
        ) { onOption(Options.CONTRAST, it.toString()) }
    }
}

/** One colour: a circle with a tick when chosen, its name under it, on a tile that is outlined when chosen. */
@Composable
private fun SeedTile(seed: MaterialSeed, color: Color, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = FlowFolio.palette
    val label = stringResource(seed.label)
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(p.surface2)
            .border(if (on) 2.dp else 0.dp, if (on) p.accent else Color.Transparent, RoundedCornerShape(16.dp))
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(LibraryTestTags.SEED_PREFIX + seed.name)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(SWATCH).clip(CircleShape).background(color),
            contentAlignment = Alignment.Center
        ) {
            when {
                on -> FlowFolioGlyph(Glyph.Check, null, color = Color.White, size = 20.dp)
                seed == MaterialSeed.CUSTOM -> FlowFolioGlyph(Glyph.Add, null, color = Color.White, size = 20.dp)
                seed == MaterialSeed.WALLPAPER -> Box(Modifier.size(10.dp).border(2.dp, p.background, CircleShape))
            }
        }
        Text(
            label,
            style = FlowFolioType.chip.merge(FlowFolio.hint),
            maxLines = 1,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/** A miniature screen in [p]: background, a card with a title and text, a button and an accent dot. */
private fun DrawScope.preview(p: Palette) {
    drawRect(Brush.verticalGradient(listOf(p.surface, p.backgroundDeep)))
    val pad = size.width * PAD
    val cardTop = size.height * CARD_TOP
    val cardHeight = size.height * CARD_HEIGHT
    val radius = CornerRadius(size.width * CARD_RADIUS)
    drawRoundRect(
        Brush.verticalGradient(listOf(p.cardStart, p.cardEnd), startY = cardTop, endY = cardTop + cardHeight),
        Offset(pad, cardTop),
        Size(size.width - 2 * pad, cardHeight),
        radius
    )
    val line = size.height * LINE
    // The title, then two lines of text.
    drawRoundRect(
        p.ink,
        Offset(pad * 2, cardTop + pad),
        Size(size.width * TITLE_WIDTH, line * 1.4f),
        CornerRadius(line)
    )
    drawRoundRect(
        p.text.copy(alpha = TEXT_ALPHA),
        Offset(pad * 2, cardTop + pad * 2.6f),
        Size(size.width * TEXT_WIDTH, line),
        CornerRadius(line)
    )
    drawRoundRect(
        p.ink2.copy(alpha = TEXT_ALPHA),
        Offset(pad * 2, cardTop + pad * 3.6f),
        Size(size.width * HINT_WIDTH, line),
        CornerRadius(line)
    )
    // A button, and an icon dot in the accent.
    val buttonTop = size.height * BUTTON_TOP
    drawRoundRect(
        Brush.verticalGradient(
            listOf(p.buttonTop, p.buttonBottom),
            startY = buttonTop,
            endY =
                buttonTop + size.height * BUTTON_HEIGHT
        ),
        Offset(pad, buttonTop),
        Size(size.width * BUTTON_WIDTH, size.height * BUTTON_HEIGHT),
        CornerRadius(size.height)
    )
    drawCircle(p.ink2, size.width * DOT, Offset(size.width - pad * 1.8f, buttonTop + size.height * BUTTON_HEIGHT / 2))
    drawRoundRect(p.shelfTop, Offset(0f, size.height * SHELF_TOP), Size(size.width, size.height * (1 - SHELF_TOP)))
}

private val AppStyle.label: Int
    get() = when (this) {
        AppStyle.FLOWFOLIO -> R.string.style_flowfolio
        AppStyle.RUSTIC -> R.string.style_rustic
        AppStyle.MATERIAL -> R.string.style_material
        AppStyle.AMOLED -> R.string.style_amoled
    }

private val MaterialSeed.label: Int
    get() = when (this) {
        MaterialSeed.WALLPAPER -> R.string.seed_wallpaper
        MaterialSeed.BLUE -> R.string.seed_blue
        MaterialSeed.TEAL -> R.string.seed_teal
        MaterialSeed.GREEN -> R.string.seed_green
        MaterialSeed.AMBER -> R.string.seed_amber
        MaterialSeed.ROSE -> R.string.seed_rose
        MaterialSeed.VIOLET -> R.string.seed_violet
        MaterialSeed.INDIGO -> R.string.seed_indigo
        MaterialSeed.PINK -> R.string.seed_pink
        MaterialSeed.RED -> R.string.seed_red
        MaterialSeed.ORANGE -> R.string.seed_orange
        MaterialSeed.YELLOW -> R.string.seed_yellow
        MaterialSeed.LIME -> R.string.seed_lime
        MaterialSeed.CYAN -> R.string.seed_cyan
        MaterialSeed.CUSTOM -> R.string.seed_custom
    }

private val SchemeStyle.label: Int
    get() = when (this) {
        SchemeStyle.TONAL_SPOT -> R.string.scheme_tonal_spot
        SchemeStyle.FIDELITY -> R.string.scheme_fidelity
        SchemeStyle.NEUTRAL -> R.string.scheme_neutral
        SchemeStyle.VIBRANT -> R.string.scheme_vibrant
        SchemeStyle.EXPRESSIVE -> R.string.scheme_expressive
        SchemeStyle.CONTENT -> R.string.scheme_content
        SchemeStyle.RAINBOW -> R.string.scheme_rainbow
        SchemeStyle.FRUIT_SALAD -> R.string.scheme_fruit_salad
        SchemeStyle.MONOCHROME -> R.string.scheme_monochrome
    }

private val SchemeStyle.detail: Int
    get() = when (this) {
        SchemeStyle.TONAL_SPOT -> R.string.scheme_tonal_spot_detail
        SchemeStyle.FIDELITY -> R.string.scheme_fidelity_detail
        SchemeStyle.NEUTRAL -> R.string.scheme_neutral_detail
        SchemeStyle.VIBRANT -> R.string.scheme_vibrant_detail
        SchemeStyle.EXPRESSIVE -> R.string.scheme_expressive_detail
        SchemeStyle.CONTENT -> R.string.scheme_content_detail
        SchemeStyle.RAINBOW -> R.string.scheme_rainbow_detail
        SchemeStyle.FRUIT_SALAD -> R.string.scheme_fruit_salad_detail
        SchemeStyle.MONOCHROME -> R.string.scheme_monochrome_detail
    }

private const val SWATCHES_PER_ROW = 4
private const val SWATCHES_SHOWN = 3
private const val FULL_TURN = 360f

private val SWATCH = 36.dp
private const val PREVIEW_ASPECT = 0.78f
private val THEME_MAX_WIDTH = 180.dp
private const val PAD = 0.08f
private const val CARD_TOP = 0.12f

/** From this width the four theme previews sit on one line. */
private val THEMES_ACROSS = 520.dp

private const val CARD_HEIGHT = 0.42f
private const val CARD_RADIUS = 0.08f
private const val LINE = 0.045f
private const val TITLE_WIDTH = 0.42f
private const val TEXT_WIDTH = 0.6f
private const val HINT_WIDTH = 0.45f
private const val TEXT_ALPHA = 0.85f
private const val BUTTON_TOP = 0.62f
private const val BUTTON_HEIGHT = 0.11f
private const val BUTTON_WIDTH = 0.5f
private const val DOT = 0.05f
private const val SHELF_TOP = 0.86f
