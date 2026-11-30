package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.quran.QuranAudioManager
import com.example.data.quran.QuranMediaNotificationPolicy
import com.example.data.quran.QuranRepository
import com.example.data.quran.db.AyahArabicEntity
import com.example.domain.model.QuranCatalog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuranMediaNotificationTest {

    private lateinit var app: Application
    private lateinit var audioManager: QuranAudioManager

    private val fatihaAyahs = (1..7).map { num ->
        AyahArabicEntity(
            globalNumber = num,
            surahNumber = 1,
            ayahNumberInSurah = num,
            juz = 1,
            page = 1,
            arabicText = "Arabic text $num"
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
        audioManager.releasePlayer()
    }

    @Test
    fun `media notification policy suppresses rebuilds across ayahs in same surah and reciter`() {
        assertEquals("Quran Recitation", QuranMediaNotificationPolicy.sanitizeSurahTitle("   "))
        assertEquals("VELICHAM Reciter", QuranMediaNotificationPolicy.sanitizeReciterSubtitle(""))

        val ayah1Snapshot = QuranMediaNotificationPolicy.buildSnapshot(
            surahName = "Al-Faatiha",
            reciterName = "Mishary Rashid Alafasy",
            isPlaying = true,
            isForeground = true
        )
        assertTrue(QuranMediaNotificationPolicy.shouldRebuildNotification(null, ayah1Snapshot))

        // Transitioning to Ayah 2 in the same Surah & reciter produces identical snapshot -> no rebuild
        val ayah2Snapshot = QuranMediaNotificationPolicy.buildSnapshot(
            surahName = "Al-Faatiha",
            reciterName = "Mishary Rashid Alafasy",
            isPlaying = true,
            isForeground = true
        )
        assertFalse(
            "Consecutive Ayah transition must NOT rebuild media notification",
            QuranMediaNotificationPolicy.shouldRebuildNotification(ayah1Snapshot, ayah2Snapshot)
        )

        // Pausing, changing Surah, or changing Reciter MUST trigger an update
        assertTrue(
            QuranMediaNotificationPolicy.shouldRebuildNotification(
                ayah1Snapshot,
                ayah2Snapshot.copy(isPlaying = false)
            )
        )
        assertTrue(
            QuranMediaNotificationPolicy.shouldRebuildNotification(
                ayah1Snapshot,
                ayah2Snapshot.copy(surahName = "Al-Baqara")
            )
        )
        assertTrue(
            QuranMediaNotificationPolicy.shouldRebuildNotification(
                ayah1Snapshot,
                ayah2Snapshot.copy(reciterName = "Abdul Basit")
            )
        )
    }

    @Test
    fun `media items expose strictly Surah name and Reciter name with no Ayah text or numbers`() {
        val reciter = QuranCatalog.reciters.first()
        audioManager.playAyah(
            surahAyahs = fatihaAyahs,
            surahEnglishName = "Al-Faatiha",
            targetAyah = fatihaAyahs.first(),
            reciter = reciter
        )

        val player = audioManager.playerInstanceForTesting()
        assertNotNull(player)
        assertEquals(7, player!!.mediaItemCount)

        for (i in 0 until player.mediaItemCount) {
            val metadata = player.getMediaItemAt(i).mediaMetadata
            assertEquals("Al-Faatiha", metadata.title?.toString())
            assertEquals(reciter.name, metadata.artist?.toString())
            assertEquals(null, metadata.subtitle)
            assertEquals(null, metadata.durationMs)
            assertFalse(metadata.title.toString().contains("Ayah"))
            assertFalse(metadata.title.toString().contains("Arabic text"))
        }

        // Seamless playback flags remain intact
        assertFalse(player.pauseAtEndOfMediaItems)
        assertFalse(player.skipSilenceEnabled)
    }
}
