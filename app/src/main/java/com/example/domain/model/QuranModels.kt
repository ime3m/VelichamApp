package com.example.domain.model

enum class QuranDisplayMode(val label: String, val description: String) {
    ARABIC_ONLY("Arabic Only", "Pure Uthmani Arabic script"),
    ARABIC_SINGLE_TRANSLATION("Arabic + 1 Translation", "Uthmani Arabic with one selected language"),
    ARABIC_MULTI_TRANSLATIONS("Arabic + Multiple", "Uthmani Arabic with multiple selected languages")
}

enum class QuranReadingLayout(val label: String) {
    MUSHAF_BOOK("Book"),
    MUSHAF("Mushaf"),
    SCROLLING("Scrolling");

    val isMushafPageBased: Boolean
        get() = this == MUSHAF || this == MUSHAF_BOOK
}

enum class MushafBookTheme(val label: String) {
    LIGHT("Light"),
    SEPIA("Sepia"),
    DARK("Dark")
}

data class TranslationEditionCatalogItem(
    val editionId: String,
    val languageCode: String,
    val languageName: String,
    val nativeLanguageName: String,
    val translatorName: String,
    val editionName: String,
    val sourceAttribution: String,
    val direction: String, // "ltr" or "rtl"
    val estimatedSizeBytes: Long
) {
    val downloadUrl: String
        get() = "https://api.alquran.cloud/v1/quran/$editionId"
}

data class QuranReciter(
    val id: String,
    val name: String,
    val style: String,
    val bitrateKbps: Int,
    val origin: String
) {
    fun ayahAudioUrl(globalAyahNumber: Int): String =
        "https://cdn.islamic.network/quran/audio/$bitrateKbps/$id/$globalAyahNumber.mp3"
}

object QuranCatalog {
    const val ARABIC_SOURCE_ATTRIBUTION = "Tanzil Project / AlQuran Cloud (quran-uthmani)"
    const val TOTAL_SURAHS = 114
    const val TOTAL_AYAHS = 6236
    const val TOTAL_MUSHAF_PAGES = 604
    const val TOTAL_JUZS = 30

    val reciters: List<QuranReciter> = listOf(
        QuranReciter(
            id = "ar.alafasy",
            name = "Mishary Rashid Alafasy",
            style = "Murattal",
            bitrateKbps = 128,
            origin = "Kuwait"
        ),
        QuranReciter(
            id = "ar.abdurrahmaansudais",
            name = "Abdur-Rahman As-Sudais",
            style = "Haramain Murattal",
            bitrateKbps = 192,
            origin = "Saudi Arabia"
        ),
        QuranReciter(
            id = "ar.husary",
            name = "Mahmoud Khalil Al-Husary",
            style = "Classic Murattal",
            bitrateKbps = 128,
            origin = "Egypt"
        ),
        QuranReciter(
            id = "ar.mahermuaiqly",
            name = "Maher Al Muaiqly",
            style = "Murattal",
            bitrateKbps = 128,
            origin = "Saudi Arabia"
        ),
        QuranReciter(
            id = "ar.shaatree",
            name = "Abu Bakr Ash-Shatri",
            style = "Murattal",
            bitrateKbps = 128,
            origin = "Saudi Arabia"
        ),
        QuranReciter(
            id = "ar.minshawi",
            name = "Mohamed Siddiq El-Minshawi",
            style = "Classic Murattal",
            bitrateKbps = 128,
            origin = "Egypt"
        )
    )

