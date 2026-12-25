package com.flowfolio.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioSlider
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.model.Options
import com.flowfolio.core.model.UserSettings
import kotlin.math.abs
import kotlin.math.roundToInt

/** The Light tool: how bright and how warm the screen is while reading, and the colour of the paper. */
@Composable
internal fun LightPanel(viewModel: ReaderSettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
        PaperChoice(settings, viewModel)
        LightChoice(settings, viewModel)
    }
}

/** The page's colour as swatches; the new one spreads over the page from where it was tapped. */
@Composable
private fun PaperChoice(settings: UserSettings, viewModel: ReaderSettingsViewModel) {
    val reveal = LocalPaperReveal.current
    val eInk = Options.eInk(settings.options)
    StackedOpt(stringResource(R.string.reader_paper)) {
        PaperSwatches(settings.paperStyle.takeUnless { eInk }) { style ->
            if (reveal != null && !eInk) {
                reveal.change(style, viewModel::setPaperStyle)
            } else {
                viewModel.setPaperStyle(style)
            }
        }
    }
}

/** Brightness as five quick choices over a slider, and warmth as a slider. */
@Composable
private fun LightChoice(settings: UserSettings, viewModel: ReaderSettingsViewModel) {
    StackedOpt(stringResource(R.string.reader_chip_brightness)) {
        Row(
            Modifier.fillMaxWidth().selectableGroup().testTag(ReaderTestTags.SETTING_BRIGHTNESS),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BRIGHTNESS_STEPS.forEach { (label, level) ->
                val on = if (level < 0f) {
                    settings.readerBrightness < 0f
                } else {
                    abs(settings.readerBrightness - level) < SAME_LEVEL
                }
                BrightnessStep(stringResource(label), level, on) { viewModel.setReaderBrightness(level) }
            }
        }
        FlowFolioSlider(
            if (settings.readerBrightness >= 0f) settings.readerBrightness.coerceIn(0f, 1f) else DEFAULT_LEVEL,
            onValueChangeFinished = { viewModel.setReaderBrightness(it.coerceIn(MIN_LEVEL, 1f)) },
            label = stringResource(R.string.reader_brightness_slider),
            modifier = Modifier.fillMaxWidth().testTag(ReaderTestTags.SETTING_BRIGHTNESS_SLIDER)
        )
    }
    StackedOpt(stringResource(R.string.reader_warmth), divider = false) {
        FlowFolioSlider(
            Options.warmth(settings.options),
            onValueChangeFinished = { viewModel.setOption(Options.WARMTH, it.toString()) },
            label = stringResource(R.string.reader_warmth),
            enabled = !Options.eInk(settings.options),
            modifier = Modifier.fillMaxWidth().testTag(ReaderTestTags.SETTING_WARMTH)
        )
    }
}

@Composable
private fun RowScope.BrightnessStep(label: String, level: Float, on: Boolean, onClick: () -> Unit) {
    val p = FlowFolio.palette
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (on) p.accentSoft else Color.Transparent)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // A dot as bright as the choice; the phone's own level is a ring, since it can be anything.
        val ink = if (on) p.accent else p.ink
        androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())
            val r = size.minDimension / 2 - stroke.width / 2
            if (level >= 0f) drawCircle(ink.copy(alpha = level), r)
            drawCircle(ink, r, style = stroke)
        }
        Text(
            label,
            style = FlowFolioType.body.copy(fontSize = 12.sp, color = if (on) p.accent else p.ink2),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The page's warm wash for [warmth] (0..1), as a share of full colour. */
internal fun warmAlpha(warmth: Float): Float = (warmth * WARMEST * HUNDRED).roundToInt() / HUNDRED

private val BRIGHTNESS_STEPS = listOf(
    R.string.reader_bright_phone to -1f,
    R.string.reader_bright_night to 0.05f,
    R.string.reader_bright_dim to 0.25f,
    R.string.reader_bright_room to 0.6f,
    R.string.reader_bright_sun to 1f
)
private const val SAME_LEVEL = 0.02f
private const val DEFAULT_LEVEL = 0.75f
private const val MIN_LEVEL = 0.05f
private const val WARMEST = 0.32f
private const val HUNDRED = 100f
