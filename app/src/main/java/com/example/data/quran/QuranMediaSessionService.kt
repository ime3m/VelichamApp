package com.example.data.quran

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.example.MainActivity
import com.example.R
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.DailyReminderReceiver
import com.example.notifications.PrayerNotificationVisuals
import com.example.ui.navigation.VelichamRoutes
import com.google.common.collect.ImmutableList

/**
 * Native Media3 [MediaSessionService] for background & screen-locked Quran recitation,
 * Bluetooth/media button controls, and a minimal media notification displaying ONLY
 * Surah name, Reciter name, and Quran artwork/icon (updating only when Surah, Reciter, or
 * Play/Pause state changes — never on every Ayah transition).
 */
@OptIn(UnstableApi::class)
class QuranMediaSessionService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var audioManager: QuranAudioManager
    private var lastPostedSnapshot: QuranMediaNotificationSnapshot? = null
    private var cachedArtworkBitmap: Bitmap? = null

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val allowedCommands = Player.Commands.Builder()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_PREPARE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA,
                    Player.COMMAND_SET_REPEAT_MODE,
                    Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                    Player.COMMAND_ADJUST_DEVICE_VOLUME,
                    Player.COMMAND_SET_VOLUME
                )
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailablePlayerCommands(allowedCommands)
                .build()
        }
    }

    override fun onCreate() {
        super.onCreate()
        AdhanSoundHelper.ensureAllChannels(this)
        audioManager = QuranAudioRuntime.getAudioManager(this)
        cachedArtworkBitmap = loadAppArtworkBitmap()

        val player = audioManager.ensurePlayer()
        val openQuranIntent = PendingIntent.getActivity(
            this,
            QuranMediaNotificationPolicy.NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(DailyReminderReceiver.EXTRA_NAVIGATE_ROUTE, VelichamRoutes.QURAN)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, player)
            .setId("velicham_quran_session")
            .setSessionActivity(openQuranIntent)
            .setCallback(sessionCallback)
            .build()

        mediaSession = session
        setMediaNotificationProvider(MinimalQuranNotificationProvider())
        addSession(session)

        if (player.isPlaying || player.playWhenReady) {
            onUpdateNotification(session, true)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_QURAN_SERVICE) {
            cancelNotificationAndStopForeground()
            stopSelf()
            return START_NOT_STICKY
        }
        val res = super.onStartCommand(intent, flags, startId)
        val session = mediaSession
        if (session != null && (session.player.isPlaying || session.player.playWhenReady)) {
            onUpdateNotification(session, true)
        }
        return res
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onUpdateNotification(
        session: MediaSession,
        startInForegroundRequired: Boolean
    ) {
        val state = audioManager.playbackState.value
        val player = session.player

        if (state.activeGlobalAyah == null ||
            (player.playbackState == Player.STATE_IDLE && !player.playWhenReady && !state.isPlaying)
        ) {
            cancelNotificationAndStopForeground()
            return
        }

        val nextSnapshot = QuranMediaNotificationPolicy.buildSnapshot(
            surahName = state.activeSurahName,
            reciterName = state.reciterName,
            isPlaying = player.isPlaying || (player.playWhenReady && player.playbackState != Player.STATE_ENDED),
            isForeground = startInForegroundRequired
        )

        if (!QuranMediaNotificationPolicy.shouldRebuildNotification(lastPostedSnapshot, nextSnapshot)) {
            return
        }

        lastPostedSnapshot = nextSnapshot
        super.onUpdateNotification(session, startInForegroundRequired)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || (!player.playWhenReady && !player.isPlaying)) {
            cancelNotificationAndStopForeground()
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        cancelNotificationAndStopForeground()
        mediaSession?.let { session ->
            runCatching { removeSession(session) }
            runCatching { session.release() }
        }
        mediaSession = null
        cachedArtworkBitmap?.recycle()
        cachedArtworkBitmap = null
        super.onDestroy()
    }

    private fun cancelNotificationAndStopForeground() {
        lastPostedSnapshot = null
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        runCatching {
            NotificationManagerCompat.from(this).cancel(QuranMediaNotificationPolicy.NOTIFICATION_ID)
        }
    }

    private fun loadAppArtworkBitmap(): Bitmap? {
        return runCatching {
            val drawable = ContextCompat.getDrawable(this, R.mipmap.ic_launcher_round) ?: return null
            val sizePx = 192
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }

    private inner class MinimalQuranNotificationProvider : MediaNotification.Provider {
        override fun createNotification(
            mediaSession: MediaSession,
            mediaButtonPreferences: ImmutableList<CommandButton>,
            actionFactory: MediaNotification.ActionFactory,
            onNotificationChangedCallback: MediaNotification.Provider.Callback
        ): MediaNotification {
            AdhanSoundHelper.ensureAllChannels(this@QuranMediaSessionService)
            val state = audioManager.playbackState.value
            val isPlaying = mediaSession.player.isPlaying ||
                (mediaSession.player.playWhenReady && mediaSession.player.playbackState != Player.STATE_ENDED)

            val surahTitle = QuranMediaNotificationPolicy.sanitizeSurahTitle(state.activeSurahName)
            val reciterSubtitle = QuranMediaNotificationPolicy.sanitizeReciterSubtitle(state.reciterName)

            val prevAction = actionFactory.createMediaAction(
                mediaSession,
                IconCompat.createWithResource(this@QuranMediaSessionService, R.drawable.ic_media_prev),
                "Previous",
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
            )
            val playPauseAction = actionFactory.createMediaAction(
                mediaSession,
                IconCompat.createWithResource(
                    this@QuranMediaSessionService,
                    if (isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play
                ),
                if (isPlaying) "Pause" else "Play",
                Player.COMMAND_PLAY_PAUSE
            )
            val nextAction = actionFactory.createMediaAction(
                mediaSession,
                IconCompat.createWithResource(this@QuranMediaSessionService, R.drawable.ic_media_next),
                "Next",
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
            )

            val deleteIntent = actionFactory.createNotificationDismissalIntent(mediaSession)

            val builder = NotificationCompat.Builder(
                this@QuranMediaSessionService,
                AdhanSoundHelper.CHANNEL_QURAN_MEDIA
            )
                .setSmallIcon(PrayerNotificationVisuals.SMALL_ICON_RES_ID)
                .setLargeIcon(cachedArtworkBitmap)
                .setContentTitle(surahTitle)
                .setContentText(reciterSubtitle)
                .setSubText(null)
                .setShowWhen(false)
                .setUsesChronometer(false)
                .setProgress(0, 0, false)
                .setOngoing(isPlaying)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setContentIntent(mediaSession.sessionActivity)
                .setDeleteIntent(deleteIntent)
                .addAction(prevAction)
                .addAction(playPauseAction)
                .addAction(nextAction)
                .setStyle(
                    MediaStyleNotificationHelper.MediaStyle(mediaSession)
                        .setShowActionsInCompactView(0, 1, 2)
                )

            return MediaNotification(
                QuranMediaNotificationPolicy.NOTIFICATION_ID,
                builder.build()
            )
        }

        override fun handleCustomCommand(
            session: MediaSession,
            action: String,
            extras: Bundle
        ): Boolean = false
    }

    companion object {
        const val ACTION_STOP_QURAN_SERVICE = "com.example.data.quran.STOP_QURAN_SERVICE"

        fun startOrSync(context: Context) {
            runCatching {
                val intent = Intent(context, QuranMediaSessionService::class.java)
                context.startService(intent)
            }
        }

        fun stopIfRunning(context: Context) {
            runCatching {
                NotificationManagerCompat.from(context)
                    .cancel(QuranMediaNotificationPolicy.NOTIFICATION_ID)
            }
            runCatching {
                context.stopService(Intent(context, QuranMediaSessionService::class.java))
            }
        }
    }
}
