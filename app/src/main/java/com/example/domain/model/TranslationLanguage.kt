package com.example.domain.model

import java.util.Locale

/**
 * A reviewed religious translation language available in VELICHAM's content catalogs.
 * Independent from [AppLanguage] (interface language), because UI and translation coverage may differ.
 */
data class TranslationLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val group: LanguageGroup,
    val isRtl: Boolean = false,
    val preferredQuranEditionId: String? = null
) {
    /**
     * Whether a non-Latin complex script typeface (Android system sans-serif fallback) should be used
     * for clean shaping in Canvas/Bitmap rendering.
     */
    val requiresSystemScriptTypeface: Boolean
        get() = code !in setOf("en", "id", "ms", "tr", "fr", "de", "es")
}

/**
 * Catalog-driven registry of supported religious translation languages.
 *
 * Built dynamically from [QuranCatalog.translationEditions] (and any bundled reviewed reflection/dua
 * translations), ordered with supported South Indian languages first (മലയാളം, தமிழ், తెలుగు, ಕನ್ನಡ),
 * followed by English and other languages that have reviewed translations.
 */
object TranslationLanguageCatalog {

    private val SOUTH_INDIAN_ORDER = listOf("ml", "ta", "te", "kn")
    private val GLOBAL_PRIORITY_ORDER = listOf("en", "hi", "ur", "id", "bn", "ms", "tr", "fr", "de", "es")

    /**
     * All reviewed translation languages derived directly from the available translation catalog.
     */
    val allLanguages: List<TranslationLanguage> by lazy {
        buildFromCatalog(QuranCatalog.translationEditions)
    }

    val southIndianLanguages: List<TranslationLanguage>
        get() = allLanguages.filter { it.group == LanguageGroup.SOUTH_INDIAN }

    val otherLanguages: List<TranslationLanguage>
        get() = allLanguages.filter { it.group == LanguageGroup.GLOBAL }

    val ENGLISH: TranslationLanguage
        get() = fromCode("en") ?: TranslationLanguage(
            code = "en",
            nativeName = "English",
            englishName = "English",
            group = LanguageGroup.GLOBAL,
            isRtl = false,
            preferredQuranEditionId = "en.sahih"
        )

    val MALAYALAM: TranslationLanguage
        get() = fromCode("ml") ?: TranslationLanguage(
            code = "ml",
            nativeName = "മലയാളം",
            englishName = "Malayalam",
            group = LanguageGroup.SOUTH_INDIAN,
            isRtl = false,
            preferredQuranEditionId = "ml.abdulhameed"
        )

    val TAMIL: TranslationLanguage
        get() = fromCode("ta") ?: TranslationLanguage(
            code = "ta",
            nativeName = "தமிழ்",
            englishName = "Tamil",
            group = LanguageGroup.SOUTH_INDIAN,
            isRtl = false,
            preferredQuranEditionId = "ta.tamil"
        )

    fun buildFromCatalog(editions: List<TranslationEditionCatalogItem>): List<TranslationLanguage> {
        val byCode = LinkedHashMap<String, TranslationLanguage>()

        // Derive every language directly from the reviewed catalog editions
        editions.forEach { edition ->
            val normalized = normalizeCode(edition.languageCode)
            if (normalized.isNotEmpty() && normalized != "ar" && !byCode.containsKey(normalized)) {
                val group = if (normalized in SOUTH_INDIAN_ORDER) {
                    LanguageGroup.SOUTH_INDIAN
                } else {
                    LanguageGroup.GLOBAL
                }
                byCode[normalized] = TranslationLanguage(
                    code = normalized,
                    nativeName = edition.nativeLanguageName,
                    englishName = edition.languageName,
                    group = group,
                    isRtl = edition.direction.equals("rtl", ignoreCase = true),
                    preferredQuranEditionId = edition.editionId
                )
            }
        }

        val ordered = mutableListOf<TranslationLanguage>()
        // 1. Supported South Indian languages first in canonical order: ml, ta, te, kn
        SOUTH_INDIAN_ORDER.forEach { code ->
            byCode.remove(code)?.let { ordered.add(it) }
        }
        // 2. English followed by prioritized global languages with reviewed translations
        GLOBAL_PRIORITY_ORDER.forEach { code ->
            byCode.remove(code)?.let { ordered.add(it) }
        }
        // 3. Any additional reviewed catalog languages sorted alphabetically
        ordered.addAll(byCode.values.sortedBy { it.englishName.lowercase(Locale.ROOT) })
        return ordered
    }

    fun normalizeCode(code: String?): String {
        val raw = code?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return if (raw == "in") "id" else raw
    }

    fun fromCode(code: String?): TranslationLanguage? {
        val normalized = normalizeCode(code)
        if (normalized.isEmpty()) return null
        return allLanguages.firstOrNull { it.code == normalized }
    }

    fun fromAppLanguage(appLanguage: AppLanguage): TranslationLanguage? =
        fromCode(appLanguage.code)

    fun resolveDeviceMatch(deviceLocale: Locale = Locale.getDefault()): TranslationLanguage? =
        fromCode(deviceLocale.language)

    fun defaultForDevice(deviceLocale: Locale = Locale.getDefault()): TranslationLanguage =
        resolveDeviceMatch(deviceLocale) ?: ENGLISH

    fun sortCanonical(languages: Collection<TranslationLanguage>): List<TranslationLanguage> {
        val orderMap = allLanguages.withIndex().associate { (idx, lang) -> lang.code to idx }
        return languages.distinctBy { it.code }.sortedBy { orderMap[it.code] ?: Int.MAX_VALUE }
    }
}
