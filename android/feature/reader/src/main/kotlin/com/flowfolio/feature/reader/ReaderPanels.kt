package com.flowfolio.feature.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolio
import com.flowfolio.core.designsystem.FlowFolioGlyph
import com.flowfolio.core.designsystem.FlowFolioIconButton
import com.flowfolio.core.designsystem.FlowFolioTabs
import com.flowfolio.core.designsystem.Glyph
import com.flowfolio.core.designsystem.swipeTabs
import com.flowfolio.core.model.Annotation
import com.flowfolio.core.model.Bookmark

/**
 * Catches taps outside an open panel and closes it (and Back closes it), so a tap meant to dismiss never turns a
 * page. Sits under the bars, so they stay usable.
 */
@Composable
internal fun BoxScope.PanelDismiss(panel: Panel, onDismiss: () -> Unit) {
    BackHandler(enabled = panel != Panel.NONE, onBack = onDismiss)
    if (panel != Panel.NONE) {
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { onDismiss() } })
    }
}

/**
 * What the reader's bar shows above its tools for each [panel] ([BottomBar], ADR-0063). It is part of the reader's own
 * window: a sheet or a dialog is a separate one, which glass cannot see through.
 */
@Composable
internal fun ColumnScope.ReaderPanel(
    panel: Panel,
    s: ReaderState.Ready,
    navigation: BookNavigation,
    mark: ChromeMark,
    jump: (Int) -> Unit,
    onDismiss: () -> Unit,
    flow: FlowState? = null,
    onFlow: ((Boolean, Boolean) -> Unit)? = null,
    onPanel: (Panel) -> Unit = {},
    hits: List<SearchHit> = emptyList(),
    searchQuery: String = "",
    onSearchQuery: (String) -> Unit = {},
    searchMatchCase: Boolean = false,
    onSearchMatchCase: (Boolean) -> Unit = {},
    onSearchJump: (SearchHit) -> Unit = {},
    narrator: NarratorUi = NarratorUi(),
    onNarratorToggle: () -> Unit = {},
    onNarratorRate: (Float) -> Unit = {},
    onNarratorContinuous: (Boolean) -> Unit = {},
    onNarratorVoice: (String) -> Unit = {},
    onSpeechSettings: () -> Unit = {},
    onNarratorShown: () -> Unit = {},
    onSleep: (SleepAfter) -> Unit = {}
) {
    val inner = if (panel in LISTS) LIST_PADDING else PANEL_PADDING
    Column(Modifier.weight(1f, fill = false).padding(start = inner, end = inner, bottom = 6.dp)) {
        when (panel) {
            Panel.NONE -> Unit

            Panel.CONTENTS -> ContentsPanel(navigation, s.anchorPage, mark.all, jump) { onPanel(Panel.GO_TO) }

            Panel.ANNOTATIONS -> NotebookPanel(mark.notes, navigation, jump)

            Panel.GO_TO -> GoToForm(navigation.labels, s.pageCount, jump, onDismiss)

            Panel.MARK -> {
                ColourStrip(mark) { chosen ->
                    if (chosen == null) mark.onUnmark() else mark.onMark(chosen)
                    onDismiss()
                }
                RibbonList(mark.all, navigation, jump)
            }

            Panel.SETTINGS -> ReaderSettingsContent(s.reflowable, s.bookFont, flow, onFlow, pdf = s.pdf)

            Panel.SEARCH -> ReaderSearchPanel(
                searchQuery,
                hits,
                onSearchQuery,
                onSearchJump,
                navigation,
                s.anchorPage,
                searchMatchCase,
                onSearchMatchCase,
                onDismiss
            )

            Panel.NARRATOR -> ReaderNarratorPanel(
                narrator.narrating,
                narrator.rate,
                narrator.continuous,
                narrator.voices,
                narrator.voice,
                narrator.error,
                onNarratorToggle,
                onNarratorRate,
                onNarratorContinuous,
                onNarratorVoice,
                onSpeechSettings,
                onNarratorShown,
                narrator.sleep,
                narrator.chapters,
                onSleep
            )

            Panel.LIGHT -> LightPanel()
        }
    }
}

/** Narrator Mode's state, collected in [ReadyReader] and passed to [ReaderNarratorPanel] (Phase 6 M3). */
internal data class NarratorUi(
    val narrating: Boolean = false,
    val rate: Float = 1f,
    val continuous: Boolean = true,
    val voices: List<NarratorVoice> = emptyList(),
    val voice: String? = null,
    val error: String? = null,
    val sleep: SleepTimer = SleepTimer(),
    /** The book's contents say where its chapters start, so reading can stop at the end of one. */
    val chapters: Boolean = false
)

/** Contents and Bookmarks as tabs, the bookmarks with their count; Go to page sits beside them. */
@Composable
private fun ContentsPanel(
    navigation: BookNavigation,
    page: Int,
    ribbonMarks: List<Bookmark>,
    jump: (Int) -> Unit,
    onGoTo: () -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.swipeTabs(tab, 2) { tab = it }) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            FlowFolioTabs(
                listOf(stringResource(R.string.reader_contents), stringResource(R.string.reader_ribbons_tab)),
                tab,
                { tab = it },
                Modifier.weight(1f),
                counts = listOf(null, ribbonMarks.size)
            )
            FlowFolioIconButton(
                onGoTo,
                Modifier.testTag(ReaderTestTags.GO_TO),
                ghost = true,
                tooltip = stringResource(R.string.reader_go_to)
            ) {
                FlowFolioGlyph(Glyph.GoTo, null, color = FlowFolio.palette.ink2, size = 20.dp)
            }
        }
        if (tab == 1) {
            RibbonList(ribbonMarks, navigation, jump, heading = false)
        } else {
            ContentsList(navigation.outline, navigation.labels, page, jump)
        }
    }
}

/** The Notebook tool: this book's highlights and notes, its voice notes, and the words looked up in it. */
@Composable
private fun NotebookPanel(notes: List<Annotation>, navigation: BookNavigation, jump: (Int) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val voices = notes.count { it.voice != null }
    Column(Modifier.swipeTabs(tab, NOTEBOOK_TABS) { tab = it }) {
        FlowFolioTabs(
            listOf(
                stringResource(R.string.reader_tab_notes),
                stringResource(R.string.reader_voicemark_tab),
                stringResource(R.string.reader_words)
            ),
            tab,
            { tab = it },
            Modifier.padding(horizontal = 14.dp),
            counts = listOf(notes.size - voices, voices, null)
        )
        if (tab < NOTEBOOK_TABS - 1) {
            NotesList(notes, tab, navigation, jump)
        } else {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp)) {
                ReaderDictionaryPanel(navigation, jump, header = false)
            }
        }
    }
}

/** Panels whose rows run to the card's edges and bring their own padding. */
private val LISTS = setOf(Panel.CONTENTS, Panel.ANNOTATIONS, Panel.GO_TO, Panel.MARK)
private const val NOTEBOOK_TABS = 3
private val PANEL_PADDING = 18.dp
private val LIST_PADDING = 4.dp
