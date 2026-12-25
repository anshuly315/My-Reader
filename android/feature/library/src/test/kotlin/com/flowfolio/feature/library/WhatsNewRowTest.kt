package com.flowfolio.feature.library

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.data.UpdateState
import com.flowfolio.core.designsystem.FlowFolioTheme
import com.flowfolio.core.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WhatsNewRowTest {
    @get:Rule
    val compose = createComposeRule()

    private val whatsNew = ApplicationProvider.getApplicationContext<android.content.Context>()
        .getString(R.string.settings_update_whats_new)

    @Test
    fun updatesOffersThisVersionsNewsWithNothingToInstall() {
        compose.setContent {
            FlowFolioTheme { UpdatesGroup(UserSettings(), "1.0", UpdateState.UpToDate, SettingsActions()) }
        }

        compose.onNodeWithText(whatsNew).performClick()
        compose.waitForIdle()

        assertEquals(
            "the row and the sheet's title",
            2,
            compose.onAllNodesWithText(whatsNew).fetchSemanticsNodes().size
        )
    }
}
