package com.example.domain.model

import java.util.Locale

enum class LanguageGroup {
    SOUTH_INDIAN,
    GLOBAL
}

/**
 * Supported interface languages for VELICHAM.
 * Ordered with South Indian languages first, followed by prioritized global languages.
 * Every entry has complete Android string resources in `res/values-*` and explicit RTL metadata.
 */
enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val group: LanguageGroup,
    val isRtl: Boolean = false,
    val hasCompleteUiResources: Boolean = true,
    val preferredQuranEditionId: String? = null
) {
    // South Indian languages first
    MALAYALAM(
        code = "ml",
        nativeName = "മലയാളം",
        englishName = "Malayalam",
        group = LanguageGroup.SOUTH_INDIAN,
        isRtl = false,
        preferredQuranEditionId = "ml.abdulhameed"
    ),
    TAMIL(
        code = "ta",
        nativeName = "தமிழ்",
        englishName = "Tamil",
        group = LanguageGroup.SOUTH_INDIAN,
        isRtl = false,
        preferredQuranEditionId = "ta.tamil"
    ),
    TELUGU(
        code = "te",
        nativeName = "తెలుగు",
        englishName = "Telugu",
        group = LanguageGroup.SOUTH_INDIAN,
        isRtl = false,
        preferredQuranEditionId = null
    ),
    KANNADA(
        code = "kn",
        nativeName = "ಕನ್ನಡ",
        englishName = "Kannada",
        group = LanguageGroup.SOUTH_INDIAN,
        isRtl = false,
        preferredQuranEditionId = null
    ),

    // Prioritized global languages
    ENGLISH(
        code = "en",
        nativeName = "English",
        englishName = "English",
        group = LanguageGroup.GLOBAL,
        isRtl = false,
        preferredQuranEditionId = "en.sahih"
    ),
    HINDI(
        code = "hi",
        nativeName = "हिन्दी",
        englishName = "Hindi",
        group = LanguageGroup.GLOBAL,
        isRtl = false,
        preferredQuranEditionId = "hi.hindi"
    ),
    ARABIC(
        code = "ar",
        nativeName = "العربية",
        englishName = "Arabic",
        group = LanguageGroup.GLOBAL,
        isRtl = true,
        preferredQuranEditionId = null // Original Uthmani Arabic is always bundled offline
    ),
    URDU(
        code = "ur",
        nativeName = "اردو",
        englishName = "Urdu",
        group = LanguageGroup.GLOBAL,
        isRtl = true,
        preferredQuranEditionId = "ur.jalandhry"
    ),
    INDONESIAN(
        code = "id",
        nativeName = "Bahasa Indonesia",
        englishName = "Indonesian",
        group = LanguageGroup.GLOBAL,
        isRtl = false,
        preferredQuranEditionId = "id.muntakhab"
    ),
    BENGALI(
        code = "bn",
        nativeName = "বাংলা",
        englishName = "Bengali",
        group = LanguageGroup.GLOBAL,
        isRtl = false,
        preferredQuranEditionId = "bn.bengali"
    ),
    FRENCH(
        code = "fr",
        nativeName = "Français",
        englishName = "French",
        group = LanguageGroup.GLOBAL,
        isRtl = false,
        preferredQuranEditionId = "fr.hamidullah"
    ),
    SPANISH(
        code = "es",
        nativeName = "Español",
        englishName = "Spanish",
        group = LanguageGroup.GLOBAL,
        isRtl = false,
        preferredQuranEditionId = "es.cortes"
    );

    fun toLocale(): Locale = Locale.forLanguageTag(code)

    /**
     * Whether a non-Latin complex script typeface (Android system sans-serif fallback) should be used
     * for clean shaping in Canvas/Bitmap rendering.
     */
    val requiresSystemScriptTypeface: Boolean
        get() = code !in setOf("en", "id", "fr", "es")

    companion object {
        val selectableLanguages: List<AppLanguage>
            get() = entries.filter { it.hasCompleteUiResources }

        val southIndianLanguages: List<AppLanguage>
            get() = selectableLanguages.filter { it.group == LanguageGroup.SOUTH_INDIAN }

        val otherSupportedLanguages: List<AppLanguage>
            get() = selectableLanguages.filter { it.group == LanguageGroup.GLOBAL }

        fun fromCode(code: String?): AppLanguage? {
            val normalized = code?.trim()?.lowercase(Locale.ROOT) ?: return null
            if (normalized == "in") return INDONESIAN // Legacy Android/Java code for Indonesian
            return entries.firstOrNull { it.code == normalized }
        }

        fun fromLocale(locale: Locale?): AppLanguage? {
            if (locale == null) return null
            return fromCode(locale.language)
        }

        fun resolveDeviceMatch(deviceLocale: Locale = Locale.getDefault()): AppLanguage? =
            fromLocale(deviceLocale)?.takeIf { it.hasCompleteUiResources }
    }
}
