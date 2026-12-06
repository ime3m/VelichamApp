package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.quran.QuranPreferencesRepository
import com.example.data.quran.db.SurahEntity
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.MushafBookTheme
import com.example.domain.model.MushafPageData
import com.example.domain.model.MushafSurahSection
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranReaderSettings
import com.example.domain.model.QuranReadingLayout
import com.example.ui.screens.quran.MushafBookLayoutPolicy
import com.example.ui.screens.quran.MushafBookPalettes
import com.example.ui.screens.quran.MushafHingeMetrics
import com.example.ui.screens.quran.QuranMushafBookReader
import com.example.ui.screens.quran.QuranUiState
import com.example.ui.screens.quran.QuranViewModel
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MushafBookModeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // ---- 1. Adaptive Form-Factor & Foldable Hinge Layout Policy Tests ----

    @Test
    fun `portrait phone resolves single page layout`() {
        val spec = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 390f,
            containerHeightDp = 844f,
            containerWidthPx = 1170,
            density = 3f,
            hinge = null
        )
        assertFalse(spec.isDualPage)
        assertEquals(0f, spec.centerHingeGapDp, 0.01f)
        assertFalse(spec.isFoldableBookPosture)
    }

    @Test
    fun `wide landscape phone resolves dual page layout while compact landscape stays single page`() {
        val wideLandscape = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 844f,
            containerHeightDp = 390f,
            containerWidthPx = 2532,
            density = 3f,
            hinge = null
        )
        assertTrue(wideLandscape.isDualPage)
        assertEquals(0.5f, wideLandscape.leftPaneWeight, 0.01f)
        assertEquals(0.5f, wideLandscape.rightPaneWeight, 0.01f)

        val compactLandscape = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 560f,
            containerHeightDp = 320f,
            containerWidthPx = 1680,
            density = 3f,
            hinge = null
        )
        assertFalse(compactLandscape.isDualPage)
    }

    @Test
    fun `unfolded Galaxy Z Fold vertical hinge resolves dual page with hinge-safe center gap`() {
        // Galaxy Z Fold unfolded inner display (~768dp x 904dp, zero-width UTG crease in center)
        val flatCrease = MushafHingeMetrics(
            isSeparating = false,
            isVertical = true,
            isBookPosture = false,
            isTabletopPosture = false,
            isOccluding = false,
            hingeStartPx = 1152,
            hingeEndPx = 1152,
            hingeWidthPx = 0
        )
        val flatSpec = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 768f,
            containerHeightDp = 904f,
            containerWidthPx = 2304,
            density = 3f,
            hinge = flatCrease
        )
        assertTrue(flatSpec.isDualPage)
        assertEquals(0.5f, flatSpec.leftPaneWeight, 0.01f)
        assertEquals(0.5f, flatSpec.rightPaneWeight, 0.01f)
        assertTrue("Foldable crease must have safe center gutter", flatSpec.centerHingeGapDp >= 16f)

        // Book posture (half-opened) increases safety gutter
        val bookPosture = flatCrease.copy(isSeparating = true, isBookPosture = true)
        val bookSpec = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 768f,
            containerHeightDp = 904f,
            containerWidthPx = 2304,
            density = 3f,
            hinge = bookPosture
        )
        assertTrue(bookSpec.isDualPage)
        assertTrue(bookSpec.isFoldableBookPosture)
        assertTrue(bookSpec.centerHingeGapDp >= 22f)
    }

    @Test
    fun `unfolded Pixel Fold or dual-screen occluding hinge never obscures Arabic text`() {
        // 840dp wide at density 3f -> 2520px wide, with a 60px (20dp) physical occluding hinge
        val occludingHinge = MushafHingeMetrics(
            isSeparating = true,
            isVertical = true,
            isBookPosture = true,
            isTabletopPosture = false,
            isOccluding = true,
            hingeStartPx = 1230,
            hingeEndPx = 1290,
            hingeWidthPx = 60
        )
        val spec = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 840f,
            containerHeightDp = 720f,
            containerWidthPx = 2520,
            density = 3f,
            hinge = occludingHinge
        )
        assertTrue(spec.isDualPage)
        // Physical hinge is 20dp -> center gap must strictly exceed 20dp so text is never clipped
        assertTrue(spec.centerHingeGapDp >= 28f)
        assertEquals(1.0f, spec.leftPaneWeight + spec.rightPaneWeight, 0.001f)
    }

    @Test
    fun `tablets in portrait and landscape resolve balanced dual page spreads`() {
        val tabletPortrait = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 800f,
            containerHeightDp = 1280f,
            containerWidthPx = 1600,
            density = 2f,
            hinge = null
        )
        val tabletLandscape = MushafBookLayoutPolicy.resolveLayoutSpec(
            containerWidthDp = 1280f,
            containerHeightDp = 800f,
            containerWidthPx = 2560,
            density = 2f,
            hinge = null
        )
        assertTrue(tabletPortrait.isDualPage)
        assertTrue(tabletLandscape.isDualPage)
        assertEquals(0.5f, tabletPortrait.leftPaneWeight, 0.01f)
        assertEquals(0.5f, tabletLandscape.rightPaneWeight, 0.01f)
    }

    // ---- 2. Authentic 604-Page Madani Mushaf RTL Spread Mapping Tests ----

    @Test
    fun `604 Madani Mushaf pages map to 302 RTL spreads with odd right page and even left page`() {
        assertEquals(604, MushafBookLayoutPolicy.spreadCount(isDualPage = false))
        assertEquals(302, MushafBookLayoutPolicy.spreadCount(isDualPage = true))

        // First spread: Right = Page 1, Left = Page 2
        assertEquals(0, MushafBookLayoutPolicy.pageToPagerIndex(1, isDualPage = true))
        assertEquals(0, MushafBookLayoutPolicy.pageToPagerIndex(2, isDualPage = true))
        assertEquals(1, MushafBookLayoutPolicy.pagerIndexToRightPage(0, isDualPage = true))
        assertEquals(2, MushafBookLayoutPolicy.pagerIndexToLeftPage(0, isDualPage = true))

        // Reference spread (Surah Al-Insan / Al-Mursalat): Right = Page 579, Left = Page 580
        val spread579 = MushafBookLayoutPolicy.pageToPagerIndex(579, isDualPage = true)
        assertEquals(289, spread579)
        assertEquals(289, MushafBookLayoutPolicy.pageToPagerIndex(580, isDualPage = true))
        assertEquals(579, MushafBookLayoutPolicy.pagerIndexToRightPage(spread579, isDualPage = true))
        assertEquals(580, MushafBookLayoutPolicy.pagerIndexToLeftPage(spread579, isDualPage = true))
        assertTrue(MushafBookLayoutPolicy.spreadContainsPage(spread579, 579, isDualPage = true))
        assertTrue(MushafBookLayoutPolicy.spreadContainsPage(spread579, 580, isDualPage = true))
        assertFalse(MushafBookLayoutPolicy.spreadContainsPage(spread579, 581, isDualPage = true))

        // Final spread: Right = Page 603, Left = Page 604
        assertEquals(301, MushafBookLayoutPolicy.pageToPagerIndex(604, isDualPage = true))
        assertEquals(603, MushafBookLayoutPolicy.pagerIndexToRightPage(301, isDualPage = true))
        assertEquals(604, MushafBookLayoutPolicy.pagerIndexToLeftPage(301, isDualPage = true))

        // Single-page mode leaves leftPage null and maps 1:1 for all 604 pages
        for (page in 1..QuranCatalog.TOTAL_MUSHAF_PAGES) {
            val singleIdx = MushafBookLayoutPolicy.pageToPagerIndex(page, isDualPage = false)
            assertEquals(page, MushafBookLayoutPolicy.pagerIndexToRightPage(singleIdx, isDualPage = false))
            assertNull(MushafBookLayoutPolicy.pagerIndexToLeftPage(singleIdx, isDualPage = false))

            val dualIdx = MushafBookLayoutPolicy.pageToPagerIndex(page, isDualPage = true)
            assertTrue(MushafBookLayoutPolicy.spreadContainsPage(dualIdx, page, isDualPage = true))
        }
    }

    @Test
    fun `light sepia and dark Mushaf Book themes provide distinct reading surfaces`() {
        val light = MushafBookPalettes.forTheme(MushafBookTheme.LIGHT)
        val sepia = MushafBookPalettes.forTheme(MushafBookTheme.SEPIA)
        val dark = MushafBookPalettes.forTheme(MushafBookTheme.DARK)

        assertFalse(light.isDark)
        assertFalse(sepia.isDark)
        assertTrue(dark.isDark)
        assertNotEquals(light.pageSurface, sepia.pageSurface)
        assertNotEquals(sepia.pageSurface, dark.pageSurface)
        assertNotEquals(light.arabicInk, dark.arabicInk)
    }

    // ---- 3. Persistence & ViewModel Mode-Switching Tests ----

    @Test
    fun `preferences persist MUSHAF_BOOK layout and Light Sepia Dark book themes`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = QuranPreferencesRepository(app)

        repo.setReadingLayout(QuranReadingLayout.MUSHAF_BOOK)
        repo.setMushafBookTheme(MushafBookTheme.SEPIA)
        val savedSepia = repo.settingsFlow.first()
        assertEquals(QuranReadingLayout.MUSHAF_BOOK, savedSepia.readingLayout)
        assertEquals(MushafBookTheme.SEPIA, savedSepia.mushafBookTheme)

        repo.setMushafBookTheme(MushafBookTheme.DARK)
        val savedDark = repo.settingsFlow.first()
        assertEquals(MushafBookTheme.DARK, savedDark.mushafBookTheme)

        // Restore defaults cleanly
        repo.setMushafBookTheme(MushafBookTheme.LIGHT)
        repo.setReadingLayout(QuranReadingLayout.MUSHAF)
    }

    @Test
    fun `QuranViewModel preloads both pages of a dual spread and preserves page across mode switches`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        com.example.data.quran.QuranAudioRuntime.getRepository(app).ensureArabicQuranLoaded()
        val vm = QuranViewModel(app)
        val collector = launch { vm.uiState.collect {} }

        try {
            waitForCondition { vm.uiState.value.isArabicReady && vm.uiState.value.surahs.size == 114 }

            vm.setReadingLayout(QuranReadingLayout.MUSHAF_BOOK)
            vm.openMushafPage(579)

            waitForCondition {
                val state = vm.uiState.value
                state.settings.readingLayout == QuranReadingLayout.MUSHAF_BOOK &&
                    state.activeMushafPage == 579 &&
                    state.mushafPages.containsKey(579) &&
                    state.mushafPages.containsKey(580)
            }

            // Both right page (579) and left page (580) of the dual spread are loaded offline from Room
            val state = vm.uiState.value
            assertTrue(state.mushafPages[579]?.ayahs?.isNotEmpty() == true)
            assertTrue(state.mushafPages[580]?.ayahs?.isNotEmpty() == true)

            // Switching from Book Mode -> Classic Mushaf preserves exact page 579
            vm.setReadingLayout(QuranReadingLayout.MUSHAF)
            waitForCondition { vm.uiState.value.settings.readingLayout == QuranReadingLayout.MUSHAF }
            assertEquals(579, vm.uiState.value.activeMushafPage)

            // Switching from Mushaf -> Scrolling preserves Surah on page 579 (Surah 76 Al-Insan)
            vm.setReadingLayout(QuranReadingLayout.SCROLLING)
            waitForCondition { vm.uiState.value.settings.readingLayout == QuranReadingLayout.SCROLLING }
            assertEquals(76, vm.uiState.value.activeSurah?.surahNumber)
        } finally {
            collector.cancel()
        }
    }

    // ---- 4. Compose UI Adaptive Rendering Tests (Phone vs Foldable/Tablet) ----

    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h920dp")
    fun `Mushaf Book UI renders dual pages with spine and toolbar on unfolded foldable width`() {
        val sampleState = buildSampleBookUiState(activePage = 579)
        var navOpened = false
        var settingsOpened = false

        composeTestRule.setContent {
            VelichamTheme {
                Box(modifier = Modifier.size(width = 768.dp, height = 900.dp)) {
                    QuranMushafBookReader(
                        uiState = sampleState,
                        onBack = {},
                        onPageSettled = {},
                        onSelectLayout = {},
                        onSelectBookTheme = {},
                        onOpenNavigator = { navOpened = true },
                        onOpenSettings = { settingsOpened = true },
                        onOpenLanguageLibrary = {},
                        onSearchQueryChange = {},
                        onOpenSurah = { _, _ -> },
                        onInspectAyah = {},
                        onPlayAyah = {},
                        onTogglePlayPause = {},
                        onNextAyah = {},
                        onPreviousAyah = {},
                        onStopAudio = {},
                        onToggleBookmark = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_dual_spread_579_580").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_book_leaf_579").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_book_leaf_580").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_book_spine_579_580").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_book_side_toolbar").assertIsDisplayed()

        composeTestRule.onNodeWithTag("book_toolbar_navigation").performClick()
        composeTestRule.onNodeWithTag("book_toolbar_settings").performClick()
        composeTestRule.waitForIdle()
        assertTrue(navOpened)
        assertTrue(settingsOpened)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h844dp")
    fun `Mushaf Book UI renders single page on portrait phone width`() {
        val sampleState = buildSampleBookUiState(activePage = 579)

        composeTestRule.setContent {
            VelichamTheme {
                Box(modifier = Modifier.size(width = 390.dp, height = 820.dp)) {
                    QuranMushafBookReader(
                        uiState = sampleState,
                        onBack = {},
                        onPageSettled = {},
                        onSelectLayout = {},
                        onSelectBookTheme = {},
                        onOpenNavigator = {},
                        onOpenSettings = {},
                        onOpenLanguageLibrary = {},
                        onSearchQueryChange = {},
                        onOpenSurah = { _, _ -> },
                        onInspectAyah = {},
                        onPlayAyah = {},
                        onTogglePlayPause = {},
                        onNextAyah = {},
                        onPreviousAyah = {},
                        onStopAudio = {},
                        onToggleBookmark = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mushaf_single_page_579").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_book_leaf_579").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mushaf_book_side_toolbar").assertIsDisplayed()
    }

    private fun buildSampleBookUiState(activePage: Int): QuranUiState {
        val surah76 = SurahEntity(76, "سورة الإنسان", "Al-Insaan", "Man", "Medinan", 31, 5592)
        val surah77 = SurahEntity(77, "سورة المرسلات", "Al-Mursalaat", "The Emissaries", "Meccan", 50, 5623)
        val ayah579 = AyahDisplayItem(
            globalNumber = 5597,
            surahNumber = 76,
            ayahNumberInSurah = 6,
            juz = 29,
            page = 579,
            arabicText = "عَيْنًا يَشْرَبُ بِهَا عِبَادُ ٱللَّهِ يُفَجِّرُونَهَا تَفْجِيرًا",
            translations = emptyList(),
            isBookmarked = false,
            isAudioDownloadedForReciter = false
        )
        val ayah580 = AyahDisplayItem(
            globalNumber = 5623,
            surahNumber = 77,
            ayahNumberInSurah = 1,
            juz = 29,
            page = 580,
            arabicText = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ وَٱلْمُرْسَلَٰتِ عُرْفًا",
            translations = emptyList(),
            isBookmarked = false,
            isAudioDownloadedForReciter = false
        )
        val page579 = MushafPageData(
            pageNumber = 579,
            juzNumber = 29,
            primarySurahNumber = 76,
            primarySurahArabicName = surah76.arabicName,
            primarySurahEnglishName = surah76.englishName,
            surahSections = listOf(
                MushafSurahSection(
                    surahNumber = 76,
                    surahArabicName = surah76.arabicName,
                    surahEnglishName = surah76.englishName,
                    ayahCount = 31,
                    revelationType = "Medinan",
                    showSurahHeader = false,
                    showBismillah = false,
                    ayahs = listOf(ayah579)
                )
            ),
            ayahs = listOf(ayah579)
        )
        val page580 = MushafPageData(
            pageNumber = 580,
            juzNumber = 29,
            primarySurahNumber = 77,
            primarySurahArabicName = surah77.arabicName,
            primarySurahEnglishName = surah77.englishName,
            surahSections = listOf(
                MushafSurahSection(
                    surahNumber = 77,
                    surahArabicName = surah77.arabicName,
                    surahEnglishName = surah77.englishName,
                    ayahCount = 50,
                    revelationType = "Meccan",
                    showSurahHeader = true,
                    showBismillah = true,
                    ayahs = listOf(ayah580)
                )
            ),
            ayahs = listOf(ayah580)
        )
        return QuranUiState(
            isArabicReady = true,
            surahs = listOf(surah76, surah77),
            settings = QuranReaderSettings(
                readingLayout = QuranReadingLayout.MUSHAF_BOOK,
                mushafBookTheme = MushafBookTheme.LIGHT
            ),
            activeSurah = surah76,
            activeMushafPage = activePage,
            mushafPages = mapOf(579 to page579, 580 to page580)
        )
    }

    private suspend fun waitForCondition(
        timeoutMs: Long = 10_000L,
        predicate: () -> Boolean
    ) {
        val start = System.currentTimeMillis()
        while (!predicate()) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            if (System.currentTimeMillis() - start > timeoutMs) {
                throw AssertionError("Timed out waiting for condition after ${timeoutMs}ms")
            }
            delay(40L)
        }
    }
}
