package com.example

import android.Manifest
import android.app.Application
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.reminders.DailyReminderRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.ReminderCategory
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserPreferences
import com.example.localization.ProvideAppLanguage
import com.example.sharing.ReflectionShareCardRenderer
import com.example.sharing.ReflectionShareFormatter
import com.example.sharing.ReflectionShareOptions
import com.example.ui.VelichamUiState
import com.example.ui.screens.reminders.DailyRemindersScreen
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import androidx.core.content.FileProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DailyReflectionShareTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var reminders: List<DailyIslamicReminder>
    private lateinit var todayQuranReflection: DailyIslamicReminder
    private lateinit var savedLongHadith: DailyIslamicReminder
    private lateinit var savedSecondHadith: DailyIslamicReminder

    @Before
    fun setUp() = runBlocking {
        clearFileProviderStaticCache()
        app = ApplicationProvider.getApplicationContext()
        val repository = DailyReminderRepository(app)
        repository.ensureOfflineSeeded()
        reminders = repository.observeReminders().first()

        todayQuranReflection = reminders.first { it.id == "q_2_186" }
        savedLongHadith = reminders.first { it.id == "h_nawawi_1" }.copy(isBookmarked = true)
        savedSecondHadith = reminders.first { it.id == "h_nawawi_26" }.copy(isBookmarked = true)
    }

    private fun clearFileProviderStaticCache() {
        runCatching {
            val cacheField = FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    // ---- 1. Plain-text formatter tests (both items + all 4 translation combinations + edge cases) ----

    @Test
    fun `plain text formatter handles all four translation toggle combinations for today and saved item`() {
        val targets = listOf(todayQuranReflection, savedLongHadith)

        for (target in targets) {
            // 1) Arabic only
            val arabicOnly = ReflectionShareFormatter.formatAsPlainText(
                reminder = target,
                options = ReflectionShareOptions(includeEnglish = false, includeMalayalam = false)
            )
            assertTrue("Title missing for ${target.id}", arabicOnly.startsWith("${target.title}\n\n"))
            assertTrue("Exact Arabic with diacritics missing for ${target.id}", arabicOnly.contains(target.arabicText))
            assertFalse("English label must be omitted in Arabic-only", arabicOnly.contains("English:"))
            assertFalse("English text must be omitted in Arabic-only", arabicOnly.contains(target.englishMeaning))
            assertFalse("Malayalam label must be omitted in Arabic-only", arabicOnly.contains("Malayalam:"))
            assertFalse("Malayalam text must be omitted in Arabic-only", arabicOnly.contains(target.malayalamMeaning))
            assertTrue("Source reference missing for ${target.id}", arabicOnly.contains(target.sourceReference))
            assertTrue("Source detail/narrator missing for ${target.id}", arabicOnly.contains(target.sourceDetail))
            assertTrue("Footer missing for ${target.id}", arabicOnly.endsWith("\n\n${ReflectionShareFormatter.FOOTER_SIGNATURE}"))

            // 2) English only
            val englishOnly = ReflectionShareFormatter.formatAsPlainText(
                reminder = target,
                options = ReflectionShareOptions(includeEnglish = true, includeMalayalam = false)
            )
            assertTrue(englishOnly.contains("\n\n${target.arabicText}\n\n"))
            assertTrue(englishOnly.contains("\n\nEnglish:\n${target.englishMeaning}\n\n"))
            assertFalse(englishOnly.contains("Malayalam:"))
            assertFalse(englishOnly.contains(target.malayalamMeaning))
            assertTrue(englishOnly.contains("${target.sourceReference}\n${target.sourceDetail}"))

            // 3) Malayalam only
            val malayalamOnly = ReflectionShareFormatter.formatAsPlainText(
                reminder = target,
                options = ReflectionShareOptions(includeEnglish = false, includeMalayalam = true)
            )
            assertFalse(malayalamOnly.contains("English:"))
            assertFalse(malayalamOnly.contains(target.englishMeaning))
            assertTrue(malayalamOnly.contains("\n\nMalayalam:\n${target.malayalamMeaning}\n\n"))
            assertTrue(malayalamOnly.contains("${target.sourceReference}\n${target.sourceDetail}"))

            // 4) Both English and Malayalam
            val both = ReflectionShareFormatter.formatAsPlainText(
                reminder = target,
                options = ReflectionShareOptions(includeEnglish = true, includeMalayalam = true)
            )
            assertTrue(both.contains("\n\nEnglish:\n${target.englishMeaning}\n\n"))
            assertTrue(both.contains("\n\nMalayalam:\n${target.malayalamMeaning}\n\n"))
            assertTrue(both.indexOf("English:") < both.indexOf("Malayalam:"))
            assertTrue(both.indexOf("Malayalam:") < both.indexOf(target.sourceReference))
            assertTrue(both.endsWith("\n\n${ReflectionShareFormatter.FOOTER_SIGNATURE}"))
        }
    }

    @Test
    fun `plain text formatter omits empty fields and appends play url only when configured`() {
        val sparseReminder = DailyIslamicReminder(
            id = "sparse_1",
            category = ReminderCategory.DAILY_DUA,
            title = "Seeking Guidance",
            arabicText = "رَبِّ زِدْنِي عِلْمًا",
            englishMeaning = "",
            malayalamMeaning = "   ",
            sourceReference = "Surah Taha 20:114",
            sourceDetail = ""
        )

        val withoutUrl = ReflectionShareFormatter.formatAsPlainText(
            reminder = sparseReminder,
            options = ReflectionShareOptions(
                includeEnglish = true,
                includeMalayalam = true,
                googlePlayListingUrl = ""
            )
        )
        assertEquals(
            "Seeking Guidance\n\nرَبِّ زِدْنِي عِلْمًا\n\nSurah Taha 20:114\n\nShared from VELICHAM",
            withoutUrl
        )

        val playUrl = "https://play.google.com/store/apps/details?id=com.aistudio.velicham.qmrzkp"
        val withUrl = ReflectionShareFormatter.formatAsPlainText(
            reminder = sparseReminder,
            options = ReflectionShareOptions(
                includeEnglish = true,
                includeMalayalam = true,
                googlePlayListingUrl = playUrl
            )
        )
        assertTrue(withUrl.endsWith("\n\nShared from VELICHAM\n$playUrl"))

        // Verify current bundled config omits unconfirmed URL
        assertEquals(null, ReflectionShareFormatter.resolveConfirmedPlayUrl(app))
    }

    // ---- 2. Offline PNG card rendering & FileProvider export tests ----

    @Test
    fun `png card renders cleanly across all translation combinations without overlap and exports via FileProvider`() = runBlocking {
        val allCombos = listOf(
            ReflectionShareOptions(includeEnglish = false, includeMalayalam = false),
            ReflectionShareOptions(includeEnglish = true, includeMalayalam = false),
            ReflectionShareOptions(includeEnglish = false, includeMalayalam = true),
            ReflectionShareOptions(includeEnglish = true, includeMalayalam = true)
        )

        val contentBottoms = mutableListOf<Int>()
        for (options in allCombos) {
            val rendered = ReflectionShareCardRenderer.renderCardBitmap(app, savedLongHadith, options)
            try {
                assertEquals(ReflectionShareCardRenderer.CARD_WIDTH_PX, rendered.widthPx)
                assertEquals(1080, rendered.bitmap.width)
                assertTrue("Height must be portrait >= 1350px", rendered.heightPx >= ReflectionShareCardRenderer.MIN_CARD_HEIGHT_PX)
                assertEquals(rendered.heightPx, rendered.bitmap.height)
                assertTrue(
                    "Content (${rendered.contentBottomY}) must stay well above footer (${rendered.footerTopY})",
                    rendered.contentBottomY + 40 <= rendered.footerTopY
                )
                assertTrue("Footer must sit inside canvas", rendered.footerTopY < rendered.heightPx)
                assertEquals(options.includeEnglish, rendered.includedEnglish)
                assertEquals(options.includeMalayalam, rendered.includedMalayalam)
                assertTrue(rendered.includedReference)
                assertTrue(rendered.includedSourceDetail)
                assertTrue("Arabic text must render at least 1 line", rendered.arabicLineCount >= 1)
                contentBottoms.add(rendered.contentBottomY)
            } finally {
                rendered.bitmap.recycle()
            }
        }

        // Verify enabling translations expands vertical content relative to Arabic-only
        assertTrue(
            "English+Malayalam contentBottomY (${contentBottoms[3]}) should exceed Arabic-only (${contentBottoms[0]})",
            contentBottoms[3] > contentBottoms[0]
        )

        // Also test a very long multi-line reflection to verify canvas height expands smoothly beyond 1350px
        val veryLongReflection = savedLongHadith.copy(
            id = "long_passage_check",
            arabicText = "${savedLongHadith.arabicText} ${todayQuranReflection.arabicText} ${savedSecondHadith.arabicText}",
            englishMeaning = "${savedLongHadith.englishMeaning} ${todayQuranReflection.englishMeaning} ${savedSecondHadith.englishMeaning}",
            malayalamMeaning = "${savedLongHadith.malayalamMeaning} ${todayQuranReflection.malayalamMeaning} ${savedSecondHadith.malayalamMeaning}"
        )
        val bothOptions = ReflectionShareOptions(includeEnglish = true, includeMalayalam = true)

        // Export today's reflection, long saved Hadith, and very long passage to cache PNG via FileProvider
        val exportedToday = ReflectionShareCardRenderer.exportToCachePng(app, todayQuranReflection, bothOptions)
        val exportedLongHadith = ReflectionShareCardRenderer.exportToCachePng(app, savedLongHadith, bothOptions)
        val exportedVeryLong = ReflectionShareCardRenderer.exportToCachePng(app, veryLongReflection, bothOptions)

        val renderedVeryLong = ReflectionShareCardRenderer.renderCardBitmap(app, veryLongReflection, bothOptions)
        try {
            assertEquals(1080, renderedVeryLong.widthPx)
            assertTrue(
                "Very long passage must expand dynamically beyond 1350px (was ${renderedVeryLong.heightPx}px)",
                renderedVeryLong.heightPx > ReflectionShareCardRenderer.MIN_CARD_HEIGHT_PX
            )
            assertTrue(
                "Very long passage content (${renderedVeryLong.contentBottomY}) must not overlap footer (${renderedVeryLong.footerTopY})",
                renderedVeryLong.contentBottomY + 40 <= renderedVeryLong.footerTopY
            )
        } finally {
            renderedVeryLong.bitmap.recycle()
        }

        for (exported in listOf(exportedToday, exportedLongHadith, exportedVeryLong)) {
            assertTrue("PNG file must exist", exported.file.exists())
            assertTrue("PNG file must reside in app cacheDir", exported.file.absolutePath.startsWith(app.cacheDir.absolutePath))
            val bytes = exported.file.readBytes()
            assertTrue("PNG file must be non-empty", bytes.size > 4096)
            // Verify PNG magic header: 89 50 4E 47
            assertEquals(0x89.toByte(), bytes[0])
            assertEquals(0x50.toByte(), bytes[1])
            assertEquals(0x4E.toByte(), bytes[2])
            assertEquals(0x47.toByte(), bytes[3])

            val decoded = BitmapFactory.decodeFile(exported.file.absolutePath)
            assertNotNull("Exported PNG must decode cleanly", decoded)
            assertEquals(1080, decoded.width)
            assertEquals(exported.heightPx, decoded.height)
            decoded.recycle()

            val expectedPrefix = "content://${app.packageName}.fileprovider/shared_reflections/"
            assertTrue(
                "URI must use app FileProvider authority: ${exported.contentUri}",
                exported.contentUri.toString().startsWith(expectedPrefix)
            )
            assertTrue(exported.contentBottomY + 40 <= exported.footerTopY)
        }

        // Verify Android Sharesheet Intent for image sharing
        val imageChooser = ReflectionShareFormatter.buildImageShareChooser(
            context = app,
            contentUri = exportedLongHadith.contentUri,
            reminder = savedLongHadith
        )
        assertEquals(Intent.ACTION_CHOOSER, imageChooser.action)
        assertTrue(
            "Chooser must grant read URI permission",
            (imageChooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0
        )
        val wrapped = extractTargetIntent(imageChooser)
        assertNotNull(wrapped)
        assertEquals(Intent.ACTION_SEND, wrapped!!.action)
        assertEquals("image/png", wrapped.type)
        assertEquals(exportedLongHadith.contentUri, extractStreamUri(wrapped))
        assertTrue((wrapped.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        assertNotNull("ClipData must be attached for receiving apps", wrapped.clipData)
        assertEquals(exportedLongHadith.contentUri, wrapped.clipData!!.getItemAt(0).uri)
    }

    @Test
    fun `app does not declare broad storage permissions and caps legacy write permission at API 28`() {
        val pkgInfo = app.packageManager.getPackageInfo(
            app.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(requested.contains(Manifest.permission.READ_EXTERNAL_STORAGE))
        assertFalse(requested.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(requested.contains("android.permission.READ_MEDIA_VIDEO"))

        // Inspect AndroidManifest XML to confirm WRITE_EXTERNAL_STORAGE is strictly capped at maxSdkVersion <= 28
        var foundWritePermission = false
        var writeMaxSdk = Int.MAX_VALUE
        app.resources.assets.openXmlResourceParser("AndroidManifest.xml").use { parser ->
            var eventType = parser.eventType
            while (eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "uses-permission") {
                    val permName = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
                    if (permName == Manifest.permission.WRITE_EXTERNAL_STORAGE) {
                        foundWritePermission = true
                        writeMaxSdk = parser.getAttributeIntValue(
                            "http://schemas.android.com/apk/res/android",
                            "maxSdkVersion",
                            Int.MAX_VALUE
                        )
                    }
                }
                eventType = parser.next()
            }
        }
        if (foundWritePermission) {
            assertTrue(
                "WRITE_EXTERNAL_STORAGE must be restricted to maxSdkVersion <= 28, was $writeMaxSdk",
                writeMaxSdk <= Build.VERSION_CODES.P
            )
        }
    }

    // ---- 3. Compose UI tests: Today's reflection, Saved filter, and filtered library items ----

    @Test
    fun `share button on todays reflection opens bottom sheet and shares exact item as text`() {
        val dispatchedIntents = mutableListOf<Intent>()
        val state = buildUiState(
            appLanguage = AppLanguage.ENGLISH,
            showMeanings = true
        )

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
                        onOpenQuranVerse = { _, _ -> },
                        onLaunchShareIntent = { dispatchedIntents.add(it) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("featured_reminder_share_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reflection_share_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share as Image").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save Image").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share as Text").assertIsDisplayed()

        composeTestRule.onNodeWithTag("share_as_text_option").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, dispatchedIntents.size)
        val targetIntent = extractTargetIntent(dispatchedIntents.single())!!
        assertEquals(Intent.ACTION_SEND, targetIntent.action)
        assertEquals("text/plain", targetIntent.type)
        val sharedText = targetIntent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(sharedText.contains(todayQuranReflection.title))
        assertTrue(sharedText.contains(todayQuranReflection.arabicText))
        assertTrue(sharedText.contains("English:\n${todayQuranReflection.englishMeaning}"))
        assertFalse(sharedText.contains("Malayalam:"))
        assertTrue(sharedText.contains(todayQuranReflection.sourceReference))
        assertTrue(sharedText.endsWith("Shared from VELICHAM"))
    }

    @Test
    fun `share button on saved list item under active Saved filter shares exact tapped item as text and image`() {
        val dispatchedIntents = mutableListOf<Intent>()
        val state = buildUiState(
            appLanguage = AppLanguage.MALAYALAM,
            showMeanings = true
        )

        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.MALAYALAM) {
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
                        onOpenQuranVerse = { _, _ -> },
                        onLaunchShareIntent = { dispatchedIntents.add(it) }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Scroll LazyColumn to the filter bar and select the Saved filter
        composeTestRule.onNodeWithTag("daily_reminders_lazy_column")
            .performScrollToNode(hasTestTag("reminder_filter_saved"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reminder_filter_saved").performClick()
        composeTestRule.waitForIdle()

        // Scroll to and tap Share on a DIFFERENT saved item (savedLongHadith, NOT todayQuranReflection)
        composeTestRule.onNodeWithTag("daily_reminders_lazy_column")
            .performScrollToNode(hasTestTag("reminder_library_card_${savedLongHadith.id}"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reminder_library_share_${savedLongHadith.id}")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reflection_share_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_as_text_option").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, dispatchedIntents.size)
        val textTarget = extractTargetIntent(dispatchedIntents[0])!!
        val sharedText = textTarget.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue("Must share tapped Saved Hadith title", sharedText.contains(savedLongHadith.title))
        assertTrue("Must share tapped Saved Hadith Arabic", sharedText.contains(savedLongHadith.arabicText))
        assertTrue("Must include narrator from sourceDetail", sharedText.contains(savedLongHadith.sourceDetail))
        assertTrue("Must include Malayalam meaning when Malayalam is selected", sharedText.contains(savedLongHadith.malayalamMeaning))
        assertFalse("Must NOT include English when Malayalam is selected", sharedText.contains(savedLongHadith.englishMeaning))
        assertFalse("Must NOT accidentally share today's reflection", sharedText.contains(todayQuranReflection.title))

        // Scroll to and tap Share on the second saved item and choose "Share as image"
        composeTestRule.onNodeWithTag("daily_reminders_lazy_column")
            .performScrollToNode(hasTestTag("reminder_library_card_${savedSecondHadith.id}"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reminder_library_share_${savedSecondHadith.id}")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_as_image_option").performClick()
        composeTestRule.waitUntil(timeoutMillis = 10_000L) { dispatchedIntents.size == 2 }

        val imageTarget = extractTargetIntent(dispatchedIntents[1])!!
        assertEquals(Intent.ACTION_SEND, imageTarget.action)
        assertEquals("image/png", imageTarget.type)
        assertEquals(savedSecondHadith.title, imageTarget.getStringExtra(Intent.EXTRA_SUBJECT))
        val uri = extractStreamUri(imageTarget)
        assertNotNull(uri)
        assertTrue(
            "Expected descriptive Hadith PNG URI under shared_cards, was $uri",
            uri.toString().contains("shared_cards/velicham_hadith_sahih_al_bukhari_2989_") &&
                uri.toString().endsWith(".png")
        )
        assertTrue((imageTarget.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    private fun buildUiState(
        appLanguage: AppLanguage = AppLanguage.ENGLISH,
        translationLanguage: TranslationLanguage = TranslationLanguageCatalog.fromAppLanguage(appLanguage)
            ?: TranslationLanguageCatalog.ENGLISH,
        showMeanings: Boolean = true
    ): VelichamUiState {
        val list = listOf(todayQuranReflection, savedLongHadith, savedSecondHadith)
        return VelichamUiState(
            isReady = true,
            preferences = UserPreferences(
                appLanguage = appLanguage,
                translationLanguage = translationLanguage,
                showMeanings = showMeanings,
                dailyReminder = DailyReminderPreferences(
                    enabled = true,
                    hour = 7,
                    minute = 30
                )
            ),
            todayReminder = todayQuranReflection,
            allReminders = list
        )
    }

    @Suppress("DEPRECATION")
    private fun extractTargetIntent(chooser: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            chooser.getParcelableExtra(Intent.EXTRA_INTENT)
        }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}
