package com.flowfolio.feature.reader

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.flowfolio.core.designsystem.LocalGlassState
import com.flowfolio.core.model.Bookmark
import dev.chrisbanes.haze.HazeState

/**
 * The reader's bars and the panels they open.
 *
 * The page slider and the page number are both composed in here, so one place hands them the detour: the mark can be
 * made on the bar and cleared from beside the page number, and neither has to know about the other.
 */
@Suppress("LongParameterList") // the bars need most of what the reader has
@Composable
internal fun BoxScope.ReaderControls(
    s: ReaderState.Ready,
    navigation: BookNavigation,
    viewModel: ReaderViewModel,
    riffling: Riffling,
    overlay: Overlay,
    mark: ChromeMark,
    marks: List<Bookmark>,
    haze: HazeState,
    detour: DetourState,
    onBack: () -> Unit,
    jump: (Int) -> Unit
) {
    val slider: @Composable () -> Unit = { PageSlider(s, riffling, marks, viewModel, overlay.chrome) }
    CompositionLocalProvider(
        LocalGlassState provides haze,
        LocalReaderSounds provides riffling.sounds,
        LocalDetour provides detour,
        LocalDetourJump provides riffling.land
    ) {
        Controls(s, navigation, overlay, mark, ChromeParts(onBack, jump, slider, viewModel))
    }
}
