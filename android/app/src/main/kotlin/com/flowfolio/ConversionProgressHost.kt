package com.flowfolio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Gives every cover under [content] its book's conversion progress, for the bar along its foot (TM1). */
@Composable
internal fun ConversionProgressHost(appViewModel: AppViewModel, content: @Composable () -> Unit) {
    val converting by appViewModel.conversionProgress.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(
        com.flowfolio.core.designsystem.LocalConversionProgress provides converting,
        content = content
    )
}
