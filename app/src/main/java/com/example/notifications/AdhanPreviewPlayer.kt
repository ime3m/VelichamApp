package com.example.notifications

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.domain.model.AdhanSound
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdhanPreviewState(
    val activeSound: AdhanSound? = null,
    val isFullPreview: Boolean = false
)

/**
 * Plays offline Adhan sound previews (short or full) on the settings screen
 * without interfering with Quran playback or scheduled Adhan alarms.
 */
class AdhanPreviewPlayer(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private val _state = MutableStateFlow(AdhanPreviewState())
    val state: StateFlow<AdhanPreviewState> = _state.asStateFlow()

    fun togglePreview(sound: AdhanSound, full: Boolean) {
        val current = _state.value
        if (current.activeSound == sound && current.isFullPreview == full) {
            stop()
            return
        }
        play(sound, full)
    }

    fun play(sound: AdhanSound, full: Boolean) {
        stop()
        val resId = if (full) {
            AdhanSoundHelper.fullRawResId(sound)
        } else {
            AdhanSoundHelper.shortRawResId(sound)
        }

        val player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                val afd = context.resources.openRawResourceFd(resId)
                    ?: throw IllegalStateException("Audio resource unavailable")
                afd.use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                start()
            }
        }.getOrNull()

        if (player != null) {
            mediaPlayer = player
            _state.value = AdhanPreviewState(activeSound = sound, isFullPreview = full)
        } else {
            _state.value = AdhanPreviewState()
        }
    }

    fun stop() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        _state.value = AdhanPreviewState()
    }
}
