package com.example.data.quran

import com.example.data.quran.db.AyahArabicEntity
import com.example.domain.model.QuranRepeatMode

data class QuranPlaylistSpec(
    val surahNumber: Int,
    val reciterId: String,
    val repeatMode: QuranRepeatMode,
    val normalizedRange: IntRange?,
    val ayahs: List<AyahArabicEntity>
)

object QuranPlaylistPlanner {

    fun normalizeRange(
        surahAyahs: List<AyahArabicEntity>,
        startAyah: Int?,
        endAyah: Int?
    ): IntRange? {
        if (surahAyahs.isEmpty()) return null
        val minAyah = surahAyahs.first().ayahNumberInSurah
        val maxAyah = surahAyahs.last().ayahNumberInSurah
        val rawStart = (startAyah ?: minAyah).coerceIn(minAyah, maxAyah)
        val rawEnd = (endAyah ?: rawStart).coerceIn(minAyah, maxAyah)
        return minOf(rawStart, rawEnd)..maxOf(rawStart, rawEnd)
    }

    fun buildPlaylistSpec(
        surahAyahs: List<AyahArabicEntity>,
        reciterId: String,
        repeatMode: QuranRepeatMode,
        rangeStartAyah: Int? = null,
        rangeEndAyah: Int? = null
    ): QuranPlaylistSpec {
        val surahNumber = surahAyahs.firstOrNull()?.surahNumber ?: 0
        if (repeatMode == QuranRepeatMode.REPEAT_RANGE) {
            val range = normalizeRange(surahAyahs, rangeStartAyah, rangeEndAyah)
            val sliced = if (range != null) {
                surahAyahs.filter { it.ayahNumberInSurah in range }
            } else {
                surahAyahs
            }
            return QuranPlaylistSpec(
                surahNumber = surahNumber,
                reciterId = reciterId,
                repeatMode = repeatMode,
                normalizedRange = range,
                ayahs = sliced
            )
        }
        return QuranPlaylistSpec(
            surahNumber = surahNumber,
            reciterId = reciterId,
            repeatMode = repeatMode,
            normalizedRange = null,
            ayahs = surahAyahs
        )
    }

    fun requiresPlaylistReload(
        currentSpec: QuranPlaylistSpec?,
        nextSpec: QuranPlaylistSpec
    ): Boolean {
        if (currentSpec == null) return true
        if (currentSpec.surahNumber != nextSpec.surahNumber) return true
        if (currentSpec.reciterId != nextSpec.reciterId) return true
        val currentIsRange = currentSpec.repeatMode == QuranRepeatMode.REPEAT_RANGE
        val nextIsRange = nextSpec.repeatMode == QuranRepeatMode.REPEAT_RANGE
        if (currentIsRange != nextIsRange) return true
        if (nextIsRange && currentSpec.normalizedRange != nextSpec.normalizedRange) return true
        if (currentSpec.ayahs.size != nextSpec.ayahs.size) return true
        if (currentSpec.ayahs.firstOrNull()?.globalNumber != nextSpec.ayahs.firstOrNull()?.globalNumber) return true
        return false
    }

    fun resolveTargetIndex(
        playlistAyahs: List<AyahArabicEntity>,
        targetGlobalAyah: Int
    ): Int = playlistAyahs.indexOfFirst { it.globalNumber == targetGlobalAyah }
        .let { if (it >= 0) it else 0 }
}
