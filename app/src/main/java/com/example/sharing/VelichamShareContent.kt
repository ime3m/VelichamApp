package com.example.sharing

import android.content.Context
import com.example.R
import com.example.data.worship.AuthenticDua
import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.ReminderCategory
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.localization.ReligiousTranslationResolver
import com.example.localization.VisibleTranslation

/**
 * Semantic content category for VELICHAM's unified share card, gallery filename, and text formatter.
 */
enum class ShareContentType(val filenamePrefix: String) {
    QURAN_AYAH("quran"),
    HADITH("hadith"),
    DUA("dua"),
    DHIKR("dhikr"),
    REFLECTION("reflection")
}

/**
 * Reusable, content-agnostic payload rendered by [VelichamShareCardRenderer] and formatted
 * by [VelichamShareFormatter]. Every field is strictly populated from authentic source data;
 * blank fields and their spacing are omitted automatically.
 */
data class VelichamShareContent(
    val id: String,
    val contentType: ShareContentType,
    val categoryLabel: String = "",
    val isVerified: Boolean = false,
    val title: String = "",
    val arabicText: String = "",
    val transliteration: String = "",
    val visibleTranslations: List<VisibleTranslation> = emptyList(),
    val sourceReference: String = "",
    val sourceDetail: String = "",
    val footerSubtitle: String = "",
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val googlePlayListingUrl: String? = null,
    val sourcePrefixInText: Boolean = false
)

/**
 * Context-specific localized display helpers for VELICHAM sharing and reflection cards.
 */
object ShareLocalizationHelper {

    const val MALAYALAM_MEANING_HEADING = "മലയാള അർത്ഥം"
    const val BUKHARI_6406_MALAYALAM_TITLE = "തുലാസിൽ ഭാരമുള്ള രണ്ട് വചനങ്ങൾ"

    /**
     * Resolves the localized display title for a [DailyIslamicReminder].
     * Applies the reviewed Malayalam title specifically for Sahih al-Bukhari 6406 when Malayalam UI is active,
     * preserving the original stored title for all other items and languages.
     */
    fun resolveReminderDisplayTitle(
        reminder: DailyIslamicReminder,
        appLanguage: AppLanguage
    ): String {
        if (appLanguage == AppLanguage.MALAYALAM && isBukhari6406(reminder.id, reminder.sourceReference)) {
            return BUKHARI_6406_MALAYALAM_TITLE
        }
        return reminder.title
    }

    fun isBukhari6406(id: String, sourceReference: String): Boolean {
        if (id.equals("h_bukhari_6406", ignoreCase = true)) return true
        val ref = sourceReference.lowercase()
        return ref.contains("bukhari") && ref.contains("6406")
    }

    /**
     * Returns the localized heading above a translation block in cards and UI.
     * - Malayalam translation + Malayalam UI -> "മലയാള അർത്ഥം"
     * - Any translation + English UI -> "<ENGLISH_NAME> MEANING" (e.g. "MALAYALAM MEANING")
     * - Other UI languages -> localized R.string.daily_meaning_header with translationLanguage.nativeName
     */
    fun resolveMeaningHeading(
        context: Context?,
        translationLanguage: TranslationLanguage,
        appLanguage: AppLanguage
    ): String {
        if (translationLanguage.code == "ml" && appLanguage == AppLanguage.MALAYALAM) {
            return MALAYALAM_MEANING_HEADING
        }
        if (appLanguage == AppLanguage.ENGLISH) {
            return "${translationLanguage.englishName.uppercase()} MEANING"
        }
        return context?.let { ctx ->
            runCatching {
                ctx.getString(R.string.daily_meaning_header, translationLanguage.nativeName)
            }.getOrNull()
        }?.takeIf { it.isNotBlank() } ?: "${translationLanguage.nativeName} MEANING"
    }

    /**
     * Returns the label used for a translation section inside plain-text shares.
     */
    fun resolvePlainTextTranslationLabel(
        translationLanguage: TranslationLanguage,
        appLanguage: AppLanguage
    ): String {
        return when {
            translationLanguage.code == "ml" && appLanguage == AppLanguage.MALAYALAM ->
                MALAYALAM_MEANING_HEADING
            appLanguage == AppLanguage.ENGLISH -> translationLanguage.englishName
            else -> translationLanguage.nativeName
        }
    }

