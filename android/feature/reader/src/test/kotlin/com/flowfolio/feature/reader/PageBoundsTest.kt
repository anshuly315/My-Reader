package com.flowfolio.feature.reader

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Selecting and zooming place text by fractions of the whole page, so its bounds may not be cut at the screen. */
@RunWith(AndroidJUnit4::class)
class PageBoundsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aPageScrolledPartlyOffKeepsItsWholeSize() {
        val bounds = PageBounds()
        compose.setContent {
            CompositionLocalProvider(LocalPageBounds provides bounds, LocalDensity provides Density(1f)) {
                Column(Modifier.size(100.dp, 200.dp).verticalScroll(ScrollState(60))) {
                    repeat(3) { Box(Modifier.reportBounds(it).size(100.dp, 150.dp)) }
                }
            }
        }
        compose.waitForIdle()
        assertEquals(Rect(0f, -60f, 100f, 90f), bounds.boundsOf(0))
        assertEquals("cut at the bottom", Rect(0f, 90f, 100f, 240f), bounds.boundsOf(1))
    }
}
