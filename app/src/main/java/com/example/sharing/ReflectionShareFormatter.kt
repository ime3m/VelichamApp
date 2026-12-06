package com.example.sharing

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.localization.VisibleTranslation

data class ReflectionShareOptions(
    val includeEnglish: Boolean,
    val includeMalayalam: Boolean,
    val googlePlayListingUrl: String? = null,
    val visibleTranslations: List<VisibleTranslation>? = null,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH
)

/**
 * Compatibility facade delegating Daily Reflection formatting and Sharesheet intents
 * to [VelichamShareFormatter].
 */
object ReflectionShareFormatter {

    const val FOOTER_SIGNATURE = VelichamShareFormatter.FOOTER_SIGNATURE

    /**
     * Resolves the confirmed public Google Play listing URL from string resources, or null if not yet configured.
     */
    fun resolveConfirmedPlayUrl(context: Context): String? {
        return runCatching { context.getString(R.string.google_play_listing_url) }
            .getOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    /**
     * Resolves the exact ordered, deduplicated list of translations to include in both text and image shares.
     */
    fun resolveOrderedTranslations(
        reminder: DailyIslamicReminder,
        options: ReflectionShareOptions
    ): List<VisibleTranslation> {
        val explicit = options.visibleTranslations
        if (explicit != null) {
            val seen = LinkedHashSet<TranslationLanguage>()
            return explicit.filter { item ->
                item.text.isNotBlank() && seen.add(item.language)
            }
        }
        return buildList {
            if (options.includeEnglish && reminder.englishMeaning.isNotBlank()) {
                add(VisibleTranslation(TranslationLanguageCatalog.ENGLISH, reminder.englishMeaning))
            }
            if (options.includeMalayalam && reminder.malayalamMeaning.isNotBlank()) {
                add(VisibleTranslation(TranslationLanguageCatalog.MALAYALAM, reminder.malayalamMeaning))
            }
        }
    }

    fun formatAsPlainText(
        reminder: DailyIslamicReminder,
        options: ReflectionShareOptions,
        context: Context? = null
    ): String {
        val content = VelichamShareContent(
            id = reminder.id,
            contentType = ShareContentType.REFLECTION,
            title = ShareLocalizationHelper.resolveReminderDisplayTitle(reminder, options.appLanguage),
            arabicText = reminder.arabicText,
            visibleTranslations = resolveOrderedTranslations(reminder, options),
            sourceReference = reminder.sourceReference,
            sourceDetail = reminder.sourceDetail,
            appLanguage = options.appLanguage,
            googlePlayListingUrl = options.googlePlayListingUrl
        )
        return VelichamShareFormatter.formatAsPlainText(content, context)
    }

    fun buildTextShareIntent(
        reminder: DailyIslamicReminder,
        options: ReflectionShareOptions,
        context: Context? = null
    ): Intent {
        val content = VelichamShareContent(
            id = reminder.id,
            contentType = ShareContentType.REFLECTION,
            title = ShareLocalizationHelper.resolveReminderDisplayTitle(reminder, options.appLanguage),
            arabicText = reminder.arabicText,
            visibleTranslations = resolveOrderedTranslations(reminder, options),
            sourceReference = reminder.sourceReference,
            sourceDetail = reminder.sourceDetail,
            appLanguage = options.appLanguage,
            googlePlayListingUrl = options.googlePlayListingUrl
        )
        return VelichamShareFormatter.buildTextShareIntent(content, context)
    }

    fun buildTextShareChooser(
        context: Context,
        reminder: DailyIslamicReminder,
        options: ReflectionShareOptions
    ): Intent {
        val sendIntent = buildTextShareIntent(reminder, options, context)
        return Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_chooser_text_title)
        )
    }

    fun buildImageShareIntent(
        contentUri: Uri,
        reminder: DailyIslamicReminder
    ): Intent {
        val content = VelichamShareContent(
            id = reminder.id,
            contentType = ShareContentType.REFLECTION,
            title = reminder.title
        )
        return VelichamShareFormatter.buildImageShareIntent(contentUri, content)
    }

    fun buildImageShareChooser(
        context: Context,
        contentUri: Uri,
        reminder: DailyIslamicReminder
    ): Intent {
        val sendIntent = buildImageShareIntent(contentUri, reminder)
        return Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_chooser_image_title)
        ).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
