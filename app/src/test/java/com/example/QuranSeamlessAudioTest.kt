package com.example

import android.app.Application
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import com.example.data.quran.QuranAudioManager
import com.example.data.quran.QuranPlaylistPlanner
import com.example.data.quran.QuranRepository
import com.example.data.quran.db.AyahArabicEntity
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranRepeatMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuranSeamlessAudioTest {

    private lateinit var app: Application
    private lateinit var audioManager: QuranAudioManager

    private val fatihaAyahs = (1..7).map { num ->
        AyahArabicEntity(
            globalNumber = num,
            surahNumber = 1,
            ayahNumberInSurah = num,
            juz = 1,
            page = 1,
            arabicText = "Ayah $num"
        )
    }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val repo = QuranRepository(app)
        audioManager = QuranAudioManager(app, repo)
    }

    @After
    fun tearDown() {
        audioManager.deleteAllAudio()
        audioManager.releasePlayer()
    }

    @Test
    fun `playlist planner normalizes ranges and avoids unnecessary reloads between consecutive ayahs`() {
        val reciter = QuranCatalog.reciters.first()
        val spec1 = QuranPlaylistPlanner.buildPlaylistSpec(
            surahAyahs = fatihaAyahs,
            reciterId = reciter.id,
            repeatMode = QuranRepeatMode.CONTINUOUS_SURAH
        )
        val specRepeatOne = QuranPlaylistPlanner.buildPlaylistSpec(
            surahAyahs = fatihaAyahs,
            reciterId = reciter.id,
            repeatMode = QuranRepeatMode.REPEAT_AYAH
        )
        assertFalse(
            "Switching between Continuous Surah and Repeat Ayah should not reload playlist",
            QuranPlaylistPlanner.requiresPlaylistReload(spec1, specRepeatOne)
        )

        val reversedRangeSpec = QuranPlaylistPlanner.buildPlaylistSpec(
            surahAyahs = fatihaAyahs,
            reciterId = reciter.id,
            repeatMode = QuranRepeatMode.REPEAT_RANGE,
            rangeStartAyah = 6,
            rangeEndAyah = 3
        )
        assertEquals(3..6, reversedRangeSpec.normalizedRange)
        assertEquals(listOf(3, 4, 5, 6), reversedRangeSpec.ayahs.map { it.ayahNumberInSurah })
        assertTrue(
            "Entering Repeat Range should reload sliced queue",
            QuranPlaylistPlanner.requiresPlaylistReload(spec1, reversedRangeSpec)
        )

        val reciterChangeSpec = QuranPlaylistPlanner.buildPlaylistSpec(
            surahAyahs = fatihaAyahs,
            reciterId = QuranCatalog.reciters[1].id,
            repeatMode = QuranRepeatMode.CONTINUOUS_SURAH
        )
        assertTrue(
            "Changing reciter must reload playlist URLs",
            QuranPlaylistPlanner.requiresPlaylistReload(spec1, reciterChangeSpec)
        )
    }

    @Test
    fun `single persistent ExoPlayer handles consecutive ayahs without recreation or silence clipping`() {
        val reciter = QuranCatalog.reciters.first()

        // Cache Ayah 2 locally so mixed offline + streaming playlist is verified
        val cachedAyah2 = audioManager.localAyahFile(reciter.id, 1, 2)
        cachedAyah2.parentFile?.mkdirs()
        cachedAyah2.writeBytes(ByteArray(1024) { 0x55 })

        audioManager.playAyah(
            surahAyahs = fatihaAyahs,
            surahEnglishName = "Al-Faatiha",
            targetAyah = fatihaAyahs[0],
            reciter = reciter
        )

        val firstPlayer = audioManager.playerInstanceForTesting()
        assertNotNull("Persistent ExoPlayer must be initialized", firstPlayer)
        assertEquals(7, firstPlayer!!.mediaItemCount)
        assertFalse("Tajweed pauses must NEVER be clipped by skipSilence", firstPlayer.skipSilenceEnabled)
        assertFalse("Continuous gapless playback must not pause between Ayahs", firstPlayer.pauseAtEndOfMediaItems)
        assertEquals(Player.REPEAT_MODE_OFF, firstPlayer.repeatMode)
        assertEquals(1, audioManager.playbackState.value.activeGlobalAyah)
        assertFalse(audioManager.playbackState.value.isPlayingOfflineFile)

        // Advance to Ayah 2 (offline cached file) -> same ExoPlayer instance reused via seek
        audioManager.playNextAyah()
        val playerAfterNext = audioManager.playerInstanceForTesting()
        assertSame("ExoPlayer must NOT be recreated across consecutive Ayahs", firstPlayer, playerAfterNext)
        assertEquals(2, audioManager.playbackState.value.activeGlobalAyah)
        assertTrue(audioManager.playbackState.value.isPlayingOfflineFile)

        // Toggle Repeat Ayah -> updates ExoPlayer repeat mode without recreating or reloading
        audioManager.setRepeatMode(QuranRepeatMode.REPEAT_AYAH)
        assertSame(firstPlayer, audioManager.playerInstanceForTesting())
        assertEquals(Player.REPEAT_MODE_ONE, firstPlayer.repeatMode)
        assertEquals(7, firstPlayer.mediaItemCount)
        assertEquals(QuranRepeatMode.REPEAT_AYAH, audioManager.playbackState.value.repeatMode)

        // Switch to Repeat Range (3..5) -> sliced playlist with REPEAT_MODE_ALL on same ExoPlayer
        audioManager.setRepeatMode(QuranRepeatMode.REPEAT_RANGE, rangeStartAyah = 3, rangeEndAyah = 5)
        assertSame(firstPlayer, audioManager.playerInstanceForTesting())
        assertEquals(Player.REPEAT_MODE_ALL, firstPlayer.repeatMode)
        assertEquals(3, firstPlayer.mediaItemCount)
        assertEquals(listOf("3", "4", "5"), (0 until firstPlayer.mediaItemCount).map {
            firstPlayer.getMediaItemAt(it).mediaId
        })
        assertEquals(3, audioManager.playbackState.value.activeAyahInSurah)

        // Switch reciter while active -> preserves same ExoPlayer and updates reciter metadata
        val secondReciter = QuranCatalog.reciters[2]
        audioManager.switchReciterIfActive(secondReciter)
        assertSame(firstPlayer, audioManager.playerInstanceForTesting())
        assertEquals(secondReciter.id, audioManager.playbackState.value.reciterId)
        assertTrue(
            firstPlayer.getMediaItemAt(0).localConfiguration?.uri.toString().contains(secondReciter.id)
        )
    }

    @Test
    fun `stopPlayback clears active ayah while preserving persistent player readiness`() {
        val reciter = QuranCatalog.reciters.first()
        audioManager.playAyah(fatihaAyahs, "Al-Faatiha", fatihaAyahs[2], reciter)
        val player = audioManager.playerInstanceForTesting()
        assertNotNull(player)
        assertEquals(3, audioManager.playbackState.value.activeGlobalAyah)

        audioManager.stopPlayback()
        assertEquals(null, audioManager.playbackState.value.activeGlobalAyah)
        assertFalse(audioManager.playbackState.value.isPlaying)

        // Starting again works seamlessly on the same persistent ExoPlayer instance
        audioManager.playAyah(fatihaAyahs, "Al-Faatiha", fatihaAyahs[4], reciter)
        assertSame(player, audioManager.playerInstanceForTesting())
        assertEquals(5, audioManager.playbackState.value.activeGlobalAyah)
    }
}
