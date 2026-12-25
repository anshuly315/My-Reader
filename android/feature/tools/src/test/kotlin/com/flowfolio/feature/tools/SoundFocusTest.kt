package com.flowfolio.feature.tools

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundFocusTest {
    private var playing = false
    private var free = true
    private var given = 0
    private lateinit var change: (Int) -> Unit
    private lateinit var unplug: () -> Unit

    private val phone = object : PhoneSound {
        override fun ask(changed: (Int) -> Unit, unplugged: () -> Unit): Boolean {
            change = changed
            unplug = unplugged
            return free
        }

        override fun giveBack() {
            given++
        }
    }

    private val focus: SoundFocus = SoundFocus(phone, { playing }, { playing = false }, { play() })

    private fun play() {
        if (focus.acquire()) playing = true
    }

    private fun pause() {
        focus.stay()
        playing = false
    }

    private fun callStarts() {
        free = false
        change(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
    }

    private fun callEnds() {
        free = true
        change(AudioManager.AUDIOFOCUS_GAIN)
    }

    @Test
    fun aCallPausesAndThePlayingGoesOnAfterIt() {
        play()
        callStarts()
        assertFalse(playing)
        assertEquals("the place in the queue is kept", 0, given)
        callEnds()
        assertTrue(playing)
    }

    @Test
    fun aSpokenDirectionIsWaitedForAndNotTalkedOver() {
        play()
        change(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertFalse(playing)
        change(AudioManager.AUDIOFOCUS_GAIN)
        assertTrue(playing)
    }

    @Test
    fun whatWasPausedBeforeTheCallStaysPaused() {
        play()
        pause()
        callStarts()
        callEnds()
        assertFalse(playing)
    }

    @Test
    fun aPauseDuringTheCallHolds() {
        play()
        callStarts()
        pause()
        callEnds()
        assertFalse(playing)
    }

    @Test
    fun playDuringTheCallWaitsForItsEnd() {
        play()
        callStarts()
        play()
        assertFalse("not over the call", playing)
        callEnds()
        assertTrue(playing)
    }

    @Test
    fun aSecondInterruptionInTheFirstIsOneInterruption() {
        play()
        callStarts()
        callStarts()
        callEnds()
        assertTrue(playing)
    }

    @Test
    fun headphonesOutDuringTheCallMeansSilenceAfterIt() {
        play()
        callStarts()
        unplug()
        callEnds()
        assertFalse(playing)
    }

    @Test
    fun anotherPlayerTakesOverForGood() {
        play()
        change(AudioManager.AUDIOFOCUS_LOSS)
        assertFalse(playing)
        assertEquals(1, given)
        change(AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(playing)
    }
}
