package com.flowfolio.feature.tools

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.IBinder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Keeps an audiobook playing with the app in the background or the phone locked, as a foreground service of type
 * media playback, and shows it in the phone's own player (lock screen, notifications, headsets): back 15 seconds,
 * the chapter before, play or pause, the chapter after, on 30 seconds, and a bar to move along the chapter.
 * [ListenPlayer] does the playing; this stops when it puts the book away.
 */
// One function per part of a player (metadata, state, notification, each control).
@Suppress("TooManyFunctions")
@AndroidEntryPoint
class ListenService : Service() {
    @Inject lateinit var player: ListenPlayer

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var session: MediaSession
    private lateinit var notifications: NotificationManager
    private var inForeground = false
    private var art: Pair<String, Bitmap?>? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.listen_channel), NotificationManager.IMPORTANCE_LOW)
                .apply {
                    description = getString(R.string.listen_channel_detail)
                    setShowBadge(false)
                }
        )
        session = MediaSession(this, "PagewellListen").apply {
            setCallback(Controls())
            openApp()?.let { setSessionActivity(it) }
            isActive = true
        }
        scope.launch {
            // The place moves twice a second; the phone's player counts along by itself and hears only of changes.
            player.state
                .distinctUntilChangedBy {
                    it?.run { listOf(key, index, playing, waiting, failed, rate, duration, jumps) }
                }
                .collect { show(it) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val now = player.state.value
        if (now == null) {
            // Android wants a started foreground service in the foreground, however briefly.
            if (!inForeground) enterForeground(Notification.Builder(this, CHANNEL).setSmallIcon(SMALL_ICON).build())
            stop()
            return START_NOT_STICKY
        }
        if (!inForeground) enterForeground(notification(now, art?.second))
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> player.toggle()
            ACTION_NEXT -> player.next()
            ACTION_PREVIOUS -> player.previous()
            ACTION_BACK -> player.skip(-BACK_MS)
            ACTION_ON -> player.skip(ON_MS)
            ACTION_CLOSE -> player.close()
        }
        return START_NOT_STICKY
    }

    /** Fetches the cover once for a book, and shows the player again with it; the controls do not wait for it. */
    private fun fetchArt(now: Listening) {
        if (art?.first == now.key) return
        art = now.key to null
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = coverStore(cacheDir).bytes(now.book.book.coverUrl ?: error("no cover"))
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
            } ?: return@launch
            if (player.state.value?.key != now.key) return@launch
            art = now.key to bitmap
            show(player.state.value)
        }
    }

    private fun show(now: Listening?) {
        if (now == null) {
            stop()
            return
        }
        fetchArt(now)
        val bitmap = art?.second
        session.setMetadata(metadata(now, bitmap))
        session.setPlaybackState(state(now))
        val shown = notification(now, bitmap)
        if (inForeground) notifications.notify(ID, shown) else enterForeground(shown)
    }

    private fun enterForeground(notification: Notification) {
        startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        inForeground = true
    }

    private fun metadata(now: Listening, bitmap: Bitmap?): MediaMetadata = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, now.track.title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, now.book.book.title)
        .putString(MediaMetadata.METADATA_KEY_ALBUM, now.book.book.title)
        .putString(MediaMetadata.METADATA_KEY_AUTHOR, now.book.book.authors.joinToString(", "))
        .putLong(MediaMetadata.METADATA_KEY_DURATION, now.duration.toLong().takeIf { it > 0 } ?: -1L)
        .apply { bitmap?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) } }
        .build()

    private fun state(now: Listening): PlaybackState = PlaybackState.Builder()
        .setActions(
            PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_REWIND or PlaybackState.ACTION_FAST_FORWARD or
                PlaybackState.ACTION_STOP
        )
        // Since Android 13 the phone's player draws its buttons from here, and these two only when named.
        .addCustomAction(jump(ACTION_BACK, R.string.listen_back, R.drawable.ic_listen_back))
        .addCustomAction(jump(ACTION_ON, R.string.listen_on, R.drawable.ic_listen_on))
        .setState(
            when {
                now.failed -> PlaybackState.STATE_ERROR
                now.waiting -> PlaybackState.STATE_BUFFERING
                now.playing -> PlaybackState.STATE_PLAYING
                else -> PlaybackState.STATE_PAUSED
            },
            now.position.toLong(),
            if (now.playing && !now.waiting) now.rate else 0f
        )
        .build()

    // The compact view shows the middle three of the five controls: before, play or pause, after.
    @Suppress("MagicNumber")
    private fun notification(now: Listening, bitmap: Bitmap?): Notification = Notification.Builder(this, CHANNEL)
        .setSmallIcon(SMALL_ICON)
        .setContentTitle(now.track.title)
        .setContentText(now.book.book.title)
        .setLargeIcon(bitmap)
        .setContentIntent(openApp())
        .setDeleteIntent(command(ACTION_CLOSE))
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setOngoing(now.playing)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .addAction(action(R.drawable.ic_listen_back, R.string.listen_back, ACTION_BACK))
        .addAction(action(R.drawable.ic_listen_previous, R.string.listen_previous, ACTION_PREVIOUS))
        .addAction(
            if (now.playing) {
                action(R.drawable.ic_listen_pause, R.string.listen_pause, ACTION_PLAY_PAUSE)
            } else {
                action(R.drawable.ic_listen_play, R.string.listen_play, ACTION_PLAY_PAUSE)
            }
        )
        .addAction(action(R.drawable.ic_listen_next, R.string.listen_next, ACTION_NEXT))
        .addAction(action(R.drawable.ic_listen_on, R.string.listen_on, ACTION_ON))
        .setStyle(
            Notification.MediaStyle()
                .setMediaSession(session.sessionToken)
                .setShowActionsInCompactView(1, 2, 3)
        )
        .build()

    private fun jump(action: String, label: Int, icon: Int): PlaybackState.CustomAction =
        PlaybackState.CustomAction.Builder(action, getString(label), icon).build()

    private fun action(icon: Int, label: Int, command: String): Notification.Action =
        Notification.Action.Builder(Icon.createWithResource(this, icon), getString(label), command(command)).build()

    private fun command(action: String): PendingIntent = PendingIntent.getService(
        this,
        action.hashCode(),
        Intent(this, ListenService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** Back to the app as it was left. */
    private fun openApp(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun stop() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        inForeground = false
        stopSelf()
    }

    /** Swiping the app away from the recent apps puts the book away too, with its place kept. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (player.state.value?.playing != true) player.close()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        scope.cancel()
        session.release()
        art = null
        super.onDestroy()
    }

    /** The phone's player, a headset's buttons and Bluetooth controls arrive here. */
    private inner class Controls : MediaSession.Callback() {
        override fun onPlay() = player.resume()

        override fun onPause() = player.pause()

        override fun onSkipToNext() = player.next()

        override fun onSkipToPrevious() = player.previous()

        override fun onSeekTo(pos: Long) = player.seekTo(pos.toInt())

        override fun onRewind() = player.skip(-BACK_MS)

        override fun onFastForward() = player.skip(ON_MS)

        override fun onStop() = player.pause()

        override fun onCustomAction(action: String, extras: Bundle?) {
            when (action) {
                ACTION_BACK -> player.skip(-BACK_MS)
                ACTION_ON -> player.skip(ON_MS)
            }
        }
    }

    companion object {
        internal const val BACK_MS = 15_000
        internal const val ON_MS = 30_000
        private const val CHANNEL = "listen"
        private const val ID = 4301
        private val SMALL_ICON = R.drawable.ic_listen_stat
        private const val ACTION_PLAY_PAUSE = "com.flowfolio.listen.PLAY_PAUSE"
        private const val ACTION_NEXT = "com.flowfolio.listen.NEXT"
        private const val ACTION_PREVIOUS = "com.flowfolio.listen.PREVIOUS"
        private const val ACTION_BACK = "com.flowfolio.listen.BACK"
        private const val ACTION_ON = "com.flowfolio.listen.ON"
        private const val ACTION_CLOSE = "com.flowfolio.listen.CLOSE"

        /** Starts the service for a book that just began playing (the app is in front: allowed). */
        internal fun start(context: Context) {
            context.startForegroundService(Intent(context, ListenService::class.java))
        }
    }
}
