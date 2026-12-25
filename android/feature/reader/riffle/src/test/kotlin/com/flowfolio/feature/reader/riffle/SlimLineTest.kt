package com.flowfolio.feature.reader.riffle

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.designsystem.FlowFolioTheme
import com.flowfolio.core.model.ThemePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The page slider as one slim line: what a tap, a hold and a drag on it do (ADR-0063). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w405dp-h880dp-480dpi")
class SlimLineTest {
    @get:Rule
    val compose = createComposeRule()

    private val book = SampleBook()
    private val start = book.unitOf(215)
    private val events = Recorder()
    private val state = RiffleScrubberState(book, start)

    private class Recorder : RiffleEvents {
        var released: Int? = null
        var wentTo: Int? = null
        var detour: Int? = null
        var flag: RiffleFlag? = null

        override fun onRelease(unit: Int) {
            released = unit
        }

        override fun onGoTo(unit: Int) {
            wentTo = unit
        }

        override fun onDetour(unit: Int?) {
            detour = unit
        }

        override fun onFlag(flag: RiffleFlag) {
            this.flag = flag
        }
    }

    private fun touchLine(touch: TouchInjectionScope.(StripGeometry) -> Unit) {
        compose.setContent {
            FlowFolioTheme(ThemePreference.LIGHT) { SlimDock(state, Modifier.fillMaxWidth(), events) }
        }
        compose.waitForIdle()
        val g = requireNotNull(state.geometry)
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).performTouchInput { touch(g) }
        compose.waitForIdle()
    }

    private fun StripGeometry.at(unit: Int) = Offset(state.mapping.xOf(unit, x0, x1), (top + bottom) / 2)

    @Test
    fun aTapGoesThereAndLeavesAReturnPoint() {
        val target = book.unitOf(600)
        touchLine { g ->
            down(g.at(target))
            up()
        }
        val went = requireNotNull(events.wentTo)
        assertTrue("landed near the tap: $went for $target", kotlin.math.abs(went - target) <= 3)
        assertEquals(start, events.detour)
        assertNull("a tap is not a drag", events.released)
    }

    @Test
    fun aDragMovesFromWhereTheReaderIsWhereverItStarts() {
        touchLine { g ->
            down(g.at(book.unitOf(600)))
            repeat(8) { moveBy(Offset(20f, 0f)) }
            up()
        }
        val landed = requireNotNull(events.released)
        assertTrue("onwards from $start, not from the finger: $landed", landed > start && landed < book.unitOf(600))
        assertNull(events.wentTo)
    }

    @Test
    fun holdingStillSetsAReturnPointAndGoesNowhere() {
        touchLine { g ->
            down(g.at(book.unitOf(600)))
            advanceEventTime(600)
            move()
            up()
        }
        assertEquals(start, events.detour)
        assertNull(events.wentTo)
        assertNull(events.released)
    }

    @Test
    fun aTapOnABookmarkOpensIt() {
        state.flags = listOf(RiffleFlag(1, 432, 0xFFB3364A.toInt()))
        touchLine { g ->
            down(Offset(g.at(book.unitOf(432)).x, g.top - 4 * g.density))
            up()
        }
        assertEquals(432, events.flag?.page)
        assertNull(events.wentTo)
    }
}
