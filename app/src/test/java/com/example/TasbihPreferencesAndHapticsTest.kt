package com.example

import android.app.Application
import android.provider.Settings
import android.view.View
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
import com.example.domain.model.TasbihHapticIntensity
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserPreferences
import com.example.localization.ProvideAppLanguage
import com.example.ui.WorshipToolsUiState
import com.example.ui.screens.tools.AndroidTasbihHapticEngine
import com.example.ui.screens.tools.TasbihHapticPerformer
import com.example.ui.screens.tools.TasbihScreen
import com.example.ui.screens.tools.isSystemTouchFeedbackEnabled
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class TasbihPreferencesAndHapticsTest {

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
        @Suppress("DEPRECATION")
        Settings.System.putInt(app.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
    }

    @Test
    fun `DataStore persists haptic intensity and safely ignores legacy mode keys`() =
        runBlocking {
            val defaults = prefsRepo.preferencesFlow.first()
            assertEquals(TasbihHapticIntensity.MEDIUM, defaults.tasbihHapticIntensity)

            // Seed leftover keys from earlier app versions and verify preferences load cleanly
            prefsRepo.putRawBooleanPreferenceForTesting("tasbih_remember_last_view", true)
            prefsRepo.putRawStringPreferenceForTesting("tasbih_last_used_mode", "beads")

            for (level in TasbihHapticIntensity.entries) {
                prefsRepo.setTasbihHapticIntensity(level)
                assertEquals(level, prefsRepo.preferencesFlow.first().tasbihHapticIntensity)
            }
        }

    @Test
    fun `selecting haptic intensity in Classic persists to DataStore and delivers one tick per tap or zero when OFF`() {
        val dispatchedTaps = mutableListOf<TasbihHapticIntensity>()
        val recordingPerformer = object : TasbihHapticPerformer {
            override fun performTap(intensity: TasbihHapticIntensity) {
                if (intensity.isEnabled) dispatchedTaps.add(intensity)
            }

            override fun performCycleComplete(intensity: TasbihHapticIntensity) = Unit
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
                        hapticIntensity = prefs.tasbihHapticIntensity,
                        onSetHapticIntensity = { level ->
                            scope.launch { prefsRepo.setTasbihHapticIntensity(level) }
                        },
                        appLanguage = AppLanguage.ENGLISH,
                        translationLanguage = TranslationLanguageCatalog.ENGLISH,
                        hapticPerformer = recordingPerformer,
                        reducedMotionOverride = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbih_screen").assertIsDisplayed()

        // Choose Strong in Classic preferences card -> persists to DataStore & gives immediate preview tick
        composeTestRule.onNodeWithTag("tasbih_haptic_strong").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { prefsRepo.preferencesFlow.first().tasbihHapticIntensity == TasbihHapticIntensity.STRONG }
        }
        composeTestRule.waitForIdle()
        assertEquals(listOf(TasbihHapticIntensity.STRONG), dispatchedTaps)

        // Tap Classic counter -> dispatches strictly one STRONG tick and advances count
        dispatchedTaps.clear()
        composeTestRule.onNodeWithTag("tasbih_tap_circle").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { worshipRepo.observeTasbihOverview(testDate).first().currentCount == 1 }
        }
        composeTestRule.waitForIdle()
        assertEquals(listOf(TasbihHapticIntensity.STRONG), dispatchedTaps)

        // Select OFF -> persists OFF with zero preview pulse
        dispatchedTaps.clear()
        composeTestRule.onNodeWithTag("tasbih_haptic_off").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { prefsRepo.preferencesFlow.first().tasbihHapticIntensity == TasbihHapticIntensity.OFF }
        }
        composeTestRule.waitForIdle()
        assertTrue("Selecting OFF must not fire a preview haptic pulse", dispatchedTaps.isEmpty())

        // Counting with vibration OFF still advances count cleanly with zero haptic ticks
        composeTestRule.onNodeWithTag("tasbih_tap_circle").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { worshipRepo.observeTasbihOverview(testDate).first().currentCount == 2 }
        }
        composeTestRule.waitForIdle()
        assertTrue("Counting with haptics OFF must produce zero pulses", dispatchedTaps.isEmpty())
    }

    @Test
    fun `AndroidTasbihHapticEngine respects OFF intensity and device system touch-feedback setting`() {
        val fallbackEvents = mutableListOf<HapticFeedbackType>()
        val recordingFallback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                fallbackEvents.add(hapticFeedbackType)
            }
        }
        val dummyView = View(app)

        // System touch feedback setting helper reflects Settings.System.HAPTIC_FEEDBACK_ENABLED
        @Suppress("DEPRECATION")
        Settings.System.putInt(app.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0)
        assertFalse(isSystemTouchFeedbackEnabled(app))
        @Suppress("DEPRECATION")
        Settings.System.putInt(app.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        assertTrue(isSystemTouchFeedbackEnabled(app))

        // When device touch feedback is disabled, even STRONG intensity must be a strict no-op
        val disabledSystemEngine = AndroidTasbihHapticEngine(
            context = app,
            view = dummyView,
            fallbackComposeHaptic = recordingFallback,
            touchFeedbackEnabledProvider = { false }
        )
        disabledSystemEngine.performTap(TasbihHapticIntensity.LIGHT)
        disabledSystemEngine.performTap(TasbihHapticIntensity.MEDIUM)
        disabledSystemEngine.performTap(TasbihHapticIntensity.STRONG)
        disabledSystemEngine.performCycleComplete(TasbihHapticIntensity.STRONG)
        assertTrue("No fallback haptic may fire when system touch feedback is disabled", fallbackEvents.isEmpty())

        // When enabled, OFF must still be a strict no-op, while non-off intensities execute cleanly
        val enabledEngine = AndroidTasbihHapticEngine(
            context = app,
            view = dummyView,
            fallbackComposeHaptic = recordingFallback,
            touchFeedbackEnabledProvider = { true }
        )
        enabledEngine.performTap(TasbihHapticIntensity.OFF)
        enabledEngine.performCycleComplete(TasbihHapticIntensity.OFF)
        assertTrue("OFF intensity must be a strict no-op", fallbackEvents.isEmpty())

        enabledEngine.performTap(TasbihHapticIntensity.LIGHT)
        enabledEngine.performTap(TasbihHapticIntensity.MEDIUM)
        enabledEngine.performTap(TasbihHapticIntensity.STRONG)
        enabledEngine.performCycleComplete(TasbihHapticIntensity.STRONG)
    }
}
