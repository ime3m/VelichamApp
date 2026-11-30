package com.example.data.quran

/**
 * Defines strict content and update-throttling rules for the native Quran media notification:
 * - Notification shows ONLY Surah name (title), Reciter name (subtitle), and Quran artwork/icon.
 * - Never includes Ayah number, Ayah text, or playback duration.
 * - Never rebuilds or re-posts notification during consecutive Ayah transitions in the same Surah & reciter.
 */
data class QuranMediaNotificationSnapshot(
    val surahName: String,
    val reciterName: String,
    val isPlaying: Boolean,
    val isForeground: Boolean
)

object QuranMediaNotificationPolicy {

    const val NOTIFICATION_ID = 4102

    fun sanitizeSurahTitle(rawSurahName: String): String {
        val cleaned = rawSurahName.trim()
        return if (cleaned.isEmpty()) "Quran Recitation" else cleaned
    }

    fun sanitizeReciterSubtitle(rawReciterName: String): String {
        val cleaned = rawReciterName.trim()
        return if (cleaned.isEmpty()) "VELICHAM Reciter" else cleaned
    }

    fun buildSnapshot(
        surahName: String,
        reciterName: String,
        isPlaying: Boolean,
        isForeground: Boolean
    ): QuranMediaNotificationSnapshot {
        return QuranMediaNotificationSnapshot(
            surahName = sanitizeSurahTitle(surahName),
            reciterName = sanitizeReciterSubtitle(reciterName),
            isPlaying = isPlaying,
            isForeground = isForeground
        )
    }

    /**
     * Returns true ONLY when Surah name, Reciter name, Play/Pause state, or Foreground state changes.
     * Consecutive Ayah transitions within the same Surah and reciter return false, avoiding wasted
     * notification rebuilds and battery wakeups.
     */
    fun shouldRebuildNotification(
        previous: QuranMediaNotificationSnapshot?,
        next: QuranMediaNotificationSnapshot
    ): Boolean {
        return previous == null || previous != next
    }
}
