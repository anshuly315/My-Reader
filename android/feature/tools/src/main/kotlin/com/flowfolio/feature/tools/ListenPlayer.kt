@file:Suppress("TooGenericExceptionCaught", "SwallowedException")

package com.flowfolio.feature.tools

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.flowfolio.core.catalog.AudioBook
import com.flowfolio.core.catalog.AudioTrack
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The audiobook that is loaded, and where in it the listener is. Times are in milliseconds. */
data class Listening(
    val book: AudioBook,
    val index: Int,
    val playing: Boolean = false,
    /** Sound is on its way: the chapter is opening, or the connection is catching up. */
    val waiting: Boolean = true,
    val failed: Boolean = false,
    val position: Int = 0,
    val duration: Int = 0,
    val rate: Float = 1f,
    /** When playing stops by itself, as the clock's milliseconds; null for no sleep timer. */
    val sleepAt: Long? = null,
    /** Counts the jumps, so the phone's own player hears of each. */
    val jumps: Int = 0
) {
    val track: AudioTrack get() = book.tracks[index]
    val key: String get() = book.book.key

    /** Without a sleep timer that ran out while the book was paused: it has nothing left to stop. */
    fun awakeAt(now: Long): Listening = if (sleepAt != null && sleepAt <= now) copy(sleepAt = null) else this
}

/**
 * Plays audiobooks, one at a time, with the phone's own player: chapters follow one another, the place is kept in
 * [ListenPlaces], and [ListenService] keeps it going with the screen off. Everything here runs on the main thread.
 */