    val translationEditions: List<TranslationEditionCatalogItem> = listOf(
        // English
        TranslationEditionCatalogItem(
            editionId = "en.sahih",
            languageCode = "en",
            languageName = "English",
            nativeLanguageName = "English",
            translatorName = "Saheeh International",
            editionName = "Saheeh International",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_614_163L
        ),
        TranslationEditionCatalogItem(
            editionId = "en.itani",
            languageCode = "en",
            languageName = "English",
            nativeLanguageName = "English",
            translatorName = "Talal Itani",
            editionName = "The Clear Quran",
            sourceAttribution = "AlQuran Cloud • Clear Quran Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_580_000L
        ),
        TranslationEditionCatalogItem(
            editionId = "en.yusufali",
            languageCode = "en",
            languageName = "English",
            nativeLanguageName = "English",
            translatorName = "Abdullah Yusuf Ali",
            editionName = "Yusuf Ali Classic",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_850_000L
        ),
        TranslationEditionCatalogItem(
            editionId = "en.asad",
            languageCode = "en",
            languageName = "English",
            nativeLanguageName = "English",
            translatorName = "Muhammad Asad",
            editionName = "The Message of the Qur'an",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 2_050_000L
        ),
        // Malayalam
        TranslationEditionCatalogItem(
            editionId = "ml.abdulhameed",
            languageCode = "ml",
            languageName = "Malayalam",
            nativeLanguageName = "മലയാളം",
            translatorName = "Cheriyamundam Abdul Hameed & Kunhi Mohammed Parappoor",
            editionName = "Abdul Hameed & Parappoor",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 3_944_053L
        ),
        TranslationEditionCatalogItem(
            editionId = "ml.karakunnu",
            languageCode = "ml",
            languageName = "Malayalam",
            nativeLanguageName = "മലയാളം",
            translatorName = "Muhammad Karakunnu & Vanidas Elayavoor",
            editionName = "Karakunnu & Elayavoor",
            sourceAttribution = "AlQuran Cloud • Verified Malayalam Edition",
            direction = "ltr",
            estimatedSizeBytes = 3_820_000L
        ),
        // Urdu
        TranslationEditionCatalogItem(
            editionId = "ur.jalandhry",
            languageCode = "ur",
            languageName = "Urdu",
            nativeLanguageName = "اردو",
            translatorName = "Fateh Muhammad Jalandhry",
            editionName = "Jalandhry Standard",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "rtl",
            estimatedSizeBytes = 2_163_064L
        ),
        TranslationEditionCatalogItem(
            editionId = "ur.qadri",
            languageCode = "ur",
            languageName = "Urdu",
            nativeLanguageName = "اردو",
            translatorName = "Tahir ul Qadri",
            editionName = "Irfan-ul-Quran",
            sourceAttribution = "AlQuran Cloud • Verified Urdu Edition",
            direction = "rtl",
            estimatedSizeBytes = 2_310_000L
        ),
        // Hindi
        TranslationEditionCatalogItem(
            editionId = "hi.hindi",
            languageCode = "hi",
            languageName = "Hindi",
            nativeLanguageName = "हिन्दी",
            translatorName = "Suhel Farooq Khan & Saifur Rahman Nadwi",
            editionName = "Khan & Nadwi",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 3_125_721L
        ),
        // Tamil
        TranslationEditionCatalogItem(
            editionId = "ta.tamil",
            languageCode = "ta",
            languageName = "Tamil",
            nativeLanguageName = "தமிழ்",
            translatorName = "Jan Trust Foundation",
            editionName = "Jan Trust Tamil",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 4_062_549L
        ),
        // Bengali
        TranslationEditionCatalogItem(
            editionId = "bn.bengali",
            languageCode = "bn",
            languageName = "Bengali",
            nativeLanguageName = "বাংলা",
            translatorName = "Muhiuddin Khan",
            editionName = "Muhiuddin Khan",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 2_870_230L
        ),
        // Indonesian
        TranslationEditionCatalogItem(
            editionId = "id.muntakhab",
            languageCode = "id",
            languageName = "Indonesian",
            nativeLanguageName = "Bahasa Indonesia",
            translatorName = "Muhammad Quraish Shihab et al.",
            editionName = "Al-Muntakhab / Quraish Shihab",
            sourceAttribution = "AlQuran Cloud • Verified Indonesian Edition",
            direction = "ltr",
            estimatedSizeBytes = 3_257_357L
        ),
        // Malay
        TranslationEditionCatalogItem(
            editionId = "ms.basmeih",
            languageCode = "ms",
            languageName = "Malay",
            nativeLanguageName = "Bahasa Melayu",
            translatorName = "Abdullah Muhammad Basmeih",
            editionName = "Tafsir Pimpinan Ar-Rahman",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_820_000L
        ),
        // Turkish
        TranslationEditionCatalogItem(
            editionId = "tr.diyanet",
            languageCode = "tr",
            languageName = "Turkish",
            nativeLanguageName = "Türkçe",
            translatorName = "Diyanet İşleri Başkanlığı",
            editionName = "Diyanet Meali",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_760_000L
        ),
        // French
        TranslationEditionCatalogItem(
            editionId = "fr.hamidullah",
            languageCode = "fr",
            languageName = "French",
            nativeLanguageName = "Français",
            translatorName = "Muhammad Hamidullah",
            editionName = "Hamidullah",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_780_000L
        ),
        // German
        TranslationEditionCatalogItem(
            editionId = "de.bubenheim",
            languageCode = "de",
            languageName = "German",
            nativeLanguageName = "Deutsch",
            translatorName = "A. S. F. Bubenheim & N. Elyas",
            editionName = "Bubenheim & Elyas",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_740_000L
        ),
        // Spanish
        TranslationEditionCatalogItem(
            editionId = "es.cortes",
            languageCode = "es",
            languageName = "Spanish",
            nativeLanguageName = "Español",
            translatorName = "Julio Cortés",
            editionName = "Julio Cortés",
            sourceAttribution = "AlQuran Cloud • Tanzil Verified Edition",
            direction = "ltr",
            estimatedSizeBytes = 1_710_000L
        )
    )

    fun reciterById(id: String): QuranReciter =
        reciters.firstOrNull { it.id == id } ?: reciters.first()

