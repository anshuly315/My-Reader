package com.flowfolio.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.designsystem.FlowFolioTheme
import com.flowfolio.core.model.Availability
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** A cover's label is whole words or an icon, never words broken into pieces. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoverStatusTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(item: LibraryItem, width: Dp) = compose.setContent {
        FlowFolioTheme { Box(Modifier.width(width)) { CoverStatus(item) } }
    }

    @Test
    fun aWideCoverSaysIt() {
        show(LibraryItem(book("a", linked = true), Availability.MISSING), 140.dp)
        compose.onNodeWithText("File missing").assertIsDisplayed()
    }

    @Test
    fun aSmallCoverShowsAnIconThatSaysIt() {
        show(LibraryItem(book("a", linked = true), Availability.MISSING), 54.dp)
        compose.onNodeWithText("File missing").assertDoesNotExist()
        compose.onNodeWithContentDescription("File missing").assertIsDisplayed()
    }

    @Test
    fun aSmallLockedCoverShowsALock() {
        show(LibraryItem(book("a").copy(passwordProtected = true)), 54.dp)
        compose.onNodeWithContentDescription("Password").assertIsDisplayed()
    }
}
