package com.example.localization

import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog

data class VisibleTranslation(
    val language: TranslationLanguage,
    val text: String
)

data class ResolvedReflectionTranslations(
    val visibleTranslations: List<VisibleTranslation>,
    val unavailableSelectedLanguage: TranslationLanguage?
)

/**
 * Single source of truth for resolving which reviewed religious translation is visible
 * (and eligible for notifications and sharing) for any Daily Reflection, Dua, or Adhkar entry.
 *
 * Guarantees:
 * - Follows the independent app-wide [TranslationLanguage] and global [showMeanings] preference.
 * - Never fabricates missing religious translations.
 * - Never silently substitutes another language when a reviewed translation is unavailable.
 * - Keeps original Arabic always visible.
 */
object ReligiousTranslationResolver {

    /**
     * Resolves the reviewed translation for a [DailyIslamicReminder] using the app-wide
     * [translationLanguage] and [showMeanings] preference.
     */
    fun resolveDailyReflection(
        reminder: DailyIslamicReminder,
        translationLanguage: TranslationLanguage,
        showMeanings: Boolean
    ): ResolvedReflectionTranslations {
        if (!showMeanings) {
            return ResolvedReflectionTranslations(
                visibleTranslations = emptyList(),
                unavailableSelectedLanguage = null
            )
        }

        val availableMap = buildDailyReflectionTranslationMap(reminder)
        val text = availableMap[translationLanguage.code]?.trim().orEmpty()
        return if (text.isNotEmpty()) {
            ResolvedReflectionTranslations(
                visibleTranslations = listOf(VisibleTranslation(translationLanguage, text)),
                unavailableSelectedLanguage = null
            )
        } else {
            ResolvedReflectionTranslations(
                visibleTranslations = emptyList(),
                unavailableSelectedLanguage = translationLanguage
            )
        }
    }

    /**
     * Resolves the reviewed translation for a Dua or Adhkar item using the app-wide
     * [translationLanguage] and [showMeanings] preference.
     */
    fun resolveWorshipItemTranslation(
        availableTranslations: Map<String, String>,
        translationLanguage: TranslationLanguage,
        showMeanings: Boolean
    ): ResolvedReflectionTranslations {
        if (!showMeanings) {
            return ResolvedReflectionTranslations(
                visibleTranslations = emptyList(),
                unavailableSelectedLanguage = null
            )
        }

        val normalizedMap = availableTranslations.entries.associate { (k, v) ->
            TranslationLanguageCatalog.normalizeCode(k) to v
        }
        val text = normalizedMap[translationLanguage.code]?.trim().orEmpty()
        return if (text.isNotEmpty()) {
            ResolvedReflectionTranslations(
                visibleTranslations = listOf(VisibleTranslation(translationLanguage, text)),
                unavailableSelectedLanguage = null
            )
        } else {
            ResolvedReflectionTranslations(
                visibleTranslations = emptyList(),
                unavailableSelectedLanguage = translationLanguage
            )
        }
    }

    fun buildDailyReflectionTranslationMap(reminder: DailyIslamicReminder): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        if (reminder.englishMeaning.isNotBlank()) {
            map[TranslationLanguageCatalog.ENGLISH.code] = reminder.englishMeaning
        }
        if (reminder.malayalamMeaning.isNotBlank()) {
            map[TranslationLanguageCatalog.MALAYALAM.code] = reminder.malayalamMeaning
        }
        reminder.additionalTranslations.forEach { (code, text) ->
            val normalized = TranslationLanguageCatalog.normalizeCode(code)
            if (normalized.isNotEmpty() && text.isNotBlank() && !map.containsKey(normalized)) {
                map[normalized] = text
            }
        }
        return map
    }

    /**
     * Compatibility overload for callers referencing [AppLanguage] directly.
     */
    fun resolveDailyReflection(
        reminder: DailyIslamicReminder,
        appLanguage: AppLanguage,
        showMeanings: Boolean
    ): ResolvedReflectionTranslations {
        if (!showMeanings || appLanguage == AppLanguage.ARABIC) {
            return ResolvedReflectionTranslations(emptyList(), null)
        }
        val mapped = TranslationLanguageCatalog.fromAppLanguage(appLanguage)
            ?: TranslationLanguage(
                code = appLanguage.code,
                nativeName = appLanguage.nativeName,
                englishName = appLanguage.englishName,
                group = appLanguage.group,
                isRtl = appLanguage.isRtl,
                preferredQuranEditionId = appLanguage.preferredQuranEditionId
            )
        return resolveDailyReflection(reminder, mapped, showMeanings)
    }
}
