package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PreferencesRepository
import com.example.data.quran.QuranAudioRuntime
import com.example.data.quran.QuranPreferencesRepository
import com.example.data.quran.db.AyahTranslationEntity
import com.example.data.quran.db.QuranDatabase
import com.example.data.quran.db.TranslationPackageEntity
import com.example.data.reminders.DailyReminderRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.LanguageGroup
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.TranslationEditionCatalogItem
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserPreferences
import com.example.localization.AppLocaleManager
import com.example.localization.ProvideAppLanguage
import com.example.localization.ReligiousTranslationResolver
import com.example.notifications.DailyReminderReceiver
import com.example.notifications.DailyReminderStateStore
import com.example.sharing.VelichamShareCardRenderer
import com.example.sharing.VelichamShareContentFactory
import com.example.sharing.VelichamShareFormatter
import com.example.ui.VelichamUiState
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TranslationUpgradeConfirmationDialog
import com.example.ui.screens.quran.QuranViewModel
import com.example.ui.screens.reminders.DailyRemindersScreen
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DualLanguagePreferencesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var quranPrefsRepo: QuranPreferencesRepository
    private lateinit var bukhari6406: DailyIslamicReminder
    private lateinit var quranReflection: DailyIslamicReminder
    private lateinit var tempPicturesRoot: File

    @Before
    fun setUp() = runBlocking {
        runCatching {
            val cacheField = FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        }
        app = ApplicationProvider.getApplicationContext()
        prefsRepo = PreferencesRepository(app)
        quranPrefsRepo = QuranPreferencesRepository(app)
        prefsRepo.clearAllForTesting()
        AppLocaleManager.clearForTesting(app)
        DailyReminderStateStore.clearAllForTesting(app)
        tempPicturesRoot = File(app.cacheDir, "dual_lang_gallery_${System.nanoTime()}").apply { mkdirs() }

        val repo = DailyReminderRepository(app)
        repo.ensureOfflineSeeded()
        val all = repo.observeReminders().first()
        bukhari6406 = all.first { it.id == "h_bukhari_6406" }
        quranReflection = all.first { it.id == "q_2_186" }
    }

    @After
    fun tearDown(): Unit = runBlocking {
        prefsRepo.clearAllForTesting()
        AppLocaleManager.clearForTesting(app)
        tempPicturesRoot.deleteRecursively()
    }

    @Test
    fun `translation language catalog is built dynamically from catalog with South Indian first then English and others`() {
        // Real catalog check
        val liveLanguages = TranslationLanguageCatalog.allLanguages
        assertTrue(liveLanguages.isNotEmpty())
        assertEquals(listOf("ml", "ta"), TranslationLanguageCatalog.southIndianLanguages.map { it.code })
        assertEquals("മലയാളം", liveLanguages[0].nativeName)
        assertEquals("தமிழ்", liveLanguages[1].nativeName)
        assertEquals("en", liveLanguages[2].code)
        assertFalse("Arabic must not be offered as a translation language", liveLanguages.any { it.code == "ar" })

        // Dynamic catalog expansion check: if Telugu and Kannada editions are added to catalog,
        // they automatically appear right after Malayalam and Tamil before English!
        val syntheticCatalog = QuranCatalog.translationEditions + listOf(
            TranslationEditionCatalogItem(
                editionId = "kn.kannada",
                languageCode = "kn",
                languageName = "Kannada",
                nativeLanguageName = "ಕನ್ನಡ",
                translatorName = "Reviewed Kannada",
                editionName = "Kannada Translation",
                sourceAttribution = "Verified",
                direction = "ltr",
                estimatedSizeBytes = 1_200_000L
            ),
            TranslationEditionCatalogItem(
                editionId = "te.telugu",
                languageCode = "te",
                languageName = "Telugu",
                nativeLanguageName = "తెలుగు",
                translatorName = "Reviewed Telugu",
                editionName = "Telugu Translation",
                sourceAttribution = "Verified",
                direction = "ltr",
                estimatedSizeBytes = 1_200_000L
            )
        )
        val expanded = TranslationLanguageCatalog.buildFromCatalog(syntheticCatalog)
        assertEquals(
            listOf("ml", "ta", "te", "kn", "en"),
            expanded.take(5).map { it.code }
        )
        assertEquals(
            listOf("മലയാളം", "தமிழ்", "తెలుగు", "ಕನ್ನಡ", "English"),
            expanded.take(5).map { it.nativeName }
        )
        assertEquals(
            listOf(LanguageGroup.SOUTH_INDIAN, LanguageGroup.SOUTH_INDIAN, LanguageGroup.SOUTH_INDIAN, LanguageGroup.SOUTH_INDIAN, LanguageGroup.GLOBAL),
            expanded.take(5).map { it.group }
        )
    }

    @Test
    fun `first launch shows both choices on one screen with English Recommended preselected and single Continue button`() {
        var confirmedApp: AppLanguage? = null
        var confirmedTranslation: TranslationLanguage? = null

        composeTestRule.setContent {
            VelichamTheme {
                LanguageSelectionScreen(
                    onConfirmLanguages = { appLang, trLang ->
                        confirmedApp = appLang
                        confirmedTranslation = trLang
                    },
                    deviceLocale = Locale.US
                )
            }
        }
        composeTestRule.waitForIdle()

        // Both sections visible on the same screen with "English (Recommended)" preselected
        composeTestRule.onNodeWithTag("onboarding_app_language_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("App language").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_selected_app_language", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Translation language").assertIsDisplayed()
        composeTestRule.onNodeWithTag("translation_language_option_ml").assertIsDisplayed()
        composeTestRule.onNodeWithTag("translation_language_option_ta").assertIsDisplayed()

        // Pick Malayalam as Translation language while leaving App language at English (Recommended)
        composeTestRule.onNodeWithTag("translation_language_option_ml").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("language_confirm_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppLanguage.ENGLISH, confirmedApp)
        assertEquals(TranslationLanguageCatalog.MALAYALAM, confirmedTranslation)
    }

    @Test
    fun `English app language with Malayalam translation matches screenshot across Daily Reflections Sharing and Notifications`() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        prefsRepo.setInitialLanguages(AppLanguage.ENGLISH, TranslationLanguageCatalog.MALAYALAM)
        val persisted = prefsRepo.preferencesFlow.first()
        assertEquals(AppLanguage.ENGLISH, persisted.appLanguage)
        assertEquals(TranslationLanguageCatalog.MALAYALAM, persisted.translationLanguage)
        assertTrue(persisted.hasCompletedLanguagePicker)
        assertTrue(persisted.showMeanings)

        val state = VelichamUiState(
            isReady = true,
            preferences = persisted.copy(
                dailyReminder = DailyReminderPreferences(enabled = true, hour = 7, minute = 30)
            ),
            todayReminder = bukhari6406,
            allReminders = listOf(bukhari6406, quranReflection)
        )

        // 1. Daily Reflections UI: English header/buttons/title + verbatim Arabic + "MALAYALAM MEANING" + Malayalam meaning
        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    DailyRemindersScreen(
                        uiState = state,
                        onBack = {},
                        onToggleDailyReminder = {},
                        onSetReminderTime = { _, _ -> },
                        onToggleBookmark = {},
                        onSyncMoreReminders = {},
                        onSendTestReminder = {},
                        onRequestNotificationPermission = {},
                        onOpenQuranVerse = { _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Daily Reflections").assertIsDisplayed()
        composeTestRule.onNodeWithText("Words Heavy on the Scale").assertIsDisplayed()
        composeTestRule.onNodeWithText(bukhari6406.arabicText).assertIsDisplayed()
        composeTestRule.onNodeWithText("MALAYALAM MEANING").assertIsDisplayed()
        composeTestRule.onNodeWithText(bukhari6406.malayalamMeaning).assertIsDisplayed()
        composeTestRule.onNodeWithText(bukhari6406.englishMeaning).assertDoesNotExist()
        composeTestRule.onNodeWithTag("daily_reminders_lazy_column")
            .performScrollToNode(hasTestTag("daily_reminder_preview_button"))
        composeTestRule.onNodeWithText("Preview").assertIsDisplayed()

        // 2. Sharing (Share as Text + Share as Image + Save Image): English labels/title + Arabic + Malayalam meaning
        val enCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        val shareContent = VelichamShareContentFactory.fromDailyReminder(
            context = enCtx,
            reminder = bukhari6406,
            appLanguage = AppLanguage.ENGLISH,
            translationLanguage = TranslationLanguageCatalog.MALAYALAM,
            showMeanings = true
        )
        assertEquals("Words Heavy on the Scale", shareContent.title)
        assertEquals(bukhari6406.arabicText, shareContent.arabicText)
        assertEquals(listOf(TranslationLanguageCatalog.MALAYALAM), shareContent.visibleTranslations.map { it.language })

        val plainText = VelichamShareFormatter.formatAsPlainText(shareContent, enCtx)
        assertTrue(plainText.startsWith("Words Heavy on the Scale\n\n"))
        assertTrue(plainText.contains(bukhari6406.arabicText))
        assertTrue(plainText.contains("Malayalam:\n${bukhari6406.malayalamMeaning}"))
        assertFalse("English meaning must not leak when Malayalam translation is selected", plainText.contains(bukhari6406.englishMeaning))
        assertTrue(plainText.endsWith("Shared from VELICHAM"))

        val rendered = VelichamShareCardRenderer.renderCardBitmap(enCtx, shareContent)
        try {
            assertEquals("Words Heavy on the Scale", rendered.renderedTitle)
            assertEquals(listOf("MALAYALAM MEANING"), rendered.renderedTranslationHeadings)
            assertEquals(listOf(TranslationLanguageCatalog.MALAYALAM), rendered.includedLanguages)
            assertTrue(rendered.contentBottomY + 40 <= rendered.footerTopY)
        } finally {
            rendered.bitmap.recycle()
        }

        val saved = VelichamShareCardRenderer.saveToGallery(
            context = enCtx,
            content = shareContent,
            legacyBasePicturesDirOverride = tempPicturesRoot
        )
        val decoded = BitmapFactory.decodeFile(saved.legacyFilePath!!)
        assertNotNull(decoded)
        assertEquals(1080, decoded.width)
        decoded.recycle()

        // 3. Notifications: English label/title + Arabic + Malayalam meaning
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = shadowOf(notifManager)
        val dateKey = "2026-12-03"
        val expectedDaily = DailyReminderRepository(app).getReminderForDateBlocking(java.time.LocalDate.parse(dateKey))!!
        DailyReminderReceiver().onReceive(
            app,
            Intent(app, DailyReminderReceiver::class.java).apply {
                action = DailyReminderReceiver.ACTION_DAILY_REMINDER
                putExtra(DailyReminderReceiver.EXTRA_TARGET_DATE_KEY, dateKey)
                putExtra(DailyReminderReceiver.EXTRA_IS_TEST, true)
            }
        )
        val notif = shadowNotif.allNotifications.last()
        val notifTitle = notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val notifBigText = notif.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue("Notification title must use English App language", notifTitle.contains("Preview"))
        assertTrue(notifBigText.contains(expectedDaily.arabicText))
        assertTrue("Notification body must use Malayalam Translation language", notifBigText.contains(expectedDaily.malayalamMeaning))
        assertFalse("Notification must not leak English meaning", notifBigText.contains(expectedDaily.englishMeaning))
        notifManager.cancelAll()
    }

    @Test
    fun `changing only translation language keeps menus in English and preserves Quran reading position`() = runBlocking {
        // Seed Quran Arabic + Malayalam & English packages
        val quranRepo = QuranAudioRuntime.getRepository(app)
        quranRepo.ensureArabicQuranLoaded()
        val dao = QuranDatabase.getInstance(app).quranDao()
        val mlEdition = QuranCatalog.translationEditions.first { it.editionId == "ml.abdulhameed" }
        val enEdition = QuranCatalog.translationEditions.first { it.editionId == "en.sahih" }
        val ayah25 = dao.getArabicAyah(2, 5)!!

        dao.insertPackage(
            TranslationPackageEntity(
                editionId = mlEdition.editionId,
                languageCode = mlEdition.languageCode,
                languageName = mlEdition.languageName,
                nativeLanguageName = mlEdition.nativeLanguageName,
                translatorName = mlEdition.translatorName,
                editionName = mlEdition.editionName,
                sourceAttribution = mlEdition.sourceAttribution,
                direction = mlEdition.direction,
                downloadedAtMillis = 1L,
                sizeBytes = 1024L,
                ayahCount = 1
            )
        )
        dao.insertTranslationAyahs(
            listOf(
                AyahTranslationEntity(
                    editionId = mlEdition.editionId,
                    globalNumber = ayah25.globalNumber,
                    surahNumber = 2,
                    ayahNumberInSurah = 5,
                    translatedText = "അവരത്രെ തങ്ങളുടെ രക്ഷിതാവിങ്കൽ നിന്നുള്ള നേർമാർഗ്ഗത്തിലുള്ളവർ."
                )
            )
        )
        dao.insertPackage(
            TranslationPackageEntity(
                editionId = enEdition.editionId,
                languageCode = enEdition.languageCode,
                languageName = enEdition.languageName,
                nativeLanguageName = enEdition.nativeLanguageName,
                translatorName = enEdition.translatorName,
                editionName = enEdition.editionName,
                sourceAttribution = enEdition.sourceAttribution,
                direction = enEdition.direction,
                downloadedAtMillis = 2L,
                sizeBytes = 1024L,
                ayahCount = 1
            )
        )
        dao.insertTranslationAyahs(
            listOf(
                AyahTranslationEntity(
                    editionId = enEdition.editionId,
                    globalNumber = ayah25.globalNumber,
                    surahNumber = 2,
                    ayahNumberInSurah = 5,
                    translatedText = "Those are upon [right] guidance from their Lord."
                )
            )
        )

        prefsRepo.setInitialLanguages(AppLanguage.ENGLISH, TranslationLanguageCatalog.MALAYALAM)
        val quranVm = QuranViewModel(app)
        val collectJob = launch { quranVm.uiState.collect() }

        quranVm.openSurah(2, 5)
        awaitCondition {
            val s = quranVm.uiState.value
            s.appLanguage == AppLanguage.ENGLISH &&
                s.translationLanguage == TranslationLanguageCatalog.MALAYALAM &&
                s.readerAyahs.firstOrNull { it.ayahNumberInSurah == 5 }?.translations?.map { it.editionId } == listOf("ml.abdulhameed")
        }

        // 1. Change ONLY Translation language: Malayalam -> English
        prefsRepo.setTranslationLanguage(TranslationLanguageCatalog.ENGLISH)
        awaitCondition {
            val s = quranVm.uiState.value
            s.translationLanguage == TranslationLanguageCatalog.ENGLISH &&
                s.readerAyahs.firstOrNull { it.ayahNumberInSurah == 5 }?.translations?.map { it.editionId } == listOf("en.sahih")
        }
        assertEquals(AppLanguage.ENGLISH, quranVm.uiState.value.appLanguage)
        assertEquals(2, quranVm.uiState.value.activeSurah?.surahNumber)
        assertEquals(ayah25.page, quranVm.uiState.value.activeMushafPage)

        // 2. Change ONLY Translation language: English -> Tamil (missing in Daily Reflections & not downloaded in Quran)
        prefsRepo.setTranslationLanguage(TranslationLanguageCatalog.TAMIL)
        awaitCondition {
            val s = quranVm.uiState.value
            s.translationLanguage == TranslationLanguageCatalog.TAMIL &&
                s.readerAyahs.firstOrNull { it.ayahNumberInSurah == 5 }?.translations?.isEmpty() == true
        }
        assertEquals(AppLanguage.ENGLISH, quranVm.uiState.value.appLanguage)
        assertEquals(2, quranVm.uiState.value.activeSurah?.surahNumber)
        assertEquals(ayah25.page, quranVm.uiState.value.activeMushafPage)

        // Daily Reflections availability notice is shown in English (App language) naming தமிழ் (Translation language)
        val enCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        val missingResolved = ReligiousTranslationResolver.resolveDailyReflection(
            reminder = bukhari6406,
            translationLanguage = TranslationLanguageCatalog.TAMIL,
            showMeanings = true
        )
        assertTrue(missingResolved.visibleTranslations.isEmpty())
        assertEquals(TranslationLanguageCatalog.TAMIL, missingResolved.unavailableSelectedLanguage)
        val notice = enCtx.getString(R.string.translation_unavailable_for_lang, missingResolved.unavailableSelectedLanguage!!.nativeName)
        assertTrue("English notice must name தமிழ்", notice.contains("தமிழ்"))
        assertTrue("Notice must be in English App language", notice.contains("not yet available"))

        // 3. Change ONLY App language: English -> Hindi while Translation language is Malayalam -> Malayalam meaning stays unchanged!
        prefsRepo.setTranslationLanguage(TranslationLanguageCatalog.MALAYALAM)
        awaitCondition {
            quranVm.uiState.value.readerAyahs.firstOrNull { it.ayahNumberInSurah == 5 }
                ?.translations?.map { it.editionId } == listOf("ml.abdulhameed")
        }
        prefsRepo.setAppLanguage(AppLanguage.HINDI)
        awaitCondition { quranVm.uiState.value.appLanguage == AppLanguage.HINDI }

        val afterAppLangOnlyChange = quranVm.uiState.value
        assertEquals(AppLanguage.HINDI, afterAppLangOnlyChange.appLanguage)
        assertEquals(TranslationLanguageCatalog.MALAYALAM, afterAppLangOnlyChange.translationLanguage)
        assertEquals(2, afterAppLangOnlyChange.activeSurah?.surahNumber)
        assertEquals(ayah25.page, afterAppLangOnlyChange.activeMushafPage)
        assertEquals(
            listOf("ml.abdulhameed"),
            afterAppLangOnlyChange.readerAyahs.first { it.ayahNumberInSurah == 5 }.translations.map { it.editionId }
        )

        // Clean up
        dao.deleteTranslationPackage(mlEdition.editionId)
        dao.deleteTranslationPackage(enEdition.editionId)
        collectJob.cancel()
    }

    @Test
    fun `upgrade migrations preserve appLanguage Arabic-only single translation and prompt on multiple legacy translations`() = runBlocking {
        // Case A: Existing user with single legacy translation (only Malayalam enabled in Daily Reflections)
        prefsRepo.clearAllForTesting()
        prefsRepo.setDailyReminderShowEnglish(false)
        prefsRepo.setDailyReminderShowMalayalam(true)

        val singleLegacy = prefsRepo.preferencesFlow.first()
        assertTrue(singleLegacy.hasCompletedLanguagePicker)
        assertEquals(AppLanguage.ENGLISH, singleLegacy.appLanguage)
        assertEquals(TranslationLanguageCatalog.MALAYALAM, singleLegacy.translationLanguage)
        assertTrue(singleLegacy.showMeanings)
        assertFalse("Single legacy translation must auto-select without confirmation dialog", singleLegacy.needsTranslationConfirmation)

        // Case B: Existing user with Arabic-only preference (both legacy toggles off)
        prefsRepo.clearAllForTesting()
        prefsRepo.setDailyReminderShowEnglish(false)
        prefsRepo.setDailyReminderShowMalayalam(false)

        val arabicOnlyLegacy = prefsRepo.preferencesFlow.first()
        assertTrue(arabicOnlyLegacy.hasCompletedLanguagePicker)
        assertFalse("Arabic-only preference must be preserved on upgrade", arabicOnlyLegacy.showMeanings)
        assertFalse(arabicOnlyLegacy.needsTranslationConfirmation)

        // Case C: Existing user with Quran Arabic-only mode
        prefsRepo.clearAllForTesting()
        quranPrefsRepo.setDisplayMode(QuranDisplayMode.ARABIC_ONLY)

        val quranArabicOnly = prefsRepo.preferencesFlow.first()
        assertFalse("Quran Arabic-only display mode must preserve showMeanings = false", quranArabicOnly.showMeanings)
        assertFalse(quranArabicOnly.needsTranslationConfirmation)

        // Case D: Existing user with 2+ legacy translations enabled (both English & Malayalam) -> asks to confirm
        prefsRepo.clearAllForTesting()
        prefsRepo.setDailyReminderShowEnglish(true)
        prefsRepo.setDailyReminderShowMalayalam(true)

        val multiLegacy = prefsRepo.preferencesFlow.first()
        assertTrue(multiLegacy.hasCompletedLanguagePicker)
        assertTrue(multiLegacy.showMeanings)
        assertTrue("Multiple legacy translations must prompt user to confirm preferred single translation", multiLegacy.needsTranslationConfirmation)
        assertEquals(
            listOf(TranslationLanguageCatalog.MALAYALAM, TranslationLanguageCatalog.ENGLISH),
            multiLegacy.pendingTranslationCandidates
        )

        // Verify confirmation dialog lets user pick Malayalam and clears confirmation flag
        var confirmedChoice: TranslationLanguage? = null
        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    TranslationUpgradeConfirmationDialog(
                        candidates = multiLegacy.pendingTranslationCandidates,
                        currentSelection = multiLegacy.translationLanguage,
                        onConfirmLanguage = { confirmedChoice = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("translation_upgrade_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("upgrade_translation_option_ml").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(TranslationLanguageCatalog.MALAYALAM, confirmedChoice)

        prefsRepo.setTranslationLanguage(confirmedChoice!!)
        val afterConfirm = prefsRepo.preferencesFlow.first()
        assertFalse(afterConfirm.needsTranslationConfirmation)
        assertEquals(TranslationLanguageCatalog.MALAYALAM, afterConfirm.translationLanguage)
        assertEquals(AppLanguage.ENGLISH, afterConfirm.appLanguage)
    }

    @Test
    fun `SettingsScreen edits App language and Translation language independently`() {
        var pickedAppLang: AppLanguage? = null
        var pickedTranslationLang: TranslationLanguage? = null
        val state = VelichamUiState(
            isReady = true,
            preferences = UserPreferences(
                appLanguage = AppLanguage.ENGLISH,
                translationLanguage = TranslationLanguageCatalog.MALAYALAM,
                showMeanings = true
            )
        )

        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    SettingsScreen(
                        uiState = state,
                        onRequestGps = {},
                        onOpenLocationPicker = {},
                        onSelectCalculationMethod = {},
                        onToggleAutoMethod = {},
                        onSelectAsrSchool = {},
                        onToggle24HourFormat = {},
                        onToggleNotifications = {},
                        onSelectLeadMinutes = {},
                        onTogglePrayerNotification = { _, _ -> },
                        onOpenPrayerNotifications = {},
                        onSelectAppLanguage = { pickedAppLang = it },
                        onSelectTranslationLanguage = { pickedTranslationLang = it },
                        onToggleShowMeanings = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Open Translation language dialog and pick Tamil without touching App language
        composeTestRule.onNodeWithTag("settings_translation_language_row")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_translation_language_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_translation_option_ta").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(TranslationLanguageCatalog.TAMIL, pickedTranslationLang)
        assertEquals(null, pickedAppLang)

        // Now open App language dialog and pick Hindi without touching Translation language
        composeTestRule.onNodeWithTag("settings_language_row")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_language_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_language_option_hi").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppLanguage.HINDI, pickedAppLang)
        assertEquals(TranslationLanguageCatalog.TAMIL, pickedTranslationLang)
    }

    @Test
    fun `both language preferences persist offline across repository and sync cache reload`() = runBlocking {
        prefsRepo.setInitialLanguages(AppLanguage.ENGLISH, TranslationLanguageCatalog.MALAYALAM)
        // Re-instantiate PreferencesRepository to simulate app relaunch
        val reloadedRepo = PreferencesRepository(app)
        val reloaded = reloadedRepo.preferencesFlow.first()
        assertEquals(AppLanguage.ENGLISH, reloaded.appLanguage)
        assertEquals(TranslationLanguageCatalog.MALAYALAM, reloaded.translationLanguage)
        assertTrue(reloaded.hasCompletedLanguagePicker)
        assertEquals(AppLanguage.ENGLISH, AppLocaleManager.getSavedLanguageSync(app))
        assertEquals(TranslationLanguageCatalog.MALAYALAM, AppLocaleManager.getSavedTranslationLanguageSync(app))

        // Change ONLY App language -> reloaded translation language remains Malayalam
        reloadedRepo.setAppLanguage(AppLanguage.TAMIL)
        val reloadedAfterAppChange = PreferencesRepository(app).preferencesFlow.first()
        assertEquals(AppLanguage.TAMIL, reloadedAfterAppChange.appLanguage)
        assertEquals(TranslationLanguageCatalog.MALAYALAM, reloadedAfterAppChange.translationLanguage)
        assertEquals(AppLanguage.TAMIL, AppLocaleManager.getSavedLanguageSync(app))
        assertEquals(TranslationLanguageCatalog.MALAYALAM, AppLocaleManager.getSavedTranslationLanguageSync(app))
    }

    private suspend fun awaitCondition(
        timeoutMs: Long = 8_000L,
        predicate: () -> Boolean
    ) {
        val start = System.currentTimeMillis()
        while (true) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            if (predicate()) return
            if (System.currentTimeMillis() - start > timeoutMs) {
                throw AssertionError("Timed out waiting for condition")
            }
            delay(25L)
        }
    }
}
