package com.example

import android.app.Application
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PreferencesRepository
import com.example.data.worship.TasbihOverview
import com.example.data.worship.WorshipToolsDatabase
import com.example.data.worship.WorshipToolsRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.TasbihSoundCue
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserPreferences
import com.example.localization.ProvideAppLanguage
import com.example.ui.WorshipToolsUiState
import com.example.ui.screens.tools.AcousticToneId
import com.example.ui.screens.tools.TasbihAudioPerformer
import com.example.ui.screens.tools.TasbihScreen
import com.example.ui.screens.tools.TasbihSoundSynthesizer
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class TasbihAudioAndMilestoneTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var db: WorshipToolsDatabase
    private lateinit var worshipRepo: WorshipToolsRepository
    private val testDate: LocalDate = LocalDate.of(2026, 12, 5)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        prefsRepo = PreferencesRepository(app)
        runBlocking { prefsRepo.clearAllForTesting() }
        db = Room.inMemoryDatabaseBuilder(app, WorshipToolsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        worshipRepo = WorshipToolsRepository(db.worshipDao())
        runBlocking { worshipRepo.ensureInitialized() }
    }

    @After
    fun tearDown() {
        runBlocking { prefsRepo.clearAllForTesting() }
        db.close()
    }

    @Test
    fun `DataStore persists tasbihSoundCue, migrates legacy scene_acoustic, and persists tasbihCycleMilestoneEnabled`() =
        runBlocking {
            val defaults = prefsRepo.preferencesFlow.first()
            assertEquals(TasbihSoundCue.OFF, defaults.tasbihSoundCue)
            assertTrue(defaults.tasbihCycleMilestoneEnabled)

            for (cue in TasbihSoundCue.entries) {
                prefsRepo.setTasbihSoundCue(cue)
                assertEquals(cue, prefsRepo.preferencesFlow.first().tasbihSoundCue)
            }

            // Legacy stored "scene_acoustic" gracefully migrates to WOODEN_BEAD
            assertEquals(TasbihSoundCue.WOODEN_BEAD, TasbihSoundCue.fromStorageKey("scene_acoustic"))

            prefsRepo.setTasbihCycleMilestoneEnabled(false)
            assertFalse(prefsRepo.preferencesFlow.first().tasbihCycleMilestoneEnabled)

            prefsRepo.setTasbihCycleMilestoneEnabled(true)
            assertTrue(prefsRepo.preferencesFlow.first().tasbihCycleMilestoneEnabled)
        }

    @Test
    fun `offline PCM synthesizer produces 44_1kHz audible non-clipping waveforms, valid WAV headers, and USAGE_MEDIA attributes`() {
        assertEquals(44_100, TasbihSoundSynthesizer.SAMPLE_RATE_HZ)

        val attrs = TasbihSoundSynthesizer.createAudioAttributes()
        assertEquals(android.media.AudioAttributes.USAGE_MEDIA, attrs.usage)
        assertEquals(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION, attrs.contentType)

        assertNull(TasbihSoundSynthesizer.resolveTapAcousticTone(TasbihSoundCue.OFF))
        assertNull(TasbihSoundSynthesizer.resolveTapAcousticTone(TasbihSoundCue.SYSTEM_CLICK))
        assertEquals(
            AcousticToneId.WOODEN_BEAD,
            TasbihSoundSynthesizer.resolveTapAcousticTone(TasbihSoundCue.WOODEN_BEAD)
        )

        AcousticToneId.entries.forEach { tone ->
            val pcm = TasbihSoundSynthesizer.synthesizePcm16(tone)
            assertTrue("$tone PCM buffer should be >= 3500 samples at 44.1kHz", pcm.size >= 3_500)
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("$tone peak ($peak) should be clearly audible (> 12000)", peak > 12_000)
            assertTrue("$tone peak ($peak) should remain non-clipping (< 31000)", peak < 31_000)

            val wav = TasbihSoundSynthesizer.encodeWavPcm16(pcm)
            assertEquals(44 + pcm.size * 2, wav.size)
            assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
            assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
            assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        }
    }

    @Test
    fun `AndroidTasbihAudioEngine generates cached WAV files and handles Bead taps cleanly even in Vibrate mode`() {
        val audioManager = app.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val previousRinger = audioManager.ringerMode
        audioManager.ringerMode = android.media.AudioManager.RINGER_MODE_VIBRATE
        val dummyView = android.view.View(app)
        val engine = com.example.ui.screens.tools.AndroidTasbihAudioEngine(app, dummyView)
        try {
            engine.playTap(TasbihSoundCue.WOODEN_BEAD)
            engine.playTap(TasbihSoundCue.WOODEN_BEAD)
            engine.playCycleChime(TasbihSoundCue.WOODEN_BEAD)

            val beadWav = java.io.File(java.io.File(app.cacheDir, "tasbih_audio"), AcousticToneId.WOODEN_BEAD.cacheFileName)
            val deadline = System.currentTimeMillis() + 3_000L
            while (!beadWav.exists() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20L)
            }
            assertTrue("Wooden bead WAV file should be cached for SoundPool", beadWav.exists())
            assertTrue("Wooden bead WAV file should contain header + PCM payload", beadWav.length() > 44L)
        } finally {
            engine.release()
            audioManager.ringerMode = previousRinger
        }
    }

    @Test
    fun `Classic Tasbih sound selector persists Wooden Bead and System Click cues and stays silent for Off`() {
        val tapCalls = mutableListOf<TasbihSoundCue>()
        val recordingAudio = object : TasbihAudioPerformer {
            override fun playTap(cue: TasbihSoundCue) {
                if (cue.isEnabled) tapCalls.add(cue)
            }

            override fun playCycleChime(cue: TasbihSoundCue) = Unit
            override fun release() = Unit
        }

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = UserPreferences())
            val tasbih by worshipRepo.observeTasbihOverview(testDate).collectAsState(initial = TasbihOverview())
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    TasbihScreen(
                        worshipState = WorshipToolsUiState(tasbih = tasbih),
                        onBack = {},
                        onTapTasbih = { scope.launch { worshipRepo.tapTasbih(testDate) } },
                        onUndoTasbih = { scope.launch { worshipRepo.undoTasbih(testDate) } },
                        onResetTasbih = { scope.launch { worshipRepo.resetTasbihCurrentCount() } },
                        onSelectPhrase = { preset -> scope.launch { worshipRepo.selectTasbihPhrase(preset) } },
                        onSetTarget = { target -> scope.launch { worshipRepo.setTasbihTarget(target) } },
                        soundCue = prefs.tasbihSoundCue,
                        onSetSoundCue = { cue ->
                            scope.launch { prefsRepo.setTasbihSoundCue(cue) }
                        },
                        cycleMilestoneEnabled = prefs.tasbihCycleMilestoneEnabled,
                        onSetCycleMilestoneEnabled = { enabled ->
                            scope.launch { prefsRepo.setTasbihCycleMilestoneEnabled(enabled) }
                        },
                        appLanguage = AppLanguage.ENGLISH,
                        translationLanguage = TranslationLanguageCatalog.ENGLISH,
                        audioPerformer = recordingAudio,
                        reducedMotionOverride = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Select Wooden Bead in Classic preferences card
        composeTestRule.onNodeWithTag("tasbih_sound_wooden_bead").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { prefsRepo.preferencesFlow.first().tasbihSoundCue == TasbihSoundCue.WOODEN_BEAD }
        }
        composeTestRule.waitForIdle()
        assertEquals(listOf(TasbihSoundCue.WOODEN_BEAD), tapCalls)

        // Select System Click
        tapCalls.clear()
        composeTestRule.onNodeWithTag("tasbih_sound_system_click").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { prefsRepo.preferencesFlow.first().tasbihSoundCue == TasbihSoundCue.SYSTEM_CLICK }
        }
        composeTestRule.waitForIdle()
        assertEquals(listOf(TasbihSoundCue.SYSTEM_CLICK), tapCalls)

        // Select OFF -> no preview cue played
        tapCalls.clear()
        composeTestRule.onNodeWithTag("tasbih_sound_off").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { prefsRepo.preferencesFlow.first().tasbihSoundCue == TasbihSoundCue.OFF }
        }
        composeTestRule.waitForIdle()
        assertTrue(tapCalls.isEmpty())
    }

    @Test
    fun `completing a Classic Tasbih round displays milestone summary banner and plays gentle chime when enabled`() {
        runBlocking {
            worshipRepo.setTasbihTarget(3)
            prefsRepo.setTasbihSoundCue(TasbihSoundCue.WOODEN_BEAD)
            prefsRepo.setTasbihCycleMilestoneEnabled(true)
        }

        val cycleChimes = mutableListOf<TasbihSoundCue>()
        val recordingAudio = object : TasbihAudioPerformer {
            override fun playTap(cue: TasbihSoundCue) = Unit
            override fun playCycleChime(cue: TasbihSoundCue) {
                if (cue.isEnabled) cycleChimes.add(cue)
            }

            override fun release() = Unit
        }

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val initialPrefs = remember { runBlocking { prefsRepo.preferencesFlow.first() } }
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = initialPrefs)
            val tasbih by worshipRepo.observeTasbihOverview(testDate).collectAsState(initial = TasbihOverview(targetCount = 3))
            var completedAtMs by remember { mutableLongStateOf(0L) }
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    TasbihScreen(
                        worshipState = WorshipToolsUiState(
                            tasbih = tasbih,
                            lastTasbihCycleCompletedAtMs = completedAtMs
                        ),
                        onBack = {},
                        onTapTasbih = {
                            scope.launch {
                                val completedCycle = worshipRepo.tapTasbih(testDate)
                                if (completedCycle) {
                                    completedAtMs = System.currentTimeMillis() + 1L
                                }
                            }
                        },
                        onUndoTasbih = { scope.launch { worshipRepo.undoTasbih(testDate) } },
                        onResetTasbih = { scope.launch { worshipRepo.resetTasbihCurrentCount() } },
                        onSelectPhrase = { preset -> scope.launch { worshipRepo.selectTasbihPhrase(preset) } },
                        onSetTarget = { target -> scope.launch { worshipRepo.setTasbihTarget(target) } },
                        soundCue = prefs.tasbihSoundCue,
                        cycleMilestoneEnabled = prefs.tasbihCycleMilestoneEnabled,
                        onSetCycleMilestoneEnabled = { enabled ->
                            scope.launch { prefsRepo.setTasbihCycleMilestoneEnabled(enabled) }
                        },
                        audioPerformer = recordingAudio,
                        reducedMotionOverride = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Tap 3 times to finish the round
        repeat(3) {
            composeTestRule.onNodeWithTag("tasbih_tap_circle").performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.waitUntil(5_000L) {
            composeTestRule.onAllNodesWithTag("tasbih_milestone_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Milestone summary banner appears with round & daily count summary and gentle chime fired once
        composeTestRule.onNodeWithTag("tasbih_milestone_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tasbih_milestone_title", useUnmergedTree = true)
            .assertTextContains("3", substring = true)
        composeTestRule.onNodeWithTag("tasbih_milestone_summary", useUnmergedTree = true)
            .assertTextContains("1", substring = true)
        assertEquals(listOf(TasbihSoundCue.WOODEN_BEAD), cycleChimes)

        // Dismiss banner cleanly
        composeTestRule.onNodeWithTag("tasbih_milestone_dismiss").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            composeTestRule.onAllNodesWithTag("tasbih_milestone_banner").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `disabling cycle milestone suppresses both milestone banner and completion chime`() {
        runBlocking {
            worshipRepo.setTasbihTarget(2)
            prefsRepo.setTasbihSoundCue(TasbihSoundCue.WOODEN_BEAD)
            prefsRepo.setTasbihCycleMilestoneEnabled(false)
        }

        val cycleChimes = mutableListOf<TasbihSoundCue>()
        val recordingAudio = object : TasbihAudioPerformer {
            override fun playTap(cue: TasbihSoundCue) = Unit
            override fun playCycleChime(cue: TasbihSoundCue) {
                cycleChimes.add(cue)
            }

            override fun release() = Unit
        }

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val initialPrefs = remember { runBlocking { prefsRepo.preferencesFlow.first() } }
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = initialPrefs)
            val tasbih by worshipRepo.observeTasbihOverview(testDate).collectAsState(initial = TasbihOverview(targetCount = 2))
            var completedAtMs by remember { mutableLongStateOf(0L) }
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    TasbihScreen(
                        worshipState = WorshipToolsUiState(
                            tasbih = tasbih,
                            lastTasbihCycleCompletedAtMs = completedAtMs
                        ),
                        onBack = {},
                        onTapTasbih = {
                            scope.launch {
                                val completedCycle = worshipRepo.tapTasbih(testDate)
                                if (completedCycle) {
                                    completedAtMs = System.currentTimeMillis() + 1L
                                }
                            }
                        },
                        onUndoTasbih = {},
                        onResetTasbih = {},
                        onSelectPhrase = {},
                        onSetTarget = {},
                        soundCue = prefs.tasbihSoundCue,
                        cycleMilestoneEnabled = prefs.tasbihCycleMilestoneEnabled,
                        audioPerformer = recordingAudio,
                        reducedMotionOverride = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        repeat(2) {
            composeTestRule.onNodeWithTag("tasbih_tap_circle").performClick()
        }
        composeTestRule.waitUntil(5_000L) {
            runBlocking { worshipRepo.observeTasbihOverview(testDate).first().completedCyclesToday == 1 }
        }
        composeTestRule.waitForIdle()

        assertTrue(cycleChimes.isEmpty())
        assertTrue(
            composeTestRule.onAllNodesWithTag("tasbih_milestone_banner").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `Classic Tasbih preferences card allows toggling cycle milestone`() {
        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = UserPreferences())
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    TasbihScreen(
                        worshipState = WorshipToolsUiState(tasbih = TasbihOverview()),
                        onBack = {},
                        onTapTasbih = {},
                        onUndoTasbih = {},
                        onResetTasbih = {},
                        onSelectPhrase = {},
                        onSetTarget = {},
                        soundCue = prefs.tasbihSoundCue,
                        onSetSoundCue = { cue -> scope.launch { prefsRepo.setTasbihSoundCue(cue) } },
                        cycleMilestoneEnabled = prefs.tasbihCycleMilestoneEnabled,
                        onSetCycleMilestoneEnabled = { enabled ->
                            scope.launch { prefsRepo.setTasbihCycleMilestoneEnabled(enabled) }
                        },
                        reducedMotionOverride = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tasbih_cycle_milestone_toggle").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { !prefsRepo.preferencesFlow.first().tasbihCycleMilestoneEnabled }
        }
    }
}
