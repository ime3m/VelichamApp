package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.quran.QuranAudioRuntime
import com.example.data.quran.db.SurahEntity
import com.example.domain.model.AudioPlaybackState
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.DownloadedTranslationDisplay
import com.example.domain.model.MushafPageData
import com.example.domain.model.MushafSurahSection
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.QuranReaderSettings
import com.example.domain.model.QuranReadingLayout
import com.example.ui.screens.quran.QuranMushafReader
import com.example.ui.screens.quran.QuranReaderScreen
import com.example.ui.screens.quran.QuranUiState
import com.example.ui.screens.quran.QuranViewModel
import com.example.ui.screens.quran.SurahSwipeDirection
import com.example.ui.screens.quran.SurahSwipeGesturePolicy
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuranSurahNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // ---- 1. Pure Gesture Policy & Boundary Unit Tests ----

    @Test
    fun `swipe left resolves NEXT and swipe right resolves PREVIOUS regardless of RTL text`() {
        val density = 3f
        val widthPx = 1080f

        assertEquals(
            SurahSwipeDirection.NEXT,
            SurahSwipeGesturePolicy.evaluateSwipe(
                totalDxPx = -260f,
                totalDyPx = 15f,
                velocityXPxPerSec = -900f,
                containerWidthPx = widthPx,
                density = density
            )
        )
        assertEquals(
            SurahSwipeDirection.PREVIOUS,
            SurahSwipeGesturePolicy.evaluateSwipe(
                totalDxPx = 260f,
                totalDyPx = -10f,
                velocityXPxPerSec = 900f,
                containerWidthPx = widthPx,
                density = density
            )
        )
    }

    @Test
    fun `vertical scroll and diagonal drag never trigger horizontal Surah navigation`() {
        val density = 3f
        val widthPx = 1080f

        // Pure vertical scroll
        assertNull(
            SurahSwipeGesturePolicy.evaluateSwipe(
                totalDxPx = -25f,
                totalDyPx = -420f,
                velocityXPxPerSec = -100f,
                containerWidthPx = widthPx,
                density = density
            )
        )
        // Diagonal drag (45 degrees)
        assertNull(
            SurahSwipeGesturePolicy.evaluateSwipe(
                totalDxPx = -220f,
                totalDyPx = -200f,
                velocityXPxPerSec = -800f,
                containerWidthPx = widthPx,
                density = density
            )
        )
        // Axis lock yields immediately to vertical scrolling
        assertEquals(
            -1,
            SurahSwipeGesturePolicy.classifyAxisLock(
                totalDxPx = -12f,
                totalDyPx = -30f,
                touchSlopPx = 18f
            )
        )
        // Axis lock engages horizontal only when clearly horizontal
        assertEquals(
            1,
            SurahSwipeGesturePolicy.classifyAxisLock(
                totalDxPx = -40f,
                totalDyPx = 8f,
                touchSlopPx = 18f
            )
        )
    }

    @Test
    fun `short accidental nudge and direction-reversed drag do not trigger Surah change`() {
        val density = 3f
        val widthPx = 1080f

        // Tiny horizontal tap jitter
        assertNull(
            SurahSwipeGesturePolicy.evaluateSwipe(
                totalDxPx = -45f,
                totalDyPx = 2f,
                velocityXPxPerSec = -120f,
                containerWidthPx = widthPx,
                density = density
            )
        )
        // User dragged left then pulled sharply back right before lifting
        assertNull(
            SurahSwipeGesturePolicy.evaluateSwipe(
                totalDxPx = -240f,
                totalDyPx = 4f,
                velocityXPxPerSec = 1800f,
                containerWidthPx = widthPx,
                density = density
            )
        )
    }

    @Test
    fun `surah boundary resolution blocks invalid navigation before 1 and after 114`() {
        assertNull(SurahSwipeGesturePolicy.resolveTargetSurah(1, SurahSwipeDirection.PREVIOUS))
        assertEquals(2, SurahSwipeGesturePolicy.resolveTargetSurah(1, SurahSwipeDirection.NEXT))
        assertEquals(1, SurahSwipeGesturePolicy.resolveTargetSurah(2, SurahSwipeDirection.PREVIOUS))
        assertEquals(113, SurahSwipeGesturePolicy.resolveTargetSurah(114, SurahSwipeDirection.PREVIOUS))
        assertNull(SurahSwipeGesturePolicy.resolveTargetSurah(114, SurahSwipeDirection.NEXT))
    }

    // ---- 2. QuranViewModel Real Offline Navigation & Race Condition Tests ----

    @Test
    fun `viewModel navigates Al-Fatiha to Al-Baqarah and back atomically offline with boundary guards`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = QuranAudioRuntime.getRepository(app)
        repo.ensureArabicQuranLoaded()

        val vm = QuranViewModel(app)
        val collectorJob = launch { vm.uiState.collect {} }

        try {
            vm.openSurah(1, 1)
            val stateFatiha = waitForState(vm) {
                it.activeSurah?.surahNumber == 1 && it.readerAyahs.size == 7
            }
            assertEquals(1, stateFatiha.activeSurah?.surahNumber)
            assertTrue(stateFatiha.readerAyahs.all { it.surahNumber == 1 })
            assertEquals(1, stateFatiha.pendingScrollTarget?.ayahNumber)

            // Boundary at Surah 1: previous is blocked
            assertFalse(vm.navigateToPreviousSurah())

            // Navigate forward to Al-Baqarah (Surah 2)
            assertTrue(vm.navigateToNextSurah())
            val stateBaqarah = waitForState(vm) {
                it.activeSurah?.surahNumber == 2 &&
                    it.readerAyahs.size == 286 &&
                    it.settings.lastReadSurah == 2
            }
            assertEquals(2, stateBaqarah.activeSurah?.surahNumber)
            assertTrue(stateBaqarah.readerAyahs.all { it.surahNumber == 2 })
            assertEquals(1, stateBaqarah.pendingScrollTarget?.ayahNumber)
            assertEquals(2, stateBaqarah.settings.lastReadSurah)
            assertEquals(1, stateBaqarah.settings.lastReadAyah)

            // Navigate back to Al-Fatiha (Surah 1)
            assertTrue(vm.navigateToPreviousSurah())
            val stateBackFatiha = waitForState(vm) {
                it.activeSurah?.surahNumber == 1 && it.readerAyahs.size == 7
            }
            assertEquals(1, stateBackFatiha.activeSurah?.surahNumber)
            assertTrue(stateBackFatiha.readerAyahs.all { it.surahNumber == 1 })

            // Boundary at Surah 114: next is blocked
            vm.openSurah(114, 1)
            val stateNas = waitForState(vm) {
                it.activeSurah?.surahNumber == 114 && it.readerAyahs.size == 6
            }
            assertEquals(114, stateNas.activeSurah?.surahNumber)
            assertFalse(vm.navigateToNextSurah())
        } finally {
            collectorJob.cancel()
        }
    }

    @Test
    fun `viewModel rapid consecutive swipes advance exactly one Surah per swipe without stale overwrite`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        QuranAudioRuntime.getRepository(app).ensureArabicQuranLoaded()

        val vm = QuranViewModel(app)
        val collectorJob = launch { vm.uiState.collect {} }

        try {
            vm.openSurah(1, 1)
            waitForState(vm) { it.activeSurah?.surahNumber == 1 && it.readerAyahs.size == 7 }

            // Fire 3 rapid consecutive swipes synchronously (1 -> 2 -> 3 -> 4)
            assertTrue(vm.navigateToNextSurah())
            assertTrue(vm.navigateToNextSurah())
            assertTrue(vm.navigateToNextSurah())

            val settled = waitForState(vm) {
                it.activeSurah?.surahNumber == 4 && it.readerAyahs.size == 176
            }
            assertEquals(4, settled.activeSurah?.surahNumber)
            assertTrue(settled.readerAyahs.all { it.surahNumber == 4 })
            assertEquals(1, settled.pendingScrollTarget?.ayahNumber)
        } finally {
            collectorJob.cancel()
        }
    }

    @Test
    fun `viewModel swiping away while audio plays does not snap reader back to playing Surah`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        QuranAudioRuntime.getRepository(app).ensureArabicQuranLoaded()

        val vm = QuranViewModel(app)
        val collectorJob = launch { vm.uiState.collect {} }

        try {
            vm.openSurah(1, 1)
            waitForState(vm) { it.activeSurah?.surahNumber == 1 && it.readerAyahs.size == 7 }

            // Simulate audio actively playing Surah 1, Ayah 1 (global #1)
            vm.syncReaderToPlayingAyah(1)
            delay(100)

            // User manually swipes to Al-Baqarah (Surah 2)
            assertTrue(vm.navigateToNextSurah())
            val onBaqarah = waitForState(vm) {
                it.activeSurah?.surahNumber == 2 && it.readerAyahs.size == 286
            }
            assertEquals(2, onBaqarah.activeSurah?.surahNumber)

            // Audio advances to Ayah 1:2 (global #2) while user is reading Al-Baqarah
            vm.syncReaderToPlayingAyah(2)
            delay(150)

            // Reader MUST remain on Al-Baqarah and NEVER snap back to Al-Fatiha
            assertEquals(2, vm.uiState.value.activeSurah?.surahNumber)
            assertTrue(vm.uiState.value.readerAyahs.all { it.surahNumber == 2 })
        } finally {
            collectorJob.cancel()
        }
    }

    @Test
    fun `viewModel switching between Scrolling and Mushaf modes preserves reading position and preferences`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        QuranAudioRuntime.getRepository(app).ensureArabicQuranLoaded()

        val vm = QuranViewModel(app)
        val collectorJob = launch { vm.uiState.collect {} }

        try {
            vm.setArabicFontSize(32f)
            vm.setReadingLayout(QuranReadingLayout.SCROLLING)
            waitForState(vm) { it.settings.readingLayout == QuranReadingLayout.SCROLLING }

            // Open Surah 2 (Al-Baqarah), Ayah 1 (Mushaf Page 2)
            vm.openSurah(2, 1)
            val scrollingBaqarah = waitForState(vm) {
                it.activeSurah?.surahNumber == 2 && it.readerAyahs.size == 286
            }
            assertEquals(32f, scrollingBaqarah.settings.arabicFontSizeSp, 0.01f)
            assertEquals(2, scrollingBaqarah.activeMushafPage)

            // Switch to Mushaf Mode -> must stay on Page 2 (Al-Baqarah)
            vm.setReadingLayout(QuranReadingLayout.MUSHAF)
            val mushafBaqarah = waitForState(vm) {
                it.settings.readingLayout == QuranReadingLayout.MUSHAF && it.activeMushafPage == 2
            }
            assertEquals(2, mushafBaqarah.activeMushafPage)
            assertEquals(32f, mushafBaqarah.settings.arabicFontSizeSp, 0.01f)

            // Settle Mushaf on Page 1 (Al-Fatiha) and switch back to Scrolling Mode -> must open Surah 1
            vm.onMushafPageSettled(1)
            waitForState(vm) { it.activeMushafPage == 1 && it.activeSurah?.surahNumber == 1 }

            vm.setReadingLayout(QuranReadingLayout.SCROLLING)
            val backToScrolling = waitForState(vm) {
                it.settings.readingLayout == QuranReadingLayout.SCROLLING &&
                    it.activeSurah?.surahNumber == 1 &&
                    it.readerAyahs.size == 7
            }
            assertEquals(1, backToScrolling.activeSurah?.surahNumber)
            assertEquals(32f, backToScrolling.settings.arabicFontSizeSp, 0.01f)
        } finally {
            collectorJob.cancel()
        }
    }

    // ---- 3. Compose UI Gesture & Rendering Tests (Light & Dark, Translations On/Off, Mushaf & Scrolling) ----

    @Test
    fun `scrolling reader horizontal swipe left opens Al-Baqarah, swipe right returns to Al-Fatiha, vertical scroll stays put`() {
        var currentSurahNum by mutableStateOf(1)
        var nextCalls = 0
        var prevCalls = 0

        composeTestRule.setContent {
            VelichamTheme(darkTheme = false) {
                QuranReaderScreen(
                    uiState = sampleScrollingUiState(surahNumber = currentSurahNum, withTranslation = true),
                    onBack = {},
                    onClearPendingScroll = {},
                    onUpdateLastRead = { _, _, _, _ -> },
                    onOpenLanguageLibrary = {},
                    onOpenAudioSettings = {},
                    onSetReadingLayout = {},
                    onSetDisplayMode = {},
                    onSelectSingleTranslation = {},
                    onToggleMultiTranslation = { _, _ -> },
                    onSetArabicFontSize = {},
                    onSetTranslationFontSize = {},
                    onSelectReciter = {},
                    onToggleBookmark = { _, _ -> },
                    onOpenSurah = { s, _ -> currentSurahNum = s },
                    onNavigateNextSurah = {
                        nextCalls++
                        if (currentSurahNum < 114) currentSurahNum++
                    },
                    onNavigatePreviousSurah = {
                        prevCalls++
                        if (currentSurahNum > 1) currentSurahNum--
                    },
                    onOpenMushafPage = {},
                    onOpenJuz = {},
                    onMushafPageSettled = {},
                    onSelectMushafAyah = {},
                    onSyncToPlayingAyah = {},
                    onPlayAyah = {},
                    onTogglePlayPause = {},
                    onNextAyah = {},
                    onPreviousAyah = {},
                    onStopAudio = {},
                    onRetryAudio = {},
                    onSetRepeatMode = { _, _, _ -> },
                    onDownloadSurahAudio = { _, _ -> },
                    onDeleteSurahAudio = { _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reader_surah_title").assertTextContains("1. Al-Faatiha")

        // Vertical scroll must NOT trigger Surah navigation
        composeTestRule.onNodeWithTag("reader_ayah_list").performTouchInput {
            swipeUp(startY = bottom * 0.8f, endY = top + 40f, durationMillis = 250)
        }
        composeTestRule.waitForIdle()
        assertEquals(0, nextCalls)
        assertEquals(0, prevCalls)
        assertEquals(1, currentSurahNum)

        // Horizontal swipe LEFT advances from Al-Fatiha (1) -> Al-Baqarah (2)
        composeTestRule.onNodeWithTag("reader_scrolling_viewport").performTouchInput {
            swipeLeft(startX = right * 0.85f, endX = left + width * 0.15f, durationMillis = 180)
        }
        composeTestRule.waitForIdle()
        assertEquals(1, nextCalls)
        assertEquals(2, currentSurahNum)
        composeTestRule.onNodeWithTag("reader_surah_title").assertTextContains("2. Al-Baqara")

        // Wait past debounce cooldown (advance both Compose clock and Robolectric SystemClock)
        composeTestRule.mainClock.advanceTimeBy(400L)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(400L))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reader_scrolling_viewport").performTouchInput {
            swipeRight(startX = left + width * 0.15f, endX = right * 0.85f, durationMillis = 180)
        }
        composeTestRule.waitForIdle()
        assertEquals(1, prevCalls)
        assertEquals(1, currentSurahNum)
        composeTestRule.onNodeWithTag("reader_surah_title").assertTextContains("1. Al-Faatiha")
    }

    @Test
    fun `scrolling reader Next and Previous Surah buttons work in dark mode without translations`() {
        var currentSurahNum by mutableStateOf(1)

        composeTestRule.setContent {
            VelichamTheme(darkTheme = true) {
                QuranReaderScreen(
                    uiState = sampleScrollingUiState(surahNumber = currentSurahNum, withTranslation = false),
                    onBack = {},
                    onClearPendingScroll = {},
                    onUpdateLastRead = { _, _, _, _ -> },
                    onOpenLanguageLibrary = {},
                    onOpenAudioSettings = {},
                    onSetReadingLayout = {},
                    onSetDisplayMode = {},
                    onSelectSingleTranslation = {},
                    onToggleMultiTranslation = { _, _ -> },
                    onSetArabicFontSize = {},
                    onSetTranslationFontSize = {},
                    onSelectReciter = {},
                    onToggleBookmark = { _, _ -> },
                    onOpenSurah = { s, _ -> currentSurahNum = s },
                    onNavigateNextSurah = { if (currentSurahNum < 114) currentSurahNum++ },
                    onNavigatePreviousSurah = { if (currentSurahNum > 1) currentSurahNum-- },
                    onOpenMushafPage = {},
                    onOpenJuz = {},
                    onMushafPageSettled = {},
                    onSelectMushafAyah = {},
                    onSyncToPlayingAyah = {},
                    onPlayAyah = {},
                    onTogglePlayPause = {},
                    onNextAyah = {},
                    onPreviousAyah = {},
                    onStopAudio = {},
                    onRetryAudio = {},
                    onSetRepeatMode = { _, _, _ -> },
                    onDownloadSurahAudio = { _, _ -> },
                    onDeleteSurahAudio = { _, _ -> }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reader_ayah_list").performScrollToKey("surah_footer_1")
        composeTestRule.onNodeWithTag("reader_next_surah_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(2, currentSurahNum)
        composeTestRule.onNodeWithTag("reader_surah_title").assertTextContains("2. Al-Baqara")

        composeTestRule.onNodeWithTag("reader_ayah_list").performScrollToKey("surah_footer_2")
        composeTestRule.onNodeWithTag("reader_prev_surah_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, currentSurahNum)
        composeTestRule.onNodeWithTag("reader_surah_title").assertTextContains("1. Al-Faatiha")
    }

    @Test
    fun `mushaf mode swipe left navigates from Page 1 Al-Fatiha to Page 2 Al-Baqarah without RTL reversal`() {
        var settledPage by mutableStateOf(1)

        composeTestRule.setContent {
            VelichamTheme(darkTheme = false) {
                QuranMushafReader(
                    uiState = sampleMushafUiState(activePage = settledPage),
                    onPageSettled = { settledPage = it },
                    onSelectAyah = {},
                    onPlayAyah = {},
                    onToggleBookmark = { _, _ -> },
                    onOpenPageNavigator = {},
                    onOpenTranslationSelector = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_page_1").assertIsDisplayed()

        // Swipe LEFT on Mushaf pager -> MUST advance to Page 2 (Al-Baqarah)
        composeTestRule.onNodeWithTag("mushaf_pager").performTouchInput {
            swipeLeft(startX = right * 0.85f, endX = left + width * 0.15f, durationMillis = 200)
        }
        composeTestRule.waitForIdle()
        assertEquals(2, settledPage)
        composeTestRule.onNodeWithTag("mushaf_page_2").assertIsDisplayed()

        // Swipe RIGHT on Mushaf pager -> MUST return to Page 1 (Al-Fatiha)
        composeTestRule.onNodeWithTag("mushaf_pager").performTouchInput {
            swipeRight(startX = left + width * 0.15f, endX = right * 0.85f, durationMillis = 200)
        }
        composeTestRule.waitForIdle()
        assertEquals(1, settledPage)
        composeTestRule.onNodeWithTag("mushaf_page_1").assertIsDisplayed()
    }

    // ---- Helpers ----

    private suspend fun waitForState(
        vm: QuranViewModel,
        timeoutMs: Long = 5_000L,
        predicate: (QuranUiState) -> Boolean
    ): QuranUiState {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            val current = vm.uiState.value
            if (predicate(current)) return current
            delay(25L)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val finalState = vm.uiState.value
        if (predicate(finalState)) return finalState
        throw AssertionError("Timed out after ${timeoutMs}ms waiting for QuranUiState predicate; last state=$finalState")
    }

    private fun sampleScrollingUiState(
        surahNumber: Int,
        withTranslation: Boolean
    ): QuranUiState {
        val surah = if (surahNumber == 1) {
            SurahEntity(1, "سُورَةُ ٱلْفَاتِحَةِ", "Al-Faatiha", "The Opening", "Meccan", 7, 1)
        } else {
            SurahEntity(2, "سُورَةُ البَقَرَةِ", "Al-Baqara", "The Cow", "Medinan", 286, 8)
        }
        val translation = if (withTranslation) {
            listOf(
                DownloadedTranslationDisplay(
                    editionId = "en.sahih",
                    languageName = "English",
                    nativeLanguageName = "English",
                    translatorName = "Saheeh International",
                    editionName = "Saheeh International",
                    sourceAttribution = "AlQuran Cloud",
                    direction = "ltr",
                    translatedText = "In the name of Allah, the Entirely Merciful, the Especially Merciful."
                )
            )
        } else {
            emptyList()
        }
        val ayahs = if (surahNumber == 1) {
            listOf(
                AyahDisplayItem(1, 1, 1, 1, 1, "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ", translation, false, false),
                AyahDisplayItem(2, 1, 2, 1, 1, "ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَـٰلَمِينَ", translation, false, false)
            )
        } else {
            listOf(
                AyahDisplayItem(8, 2, 1, 1, 2, "الٓمٓ", translation, false, false),
                AyahDisplayItem(9, 2, 2, 1, 2, "ذَٰلِكَ ٱلْكِتَـٰبُ لَا رَيْبَ ۛ فِيهِ ۛ هُدًى لِّلْمُتَّقِينَ", translation, false, false)
            )
        }
        return QuranUiState(
            isArabicReady = true,
            activeSurah = surah,
            readerAyahs = ayahs,
            settings = QuranReaderSettings(
                readingLayout = QuranReadingLayout.SCROLLING,
                displayMode = if (withTranslation) {
                    QuranDisplayMode.ARABIC_SINGLE_TRANSLATION
                } else {
                    QuranDisplayMode.ARABIC_ONLY
                }
            ),
            playbackState = AudioPlaybackState()
        )
    }

    private fun sampleMushafUiState(activePage: Int): QuranUiState {
        val fatihaAyah = AyahDisplayItem(1, 1, 1, 1, 1, "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ", emptyList(), false, false)
        val baqarahAyah = AyahDisplayItem(8, 2, 1, 1, 2, "الٓمٓ", emptyList(), false, false)
        val page1 = MushafPageData(
            pageNumber = 1,
            juzNumber = 1,
            primarySurahNumber = 1,
            primarySurahArabicName = "سُورَةُ ٱلْفَاتِحَةِ",
            primarySurahEnglishName = "Al-Faatiha",
            surahSections = listOf(
                MushafSurahSection(
                    surahNumber = 1,
                    surahArabicName = "سُورَةُ ٱلْفَاتِحَةِ",
                    surahEnglishName = "Al-Faatiha",
                    ayahCount = 7,
                    revelationType = "Meccan",
                    showSurahHeader = true,
                    showBismillah = false,
                    ayahs = listOf(fatihaAyah)
                )
            ),
            ayahs = listOf(fatihaAyah)
        )
        val page2 = MushafPageData(
            pageNumber = 2,
            juzNumber = 1,
            primarySurahNumber = 2,
            primarySurahArabicName = "سُورَةُ البَقَرَةِ",
            primarySurahEnglishName = "Al-Baqara",
            surahSections = listOf(
                MushafSurahSection(
                    surahNumber = 2,
                    surahArabicName = "سُورَةُ البَقَرَةِ",
                    surahEnglishName = "Al-Baqara",
                    ayahCount = 286,
                    revelationType = "Medinan",
                    showSurahHeader = true,
                    showBismillah = true,
                    ayahs = listOf(baqarahAyah)
                )
            ),
            ayahs = listOf(baqarahAyah)
        )
        return QuranUiState(
            isArabicReady = true,
            activeMushafPage = activePage,
            mushafPages = mapOf(1 to page1, 2 to page2),
            settings = QuranReaderSettings(readingLayout = QuranReadingLayout.MUSHAF)
        )
    }
}
