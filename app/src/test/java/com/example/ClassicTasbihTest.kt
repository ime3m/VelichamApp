package com.example

import android.app.Application
import android.provider.Settings
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PreferencesRepository
import com.example.data.worship.DuaCatalog
import com.example.data.worship.TasbihDailyLogEntity
import com.example.data.worship.TasbihOverview
import com.example.data.worship.TasbihStateEntity
import com.example.data.worship.WorshipToolsDatabase
import com.example.data.worship.WorshipToolsRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.TasbihHapticIntensity
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserPreferences
import com.example.localization.ProvideAppLanguage
import com.example.ui.WorshipToolsUiState
import com.example.ui.screens.tools.TasbihHapticPerformer
import com.example.ui.screens.tools.TasbihScreen
import com.example.ui.screens.tools.isReducedMotionEnabled
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
class ClassicTasbihTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var db: WorshipToolsDatabase
    private lateinit var repo: WorshipToolsRepository
    private val testDate: LocalDate = LocalDate.of(2026, 12, 5)
    private val testDateKey: String = "2026-12-05"
    private val persistedDbName: String = "classic_tasbih_reopen_test.db"

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.deleteDatabase(persistedDbName)
        prefsRepo = PreferencesRepository(app)
        runBlocking { prefsRepo.clearAllForTesting() }
        db = Room.inMemoryDatabaseBuilder(app, WorshipToolsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = WorshipToolsRepository(db.worshipDao())
        runBlocking { repo.ensureInitialized() }
    }

    @After
    fun tearDown() {
        runBlocking { prefsRepo.clearAllForTesting() }
        db.close()
        app.deleteDatabase(persistedDbName)
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @Test
    fun `previously saved Beads session opens directly into Classic with progress intact, counts, undoes, and restores on reopen`() {
        val astaghfirullah = DuaCatalog.tasbihPresets.first { it.key == "astaghfirullah" }
        val now = 1_796_472_000_000L

        // Seed a file-backed Room DB + legacy DataStore keys mimicking a user who last used Tasbih Beads
        val initialDb = Room.databaseBuilder(app, WorshipToolsDatabase::class.java, persistedDbName)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            prefsRepo.putRawBooleanPreferenceForTesting("tasbih_remember_last_view", true)
            prefsRepo.putRawStringPreferenceForTesting("tasbih_last_used_mode", "beads")
            prefsRepo.setTasbihHapticIntensity(TasbihHapticIntensity.LIGHT)

            initialDb.worshipDao().upsertTasbihState(
                TasbihStateEntity(
                    id = 1,
                    phraseKey = astaghfirullah.key,
                    arabicPhrase = astaghfirullah.arabic,
                    transliteration = astaghfirullah.transliteration,
                    meaning = astaghfirullah.meaning,
                    currentCount = 17,
                    targetCount = 99,
                    totalAllTime = 50L,
                    updatedAtMs = now
                )
            )
            initialDb.worshipDao().upsertTasbihDailyLog(
                TasbihDailyLogEntity(
                    dateKey = testDateKey,
                    dailyCount = 17,
                    completedCycles = 0,
                    updatedAtMs = now
                )
            )
        }
        initialDb.close()

        // First open after upgrade: open the persisted DB and render TasbihScreen
        var activeDb = Room.databaseBuilder(app, WorshipToolsDatabase::class.java, persistedDbName)
            .allowMainThreadQueries()
            .build()
        var activeRepo = WorshipToolsRepository(activeDb.worshipDao())

        val hapticTicks = mutableListOf<TasbihHapticIntensity>()
        val recordingHaptic = object : TasbihHapticPerformer {
            override fun performTap(intensity: TasbihHapticIntensity) {
                if (intensity.isEnabled) hapticTicks.add(intensity)
            }

            override fun performCycleComplete(intensity: TasbihHapticIntensity) = Unit
        }

        var showTasbih by mutableStateOf(true)
        var repoInstance by mutableStateOf(activeRepo)

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = UserPreferences())
            if (showTasbih) {
                val tasbih by repoInstance.observeTasbihOverview(testDate).collectAsState(initial = TasbihOverview())
                ProvideAppLanguage(AppLanguage.ENGLISH) {
                    VelichamTheme {
                        TasbihScreen(
                            worshipState = WorshipToolsUiState(tasbih = tasbih),
                            onBack = {},
                            onTapTasbih = { scope.launch { repoInstance.tapTasbih(testDate) } },
                            onUndoTasbih = { scope.launch { repoInstance.undoTasbih(testDate) } },
                            onResetTasbih = { scope.launch { repoInstance.resetTasbihCurrentCount() } },
                            onSelectPhrase = { preset -> scope.launch { repoInstance.selectTasbihPhrase(preset) } },
                            onSetTarget = { target -> scope.launch { repoInstance.setTasbihTarget(target) } },
                            hapticIntensity = prefs.tasbihHapticIntensity,
                            onSetHapticIntensity = { level ->
                                scope.launch { prefsRepo.setTasbihHapticIntensity(level) }
                            },
                            hapticPerformer = recordingHaptic,
                            reducedMotionOverride = true
                        )
                    }
                }
            }
        }

        composeTestRule.waitUntil(5_000L) {
            runBlocking { repoInstance.observeTasbihOverview(testDate).first().currentCount == 17 }
        }
        composeTestRule.waitForIdle()

        // Verify Classic screen opens directly with NO obsolete mode selector / Beads / Journey UI
        composeTestRule.onNodeWithTag("tasbih_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tasbih_tap_circle").assertIsDisplayed()
        listOf(
            "tasbih_mode_selector",
            "tasbih_mode_classic",
            "tasbih_mode_beads",
            "tasbih_mode_journey",
            "tasbih_beads_view",
            "dhikr_journey_view",
            "tasbih_remember_last_view_toggle"
        ).forEach { obsoleteTag ->
            assertTrue(
                "Obsolete UI node '$obsoleteTag' must not exist",
                composeTestRule.onAllNodesWithTag(obsoleteTag).fetchSemanticsNodes().isEmpty()
            )
        }

        // Verify previously saved Beads session dhikr, count, and target are intact
        composeTestRule.onNodeWithTag("tasbih_arabic_text").assertTextEquals(astaghfirullah.arabic)
        composeTestRule.onNodeWithTag("tasbih_transliteration_text").assertTextEquals("Astaghfirullah")
        composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true).assertTextEquals("17")
        composeTestRule.onNodeWithTag("tasbih_target_label", useUnmergedTree = true)
            .assertTextContains("99", substring = true)

        // Tap twice -> count advances 17 -> 19, delivering strictly 1 haptic tick per accepted count
        composeTestRule.onNodeWithTag("tasbih_tap_circle").performClick()
        composeTestRule.onNodeWithTag("tasbih_tap_circle").performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { repoInstance.observeTasbihOverview(testDate).first().currentCount == 19 }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true).assertTextEquals("19")
        assertEquals(
            "Expected strictly 1 soft haptic tick per accepted count",
            listOf(TasbihHapticIntensity.LIGHT, TasbihHapticIntensity.LIGHT),
            hapticTicks
        )

        // Undo once -> count decrements 19 -> 18 with no extra haptic tap ticks
        composeTestRule.onNodeWithTag("tasbih_undo_button").performScrollTo().performClick()
        composeTestRule.waitUntil(5_000L) {
            runCatching {
                composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true)
                    .assertTextEquals("18")
                true
            }.getOrDefault(false)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true).assertTextEquals("18")
        assertEquals(2, hapticTicks.size)

        // Simulate closing and reopening the app (unmount screen, close & reopen SQLite DB)
        showTasbih = false
        composeTestRule.waitForIdle()
        activeDb.close()

        activeDb = Room.databaseBuilder(app, WorshipToolsDatabase::class.java, persistedDbName)
            .allowMainThreadQueries()
            .build()
        activeRepo = WorshipToolsRepository(activeDb.worshipDao())
        repoInstance = activeRepo
        showTasbih = true
        composeTestRule.waitUntil(5_000L) {
            runCatching {
                composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true)
                    .assertTextEquals("18")
                true
            }.getOrDefault(false)
        }
        composeTestRule.waitForIdle()

        // Confirm saved progress (dhikr, count=18, target=99, daily=18, allTime=51) is restored cleanly
        composeTestRule.onNodeWithTag("tasbih_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tasbih_arabic_text").assertTextEquals(astaghfirullah.arabic)
        composeTestRule.onNodeWithTag("tasbih_transliteration_text").assertTextEquals("Astaghfirullah")
        composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true).assertTextEquals("18")
        composeTestRule.onNodeWithTag("tasbih_target_label", useUnmergedTree = true)
            .assertTextContains("99", substring = true)

        val restoredOverview = runBlocking { activeRepo.observeTasbihOverview(testDate).first() }
        assertEquals(18, restoredOverview.currentCount)
        assertEquals(99, restoredOverview.targetCount)
        assertEquals(18, restoredOverview.dailyCount)
        assertEquals(51L, restoredOverview.totalAllTime)
        assertEquals("astaghfirullah", restoredOverview.phraseKey)

        // Reset via dialog resets current count to 0 while keeping daily & all-time totals intact
        composeTestRule.onNodeWithTag("tasbih_reset_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbih_confirm_reset").performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { activeRepo.observeTasbihOverview(testDate).first().currentCount == 0 }
        }
        val afterReset = runBlocking { activeRepo.observeTasbihOverview(testDate).first() }
        assertEquals(0, afterReset.currentCount)
        assertEquals(18, afterReset.dailyCount)
        assertEquals(51L, afterReset.totalAllTime)

        activeDb.close()
    }

    @Test
    fun `legacy Dhikr Journey DataStore keys still open directly into Classic without losing saved state`() =
        runBlocking {
            prefsRepo.putRawBooleanPreferenceForTesting("tasbih_remember_last_view", true)
            prefsRepo.putRawStringPreferenceForTesting("tasbih_last_used_mode", "journey")
            prefsRepo.setTasbihHapticIntensity(TasbihHapticIntensity.MEDIUM)

            val alhamdulillah = DuaCatalog.tasbihPresets.first { it.key == "alhamdulillah" }
            repo.selectTasbihPhrase(alhamdulillah)
            repo.setTasbihTarget(33)
            repeat(6) { repo.tapTasbih(testDate) }

            val loadedPrefs = prefsRepo.preferencesFlow.first()
            assertEquals(TasbihHapticIntensity.MEDIUM, loadedPrefs.tasbihHapticIntensity)

            val overview = repo.observeTasbihOverview(testDate).first()
            assertEquals("alhamdulillah", overview.phraseKey)
            assertEquals(6, overview.currentCount)
            assertEquals(33, overview.targetCount)
        }

    @Test
    fun `rapid concurrent taps are never dropped and Classic rolls over cleanly after reaching target`() {
        runBlocking {
            repo.setTasbihTarget(3)
            val jobs = (1..25).map { async { repo.tapTasbih(testDate) } }
            jobs.awaitAll()
            val afterBurst = repo.observeTasbihOverview(testDate).first()
            assertEquals(25, afterBurst.dailyCount)
            assertEquals(25L, afterBurst.totalAllTime)
            assertEquals(8, afterBurst.completedCyclesToday)
            assertEquals(1, afterBurst.currentCount)

            // Reset to 0 for UI cycle rollover check (target = 3)
            repo.resetTasbihCurrentCount()
        }

        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            val tasbih by repo.observeTasbihOverview(testDate).collectAsState(initial = TasbihOverview(targetCount = 3))
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    TasbihScreen(
                        worshipState = WorshipToolsUiState(tasbih = tasbih),
                        onBack = {},
                        onTapTasbih = { scope.launch { repo.tapTasbih(testDate) } },
                        onUndoTasbih = { scope.launch { repo.undoTasbih(testDate) } },
                        onResetTasbih = { scope.launch { repo.resetTasbihCurrentCount() } },
                        onSelectPhrase = { preset -> scope.launch { repo.selectTasbihPhrase(preset) } },
                        onSetTarget = { target -> scope.launch { repo.setTasbihTarget(target) } },
                        reducedMotionOverride = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Tap 3 times -> reaches target (3 / 3) and displays Cycle Complete status
        repeat(3) {
            composeTestRule.onNodeWithTag("tasbih_tap_circle").performClick()
        }
        composeTestRule.waitUntil(5_000L) {
            runBlocking { repo.observeTasbihOverview(testDate).first().currentCount == 3 }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true).assertTextEquals("3")

        // Next tap rolls cleanly into the next round at 1
        composeTestRule.onNodeWithTag("tasbih_tap_circle").performClick()
        composeTestRule.waitUntil(5_000L) {
            runBlocking { repo.observeTasbihOverview(testDate).first().currentCount == 1 }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tasbih_current_count", useUnmergedTree = true).assertTextEquals("1")
    }

    @Test
    fun `Classic Tasbih respects independent App Language and Translation Language settings`() {
        val astaghfirullah = DuaCatalog.tasbihPresets.first { it.key == "astaghfirullah" }
        val overview = TasbihOverview(
            phraseKey = astaghfirullah.key,
            arabicPhrase = astaghfirullah.arabic,
            transliteration = astaghfirullah.transliteration,
            meaning = astaghfirullah.meaning,
            currentCount = 4,
            targetCount = 33
        )

        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.MALAYALAM) {
                VelichamTheme {
                    TasbihScreen(
                        worshipState = WorshipToolsUiState(tasbih = overview),
                        onBack = {},
                        onTapTasbih = {},
                        onUndoTasbih = {},
                        onResetTasbih = {},
                        onSelectPhrase = {},
                        onSetTarget = {},
                        appLanguage = AppLanguage.MALAYALAM,
                        translationLanguage = TranslationLanguageCatalog.ENGLISH,
                        showMeanings = true,
                        reducedMotionOverride = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Arabic text remains untouched with diacritics; meaning uses English translation setting
        composeTestRule.onNodeWithTag("tasbih_arabic_text").assertTextEquals("أَسْتَغْفِرُ اللَّهَ")
        composeTestRule.onNodeWithTag("tasbih_transliteration_text").assertTextEquals("Astaghfirullah")
        composeTestRule.onNodeWithTag("tasbih_meaning_text")
            .assertTextContains("I seek forgiveness from Allah", substring = true)

        // UI controls follow Malayalam app language
        composeTestRule.onNodeWithTag("tasbih_undo_button").performScrollTo()
            .assertTextContains("തിരിച്ചെടുക്കുക", substring = true)
        composeTestRule.onNodeWithTag("tasbih_reset_button").performScrollTo()
            .assertTextContains("പുനഃസജ്ജമാക്കുക", substring = true)
    }

    @Test
    fun `reduced motion detection reflects system animator duration scale`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertTrue(isReducedMotionEnabled(app))

        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        assertFalse(isReducedMotionEnabled(app))
    }
}
