package com.example.data.quran

import android.content.Context

/**
 * Application-scoped runtime holder so Quran ExoPlayer playback and offline audio state
 * survive ViewModel clearing, tab navigation, screen lock, and background playback via
 * [QuranMediaSessionService].
 */
object QuranAudioRuntime {

    @Volatile
    private var repository: QuranRepository? = null

    @Volatile
    private var audioManager: QuranAudioManager? = null

    fun getRepository(context: Context): QuranRepository {
        return repository ?: synchronized(this) {
            repository ?: QuranRepository(context.applicationContext).also {
                repository = it
            }
        }
    }

    fun getAudioManager(context: Context): QuranAudioManager {
        return audioManager ?: synchronized(this) {
            audioManager ?: QuranAudioManager(
                context = context.applicationContext,
                quranRepository = getRepository(context)
            ).also {
                audioManager = it
            }
        }
    }
}
