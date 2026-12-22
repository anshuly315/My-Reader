package com.flowfolio.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Our own watercolours for a page with nothing on it, or something to celebrate; each has a version for dark themes. */
enum class Scene(@param:DrawableRes internal val light: Int, @param:DrawableRes internal val dark: Int) {
    EMPTY_LIBRARY(R.drawable.art_scene_empty_library, R.drawable.art_scene_empty_library_dark),
    NO_RESULTS(R.drawable.art_scene_no_results, R.drawable.art_scene_no_results_dark),
    EMPTY_NOTEBOOK(R.drawable.art_scene_empty_notebook, R.drawable.art_scene_empty_notebook_dark),
    OFFLINE(R.drawable.art_scene_offline, R.drawable.art_scene_offline_dark),
    FINISHED(R.drawable.art_scene_finished, R.drawable.art_scene_finished_dark),
    STREAK(R.drawable.art_scene_streak, R.drawable.art_scene_streak_dark)
}

/** [scene] in the theme's light or dark version. The words beside it say what it means, so TalkBack skips it. */
@Composable
fun SceneArt(scene: Scene, modifier: Modifier = Modifier, width: Dp = 220.dp) = Image(
    painterResource(if (FlowFolio.palette.dark) scene.dark else scene.light),
    contentDescription = null,
    modifier = modifier.width(width).aspectRatio(SCENE_ASPECT)
)

private const val SCENE_ASPECT = 1.25f