    fun containsNonLatinScript(text: String): Boolean {
        return text.any { ch -> ch.code > 0x024F && !ch.isWhitespace() && ch != '·' && ch != '—' && ch != '–' && ch != '•' }
    }
}

/**
 * Builders mapping VELICHAM domain models into [VelichamShareContent].
 */
object VelichamShareContentFactory {

    fun fromDailyReminder(
        context: Context,
        reminder: DailyIslamicReminder,
        appLanguage: AppLanguage,
        showMeanings: Boolean,
        translationLanguage: TranslationLanguage =
            TranslationLanguageCatalog.fromAppLanguage(appLanguage) ?: TranslationLanguageCatalog.ENGLISH,
        optionsOverride: ReflectionShareOptions? = null
    ): VelichamShareContent {
        val effectiveAppLanguage = optionsOverride?.appLanguage ?: appLanguage
        val visibleTranslations = if (optionsOverride != null) {
            ReflectionShareFormatter.resolveOrderedTranslations(reminder, optionsOverride)
        } else {
            ReligiousTranslationResolver.resolveDailyReflection(
                reminder = reminder,
                translationLanguage = translationLanguage,
                showMeanings = showMeanings
            ).visibleTranslations
        }

        val isVerifiedHadith = reminder.category == ReminderCategory.HADITH &&
            hasVerifiedHadithReference(reminder.sourceReference, reminder.sourceDetail)

        val categoryLabel = when (reminder.category) {
            ReminderCategory.QURAN_VERSE ->
                runCatching { context.getString(R.string.category_quran_verse) }.getOrDefault("Quran Verse")
            ReminderCategory.HADITH -> if (isVerifiedHadith) {
                runCatching { context.getString(R.string.category_hadith) }.getOrDefault("Verified Hadith")
            } else {
                runCatching { context.getString(R.string.share_category_hadith_plain) }.getOrDefault("Hadith")
            }
            ReminderCategory.DAILY_DUA ->
                runCatching { context.getString(R.string.category_daily_dua) }.getOrDefault("Daily Dua")
        }

        val contentType = when (reminder.category) {
            ReminderCategory.QURAN_VERSE -> ShareContentType.QURAN_AYAH
            ReminderCategory.HADITH -> ShareContentType.HADITH
            ReminderCategory.DAILY_DUA -> ShareContentType.DUA
        }

        val playUrl = optionsOverride?.googlePlayListingUrl
            ?: ReflectionShareFormatter.resolveConfirmedPlayUrl(context)

        return VelichamShareContent(
            id = reminder.id,
            contentType = contentType,
            categoryLabel = categoryLabel,
            isVerified = isVerifiedHadith,
            title = ShareLocalizationHelper.resolveReminderDisplayTitle(reminder, effectiveAppLanguage),
            arabicText = reminder.arabicText,
            transliteration = "",
            visibleTranslations = visibleTranslations,
            sourceReference = reminder.sourceReference,
            sourceDetail = reminder.sourceDetail,
            footerSubtitle = runCatching { context.getString(R.string.daily_reflections_title) }
                .getOrDefault("Daily Reflections"),
            appLanguage = effectiveAppLanguage,
            googlePlayListingUrl = playUrl,
            sourcePrefixInText = false
        )
    }

    fun fromAuthenticDua(
        context: Context,
        dua: AuthenticDua,
        appLanguage: AppLanguage,
        showMeanings: Boolean,
        translationLanguage: TranslationLanguage =
            TranslationLanguageCatalog.fromAppLanguage(appLanguage) ?: TranslationLanguageCatalog.ENGLISH,
        includeTransliteration: Boolean = true
    ): VelichamShareContent {
        val resolved = ReligiousTranslationResolver.resolveWorshipItemTranslation(
            availableTranslations = mapOf("en" to dua.translation),
            translationLanguage = translationLanguage,
            showMeanings = showMeanings
        )
        val duaWord = runCatching { context.getString(R.string.share_category_dua) }.getOrDefault("Dua")
        val categoryLabel = if (dua.category.displayName.isNotBlank()) {
            "$duaWord · ${dua.category.displayName}"
        } else {
            duaWord
        }

        return VelichamShareContent(
            id = dua.id,
            contentType = ShareContentType.DUA,
            categoryLabel = categoryLabel,
            isVerified = false,
            title = dua.title,
            arabicText = dua.arabic,
            transliteration = if (includeTransliteration) dua.transliteration else "",
            visibleTranslations = resolved.visibleTranslations,
            sourceReference = dua.reference,
            sourceDetail = "",
            footerSubtitle = runCatching { context.getString(R.string.dua_library_title) }
                .getOrDefault("Dua Library"),
            appLanguage = appLanguage,
            googlePlayListingUrl = ReflectionShareFormatter.resolveConfirmedPlayUrl(context),
            sourcePrefixInText = true
        )
    }

