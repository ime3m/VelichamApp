package com.example

import android.app.Application
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.reminders.DailyReminderRepository
import com.example.data.worship.AuthenticDua
import com.example.data.worship.DuaCatalog
import com.example.data.worship.DuaCategory
import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.ReminderCategory
import com.example.domain.model.TranslationLanguageCatalog
import com.example.domain.model.UserPreferences
import com.example.localization.AppLocaleManager
import com.example.localization.ProvideAppLanguage
import com.example.localization.VisibleTranslation
import com.example.sharing.SavedGalleryImage
import com.example.sharing.ShareContentType
import com.example.sharing.ShareLocalizationHelper
import com.example.sharing.VelichamShareCardRenderer
import com.example.sharing.VelichamShareContent
import com.example.sharing.VelichamShareContentFactory
import com.example.sharing.VelichamShareFormatter
import com.example.ui.VelichamUiState
import com.example.ui.WorshipToolsUiState
import com.example.ui.screens.reminders.DailyRemindersScreen
import com.example.ui.screens.tools.DuaLibraryScreen
import com.example.ui.theme.VelichamTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppWideSharingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var tempPicturesRoot: File
    private lateinit var reminders: List<DailyIslamicReminder>
    private lateinit var quranVerseReminder: DailyIslamicReminder
    private lateinit var bukhari6406: DailyIslamicReminder
    private lateinit var longHadith: DailyIslamicReminder
    private lateinit var dailyDuaReminder: DailyIslamicReminder
    private lateinit var sampleDua: AuthenticDua
    private lateinit var longDua: AuthenticDua

    @Before
    fun setUp() = runBlocking {
        clearFileProviderStaticCache()
        app = ApplicationProvider.getApplicationContext()
        tempPicturesRoot = File(app.cacheDir, "test_gallery_pictures_${System.nanoTime()}").apply { mkdirs() }

        val repo = DailyReminderRepository(app)
        repo.ensureOfflineSeeded()
        reminders = repo.observeReminders().first()

        quranVerseReminder = reminders.first { it.id == "q_2_186" }
        bukhari6406 = reminders.first { it.id == "h_bukhari_6406" }
        longHadith = reminders.first { it.id == "h_nawawi_1" }
        dailyDuaReminder = reminders.first { it.category == ReminderCategory.DAILY_DUA }
        sampleDua = DuaCatalog.allDuas.first { it.category == DuaCategory.PROTECTION }
        longDua = DuaCatalog.allDuas.maxBy { it.arabic.length + it.translation.length }
    }

    @After
    fun tearDown() {
        tempPicturesRoot.deleteRecursively()
    }

    private fun clearFileProviderStaticCache() {
        runCatching {
            val cacheField = FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    @Test
    fun `all 12 interface languages define localized three-action share labels and gallery messages`() {
        val enCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        assertEquals("Share as Image", enCtx.getString(R.string.share_as_image))
        assertEquals("Save Image", enCtx.getString(R.string.share_save_image))
        assertEquals("Share as Text", enCtx.getString(R.string.share_as_text))

        val enSave = enCtx.getString(R.string.share_save_image)
        val enSaved = enCtx.getString(R.string.share_saved_to_gallery)
        val enRetry = enCtx.getString(R.string.share_action_retry)

        for (lang in AppLanguage.entries) {
            val ctx = AppLocaleManager.createLocalizedContext(app, lang)
            val title = ctx.getString(R.string.share_sheet_title)
            val asImage = ctx.getString(R.string.share_as_image)
            val saveImage = ctx.getString(R.string.share_save_image)
            val asText = ctx.getString(R.string.share_as_text)
            val savedMsg = ctx.getString(R.string.share_saved_to_gallery)
            val failMsg = ctx.getString(R.string.share_save_failed)
            val retryLabel = ctx.getString(R.string.share_action_retry)

            assertTrue("Blank share_sheet_title for ${lang.code}", title.isNotBlank())
            assertTrue("Blank share_as_image for ${lang.code}", asImage.isNotBlank())
            assertTrue("Blank share_save_image for ${lang.code}", saveImage.isNotBlank())
            assertTrue("Blank share_as_text for ${lang.code}", asText.isNotBlank())
            assertTrue("Blank share_saved_to_gallery for ${lang.code}", savedMsg.isNotBlank())
            assertTrue("Blank share_save_failed for ${lang.code}", failMsg.isNotBlank())
            assertTrue("Blank share_action_retry for ${lang.code}", retryLabel.isNotBlank())

            if (lang != AppLanguage.ENGLISH) {
                assertNotEquals("Expected localized share_save_image for ${lang.code}", enSave, saveImage)
                assertNotEquals("Expected localized share_saved_to_gallery for ${lang.code}", enSaved, savedMsg)
                assertNotEquals("Expected localized share_action_retry for ${lang.code}", enRetry, retryLabel)
            }
        }
    }

    @Test
    fun `malayalam Sahih al-Bukhari 6406 uses exact title and meaning heading with official Google Play badge`() = runBlocking {
        val mlCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.MALAYALAM)
        val content = VelichamShareContentFactory.fromDailyReminder(
            context = mlCtx,
            reminder = bukhari6406,
            appLanguage = AppLanguage.MALAYALAM,
            showMeanings = true
        )

        assertEquals(ShareContentType.HADITH, content.contentType)
        assertTrue("Sahih al-Bukhari 6406 must be marked verified", content.isVerified)
        assertEquals(ShareLocalizationHelper.BUKHARI_6406_MALAYALAM_TITLE, content.title)
        assertEquals("തുലാസിൽ ഭാരമുള്ള രണ്ട് വചനങ്ങൾ", content.title)
        assertEquals(bukhari6406.arabicText, content.arabicText)
        assertEquals(listOf(TranslationLanguageCatalog.MALAYALAM), content.visibleTranslations.map { it.language })
        assertEquals(bukhari6406.malayalamMeaning, content.visibleTranslations.single().text)

        // Plain-text formatting check
        val plainText = VelichamShareFormatter.formatAsPlainText(content, mlCtx)
        assertTrue(plainText.startsWith("തുലാസിൽ ഭാരമുള്ള രണ്ട് വചനങ്ങൾ\n\n"))
        assertTrue(plainText.contains(bukhari6406.arabicText))
        assertTrue("Plain text must use മലയാള അർത്ഥം heading", plainText.contains("മലയാള അർത്ഥം:\n${bukhari6406.malayalamMeaning}"))
        assertFalse("English meaning must never leak when Malayalam is active", plainText.contains(bukhari6406.englishMeaning))
        assertTrue(plainText.contains("Sahih al-Bukhari 6406"))
        assertTrue(plainText.contains(bukhari6406.sourceDetail))

        // Card bitmap rendering check
        val rendered = VelichamShareCardRenderer.renderCardBitmap(mlCtx, content)
        try {
            assertEquals(1080, rendered.widthPx)
            assertTrue(rendered.heightPx >= VelichamShareCardRenderer.MIN_CARD_HEIGHT_PX)
            assertTrue(rendered.contentBottomY + 40 <= rendered.footerTopY)
            assertEquals("തുലാസിൽ ഭാരമുള്ള രണ്ട് വചനങ്ങൾ", rendered.renderedTitle)
            assertEquals(listOf("മലയാള അർത്ഥം"), rendered.renderedTranslationHeadings)
            assertTrue(rendered.includedArabic)
            assertTrue(rendered.includedReference)
            assertTrue(rendered.includedSourceDetail)
            assertFalse(rendered.includedTransliteration)

            // Confirm official unmodified Google Play badge PNG loads and renders cleanly on canvas
            val playBadge = ContextCompat.getDrawable(mlCtx, R.drawable.ic_google_play_badge)
            assertNotNull("ic_google_play_badge drawable must exist", playBadge)
            assertTrue("ic_google_play_badge must be an official raster PNG BitmapDrawable", playBadge is BitmapDrawable)
            // Sample a pixel in the deep emerald background area to verify brand palette
            val cornerPixel = rendered.bitmap.getPixel(10, 10)
            val red = android.graphics.Color.red(cornerPixel)
            val green = android.graphics.Color.green(cornerPixel)
            val blue = android.graphics.Color.blue(cornerPixel)
            assertTrue("Background must be deep emerald (green > red & green > blue)", green > red && green > blue)
        } finally {
            rendered.bitmap.recycle()
        }

        // English title must remain untouched when English is active
        val enCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        val enContent = VelichamShareContentFactory.fromDailyReminder(
            context = enCtx,
            reminder = bukhari6406,
            appLanguage = AppLanguage.ENGLISH,
            showMeanings = true
        )
        assertEquals(bukhari6406.title, enContent.title)
    }

    @Test
    fun `saved gallery PNG is byte-for-byte identical to shared PNG across every content type and long passages`() = runBlocking {
        val enCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        val mlCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.MALAYALAM)

        val veryLongPassage = longHadith.copy(
            id = "h_long_combined",
            arabicText = "${longHadith.arabicText} ${quranVerseReminder.arabicText} ${bukhari6406.arabicText}",
            englishMeaning = "${longHadith.englishMeaning} ${quranVerseReminder.englishMeaning} ${bukhari6406.englishMeaning}"
        )

        val testCases = listOf(
            enCtx to VelichamShareContentFactory.fromDailyReminder(enCtx, quranVerseReminder, AppLanguage.ENGLISH, showMeanings = true),
            mlCtx to VelichamShareContentFactory.fromDailyReminder(mlCtx, bukhari6406, AppLanguage.MALAYALAM, showMeanings = true),
            enCtx to VelichamShareContentFactory.fromDailyReminder(enCtx, dailyDuaReminder, AppLanguage.ENGLISH, showMeanings = true),
            enCtx to VelichamShareContentFactory.fromAuthenticDua(enCtx, sampleDua, AppLanguage.ENGLISH, showMeanings = true),
            enCtx to VelichamShareContentFactory.fromAuthenticDua(enCtx, longDua, AppLanguage.ENGLISH, showMeanings = true),
            enCtx to VelichamShareContentFactory.fromDailyReminder(enCtx, veryLongPassage, AppLanguage.ENGLISH, showMeanings = true)
        )

        for ((ctx, content) in testCases) {
            val shared = VelichamShareCardRenderer.exportToCachePng(ctx, content)
            val saved = VelichamShareCardRenderer.saveToGallery(
                context = ctx,
                content = content,
                legacyBasePicturesDirOverride = tempPicturesRoot
            )

            assertTrue("Shared cache file must exist for ${content.id}", shared.file.exists())
            assertNotNull("Saved legacy file path must be present", saved.legacyFilePath)
            val savedFile = File(saved.legacyFilePath!!)
            assertTrue("Saved gallery file must exist at ${savedFile.absolutePath}", savedFile.exists())
            assertEquals("Velicham", savedFile.parentFile?.name)
            assertEquals(VelichamShareCardRenderer.GALLERY_RELATIVE_PATH, saved.relativePath)

            // Descriptive filename with prefix + unique suffix
            assertTrue(
                "Filename must start with velicham_${content.contentType.filenamePrefix}_, got ${saved.displayName}",
                saved.displayName.startsWith("velicham_${content.contentType.filenamePrefix}_") &&
                    saved.displayName.endsWith(".png")
            )

            // Identical PNG bytes between Share as Image and Save Image!
            val sharedBytes = shared.file.readBytes()
            val savedBytes = savedFile.readBytes()
            assertTrue(
                "Saved gallery PNG must match shared PNG byte-for-byte for ${content.id}",
                savedBytes.contentEquals(sharedBytes)
            )
            assertEquals(shared.widthPx, saved.widthPx)
            assertEquals(shared.heightPx, saved.heightPx)
            assertEquals(1080, saved.widthPx)
            assertTrue("Content must not clip or overlap footer for ${content.id}", saved.contentBottomY + 40 <= saved.footerTopY)

            // Reopen and decode saved PNG to verify valid gallery image
            val decoded = BitmapFactory.decodeFile(savedFile.absolutePath)
            assertNotNull("Reopened gallery PNG must decode cleanly for ${content.id}", decoded)
            assertEquals(1080, decoded.width)
            assertEquals(saved.heightPx, decoded.height)
            decoded.recycle()

            // Verify Share as Text also works cleanly for each content type
            val textChooser = VelichamShareFormatter.buildTextShareChooser(ctx, content)
            val textTarget = extractTargetIntent(textChooser)!!
            val text = textTarget.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            assertTrue("Plain text must include verbatim Arabic for ${content.id}", text.contains(content.arabicText))
            if (content.sourceReference.isNotBlank()) {
                assertTrue("Plain text must include reference for ${content.id}", text.contains(content.sourceReference))
            }
        }

        // Verify repeated saves of the exact same item generate distinct filenames (no overwrite collision)
        val firstSave = VelichamShareCardRenderer.saveToGallery(
            context = enCtx,
            content = testCases.first().second,
            legacyBasePicturesDirOverride = tempPicturesRoot
        )
        val secondSave = VelichamShareCardRenderer.saveToGallery(
            context = enCtx,
            content = testCases.first().second,
            legacyBasePicturesDirOverride = tempPicturesRoot
        )
        assertNotEquals(
            "Repeated saves must produce unique filenames",
            firstSave.displayName,
            secondSave.displayName
        )
        assertTrue(File(firstSave.legacyFilePath!!).exists())
        assertTrue(File(secondSave.legacyFilePath!!).exists())

        // Confirm very long passage expanded dynamically past MIN_CARD_HEIGHT_PX
        val longRendered = VelichamShareCardRenderer.renderCardBitmap(enCtx, testCases.last().second)
        try {
            assertTrue(
                "Long passage height (${longRendered.heightPx}) must expand beyond 1350px",
                longRendered.heightPx > VelichamShareCardRenderer.MIN_CARD_HEIGHT_PX
            )
        } finally {
            longRendered.bitmap.recycle()
        }
    }

    @Test
    fun `empty fields and unsupported verification labels are omitted without extra spacing`() {
        val enCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        val minimalContent = VelichamShareContent(
            id = "minimal_quran_test",
            contentType = ShareContentType.QURAN_AYAH,
            categoryLabel = "",
            isVerified = false,
            title = "",
            arabicText = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
            transliteration = "",
            visibleTranslations = emptyList(),
            sourceReference = "",
            sourceDetail = "",
            footerSubtitle = ""
        )
        val rendered = VelichamShareCardRenderer.renderCardBitmap(enCtx, minimalContent)
        try {
            assertFalse(rendered.includedCategory)
            assertFalse(rendered.includedTitle)
            assertTrue(rendered.includedArabic)
            assertFalse(rendered.includedTransliteration)
            assertFalse(rendered.includedReference)
            assertFalse(rendered.includedSourceDetail)
            assertTrue(rendered.includedLanguages.isEmpty())
            assertTrue(rendered.contentBottomY + 40 <= rendered.footerTopY)
        } finally {
            rendered.bitmap.recycle()
        }

        // Unverified Hadith must not display "Verified Hadith"
        val unverifiedHadith = bukhari6406.copy(
            id = "h_unverified",
            sourceReference = "General Teaching",
            sourceDetail = ""
        )
        val unverifiedContent = VelichamShareContentFactory.fromDailyReminder(
            context = enCtx,
            reminder = unverifiedHadith,
            appLanguage = AppLanguage.ENGLISH,
            showMeanings = true
        )
        assertFalse(unverifiedContent.isVerified)
        assertEquals("Hadith", unverifiedContent.categoryLabel)

        // Authentic Dua under Tamil (no Tamil translation available) must NOT silently substitute English
        val taCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.TAMIL)
        val tamilDuaContent = VelichamShareContentFactory.fromAuthenticDua(
            context = taCtx,
            dua = sampleDua,
            appLanguage = AppLanguage.TAMIL,
            showMeanings = true
        )
        assertTrue("Must not substitute English for missing Tamil Dua translation", tamilDuaContent.visibleTranslations.isEmpty())
        val tamilDuaText = VelichamShareFormatter.formatAsPlainText(tamilDuaContent, taCtx)
        assertTrue(tamilDuaText.contains(sampleDua.arabic))
        assertFalse(tamilDuaText.contains(sampleDua.translation))

        // Reusable factory coverage for Quran Ayah and Dhikr
        val ayahContent = VelichamShareContentFactory.fromQuranAyah(
            context = enCtx,
            surahNumber = 1,
            ayahNumber = 1,
            surahName = "Al-Fatihah",
            arabicText = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
            visibleTranslations = listOf(VisibleTranslation(TranslationLanguageCatalog.ENGLISH, "In the name of Allah, the Entirely Merciful, the Especially Merciful.")),
            translatorAttribution = "Saheeh International",
            appLanguage = AppLanguage.ENGLISH
        )
        assertEquals(ShareContentType.QURAN_AYAH, ayahContent.contentType)
        assertEquals("Surah Al-Fatihah 1:1", ayahContent.sourceReference)

        val dhikrContent = VelichamShareContentFactory.fromDhikr(
            context = enCtx,
            id = "dhikr_subhanallah",
            title = "SubhanAllah",
            arabicText = "سُبْحَانَ اللَّهِ",
            transliteration = "SubhanAllah",
            availableTranslations = mapOf("en" to "Glory be to Allah"),
            reference = "Sahih Muslim",
            appLanguage = AppLanguage.ENGLISH,
            translationLanguage = TranslationLanguageCatalog.ENGLISH,
            showMeanings = true
        )
        assertEquals(ShareContentType.DHIKR, dhikrContent.contentType)
        assertEquals(listOf(TranslationLanguageCatalog.ENGLISH), dhikrContent.visibleTranslations.map { it.language })
    }

    @Test
    fun `gallery save failure throws cleanly and leaves no incomplete files behind`() = runBlocking {
        val enCtx = AppLocaleManager.createLocalizedContext(app, AppLanguage.ENGLISH)
        val content = VelichamShareContentFactory.fromDailyReminder(
            context = enCtx,
            reminder = quranVerseReminder,
            appLanguage = AppLanguage.ENGLISH,
            showMeanings = true
        )

        // Create a regular file named "Velicham" inside a temporary root so mkdirs() fails deterministically
        val blockedRoot = File(app.cacheDir, "blocked_gallery_${System.nanoTime()}").apply { mkdirs() }
        val blockingFile = File(blockedRoot, VelichamShareCardRenderer.GALLERY_SUBFOLDER).apply { writeText("block") }
        try {
            var threw = false
            try {
                VelichamShareCardRenderer.saveToGallery(
                    context = enCtx,
                    content = content,
                    legacyBasePicturesDirOverride = blockedRoot
                )
            } catch (_: IOException) {
                threw = true
            }
            assertTrue("Expected IOException when gallery folder cannot be created", threw)
            assertEquals("No partial PNG files may be left behind", listOf("Velicham"), blockedRoot.list()?.toList())
        } finally {
            blockingFile.delete()
            blockedRoot.deleteRecursively()
        }
    }

    @Test
    fun `DuaLibraryScreen share button opens unified three-action menu and supports text, image, and retryable save`() {
        val dispatchedIntents = mutableListOf<Intent>()
        var saveAttempts = 0
        var savedSuccessfully = false
        val targetDua = DuaCatalog.allDuas.first { it.category == DuaCategory.PROTECTION }

        composeTestRule.setContent {
            ProvideAppLanguage(AppLanguage.ENGLISH) {
                VelichamTheme {
                    DuaLibraryScreen(
                        worshipState = WorshipToolsUiState(),
                        onBack = {},
                        onToggleBookmark = {},
                        appLanguage = AppLanguage.ENGLISH,
                        showMeanings = true,
                        onLaunchShareIntent = { dispatchedIntents.add(it) },
                        onSaveImageOverride = { ctx, content ->
                            saveAttempts++
                            if (saveAttempts == 1) {
                                throw IOException("Simulated gallery write failure")
                            }
                            VelichamShareCardRenderer.saveToGallery(
                                context = ctx,
                                content = content,
                                legacyBasePicturesDirOverride = tempPicturesRoot
                            ).also { savedSuccessfully = true }
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Filter to Protection category so exact filtered item routing is also verified
        composeTestRule.onNodeWithTag("dua_cat_${DuaCategory.PROTECTION.name.lowercase()}")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        // 1. Tap Share on exact Dua -> confirm all 3 actions appear -> choose Share as Text
        composeTestRule.onNodeWithTag("dua_library_screen")
            .performScrollToNode(hasTestTag("dua_share_${targetDua.id}"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dua_share_${targetDua.id}").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("velicham_share_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share as Image").assertIsDisplayed()
        composeTestRule.onNodeWithText("Save Image").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share as Text").assertIsDisplayed()

        composeTestRule.onNodeWithTag("share_as_text_option").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, dispatchedIntents.size)
        val textTarget = extractTargetIntent(dispatchedIntents[0])!!
        assertEquals("text/plain", textTarget.type)
        val sharedText = textTarget.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(sharedText.contains(targetDua.title))
        assertTrue(sharedText.contains(targetDua.arabic))
        assertTrue(sharedText.contains(targetDua.transliteration))
        assertTrue(sharedText.contains(targetDua.translation))
        assertTrue("Must preserve Source: prefix for Dua text shares", sharedText.contains("Source: ${targetDua.reference}"))

        // 2. Tap Share again -> choose Share as Image
        composeTestRule.onNodeWithTag("dua_share_${targetDua.id}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("share_as_image_option").performClick()
        composeTestRule.waitUntil(timeoutMillis = 10_000L) { dispatchedIntents.size == 2 }

        val imageTarget = extractTargetIntent(dispatchedIntents[1])!!
        assertEquals("image/png", imageTarget.type)
        val streamUri = extractStreamUri(imageTarget)!!
        assertTrue(streamUri.toString().contains("shared_cards/velicham_dua_"))
        assertTrue(streamUri.toString().endsWith(".png"))

        // 3. Tap Share again -> choose Save Image -> first attempt fails -> Retry button appears -> Retry succeeds
        composeTestRule.onNodeWithTag("dua_share_${targetDua.id}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_image_option").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) { saveAttempts == 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reflection_share_error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_retry_button").assertIsDisplayed().performClick()

        composeTestRule.waitUntil(timeoutMillis = 10_000L) { savedSuccessfully }
        composeTestRule.waitForIdle()

        // Confirmation banner appears and user remains on Dua Library screen
        composeTestRule.onNodeWithTag("share_save_confirmation_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dua_share_${targetDua.id}").assertIsDisplayed()
        val savedFiles = File(tempPicturesRoot, "Velicham").listFiles().orEmpty()
        assertEquals(1, savedFiles.size)
        assertTrue(savedFiles.single().name.startsWith("velicham_dua_"))
    }

    @Test
    fun `DailyRemindersScreen Malayalam Bukhari 6406 share sheet saves image with confirmation banner`() {
        val state = VelichamUiState(
            isReady = true,
            preferences = UserPreferences(
                appLanguage = AppLanguage.MALAYALAM,
                translationLanguage = TranslationLanguageCatalog.MALAYALAM,
                showMeanings = true,
                dailyReminder = DailyReminderPreferences(enabled = true)
            ),
            todayReminder = quranVerseReminder,
            allReminders = listOf(quranVerseReminder, bukhari6406)
        )
        var savedImage: SavedGalleryImage? = null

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
                        onSaveImageOverride = { ctx, content ->
                            VelichamShareCardRenderer.saveToGallery(
                                context = ctx,
                                content = content,
                                legacyBasePicturesDirOverride = tempPicturesRoot
                            ).also { savedImage = it }
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("daily_reminders_lazy_column")
            .performScrollToNode(hasTestTag("reminder_library_card_${bukhari6406.id}"))
        composeTestRule.waitForIdle()

        // Malayalam card displays the requested title
        composeTestRule.onNodeWithText("തുലാസിൽ ഭാരമുള്ള രണ്ട് വചനങ്ങൾ").assertIsDisplayed()

        composeTestRule.onNodeWithTag("reminder_library_share_${bukhari6406.id}")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reflection_share_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_image_option").performClick()

        composeTestRule.waitUntil(timeoutMillis = 10_000L) { savedImage != null }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_save_confirmation_banner").assertIsDisplayed()
        val result = savedImage!!
        assertTrue(result.displayName.startsWith("velicham_hadith_sahih_al_bukhari_6406_"))
        val savedFile = File(result.legacyFilePath!!)
        assertTrue(savedFile.exists())
        val decoded = BitmapFactory.decodeFile(savedFile.absolutePath)
        assertNotNull(decoded)
        assertEquals(1080, decoded.width)
        decoded.recycle()
    }

    @Test
    fun `all 12 app languages resolve distinct official unmodified raster Google Play badge PNGs`() {
        val seenHashes = mutableMapOf<String, AppLanguage>()
        for (lang in AppLanguage.entries) {
            val ctx = AppLocaleManager.createLocalizedContext(app, lang)
            val drawable = ContextCompat.getDrawable(ctx, R.drawable.ic_google_play_badge)
            assertNotNull("Missing ic_google_play_badge for ${lang.code}", drawable)
            assertTrue(
                "Expected official raster BitmapDrawable for ${lang.code}, got ${drawable?.javaClass?.simpleName}",
                drawable is BitmapDrawable
            )

            val rawBytes = ctx.resources.openRawResource(R.drawable.ic_google_play_badge).use { it.readBytes() }
            assertTrue("Expected valid PNG header for ${lang.code}", rawBytes.size > 1000)
            assertEquals(0x89.toByte(), rawBytes[0])
            assertEquals('P'.code.toByte(), rawBytes[1])
            assertEquals('N'.code.toByte(), rawBytes[2])
            assertEquals('G'.code.toByte(), rawBytes[3])

            val digestHex = MessageDigest.getInstance("SHA-256")
                .digest(rawBytes)
                .joinToString("") { "%02x".format(it) }
            val previous = seenHashes.put(digestHex, lang)
            assertTrue(
                "Expected distinct official localized Google Play badge for ${lang.code}, collided with ${previous?.code}",
                previous == null
            )

            val opts = BitmapFactory.Options().apply { inScaled = false }
            val bmp = BitmapFactory.decodeResource(ctx.resources, R.drawable.ic_google_play_badge, opts)
            assertNotNull("Failed to decode official badge PNG for ${lang.code}", bmp)
            try {
                val expectedWidth = if (lang == AppLanguage.BENGALI) 481 else 478
                assertEquals("Unexpected official PNG width for ${lang.code}", expectedWidth, bmp.width)
                assertEquals("Unexpected official PNG height for ${lang.code}", 142, bmp.height)
            } finally {
                bmp.recycle()
            }
        }
        assertEquals(12, seenHashes.size)
    }

    @Test
    fun `shared and saved cards render official full-color Google Play badge unmodified with preserved aspect ratio`() = runBlocking {
        val localesToVerify = listOf(
            AppLanguage.ENGLISH to bukhari6406,
            AppLanguage.MALAYALAM to bukhari6406
        )

        for ((lang, reminder) in localesToVerify) {
            val ctx = AppLocaleManager.createLocalizedContext(app, lang)
            val content = VelichamShareContentFactory.fromDailyReminder(
                context = ctx,
                reminder = reminder,
                appLanguage = lang,
                showMeanings = true
            )

            val rendered = VelichamShareCardRenderer.renderCardBitmap(ctx, content)
            val badgeBounds = rendered.badgeBounds
            val intrinsicRatio = rendered.badgeIntrinsicRatio
            rendered.bitmap.recycle()

            assertNotNull("Official Google Play badge must be drawn for ${lang.code}", badgeBounds)
            val bounds = badgeBounds!!
            assertTrue("Badge intrinsic aspect ratio must be positive", intrinsicRatio > 3.0f)

            val drawnRatio = bounds.width() / bounds.height()
            assertTrue(
                "Drawn badge aspect ratio ($drawnRatio) must match intrinsic ratio ($intrinsicRatio) without distortion",
                abs(drawnRatio - intrinsicRatio) < 0.01f
            )

            // Verify Google Play minimum clearspace (>= 1/4 of badge height) from footer divider & card frame
            val minClearSpace = bounds.height() * 0.25f
            assertTrue(
                "Badge top must maintain clearspace below footer divider",
                bounds.top - rendered.footerTopY >= minClearSpace
            )
            assertTrue(
                "Badge bottom must stay comfortably inside bottom gold frame",
                (rendered.heightPx - 42f) - bounds.bottom >= minClearSpace
            )
            assertTrue(
                "Badge right must stay comfortably inside right gold frame",
                (rendered.widthPx - 42f) - bounds.right >= minClearSpace
            )

            // Verify both Share as Image and Save Image outputs are byte-for-byte identical and contain full-color official badge pixels
            val exported = VelichamShareCardRenderer.exportToCachePng(ctx, content)
            val saved = VelichamShareCardRenderer.saveToGallery(
                context = ctx,
                content = content,
                legacyBasePicturesDirOverride = tempPicturesRoot
            )
            val sharedBytes = exported.file.readBytes()
            val savedBytes = File(saved.legacyFilePath!!).readBytes()
            assertTrue("Shared and saved PNGs must be identical for ${lang.code}", sharedBytes.contentEquals(savedBytes))

            val decoded = BitmapFactory.decodeByteArray(savedBytes, 0, savedBytes.size)
            assertNotNull("Decoded final PNG must not be null", decoded)
            try {
                var blackPillPixels = 0
                var whiteTextPixels = 0
                var playBluePixels = 0
                var playRedPixels = 0
                var playYellowPixels = 0
                var playGreenPixels = 0

                val startX = bounds.left.toInt().coerceAtLeast(0)
                val endX = bounds.right.toInt().coerceAtMost(decoded.width - 1)
                val startY = bounds.top.toInt().coerceAtLeast(0)
                val endY = bounds.bottom.toInt().coerceAtMost(decoded.height - 1)

                for (y in startY..endY) {
                    for (x in startX..endX) {
                        val px = decoded.getPixel(x, y)
                        val r = Color.red(px)
                        val g = Color.green(px)
                        val b = Color.blue(px)
                        if (r < 12 && g < 12 && b < 12) blackPillPixels++
                        if (r > 230 && g > 230 && b > 230) whiteTextPixels++
                        if (b > 190 && r < 110 && g in 100..210) playBluePixels++
                        if (r > 190 && g < 90 && b < 90) playRedPixels++
                        if (r > 210 && g > 150 && b < 70) playYellowPixels++
                        if (g > 150 && r < 90 && b < 130) playGreenPixels++
                    }
                }

                assertTrue("Official badge must have pure black background pill (found $blackPillPixels)", blackPillPixels > 2000)
                assertTrue("Official badge must have crisp white typography (found $whiteTextPixels)", whiteTextPixels > 200)
                assertTrue("Official badge must preserve Play triangle blue (found $playBluePixels)", playBluePixels > 30)
                assertTrue("Official badge must preserve Play triangle red (found $playRedPixels)", playRedPixels > 20)
                assertTrue("Official badge must preserve Play triangle yellow (found $playYellowPixels)", playYellowPixels > 20)
                assertTrue("Official badge must preserve Play triangle green (found $playGreenPixels)", playGreenPixels > 20)
            } finally {
                decoded.recycle()
            }
        }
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
