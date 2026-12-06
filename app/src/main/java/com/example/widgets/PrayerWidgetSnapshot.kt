package com.example.widgets

import android.content.Context
import com.example.domain.hijri.HijriCalendarEngine
import com.example.domain.model.PrayerName
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.NotificationStateStore
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WidgetPrayerRow(
    val prayer: PrayerName,
    val formattedTime: String,
    val isNext: Boolean
)

data class PrayerWidgetSnapshot(
    val isConfigured: Boolean,
    val locationLabel: String,
    val hijriDate: String,
    val gregorianDate: String,
    val nextPrayerName: String,
    val nextPrayerTime: String,
    val remainingCompact: String,
    val isNextTomorrow: Boolean,
    val prayerRows: List<WidgetPrayerRow>,
    val sunriseTime: String
)

object PrayerWidgetSnapshotBuilder {

    fun loadForContext(context: Context, now: Instant = Instant.now()): PrayerWidgetSnapshot {
        val prefs = NotificationStateStore.loadPreferencesSnapshot(context) ?: UserPreferences()
        return buildFromPreferences(prefs, now)
    }

    fun buildFromPreferences(
        preferences: UserPreferences,
        now: Instant = Instant.now()
    ): PrayerWidgetSnapshot {
        val location = preferences.location
        val zone = location?.zoneId ?: ZoneId.systemDefault()
        val localNow = now.atZone(zone)
        val today = localNow.toLocalDate()
        val hijri = HijriCalendarEngine.computeAdjustedHijriDate(today, preferences.hijriOffsetDays)
        val gregDate = today.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH))

        if (location == null) {
            return PrayerWidgetSnapshot(
                isConfigured = false,
                locationLabel = "Tap to set location",
                hijriDate = hijri.formatted,
                gregorianDate = gregDate,
                nextPrayerName = "VELICHAM",
                nextPrayerTime = "--:--",
                remainingCompact = "Open app",
                isNextTomorrow = false,
                prayerRows = emptyList(),
                sunriseTime = "--:--"
            )
        }

        val timeFormatter = DateTimeFormatter.ofPattern(
            if (preferences.use24HourFormat) "HH:mm" else "h:mm a",
            Locale.ENGLISH
        )
        val dailyTimes = PrayerTimeCalculator.calculateDailyTimes(
            date = today,
            location = location,
            method = preferences.calculationMethod,
            asrSchool = preferences.asrSchool,
            minuteAdjustments = preferences.manualMinuteOffsets
        )
        val nextPrayer = PrayerTimeCalculator.computeNextPrayer(
            now = now,
            location = location,
            method = preferences.calculationMethod,
            asrSchool = preferences.asrSchool,
            minuteAdjustments = preferences.manualMinuteOffsets
        )

        val rows = dailyTimes.orderedPrayers().map { (prayer, time) ->
            WidgetPrayerRow(
                prayer = prayer,
                formattedTime = time.format(timeFormatter),
                isNext = !nextPrayer.isTomorrow && nextPrayer.prayer == prayer
            )
        }

        val remaining = nextPrayer.remaining.coerceAtLeast(Duration.ZERO)
        return PrayerWidgetSnapshot(
            isConfigured = true,
            locationLabel = location.city.ifBlank { location.formattedLabel },
            hijriDate = hijri.formatted,
            gregorianDate = gregDate,
            nextPrayerName = nextPrayer.prayer.displayName,
            nextPrayerTime = nextPrayer.time.format(timeFormatter),
            remainingCompact = AdhanSoundHelper.formatCompactCountdown(remaining),
            isNextTomorrow = nextPrayer.isTomorrow,
            prayerRows = rows,
            sunriseTime = dailyTimes.sunrise.format(timeFormatter)
        )
    }
}
