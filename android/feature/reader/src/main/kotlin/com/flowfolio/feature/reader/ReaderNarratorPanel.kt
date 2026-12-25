package com.flowfolio.feature.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flowfolio.core.designsystem.ButtonStyle
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioButton
import com.flowfolio.core.designsystem.FlowFolioGhostButton
import com.flowfolio.core.designsystem.FlowFolioMenu
import com.flowfolio.core.designsystem.FlowFolioToggle
import com.flowfolio.core.designsystem.FlowFolioType
import com.flowfolio.core.designsystem.Glyph

/** Narrator Mode's controls: play/pause, speed, page turns, and the phone speech engine's voice (ADR-0059). */
@Suppress("LongMethod", "LongParameterList") // the panel's rows, one after another
@Composable
internal fun ReaderNarratorPanel(
    narrating: Boolean,
    rate: Float,
    continuous: Boolean,
    voices: List<NarratorVoice>,
    currentVoice: String?,
    error: String?,
    onToggle: () -> Unit,
    onRate: (Float) -> Unit,
    onContinuous: (Boolean) -> Unit,
    onVoice: (String) -> Unit,
    onSpeechSettings: () -> Unit,
    onShown: () -> Unit = {},
    sleep: SleepTimer = SleepTimer(),
    chapters: Boolean = false,
    onSleep: (SleepAfter) -> Unit = {}
) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onShown() }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.reader_narrator),
                Modifier.weight(1f),
                style = FlowFolioType.dialogTitle.copy(fontSize = 20.sp, color = FlowFolio.palette.ink)
            )
            FlowFolioButton(
                stringResource(if (narrating) R.string.reader_narrator_pause else R.string.reader_narrator_play),
                onToggle,
                style = if (narrating) ButtonStyle.SOFT else ButtonStyle.PRIMARY,
                icon = if (narrating) Glyph.Pause else Glyph.Play
            )
        }
        if (error != null) {
            Text(error, style = FlowFolioType.rowLabel.merge(FlowFolio.item), modifier = Modifier.padding(top = 12.dp))
        }
        Text(
            stringResource(R.string.reader_narrator_rate),
            style = FlowFolioType.rowLabel.merge(FlowFolio.item),
            modifier = Modifier.padding(top = 16.dp)
        )
        NarratorSpeed(rate, onRate, Modifier.padding(top = 8.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stringResource(R.string.reader_narrator_continuous),
                style = FlowFolioType.rowLabel.merge(FlowFolio.item)
            )
            FlowFolioToggle(continuous, onContinuous)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.reader_sleep), style = FlowFolioType.rowLabel.merge(FlowFolio.item))
            SleepPicker(sleep, chapters, onSleep)
        }
        Text(
            stringResource(R.string.reader_narrator_voice),
            style = FlowFolioType.rowLabel.merge(FlowFolio.item),
            modifier = Modifier.padding(top = 16.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VoicePicker(voices, currentVoice, onVoice)
            FlowFolioGhostButton(
                text = stringResource(R.string.reader_narrator_speech_settings),
                onClick = onSpeechSettings
            )
        }
    }
}

/** The sleep timer: what is left of it on the button, and a menu of when to stop. */
@Composable
private fun SleepPicker(sleep: SleepTimer, chapters: Boolean, onSleep: (SleepAfter) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val now = if (sleep.minutesLeft > 0) {
        pluralStringResource(R.plurals.reader_sleep_left, sleep.minutesLeft, sleep.minutesLeft)
    } else {
        sleepName(sleep.after)
    }
    Box {
        FlowFolioGhostButton(
            text = now,
            onClick = { open = true },
            modifier = Modifier.testTag(ReaderTestTags.SLEEP_TIMER)
        )
        FlowFolioMenu(expanded = open, onDismissRequest = { open = false }) {
            SleepAfter.entries.filter { it != SleepAfter.CHAPTER || chapters }.forEach { after ->
                DropdownMenuItem(
                    text = {
                        Text(
                            sleepName(after),
                            color = if (after == sleep.after) FlowFolio.palette.accent else FlowFolio.palette.text
                        )
                    },
                    onClick = {
                        open = false
                        onSleep(after)
                    }
                )
            }
        }
    }
}

@Composable
private fun sleepName(after: SleepAfter): String = when (after) {
    SleepAfter.OFF -> stringResource(R.string.reader_sleep_off)
    SleepAfter.CHAPTER -> stringResource(R.string.reader_sleep_chapter)
    else -> pluralStringResource(R.plurals.reader_sleep_minutes, after.minutes, after.minutes)
}

/** "English (Australia) · Voice 2 · Online". */
@Composable
private fun voiceLine(v: NarratorVoice): String = listOf(
    v.language,
    stringResource(R.string.reader_narrator_voice_number, v.label),
    stringResource(if (v.online) R.string.reader_narrator_online else R.string.reader_narrator_offline)
).joinToString(" · ")

/** The voice and a menu of the engine's voices, a language heading over each language's voices. */
@Composable
private fun VoicePicker(voices: List<NarratorVoice>, current: String?, onVoice: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = voices.firstOrNull { it.name == current }
    val label = selected?.let { voiceLine(it) } ?: stringResource(R.string.reader_narrator_voice_default)
    FlowFolioGhostButton(text = label, onClick = { if (voices.isNotEmpty()) open = true })
    FlowFolioMenu(expanded = open, onDismissRequest = { open = false }) {
        var language: String? = null
        voices.forEach { v ->
            if (v.language != language) {
                language = v.language
                Text(
                    v.language,
                    style = FlowFolioType.rowDetail.merge(FlowFolio.hint),
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp)
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.reader_narrator_voice_number, v.label) + " · " +
                            stringResource(
                                if (v.online) R.string.reader_narrator_online else R.string.reader_narrator_offline
                            ),
                        color = if (v.name == current) FlowFolio.palette.accent else FlowFolio.palette.text
                    )
                },
                onClick = {
                    open = false
                    onVoice(v.name)
                }
            )
        }
    }
}
