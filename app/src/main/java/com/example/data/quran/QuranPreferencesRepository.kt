package com.example.data.quran

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.MushafBookTheme
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.QuranReaderSettings
import com.example.domain.model.QuranReadingLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.quranDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velicham_quran_prefs"
)

data class LegacyQuranTranslationState(
    val explicitDisplayMode: QuranDisplayMode? = null,
    val activeTranslationIds: Set<String> = emptySet()
)

class QuranPreferencesRepository(private val context: Context) {

    private object Keys {
        val READING_LAYOUT = stringPreferencesKey("quran_reading_layout")
        val MUSHAF_BOOK_THEME = stringPreferencesKey("quran_mushaf_book_theme")
        val DISPLAY_MODE = stringPreferencesKey("quran_display_mode")
        val ACTIVE_TRANSLATIONS = stringSetPreferencesKey("quran_active_translations")
        val ARABIC_FONT_SIZE = floatPreferencesKey("quran_arabic_font_size")
        val TRANSLATION_FONT_SIZE = floatPreferencesKey("quran_translation_font_size")
        val SELECTED_RECITER = stringPreferencesKey("quran_selected_reciter")
        val LAST_READ_SURAH = intPreferencesKey("quran_last_read_surah")
        val LAST_READ_AYAH = intPreferencesKey("quran_last_read_ayah")
        val LAST_READ_PAGE = intPreferencesKey("quran_last_read_page")
        val LAST_READ_SURAH_NAME = stringPreferencesKey("quran_last_read_surah_name")
    }

    val legacyTranslationStateFlow: Flow<LegacyQuranTranslationState> = context.quranDataStore.data.map { prefs ->
        val explicitMode = prefs[Keys.DISPLAY_MODE]?.let { raw ->
            runCatching { QuranDisplayMode.valueOf(raw) }.getOrNull()
        }
        LegacyQuranTranslationState(
            explicitDisplayMode = explicitMode,
            activeTranslationIds = prefs[Keys.ACTIVE_TRANSLATIONS] ?: emptySet()
        )
    }

    suspend fun clearAllForTesting() {
        context.quranDataStore.edit { it.clear() }
    }

    val settingsFlow: Flow<QuranReaderSettings> = context.quranDataStore.data.map { prefs ->
        val layout = runCatching {
            QuranReadingLayout.valueOf(
                prefs[Keys.READING_LAYOUT] ?: QuranReadingLayout.MUSHAF.name
            )
        }.getOrDefault(QuranReadingLayout.MUSHAF)

        val bookTheme = runCatching {
            MushafBookTheme.valueOf(
                prefs[Keys.MUSHAF_BOOK_THEME] ?: MushafBookTheme.LIGHT.name
            )
        }.getOrDefault(MushafBookTheme.LIGHT)

        val mode = runCatching {
            QuranDisplayMode.valueOf(
                prefs[Keys.DISPLAY_MODE] ?: QuranDisplayMode.ARABIC_ONLY.name
            )
        }.getOrDefault(QuranDisplayMode.ARABIC_ONLY)

        QuranReaderSettings(
            readingLayout = layout,
            mushafBookTheme = bookTheme,
            displayMode = mode,
            activeTranslationIds = prefs[Keys.ACTIVE_TRANSLATIONS] ?: emptySet(),
            arabicFontSizeSp = (prefs[Keys.ARABIC_FONT_SIZE] ?: 28f).coerceIn(20f, 44f),
            translationFontSizeSp = (prefs[Keys.TRANSLATION_FONT_SIZE] ?: 16f).coerceIn(12f, 26f),
            selectedReciterId = prefs[Keys.SELECTED_RECITER] ?: QuranCatalog.reciters.first().id,
            lastReadSurah = (prefs[Keys.LAST_READ_SURAH] ?: 1).coerceIn(1, 114),
            lastReadAyah = (prefs[Keys.LAST_READ_AYAH] ?: 1).coerceAtLeast(1),
            lastReadPage = (prefs[Keys.LAST_READ_PAGE] ?: 1).coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES),
            lastReadSurahName = prefs[Keys.LAST_READ_SURAH_NAME] ?: "Al-Faatiha"
        )
    }

    suspend fun setReadingLayout(layout: QuranReadingLayout) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.READING_LAYOUT] = layout.name
        }
    }

    suspend fun setMushafBookTheme(theme: MushafBookTheme) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.MUSHAF_BOOK_THEME] = theme.name
        }
    }

    suspend fun setDisplayMode(mode: QuranDisplayMode) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_MODE] = mode.name
        }
    }

    suspend fun setActiveTranslations(editionIds: Set<String>) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_TRANSLATIONS] = editionIds
        }
    }

    suspend fun setSingleActiveTranslation(editionId: String) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_TRANSLATIONS] = setOf(editionId)
            val currentMode = runCatching {
                QuranDisplayMode.valueOf(prefs[Keys.DISPLAY_MODE] ?: QuranDisplayMode.ARABIC_ONLY.name)
            }.getOrDefault(QuranDisplayMode.ARABIC_ONLY)
            if (currentMode == QuranDisplayMode.ARABIC_ONLY) {
                prefs[Keys.DISPLAY_MODE] = QuranDisplayMode.ARABIC_SINGLE_TRANSLATION.name
            }
        }
    }

    suspend fun toggleTranslationInReader(editionId: String, enabled: Boolean) {
        context.quranDataStore.edit { prefs ->
            val current = (prefs[Keys.ACTIVE_TRANSLATIONS] ?: emptySet()).toMutableSet()
            if (enabled) current.add(editionId) else current.remove(editionId)
            prefs[Keys.ACTIVE_TRANSLATIONS] = current
        }
    }

    suspend fun removeDeletedTranslation(editionId: String) {
        context.quranDataStore.edit { prefs ->
            val current = (prefs[Keys.ACTIVE_TRANSLATIONS] ?: emptySet()).toMutableSet()
            if (current.remove(editionId)) {
                prefs[Keys.ACTIVE_TRANSLATIONS] = current
            }
        }
    }

    suspend fun setArabicFontSize(sizeSp: Float) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.ARABIC_FONT_SIZE] = sizeSp.coerceIn(20f, 44f)
        }
    }

    suspend fun setTranslationFontSize(sizeSp: Float) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.TRANSLATION_FONT_SIZE] = sizeSp.coerceIn(12f, 26f)
        }
    }

    suspend fun setSelectedReciter(reciterId: String) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.SELECTED_RECITER] = reciterId
        }
    }

    suspend fun saveLastRead(
        surahNumber: Int,
        ayahNumber: Int,
        surahName: String,
        pageNumber: Int? = null
    ) {
        context.quranDataStore.edit { prefs ->
            prefs[Keys.LAST_READ_SURAH] = surahNumber.coerceIn(1, 114)
            prefs[Keys.LAST_READ_AYAH] = ayahNumber.coerceAtLeast(1)
            prefs[Keys.LAST_READ_SURAH_NAME] = surahName
            if (pageNumber != null) {
                prefs[Keys.LAST_READ_PAGE] = pageNumber.coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES)
            }
        }
    }
}
