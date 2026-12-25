package com.flowfolio.feature.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat

/** What [SoundFocus] asks of the phone. */
internal interface PhoneSound {
    /** Asks for the phone's sound; false when Android refuses, as during a call. [changed] hears what becomes of it. */
    fun ask(changed: (Int) -> Unit, unplugged: () -> Unit): Boolean

    fun giveBack()
}

/**
 * Good manners with the phone's sound, for audiobooks and for reading aloud: other players pause for us, and we pause
 * ([onPause]) when a call or another player takes over, or when the headphones come out.
 *
 * What a call or a spoken direction interrupted goes on by itself afterwards ([onBack]). What the listener paused does
 * not, nor what another player took over for good, nor anything once the headphones are out: it would play aloud.
 */
class SoundFocus internal constructor(
    private val phone: PhoneSound,
    private val going: () -> Boolean,
    private val onPause: () -> Unit,
    private val onBack: () -> Unit
) {
    /** For sound of [contentType], one of [AudioAttributes]' own. [going] says whether it is playing right now. */
    constructor(
        context: Context,
        contentType: Int,
        going: () -> Boolean,
        onPause: () -> Unit,
        onBack: () -> Unit
    ) : this(AndroidSound(context, contentType), going, onPause, onBack)

    private var held = false

    /** Interrupted for a moment, and going on when the sound comes back. */
    var away = false
        private set

    /** Takes the phone's sound; false when Android refuses it, and nothing should start. */
    fun acquire(): Boolean {
        if (!held || away) {
            // During a call this is refused, and what was interrupted still goes on after it.
            if (!phone.ask(::changed, ::unplugged)) return false
            held = true
            away = false
        }
        return true
    }

    /** The listener paused: nothing goes on by itself any more. */
    fun stay() {
        away = false
    }

    /** Gives the sound back; safe to call when it is not held. */
    fun release() {
        if (held) phone.giveBack()
        held = false
        away = false
    }

    private fun changed(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                release()
                onPause()
            }

            // Android turns music down by itself while a direction or a short sound plays, but asks speech to wait.
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
                if (away || going()) {
                    away = true
                    onPause()
                }

            AudioManager.AUDIOFOCUS_GAIN -> if (away) {
                away = false
                onBack()
            }
        }
    }

    private fun unplugged() {
        away = false
        onPause()
    }
}

private class AndroidSound(private val context: Context, private val contentType: Int) : PhoneSound {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var changed: (Int) -> Unit = {}
    private var unplugged: () -> Unit = {}
    private var listening = false

    /** One request for good: asking with it again moves our place in Android's queue instead of taking a second. */
    private val request by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(contentType)
                    .build()
            )
            .setOnAudioFocusChangeListener { changed(it) }
            .build()
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) unplugged()
        }
    }

    override fun ask(changed: (Int) -> Unit, unplugged: () -> Unit): Boolean {
        this.changed = changed
        this.unplugged = unplugged
        if (audio?.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        if (!listening) {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            listening = true
        }
        return true
    }

    override fun giveBack() {
        audio?.abandonAudioFocusRequest(request)
        if (listening) {
            runCatching { context.unregisterReceiver(receiver) }
            listening = false
        }
    }
}
