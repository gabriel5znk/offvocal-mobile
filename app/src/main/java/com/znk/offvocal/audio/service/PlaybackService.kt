package com.znk.offvocal.audio.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.znk.offvocal.MainActivity
import com.znk.offvocal.OffVocalApp
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.i18n.LocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PlaybackService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private lateinit var focusRequest: AudioFocusRequest
    private var hasAudioFocus = false
    private var isForeground = false

    private var lastNotifiedTrackId: Long? = null
    private var lastNotifiedPlaying: Boolean? = null
    private var currentLanguage: AppLanguage = AppLanguage.SYSTEM

    private fun localizedContext(): Context = LocaleHelper.applyLanguage(this, currentLanguage)

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                (application as OffVocalApp).playbackController.pause()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()

        // Single reusable AudioFocusRequest so repeated state updates never steal focus from ourselves.
        focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        hasAudioFocus = false
                        (application as OffVocalApp).playbackController.pause()
                    }
                }
            }
            .build()

        mediaSession = MediaSessionCompat(this, "OffVocalSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    if (ensureAudioFocus()) {
                        (application as OffVocalApp).playbackController.togglePlayPause()
                    }
                }

                override fun onPause() {
                    (application as OffVocalApp).playbackController.pause()
                }

                override fun onSkipToNext() {
                    (application as OffVocalApp).playbackController.skipNext()
                }

                override fun onSkipToPrevious() {
                    (application as OffVocalApp).playbackController.skipPrevious()
                }

                override fun onSeekTo(pos: Long) {
                    (application as OffVocalApp).playbackController.seekTo(pos)
                }

                override fun onStop() {
                    (application as OffVocalApp).playbackController.pause()
                    abandonAudioFocus()
                    stopForegroundCompat()
                    stopSelf()
                }
            })
            isActive = true
        }

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val app = application as OffVocalApp
        val controller = app.playbackController
        serviceScope.launch {
            app.preferencesRepository.preferences
                .map { it.language }
                .distinctUntilChanged()
                .collectLatest { lang ->
                    currentLanguage = lang
                    createNotificationChannel()
                    if (isForeground) {
                        val state = controller.state.value
                        val ctx = localizedContext()
                        val title = state.currentTrack?.title ?: ctx.getString(R.string.app_name)
                        val artist = state.currentTrack?.artist ?: ctx.getString(R.string.service_no_active_track)
                        val nm = getSystemService(NotificationManager::class.java)
                        nm.notify(NOTIFICATION_ID, buildNotification(title, artist, state.isPlaying))
                    }
                }
        }
        serviceScope.launch {
            controller.state.collectLatest { state ->
                val trackId = state.currentTrack?.id
                val trackChanged = trackId != lastNotifiedTrackId
                val playingChanged = state.isPlaying != lastNotifiedPlaying

                if (!trackChanged && !playingChanged) return@collectLatest

                lastNotifiedTrackId = trackId
                lastNotifiedPlaying = state.isPlaying

                val ctx = localizedContext()
                val title = state.currentTrack?.title ?: ctx.getString(R.string.app_name)
                val artist = state.currentTrack?.artist ?: ctx.getString(R.string.service_no_active_track)

                updateMediaSession(
                    title = title,
                    artist = artist,
                    durationMs = state.durationMs,
                    positionMs = state.positionMs,
                    isPlaying = state.isPlaying
                )

                val notification = buildNotification(title, artist, state.isPlaying)
                if (state.isPlaying) {
                    ensureAudioFocus()
                    startForegroundCompat(notification)
                } else if (isForeground) {
                    val nm = getSystemService(NotificationManager::class.java)
                    nm.notify(NOTIFICATION_ID, notification)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = (application as OffVocalApp).playbackController
        val state = controller.state.value
        if (!isForeground) {
            val ctx = localizedContext()
            val notification = buildNotification(
                title = state.currentTrack?.title ?: ctx.getString(R.string.app_name),
                artist = state.currentTrack?.artist ?: ctx.getString(R.string.service_ready_to_play),
                isPlaying = state.isPlaying
            )
            startForegroundCompat(notification)
        }
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> controller.togglePlayPause()
            ACTION_NEXT -> controller.skipNext()
            ACTION_PREV -> controller.skipPrevious()
            ACTION_STOP -> {
                controller.pause()
                abandonAudioFocus()
                stopForegroundCompat()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { unregisterReceiver(noisyReceiver) }
        abandonAudioFocus()
        mediaSession.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureAudioFocus(): Boolean {
        if (hasAudioFocus) return true
        val granted = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        hasAudioFocus = granted
        return granted
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        audioManager.abandonAudioFocusRequest(focusRequest)
        hasAudioFocus = false
    }

    private fun updateMediaSession(
        title: String,
        artist: String,
        durationMs: Long,
        positionMs: Long,
        isPlaying: Boolean
    ) {
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
                .build()
        )
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(
                    if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                    positionMs,
                    if (isPlaying) 1f else 0f
                )
                .build()
        )
    }

    private fun buildNotification(title: String, artist: String, isPlaying: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val prevIntent = serviceActionIntent(ACTION_PREV, 1)
        val playPauseIntent = serviceActionIntent(ACTION_PLAY_PAUSE, 2)
        val nextIntent = serviceActionIntent(ACTION_NEXT, 3)

        val ctx = localizedContext()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(artist)
            .setContentIntent(openIntent)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, ctx.getString(R.string.action_previous), prevIntent)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) ctx.getString(R.string.action_pause) else ctx.getString(R.string.action_play),
                playPauseIntent
            )
            .addAction(android.R.drawable.ic_media_next, ctx.getString(R.string.action_next), nextIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForeground = true
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        isForeground = false
    }

    private fun createNotificationChannel() {
        val ctx = localizedContext()
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            ctx.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = ctx.getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "offvocal_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_PLAY_PAUSE = "com.znk.offvocal.action.PLAY_PAUSE"
        const val ACTION_NEXT = "com.znk.offvocal.action.NEXT"
        const val ACTION_PREV = "com.znk.offvocal.action.PREV"
        const val ACTION_STOP = "com.znk.offvocal.action.STOP"

        fun ensureStarted(context: Context) {
            val intent = Intent(context, PlaybackService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
