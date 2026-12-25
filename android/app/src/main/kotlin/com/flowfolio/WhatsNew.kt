package com.flowfolio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.flowfolio.feature.library.Changelog
import com.flowfolio.feature.library.NewsDialog

/**
 * The "What's new" window shown once after an update (owner, 2026-11-07): this version's own notes, from the changelog
 * in the app (ADR-0052), so it says what changed even with no connection.
 */
@Composable
internal fun WhatsNewDialog(onOk: () -> Unit) {
    val context = LocalContext.current
    val notes = remember { Changelog.current(Changelog.read(context), BuildConfig.VERSION_NAME) }
    NewsDialog(
        stringResource(R.string.whats_new_title, BuildConfig.VERSION_NAME.removeSuffix("-dev")),
        notes,
        stringResource(R.string.whats_new_ok),
        onOk
    )
}