// One function per control and per moment in a chapter's life: splitting the player would only scatter them.
@Suppress("TooManyFunctions")
@Singleton
class ListenPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val places: ListenPlaces
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<Listening?>(null)
    val state: StateFlow<Listening?> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var ready = false

    /** Whether the chapter being opened should play once it can: a pause meanwhile says no. */
    private var wanted = false

    /** Keeps the phone awake while a chapter opens; once it plays, [MediaPlayer.setWakeMode] does. */
    private val awake = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Pagewell:listen")
        .apply { setReferenceCounted(false) }
    private var ticking: Job? = null
    private var sinceSaved = 0
    private val focus = ListenFocus(context) { pause() }

    /** Loads [book] at chapter [index], [position] milliseconds in, and plays. */
    fun play(book: AudioBook, index: Int = 0, position: Int = 0) {
        if (book.tracks.isEmpty()) return
        val now = _state.value
        val at = index.coerceIn(0, book.tracks.lastIndex)
        val here = now != null && now.key == book.book.key && now.index == at
        if (here && ready) {
            resume()
            return
        }
        keep()
        _state.value = Listening(book, at, position = position, rate = places.rate, sleepAt = now?.sleepAt)
        open(position, thenPlay = true)
        ListenService.start(context)
    }

    private fun open(position: Int, thenPlay: Boolean) {
        val now = _state.value ?: return
        release()
        wanted = thenPlay
        if (thenPlay) awake.acquire(OPENING_MS)
        _state.update { it?.copy(waiting = true, failed = false, playing = false, position = position, duration = 0) }
        val made = MediaPlayer()
        player = made
        try {
            made.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            made.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            made.setOnPreparedListener {
                if (player !== made) return@setOnPreparedListener
                ready = true
                if (position > 0) made.seekTo(position.toLong(), MediaPlayer.SEEK_CLOSEST)
                _state.update { it?.copy(waiting = false, duration = made.duration.coerceAtLeast(0)) }
                if (wanted) resume()
            }
            made.setOnCompletionListener { if (player === made && ready) if (cutShort()) failed() else ended() }
            made.setOnInfoListener { _, what, _ ->
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> _state.update { it?.copy(waiting = true) }
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> _state.update { it?.copy(waiting = false) }
                }
                false
            }
            made.setOnErrorListener { _, _, _ ->
                if (player === made) failed()
                true
            }
            made.setDataSource(now.track.url)
            made.prepareAsync()
        } catch (e: Exception) {
            failed()
        }
    }

    private fun failed() {
        release()
        focus.release()
        if (awake.isHeld) awake.release()
        _state.update { it?.copy(playing = false, waiting = false, failed = true) }
    }

    /** The sound stopped well before the chapter's end: the connection was lost, which is not the end of it. */
    private fun cutShort(): Boolean {
        val now = _state.value ?: return false
        return now.position < now.track.seconds * MOST_OF_A_SECOND - CUT_SLACK
    }

    /** A chapter ended: on to the next, or back to the start of the book and still. */
    private fun ended() {
        val now = _state.value ?: return
        if (now.index < now.book.tracks.lastIndex) {
            _state.update { it?.copy(index = now.index + 1, jumps = now.jumps + 1) }
            open(0, thenPlay = true)
        } else {
            _state.update { it?.copy(index = 0, jumps = now.jumps + 1) }
            open(0, thenPlay = false)
            focus.release()
            keep()
        }
    }

    fun toggle() {
        if (_state.value?.playing == true || (!ready && wanted)) pause() else resume()
    }

    fun resume() {
        val now = _state.value ?: return
        val p = player
        if (p == null || now.failed) {
            open(now.position, thenPlay = true)
        } else {
            wanted = true
            if (ready && focus.acquire()) start(p, now)
        }
    }

    private fun start(p: MediaPlayer, now: Listening) = try {
        p.start()
        // Setting a speed starts a still player, so it is set only once it plays.
        p.playbackParams = p.playbackParams.setSpeed(now.rate)
        _state.update {
            it?.awakeAt(now())?.copy(playing = true, position = p.currentPosition, jumps = now.jumps + 1)
        }
        if (awake.isHeld) awake.release()
        tick()
    } catch (e: Exception) {
        failed()
    }

    fun pause() {
        wanted = false
        if (awake.isHeld) awake.release()
        val p = player ?: return
        if (ready && p.isPlaying) p.pause()
        ticking?.cancel()
        _state.update { it?.copy(playing = false, position = place(), jumps = it.jumps + 1) }
        keep()
    }

    /** To [position] milliseconds into the chapter. */
    fun seekTo(position: Int) {
        val now = _state.value ?: return
        val p = player
        if (p == null || !ready) {
            _state.update { it?.copy(position = position.coerceAtLeast(0)) }
            return
        }
        val to = position.coerceIn(0, (now.duration - END_GAP).coerceAtLeast(0))
        p.seekTo(to.toLong(), MediaPlayer.SEEK_CLOSEST)
        _state.update { it?.copy(position = to, jumps = now.jumps + 1) }
    }

    /** Back or forward by [by] milliseconds, within the chapter. */
    fun skip(by: Int) = seekTo(place() + by)

    fun next() {
        chapter((_state.value?.index ?: return) + 1)
    }

    /** The chapter before; a few seconds in, the start of this one instead. */
    fun previous() {
        val now = _state.value ?: return
        if (place() > RESTART_AFTER || now.index == 0) seekTo(0) else chapter(now.index - 1)
    }

    fun chapter(index: Int) {
        val now = _state.value ?: return
        if (index !in now.book.tracks.indices) return
        val go = now.playing || now.waiting
        _state.update { it?.copy(index = index, jumps = now.jumps + 1) }
        open(0, thenPlay = true)
        if (!go) ListenService.start(context)
    }

    /** The next of the speeds, and round again. */
    fun cycleSpeed() {
        val now = _state.value ?: return
        val rate = RATES[(RATES.indexOfFirst { it >= now.rate - NEAR }.coerceAtLeast(0) + 1) % RATES.size]
        places.rate = rate
        _state.update { it?.copy(rate = rate, jumps = now.jumps + 1) }
        val p = player ?: return
        if (ready && p.isPlaying) runCatching { p.playbackParams = p.playbackParams.setSpeed(rate) }
    }

    /** Stops by itself in [minutes]; null or 0 takes the timer off. */
    fun sleepIn(minutes: Int?) =
        _state.update { it?.copy(sleepAt = minutes?.takeIf { m -> m > 0 }?.let { m -> now() + m * MINUTE_MS }) }

    /** Puts the book away: the place is kept, the notification goes. */
    fun close() {
        keep()
        release()
        focus.release()
        _state.value = null
    }

    private fun place(): Int {
        val p = player
        return if (p != null &&
            ready
        ) {
            runCatching { p.currentPosition }.getOrDefault(0)
        } else {
            _state.value?.position ?: 0
        }
    }

    private fun tick() {
        ticking?.cancel()
        ticking = scope.launch {
            while (_state.value?.playing == true) {
                delay(TICK_MS)
                if ((_state.value?.sleepAt ?: Long.MAX_VALUE) <= now()) {
                    _state.update { it?.copy(sleepAt = null) }
                    pause()
                } else {
                    _state.update { it?.copy(position = place()) }
                    if (++sinceSaved >= SAVE_EVERY) keep()
                }
            }
        }
    }

    private fun keep() {
        sinceSaved = 0
        val now = _state.value ?: return
        places.keep(now.book, now.index, place())
    }

    private fun release() {
        ticking?.cancel()
        ready = false
        wanted = false
        player?.let { p -> runCatching { p.reset() }.also { runCatching { p.release() } } }
        player = null
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        val RATES = listOf(1f, 1.25f, 1.5f, 1.75f, 2f, 0.75f)
        private const val NEAR = 0.01f
        private const val TICK_MS = 500L
        private const val SAVE_EVERY = 10
        private const val MINUTE_MS = 60_000L
        private const val RESTART_AFTER = 4_000
        private const val END_GAP = 1_000
        private const val OPENING_MS = 60_000L

        /** Nine tenths of a second in milliseconds: the lengths the catalog gives are not exact. */
        private const val MOST_OF_A_SECOND = 900
        private const val CUT_SLACK = 5_000
    }
}

/**
 * Good manners with the phone's sound: other players pause for the book, and the book pauses when a call or another
 * player takes over, or when the headphones come out.
 */
private class ListenFocus(private val context: Context, private val onLost: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var request: AudioFocusRequest? = null
    private var listening = false

    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onLost()
        }
    }

    fun acquire(): Boolean = request != null || take()

    private fun take(): Boolean {
        val wanted = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    release()
                    onLost()
                }
            }
            .build()
        if (audio?.requestAudioFocus(wanted) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        request = wanted
        if (!listening) {
            ContextCompat.registerReceiver(
                context,
                unplugged,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            listening = true
        }
        return true
    }

    fun release() {
        request?.let { audio?.abandonAudioFocusRequest(it) }
        request = null
        if (listening) {
            runCatching { context.unregisterReceiver(unplugged) }
            listening = false
        }
    }
}