    fun fromQuranAyah(
        context: Context,
        surahNumber: Int,
        ayahNumber: Int,
        surahName: String,
        arabicText: String,
        visibleTranslations: List<VisibleTranslation>,
        translatorAttribution: String = "",
        appLanguage: AppLanguage
    ): VelichamShareContent {
        val reference = if (surahName.isNotBlank()) {
            "Surah $surahName $surahNumber:$ayahNumber"
        } else {
            "$surahNumber:$ayahNumber"
        }
        return VelichamShareContent(
            id = "quran_${surahNumber}_${ayahNumber}",
            contentType = ShareContentType.QURAN_AYAH,
            categoryLabel = runCatching { context.getString(R.string.category_quran_verse) }
                .getOrDefault("Quran Verse"),
            isVerified = false,
            title = if (surahName.isNotBlank()) "$surahName · $surahNumber:$ayahNumber" else "",
            arabicText = arabicText,
            transliteration = "",
            visibleTranslations = visibleTranslations,
            sourceReference = reference,
            sourceDetail = translatorAttribution,
            footerSubtitle = runCatching { context.getString(R.string.nav_quran) }.getOrDefault("Quran"),
            appLanguage = appLanguage,
            googlePlayListingUrl = ReflectionShareFormatter.resolveConfirmedPlayUrl(context),
            sourcePrefixInText = false
        )
    }

    fun fromDhikr(
        context: Context,
        id: String,
        title: String,
        arabicText: String,
        transliteration: String,
        availableTranslations: Map<String, String>,
        reference: String,
        appLanguage: AppLanguage,
        showMeanings: Boolean,
        translationLanguage: TranslationLanguage =
            TranslationLanguageCatalog.fromAppLanguage(appLanguage) ?: TranslationLanguageCatalog.ENGLISH,
        includeTransliteration: Boolean = true
    ): VelichamShareContent {
        val resolved = ReligiousTranslationResolver.resolveWorshipItemTranslation(
            availableTranslations = availableTranslations,
            translationLanguage = translationLanguage,
            showMeanings = showMeanings
        )
        return VelichamShareContent(
            id = id,
            contentType = ShareContentType.DHIKR,
            categoryLabel = runCatching { context.getString(R.string.adhkar_title) }.getOrDefault("Adhkar"),
            isVerified = false,
            title = title,
            arabicText = arabicText,
            transliteration = if (includeTransliteration) transliteration else "",
            visibleTranslations = resolved.visibleTranslations,
            sourceReference = reference,
            sourceDetail = "",
            footerSubtitle = runCatching { context.getString(R.string.adhkar_title) }.getOrDefault("Adhkar"),
            appLanguage = appLanguage,
            googlePlayListingUrl = ReflectionShareFormatter.resolveConfirmedPlayUrl(context),
            sourcePrefixInText = true
        )
    }

    private fun hasVerifiedHadithReference(sourceReference: String, sourceDetail: String): Boolean {
        val combined = "$sourceReference $sourceDetail".lowercase()
        return combined.contains("sahih") ||
            combined.contains("hasan") ||
            combined.contains("bukhari") ||
            combined.contains("muslim") ||
            combined.contains("nawawi") ||
            combined.contains("tirmidhi") ||
            combined.contains("abu dawud") ||
            combined.contains("nasa'i") ||
            combined.contains("ibn majah") ||
            combined.contains("riyad")
    }
}
