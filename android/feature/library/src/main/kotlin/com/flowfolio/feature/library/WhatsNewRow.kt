package com.flowfolio.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flowfolio.core.designsystem.FlowFolioSheet

/**
 * What this [version] brought and the ones before it, a tap away: under the build in Updates, where a reader who has
 * just closed the window after an update looks for it, and in Help & about.
 */
@Composable
internal fun WhatsNewRow(version: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    ActionRow(R.string.settings_update_whats_new, R.string.settings_whats_new_detail) { open = true }
    if (!open) return
    val context = LocalContext.current
    val all = remember { Changelog.read(context) }
    FlowFolioSheet(onDismissRequest = { open = false }, title = stringResource(R.string.settings_update_whats_new)) {
        Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            ChangelogView(all, Changelog.current(all, version))
        }
    }
}