    fun catalogItemById(editionId: String): TranslationEditionCatalogItem? =
        translationEditions.firstOrNull { it.editionId == editionId }
}

data class QuranReaderSettings(
    val readingLayout: QuranReadingLayout = QuranReadingLayout.MUSHAF,
    val mushafBookTheme: MushafBookTheme = MushafBookTheme.LIGHT,
    val displayMode: QuranDisplayMode = QuranDisplayMode.ARABIC_ONLY,
    val activeTranslationIds: Set<String> = emptySet(),
    val arabicFontSizeSp: Float = 28f,
    val translationFontSizeSp: Float = 16f,
    val selectedReciterId: String = "ar.alafasy",
    val lastReadSurah: Int = 1,
    val lastReadAyah: Int = 1,
    val lastReadPage: Int = 1,
    val lastReadSurahName: String = "Al-Faatiha"
)

data class DownloadedTranslationDisplay(
    val editionId: String,
    val languageName: String,
    val nativeLanguageName: String,
    val translatorName: String,
    val editionName: String,
    val sourceAttribution: String,
    val direction: String,
    val translatedText: String
)

data class AyahDisplayItem(
    val globalNumber: Int,
    val surahNumber: Int,
    val ayahNumberInSurah: Int,
    val juz: Int,
    val page: Int,
    val arabicText: String,
    val translations: List<DownloadedTranslationDisplay>,
    val isBookmarked: Boolean,
    val isAudioDownloadedForReciter: Boolean
)

data class JuzSummary(
    val juzNumber: Int,
    val startSurahNumber: Int,
    val startSurahEnglishName: String,
    val startSurahArabicName: String,
    val startAyahNumber: Int,
    val startPage: Int
)

data class MushafSurahSection(
    val surahNumber: Int,
    val surahArabicName: String,
    val surahEnglishName: String,
    val ayahCount: Int,
    val revelationType: String,
    val showSurahHeader: Boolean,
    val showBismillah: Boolean,
    val ayahs: List<AyahDisplayItem>
)

data class MushafPageData(
    val pageNumber: Int,
    val juzNumber: Int,
    val primarySurahNumber: Int,
    val primarySurahArabicName: String,
    val primarySurahEnglishName: String,
    val surahSections: List<MushafSurahSection>,
    val ayahs: List<AyahDisplayItem>
)

object QuranTextUtils {
    const val BISMILLAH_STANDARD = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"
    private val BISMILLAH_PREFIXES = listOf(
        "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ ",
        "بِّسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ "
    )

    private val ARABIC_INDIC_DIGITS = charArrayOf(
        '٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'
    )

    fun toArabicIndicDigits(number: Int): String {
        val raw = number.toString()
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '0'..'9') {
                sb.append(ARABIC_INDIC_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Authentic End-of-Ayah rosette marker with Arabic-Indic verse number (supported natively by Amiri Quran).
     */
    fun ayahEndMarker(ayahNumberInSurah: Int): String =
        "\u00A0\u06DD${toArabicIndicDigits(ayahNumberInSurah)}"

    /**
     * For Surahs 2..114 (except Surah 9 At-Tawbah), Tanzil/AlQuranCloud prepends Bismillah to Ayah 1.
     * When rendering Traditional Mushaf with a centered Bismillah banner below the Surah header,
     * strip only that exact Bismillah prefix visually so Bismillah is not repeated twice,
     * while preserving Surah 1 (where Bismillah is Ayah 1) and the underlying database text intact.
     */
    fun formatAyahTextForMushafSurahHeader(
        surahNumber: Int,
        ayahNumberInSurah: Int,
        arabicText: String
    ): String {
        if (surahNumber <= 1 || surahNumber == 9 || ayahNumberInSurah != 1) {
            return arabicText
        }
        for (prefix in BISMILLAH_PREFIXES) {
            if (arabicText.startsWith(prefix)) {
                return arabicText.removePrefix(prefix).trimStart()
            }
        }
        return arabicText
    }
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class InProgress(val progress: Float, val statusLabel: String) : DownloadState
    data class Failed(val message: String) : DownloadState
}

enum class QuranRepeatMode(val label: String, val shortLabel: String) {
    CONTINUOUS_SURAH("Continuous Surah", "Surah"),
    REPEAT_AYAH("Repeat Ayah", "1 Ayah"),
    REPEAT_RANGE("Repeat Range", "Range")
}

data class AudioPlaybackState(
    val activeGlobalAyah: Int? = null,
    val activeSurahNumber: Int? = null,
    val activeAyahInSurah: Int? = null,
    val activeSurahName: String = "",
    val reciterId: String = "",
    val reciterName: String = "",
    val repeatMode: QuranRepeatMode = QuranRepeatMode.CONTINUOUS_SURAH,
    val repeatRangeStartAyah: Int? = null,
    val repeatRangeEndAyah: Int? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isPlayingOfflineFile: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val canRetry: Boolean = false
)
