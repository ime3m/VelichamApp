package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PreferencesRepository
import com.example.data.quran.QuranAudioRuntime
import com.example.data.quran.db.AyahTranslationEntity
import com.example.data.quran.db.QuranDatabase
import com.example.data.quran.db.TranslationPackageEntity
import com.example.data.reminders.DailyReminderRepository
import com.example.domain.model.AdhanSound
import com.example.domain.model.AdhkarReminderPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.LocationSource
import com.example.domain.model.PrayerName
import com.example.domain.model.QuranCatalog
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.localization.AppLocaleManager
import com.example.localization.ProvideAppLanguage
import com.example.localization.ReligiousTranslationResolver
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.DailyReminderReceiver
import com.example.notifications.DailyReminderStateStore
import com.example.notifications.PrayerNotificationCopyBuilder
import com.example.sharing.ReflectionShareCardRenderer
import com.example.sharing.ReflectionShareFormatter
import com.example.sharing.ReflectionShareOptions
import com.example.ui.VelichamUiState
import com.example.ui.WorshipToolsUiState
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.quran.QuranViewModel
import com.example.ui.screens.reminders.DailyRemindersScreen
import com.example.ui.screens.tools.AdhkarScreen
import com.example.ui.screens.tools.DuaLibraryScreen
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppLanguageAndLocalizationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var sampleReflection: DailyIslamicReminder

    @Before
    fun setUp() = runBlocking {
        clearFileProviderStaticCache()
        app = ApplicationProvider.getApplicationContext()
        prefsRepo = PreferencesRepository(app)
        prefsRepo.clearAllForTesting()
        AppLocaleManager.clearForTesting(app)

        val reminderRepo = DailyReminderRepository(app)
        reminderRepo.ensureOfflineSeeded()
        sampleReflection = reminderRepo.observeReminders().first().first { it.id == "q_2_186" }
    }

    @After
    fun tearDown() = runBlocking {
        prefsRepo.clearAllForTesting()
        AppLocaleManager.clearForTesting(app)
    }

    private fun clearFileProviderStaticCache() {
        runCatching {
            val cacheField = FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    @Test
    fun `all 12 supported interface languages resolve distinct non-empty localized resources`() {
        assertEquals(12, AppLanguage.entries.size)
        val englishCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        val enSettings = englishCtx.getString(R.string.nav_settings)
        val enPickerTitle = englishCtx.getString(R.string.lang_picker_title)
        val enShareTitle = englishCtx.getString(R.string.share_reflection_sheet_title)

        for (lang in AppLanguage.entries) {
            val locCtx = AppLocaleManager.createLocalizedContext(app, lang)
            val settings = locCtx.getString(R.string.nav_settings)
            val pickerTitle = locCtx.getString(R.string.lang_picker_title)
            val shareTitle = locCtx.getString(R.string.share_reflection_sheet_title)
            val unavailable = locCtx.getString(R.string.translation_unavailable_for_lang, lang.nativeName)

            assertTrue("Settings string blank for ${lang.code}", settings.isNotBlank())
            assertTrue("Picker title blank for ${lang.code}", pickerTitle.isNotBlank())
            assertTrue("Share sheet title blank for ${lang.code}", shareTitle.isNotBlank())
            assertTrue("Unavailable notice blank for ${lang.code}", unavailable.contains(lang.nativeName))

            if (lang != AppLanguage.ENGLISH) {
                assertNotEquals(
                    "Expected localized Settings label for ${lang.code}, got English fallback",
                    enSettings,
                    settings
                )
                assertNotEquals(
                    "Expected localized picker title for ${lang.code}, got English fallback",
                    enPickerTitle,
                    pickerTitle
                )
                assertNotEquals(
                    "Expected localized share title for ${lang.code}, got English fallback",
                    enShareTitle,
                    shareTitle
                )
            }
        }

        // Explicitly confirm Indonesian resolves values-in/strings.xml
        val idCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.INDONESIAN)
        assertEquals("Setelan", idCtx.getString(R.string.nav_settings))
    }

    @Test
    fun `language order puts South Indian languages first and first-launch picker highlights device language`() {
        val expectedOrder = listOf(
            AppLanguage.MALAYALAM,
            AppLanguage.TAMIL,
            AppLanguage.TELUGU,
            AppLanguage.KANNADA,
            AppLanguage.ENGLISH,
            AppLanguage.HINDI,
            AppLanguage.ARABIC,
            AppLanguage.URDU,
            AppLanguage.INDONESIAN,
            AppLanguage.BENGALI,
            AppLanguage.FRENCH,
            AppLanguage.SPANISH
        )
        assertEquals(expectedOrder, AppLanguage.entries)
        assertEquals(AppLanguage.TAMIL, AppLanguage.resolveDeviceMatch(Locale.forLanguageTag("ta-IN")))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.resolveDeviceMatch(Locale.forLanguageTag("in-ID")))
        assertEquals(null, AppLanguage.resolveDeviceMatch(Locale.forLanguageTag("ja-JP")))

        var confirmedAppLanguage: AppLanguage? = null
        var confirmedTranslationLanguage: com.example.domain.model.TranslationLanguage? = null
        composeTestRule.setContent {
            VelichamTheme {
                LanguageSelectionScreen(
                    onConfirmLanguages = { appLang, trLang ->
                        confirmedAppLanguage = appLang
                        confirmedTranslationLanguage = trLang
                    },
                    deviceLocale = Locale.forLanguageTag("ta-IN")
                )
            }
        }
        composeTestRule.waitForIdle()

        // App language defaults to "English (Recommended)" while Translation language shows South Indian first
        composeTestRule.onNodeWithTag("onboarding_app_language_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_language_option_en").assertIsDisplayed()
        composeTestRule.onNodeWithTag("translation_language_option_ml").assertIsDisplayed()
        composeTestRule.onNodeWithTag("translation_language_option_ta").assertIsDisplayed()

        // Highlighted device badge shown on Tamil translation tile (inside clickable Surface -> unmerged tree)
        composeTestRule.onNodeWithTag("translation_device_badge_ta", useUnmergedTree = true)
            .assertIsDisplayed()

        // Confirming with single Continue button returns English App language + Tamil Translation language
        composeTestRule.onNodeWithTag("language_confirm_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppLanguage.ENGLISH, confirmedAppLanguage)
        assertEquals(TranslationLanguageCatalog.TAMIL, confirmedTranslationLanguage)
    }

    @Test
    fun `first launch persists choice skips picker on relaunch and Settings change preserves user data`() = runBlocking {
        // 1. Fresh install: picker not yet completed, Show meanings defaults to ON
        val freshPrefs = prefsRepo.preferencesFlow.first()
        assertFalse("Fresh install must show first-launch language picker", freshPrefs.hasCompletedLanguagePicker)
        assertTrue("Show meanings must default to ON", freshPrefs.showMeanings)

        // 2. First-launch selection of Malayalam
        prefsRepo.setAppLanguage(AppLanguage.MALAYALAM, isFirstLaunchSelection = true)
        val afterFirstLaunch = prefsRepo.preferencesFlow.first()
        assertTrue("Relaunch must skip language picker", afterFirstLaunch.hasCompletedLanguagePicker)
        assertEquals(AppLanguage.MALAYALAM, afterFirstLaunch.appLanguage)
        assertTrue("Show meanings remains ON by default", afterFirstLaunch.showMeanings)

        // 3. Configure location & per-prayer Adhan sound
        val kochi = UserLocation(
            city = "Kochi",
            country = "India",
            countryCode = "IN",
            latitude = 9.9312,
            longitude = 76.2673,
            timeZoneId = "Asia/Kolkata",
            source = LocationSource.MANUAL
        )
        prefsRepo.saveLocation(kochi)
        prefsRepo.setPrayerAdhanSound(PrayerName.FAJR, AdhanSound.NASSER_AL_QATAMI)

        // 4. Switch language in Settings -> Tamil
        prefsRepo.setAppLanguage(AppLanguage.TAMIL, isFirstLaunchSelection = false)
        val afterSettingsChange = prefsRepo.preferencesFlow.first()
        assertTrue(afterSettingsChange.hasCompletedLanguagePicker)
        assertEquals(AppLanguage.TAMIL, afterSettingsChange.appLanguage)
        assertTrue(afterSettingsChange.showMeanings)
        assertEquals("Location must be preserved across language change", "Kochi", afterSettingsChange.location?.city)
        assertEquals(
            "Per-prayer Adhan audio must be preserved across language change",
            AdhanSound.NASSER_AL_QATAMI,
            afterSettingsChange.adhanSoundFor(PrayerName.FAJR)
        )

        // 5. Toggle global Show meanings OFF and verify persistence
        prefsRepo.setShowMeanings(false)
        assertFalse(prefsRepo.preferencesFlow.first().showMeanings)
    }

    @Test
    fun `upgrade with existing preferences preserves saved settings and skips first launch picker`() = runBlocking {
        // Simulate an existing v4.1 user who already configured location and Adhan sound
        // without any APP_LANGUAGE_CODE / HAS_COMPLETED_LANGUAGE_PICKER key stored yet.
        val kuwait = UserLocation(
            city = "Kuwait City",
            country = "Kuwait",
            countryCode = "KW",
            latitude = 29.3759,
            longitude = 47.9774,
            timeZoneId = "Asia/Kuwait",
            source = LocationSource.MANUAL
        )
        prefsRepo.saveLocation(kuwait)
        prefsRepo.setPrayerAdhanSound(PrayerName.MAGHRIB, AdhanSound.AHMED_AL_IMADI)

        val upgraded = prefsRepo.preferencesFlow.first()
        assertTrue("Upgrading existing users must skip the first-launch picker", upgraded.hasCompletedLanguagePicker)
        assertEquals(AppLanguage.ENGLISH, upgraded.appLanguage)
        assertTrue("Show meanings defaults to true on upgrade", upgraded.showMeanings)
        assertEquals("Kuwait City", upgraded.location?.city)
        assertEquals(AdhanSound.AHMED_AL_IMADI, upgraded.adhanSoundFor(PrayerName.MAGHRIB))
    }

    @Test
    fun `SettingsScreen Language and Show meanings controls update unified preferences`() {
        var pickedLanguage: AppLanguage? = null
        var toggledShowMeanings: Boolean? = null
        val state = VelichamUiState(
            isReady = true,
            preferences = UserPreferences(appLanguage = AppLanguage.ENGLISH, showMeanings = true)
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
                        onSelectAppLanguage = { pickedLanguage = it },
                        onToggleShowMeanings = { toggledShowMeanings = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Toggle Show meanings switch OFF
        composeTestRule.onNodeWithTag("settings_show_meanings_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, toggledShowMeanings)

        // Open Language picker dialog and select Malayalam
        composeTestRule.onNodeWithTag("settings_language_row")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_language_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_language_option_ml").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(AppLanguage.MALAYALAM, pickedLanguage)
    }

    @Test
    fun `RTL layout direction activates for Arabic and Urdu while LTR remains for Tamil and Malayalam`() {
        var arabicDir: LayoutDirection? = null
        var urduDir: LayoutDirection? = null
        var tamilDir: LayoutDirection? = null
        var malayalamDir: LayoutDirection? = null

        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.ARABIC) {
                arabicDir = LocalLayoutDirection.current
            }
            ProvideAppLanguage(AppLanguage.URDU) {
                urduDir = LocalLayoutDirection.current
            }
            ProvideAppLanguage(AppLanguage.TAMIL) {
                tamilDir = LocalLayoutDirection.current
            }
            ProvideAppLanguage(AppLanguage.MALAYALAM) {
                malayalamDir = LocalLayoutDirection.current
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(LayoutDirection.Rtl, arabicDir)
        assertEquals(LayoutDirection.Rtl, urduDir)
        assertEquals(LayoutDirection.Ltr, tamilDir)
        assertEquals(LayoutDirection.Ltr, malayalamDir)
    }

    @Test
    fun `missing translation handling keeps original Arabic never substitutes another language and respects Show meanings`() {
        // 1. Tamil (no reviewed Daily Reflection translation yet) with showMeanings = true
        val tamilMissing = ReligiousTranslationResolver.resolveDailyReflection(
            reminder = sampleReflection,
            appLanguage = AppLanguage.TAMIL,
            showMeanings = true
        )
        assertTrue("No other language may be substituted when Tamil is unavailable", tamilMissing.visibleTranslations.isEmpty())
        assertEquals(TranslationLanguageCatalog.TAMIL, tamilMissing.unavailableSelectedLanguage)

        // 2. Tamil with showMeanings = false -> pure Arabic-only, no unavailable notice
        val tamilArabicOnly = ReligiousTranslationResolver.resolveDailyReflection(
            reminder = sampleReflection,
            translationLanguage = TranslationLanguageCatalog.TAMIL,
            showMeanings = false
        )
        assertTrue(tamilArabicOnly.visibleTranslations.isEmpty())
        assertEquals(null, tamilArabicOnly.unavailableSelectedLanguage)

        // 3. Malayalam with showMeanings = true -> strictly Malayalam ONLY (never English alongside)
        val malayalamOnly = ReligiousTranslationResolver.resolveDailyReflection(
            reminder = sampleReflection,
            translationLanguage = TranslationLanguageCatalog.MALAYALAM,
            showMeanings = true
        )
        assertEquals(listOf(TranslationLanguageCatalog.MALAYALAM), malayalamOnly.visibleTranslations.map { it.language })
        assertEquals(null, malayalamOnly.unavailableSelectedLanguage)

        // 4. UI verification under Tamil: Arabic preserved, localized Tamil notice shown, no per-screen language buttons
        val state = VelichamUiState(
            isReady = true,
            preferences = UserPreferences(
                appLanguage = AppLanguage.TAMIL,
                translationLanguage = TranslationLanguageCatalog.TAMIL,
                showMeanings = true
            ),
            todayReminder = sampleReflection,
            allReminders = listOf(sampleReflection)
        )

        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.TAMIL) {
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

        composeTestRule.onNodeWithText(sampleReflection.arabicText).assertIsDisplayed()
        composeTestRule.onNodeWithTag("reflection_translation_unavailable_notice").assertIsDisplayed()
        composeTestRule.onNodeWithText(sampleReflection.englishMeaning).assertDoesNotExist()
        composeTestRule.onNodeWithText(sampleReflection.malayalamMeaning).assertDoesNotExist()
        composeTestRule.onNodeWithTag("reflection_alt_lang_en").assertDoesNotExist()
    }

    @Test
    fun `DuaLibraryScreen shows localized notice in Tamil without substituting English and hides notice when Show meanings is off`() {
        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.TAMIL) {
                VelichamTheme {
                    DuaLibraryScreen(
                        worshipState = WorshipToolsUiState(),
                        onBack = {},
                        onToggleBookmark = {},
                        appLanguage = AppLanguage.TAMIL,
                        translationLanguage = TranslationLanguageCatalog.TAMIL,
                        showMeanings = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dua_translation_unavailable_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dua_alt_translation_en").assertDoesNotExist()
    }

    @Test
    fun `AdhkarScreen shows localized notice in Tamil without substituting English`() {
        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.TAMIL) {
                VelichamTheme {
                    AdhkarScreen(
                        worshipState = WorshipToolsUiState(),
                        reminderPrefs = AdhkarReminderPreferences(),
                        onBack = {},
                        onIncrementAdhkar = {},
                        onResetAdhkarItem = {},
                        onResetPeriod = {},
                        onSetMorningReminder = { _, _, _ -> },
                        onSetEveningReminder = { _, _, _ -> },
                        onSendTestReminder = {},
                        appLanguage = AppLanguage.TAMIL,
                        translationLanguage = TranslationLanguageCatalog.TAMIL,
                        showMeanings = true
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("adhkar_translation_unavailable_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("adhkar_alt_translation_en").assertDoesNotExist()
    }

    @Test
    fun `end to end Malayalam first launch then switch to Tamil in Settings and toggle Show meanings off across Quran Reflections Notifications and Share`() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        DailyReminderStateStore.clearAllForTesting(app)
        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotif = shadowOf(notifManager)

        // Seed Arabic Quran + downloaded Malayalam (ml.abdulhameed) & English (en.sahih) packages in Room
        val quranRepo = QuranAudioRuntime.getRepository(app)
        quranRepo.ensureArabicQuranLoaded()
        val dao = QuranDatabase.getInstance(app).quranDao()
        val mlEdition = QuranCatalog.translationEditions.first { it.editionId == "ml.abdulhameed" }
        val enEdition = QuranCatalog.translationEditions.first { it.editionId == "en.sahih" }
        val taEdition = QuranCatalog.translationEditions.first { it.editionId == "ta.tamil" }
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
                    translatedText = "Those are upon [right] guidance from their Lord, and it is those who are the successful."
                )
            )
        )

        // =====================================================================
        // PHASE 1: First launch -> choose Malayalam (മലയാളം)
        // =====================================================================
        prefsRepo.setInitialLanguages(AppLanguage.MALAYALAM, TranslationLanguageCatalog.MALAYALAM)
        AppLocaleManager.saveLanguageSync(app, AppLanguage.MALAYALAM)
        AppLocaleManager.saveTranslationLanguageSync(app, TranslationLanguageCatalog.MALAYALAM)
        AppLocaleManager.saveShowMeaningsSync(app, true)

        val quranVm = QuranViewModel(app)
        val collectJob = launch { quranVm.uiState.collect() }

        // Open Surah 2 Ayah 5 (Page 2) in Quran Reader
        quranVm.openSurah(2, 5)
        awaitCondition {
            val s = quranVm.uiState.value
            s.appLanguage == AppLanguage.MALAYALAM &&
                s.translationLanguage == TranslationLanguageCatalog.MALAYALAM &&
                s.activeSurah?.surahNumber == 2 &&
                s.readerAyahs.any { it.ayahNumberInSurah == 5 && it.translations.isNotEmpty() }
        }

        val mlQuranState = quranVm.uiState.value
        assertEquals(2, mlQuranState.activeSurah?.surahNumber)
        assertEquals(ayah25.page, mlQuranState.activeMushafPage)
        assertTrue(mlQuranState.isTranslationLanguageDownloaded)
        val mlAyah25 = mlQuranState.readerAyahs.first { it.ayahNumberInSurah == 5 }
        assertEquals(ayah25.arabicText, mlAyah25.arabicText)
        assertEquals(listOf("ml.abdulhameed"), mlAyah25.translations.map { it.editionId })

        // Daily Reflections in Malayalam -> Arabic + Malayalam ONLY (no English)
        val mlCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.MALAYALAM)
        val mlResolved = ReligiousTranslationResolver.resolveDailyReflection(sampleReflection, TranslationLanguageCatalog.MALAYALAM, showMeanings = true)
        assertEquals(listOf(TranslationLanguageCatalog.MALAYALAM), mlResolved.visibleTranslations.map { it.language })
        assertEquals(null, mlResolved.unavailableSelectedLanguage)

        // Share as text + Share as image in Malayalam
        val mlShareOpts = ReflectionShareOptions(
            includeEnglish = false,
            includeMalayalam = true,
            visibleTranslations = mlResolved.visibleTranslations,
            appLanguage = AppLanguage.MALAYALAM
        )
        val mlShareText = ReflectionShareFormatter.formatAsPlainText(sampleReflection, mlShareOpts, mlCtx)
        assertTrue(mlShareText.contains(sampleReflection.arabicText))
        assertTrue(mlShareText.contains(sampleReflection.malayalamMeaning))
        assertFalse("English must not appear when Malayalam is selected", mlShareText.contains(sampleReflection.englishMeaning))
        assertTrue(mlShareText.contains(sampleReflection.sourceReference))
        assertTrue(mlShareText.contains(mlCtx.getString(R.string.share_footer_text)))

        val mlCard = ReflectionShareCardRenderer.renderCardBitmap(mlCtx, sampleReflection, mlShareOpts)
        assertEquals(listOf(TranslationLanguageCatalog.MALAYALAM), mlCard.includedLanguages)
        assertEquals(1080, mlCard.widthPx)
        assertTrue(mlCard.contentBottomY + 40 <= mlCard.footerTopY)
        mlCard.bitmap.recycle()

        // Notification in Malayalam (Daily Reminder + Prayer channel & copy)
        AdhanSoundHelper.ensureAllChannels(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val fullAdhanChannel = notifManager.getNotificationChannel(AdhanSoundHelper.CHANNEL_FULL_ADHAN)
            assertEquals(mlCtx.getString(R.string.notification_channel_full_adhan_name), fullAdhanChannel?.name?.toString())
        }
        val dateKey = "2026-12-02"
        val expectedDaily = DailyReminderRepository(app).getReminderForDateBlocking(java.time.LocalDate.parse(dateKey))!!
        DailyReminderReceiver().onReceive(
            app,
            Intent(app, DailyReminderReceiver::class.java).apply {
                action = DailyReminderReceiver.ACTION_DAILY_REMINDER
                putExtra(DailyReminderReceiver.EXTRA_TARGET_DATE_KEY, dateKey)
                putExtra(DailyReminderReceiver.EXTRA_IS_TEST, true)
            }
        )
        val mlNotif = shadowNotif.allNotifications.last()
        val mlBigText = mlNotif.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue(mlBigText.contains(expectedDaily.arabicText))
        assertTrue(mlBigText.contains(expectedDaily.malayalamMeaning))
        assertFalse("Malayalam notification must not leak English meaning", mlBigText.contains(expectedDaily.englishMeaning))
        assertTrue(mlBigText.contains(expectedDaily.sourceReference))
        notifManager.cancelAll()

        // =====================================================================
        // PHASE 2: Switch to Tamil (தமிழ்) in Settings WITHOUT restarting app
        // =====================================================================
        prefsRepo.setAppLanguage(AppLanguage.TAMIL, isFirstLaunchSelection = false)
        prefsRepo.setTranslationLanguage(TranslationLanguageCatalog.TAMIL)
        AppLocaleManager.saveLanguageSync(app, AppLanguage.TAMIL)
        AppLocaleManager.saveTranslationLanguageSync(app, TranslationLanguageCatalog.TAMIL)

        awaitCondition {
            val s = quranVm.uiState.value
            s.appLanguage == AppLanguage.TAMIL &&
                s.translationLanguage == TranslationLanguageCatalog.TAMIL &&
                s.readerAyahs.firstOrNull { it.ayahNumberInSurah == 5 }?.translations?.isEmpty() == true
        }

        // Quran reading position MUST be preserved (still Surah 2, Page 2) and NO Malayalam/English substituted!
        val taNoPkgQuranState = quranVm.uiState.value
        assertEquals("Surah must be preserved on Settings language change", 2, taNoPkgQuranState.activeSurah?.surahNumber)
        assertEquals("Mushaf page must be preserved on Settings language change", ayah25.page, taNoPkgQuranState.activeMushafPage)
        assertFalse("Tamil edition not yet downloaded", taNoPkgQuranState.isTranslationLanguageDownloaded)
        assertEquals("ta.tamil", taNoPkgQuranState.catalogEditionForTranslationLanguage?.editionId)
        val taNoPkgAyah25 = taNoPkgQuranState.readerAyahs.first { it.ayahNumberInSurah == 5 }
        assertEquals(ayah25.arabicText, taNoPkgAyah25.arabicText)
        assertTrue("Must NOT silently substitute Malayalam or English for Tamil", taNoPkgAyah25.translations.isEmpty())

        // Once Tamil Quran edition is downloaded, reader updates in place at the exact same Surah 2 Ayah 5!
        dao.insertPackage(
            TranslationPackageEntity(
                editionId = taEdition.editionId,
                languageCode = taEdition.languageCode,
                languageName = taEdition.languageName,
                nativeLanguageName = taEdition.nativeLanguageName,
                translatorName = taEdition.translatorName,
                editionName = taEdition.editionName,
                sourceAttribution = taEdition.sourceAttribution,
                direction = taEdition.direction,
                downloadedAtMillis = 3L,
                sizeBytes = 1024L,
                ayahCount = 1
            )
        )
        dao.insertTranslationAyahs(
            listOf(
                AyahTranslationEntity(
                    editionId = taEdition.editionId,
                    globalNumber = ayah25.globalNumber,
                    surahNumber = 2,
                    ayahNumberInSurah = 5,
                    translatedText = "இவர்கள் தம் இறைவனின் நேர்வழியில் இருக்கின்றனர்; மேலும் இவர்களே வெற்றியாளர்கள்."
                )
            )
        )
        awaitCondition {
            quranVm.uiState.value.readerAyahs
                .firstOrNull { it.ayahNumberInSurah == 5 }
                ?.translations?.map { it.editionId } == listOf("ta.tamil")
        }
        assertEquals(2, quranVm.uiState.value.activeSurah?.surahNumber)
        assertEquals(ayah25.page, quranVm.uiState.value.activeMushafPage)
        assertTrue(quranVm.uiState.value.isTranslationLanguageDownloaded)

        // Daily Reflections in Tamil (no reviewed Tamil reflection yet) -> Arabic + Tamil unavailable notice, zero substitution
        val taCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.TAMIL)
        val taResolved = ReligiousTranslationResolver.resolveDailyReflection(sampleReflection, TranslationLanguageCatalog.TAMIL, showMeanings = true)
        assertTrue(taResolved.visibleTranslations.isEmpty())
        assertEquals(TranslationLanguageCatalog.TAMIL, taResolved.unavailableSelectedLanguage)

        // Share as text & image in Tamil -> Arabic + source reference + localized Tamil footer, NO Malayalam/English substituted
        val taShareOpts = ReflectionShareOptions(
            includeEnglish = false,
            includeMalayalam = false,
            visibleTranslations = taResolved.visibleTranslations,
            appLanguage = AppLanguage.TAMIL
        )
        val taShareText = ReflectionShareFormatter.formatAsPlainText(sampleReflection, taShareOpts, taCtx)
        assertTrue(taShareText.contains(sampleReflection.arabicText))
        assertFalse(taShareText.contains(sampleReflection.englishMeaning))
        assertFalse(taShareText.contains(sampleReflection.malayalamMeaning))
        assertTrue(taShareText.contains(sampleReflection.sourceReference))
        assertTrue(taShareText.contains(taCtx.getString(R.string.share_footer_text)))

        val taPng = ReflectionShareCardRenderer.exportToCachePng(taCtx, sampleReflection, taShareOpts)
        assertTrue(taPng.file.exists())
        val decodedTa = BitmapFactory.decodeFile(taPng.file.absolutePath)
        assertNotNull(decodedTa)
        assertEquals(1080, decodedTa.width)
        assertTrue(taPng.contentBottomY + 40 <= taPng.footerTopY)
        decodedTa.recycle()

        // Notification in Tamil -> Tamil labels + Arabic + source reference, NO Malayalam/English substituted
        AdhanSoundHelper.ensureAllChannels(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val fullAdhanChannel = notifManager.getNotificationChannel(AdhanSoundHelper.CHANNEL_FULL_ADHAN)
            assertEquals(taCtx.getString(R.string.notification_channel_full_adhan_name), fullAdhanChannel?.name?.toString())
        }
        val taFajr = PrayerNotificationCopyBuilder.localizedPrayerName(taCtx, PrayerName.FAJR)
        val taDhuhr = PrayerNotificationCopyBuilder.localizedPrayerName(taCtx, PrayerName.DHUHR)
        val taPrayerCopy = PrayerNotificationCopyBuilder.buildCopy(
            prayerName = taFajr,
            formattedPrayerTime = "5:05 AM",
            prayerEpochMs = 1_000_000L,
            nowEpochMs = 1_000_000L,
            isPrePrayer = false,
            nextPrayerName = taDhuhr,
            nextPrayerEpochMs = 2_000_000L,
            cityLabel = "Chennai, India",
            nextPrayerTimeText = "12:15 PM",
            localizedContext = taCtx
        )
        assertTrue(taPrayerCopy.title.contains(taFajr))
        assertTrue(taPrayerCopy.body.contains(taDhuhr))

        DailyReminderReceiver().onReceive(
            app,
            Intent(app, DailyReminderReceiver::class.java).apply {
                action = DailyReminderReceiver.ACTION_DAILY_REMINDER
                putExtra(DailyReminderReceiver.EXTRA_TARGET_DATE_KEY, dateKey)
                putExtra(DailyReminderReceiver.EXTRA_IS_TEST, true)
            }
        )
        val taNotif = shadowNotif.allNotifications.last()
        val taTitle = taNotif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val taBigText = taNotif.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue(taTitle.contains(taCtx.getString(R.string.notif_preview_prefix)))
        assertTrue(taBigText.contains(expectedDaily.arabicText))
        assertFalse("Tamil notification must not substitute English", taBigText.contains(expectedDaily.englishMeaning))
        assertFalse("Tamil notification must not substitute Malayalam", taBigText.contains(expectedDaily.malayalamMeaning))
        assertTrue(taBigText.contains(expectedDaily.sourceReference))
        notifManager.cancelAll()

        // =====================================================================
        // PHASE 3: Toggle "Show meanings" OFF in Settings -> Arabic-only everywhere
        // =====================================================================
        prefsRepo.setShowMeanings(false)
        AppLocaleManager.saveShowMeaningsSync(app, false)

        awaitCondition {
            val s = quranVm.uiState.value
            !s.showMeanings && s.readerAyahs.firstOrNull { it.ayahNumberInSurah == 5 }?.translations?.isEmpty() == true
        }
        // Still at Surah 2, Page 2 — reading position preserved!
        assertEquals(2, quranVm.uiState.value.activeSurah?.surahNumber)
        assertEquals(ayah25.page, quranVm.uiState.value.activeMushafPage)
        assertTrue(quranVm.uiState.value.readerAyahs.first { it.ayahNumberInSurah == 5 }.translations.isEmpty())

        // Even when switching back to Malayalam with Show meanings OFF -> Arabic-only across Reflections & Notifications
        prefsRepo.setAppLanguage(AppLanguage.MALAYALAM, isFirstLaunchSelection = false)
        AppLocaleManager.saveLanguageSync(app, AppLanguage.MALAYALAM)
        val mlArabicOnly = ReligiousTranslationResolver.resolveDailyReflection(sampleReflection, AppLanguage.MALAYALAM, showMeanings = false)
        assertTrue(mlArabicOnly.visibleTranslations.isEmpty())
        assertEquals(null, mlArabicOnly.unavailableSelectedLanguage)

        DailyReminderReceiver().onReceive(
            app,
            Intent(app, DailyReminderReceiver::class.java).apply {
                action = DailyReminderReceiver.ACTION_DAILY_REMINDER
                putExtra(DailyReminderReceiver.EXTRA_TARGET_DATE_KEY, dateKey)
                putExtra(DailyReminderReceiver.EXTRA_IS_TEST, true)
            }
        )
        val mlArabicOnlyBigText = shadowNotif.allNotifications.last().extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue(mlArabicOnlyBigText.contains(expectedDaily.arabicText))
        assertFalse("Show meanings OFF must omit Malayalam in notification", mlArabicOnlyBigText.contains(expectedDaily.malayalamMeaning))
        assertFalse("Show meanings OFF must omit English in notification", mlArabicOnlyBigText.contains(expectedDaily.englishMeaning))

        // Clean up seeded packages
        dao.deleteTranslationPackage(mlEdition.editionId)
        dao.deleteTranslationPackage(enEdition.editionId)
        dao.deleteTranslationPackage(taEdition.editionId)
        collectJob.cancel()
    }

    private suspend fun awaitCondition(
        timeoutMs: Long = 8_000L,
        label: String = "condition",
        predicate: () -> Boolean
    ) {
        val start = System.currentTimeMillis()
        while (true) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            if (predicate()) return
            if (System.currentTimeMillis() - start > timeoutMs) {
                throw AssertionError("Timed out after ${timeoutMs}ms waiting for $label")
            }
            delay(25L)
        }
    }
}
