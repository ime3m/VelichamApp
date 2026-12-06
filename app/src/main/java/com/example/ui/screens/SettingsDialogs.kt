package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.PrayerTimeTarget
import com.example.ui.components.VelichamIcons

@Composable
fun ManualPrayerAdjustmentsDialog(
    offsets: Map<PrayerTimeTarget, Int>,
    onAdjust: (PrayerTimeTarget, Int) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Manual Time Adjustments",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Fine-tune individual prayer times by -30 to +30 minutes to match your local masjid timetable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                PrayerTimeTarget.entries.forEachIndexed { idx, target ->
                    val current = (offsets[target] ?: 0).coerceIn(-30, 30)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = target.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onAdjust(target, (current - 1).coerceAtLeast(-30)) },
                                enabled = current > -30,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("offset_minus_${target.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = VelichamIcons.Minus,
                                    contentDescription = "Decrease ${target.displayName} offset",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = when {
                                    current > 0 -> "+${current}m"
                                    current < 0 -> "${current}m"
                                    else -> "0m"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (current == 0) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.width(44.dp)
                            )
                            IconButton(
                                onClick = { onAdjust(target, (current + 1).coerceAtMost(30)) },
                                enabled = current < 30,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("offset_plus_${target.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = VelichamIcons.Plus,
                                    contentDescription = "Increase ${target.displayName} offset",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    if (idx < PrayerTimeTarget.entries.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onResetAll,
                modifier = Modifier.testTag("offset_reset_all_button")
            ) {
                Text("Reset All")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
fun SourcesAttributionDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Sources, Licensing & Attribution",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AttributionBlock(
                    heading = "Quran Text & Madani Mushaf Layout",
                    body = "Uthmani Arabic Quran text (114 Surahs, 6,236 Ayahs) and 604-page Madani page boundaries are sourced from the Tanzil Project (tanzil.net) and AlQuran Cloud public API, preserved strictly without modification."
                )
                AttributionBlock(
                    heading = "Quran Translations & Audio Recitations",
                    body = "Optional on-demand translations (English, Malayalam, Tamil, Urdu, Hindi, Bengali, Indonesian, Turkish, French, Spanish, Malay, Russian) and verse-by-verse audio recitations are retrieved via AlQuran Cloud and Islamic Network CDN with translator credits shown on every edition."
                )
                AttributionBlock(
                    heading = "Adhkar, Duas & Daily Reflections",
                    body = "All offline Morning & Evening Adhkar, Duas, and Daily Reminders are drawn exclusively from the Noble Quran and primary authenticated Hadith collections (Sahih al-Bukhari, Sahih Muslim, Sunan Abi Dawud, Jami' at-Tirmidhi, Sunan Ibn Majah, Sunan an-Nasa'i, Al-Mustadrak). Source citations appear on every entry."
                )
                AttributionBlock(
                    heading = "Typography & Open Fonts",
                    body = "Arabic script uses Amiri and Amiri Quran (SIL Open Font License 1.1). Interface typography uses Plus Jakarta Sans and JetBrains Mono (SIL OFL 1.1)."
                )
                AttributionBlock(
                    heading = "Astronomical & Hijri Calculations",
                    body = "Prayer times are computed offline using solar astronomical formulas supporting regional conventions (MWL, Umm al-Qura, Kuwait, Karachi, ISNA, Egypt, Singapore/Philippines, Qatar, Dubai, Turkey, Tehran). Hijri and Ramadan dates use the Umm al-Qura tabular calendar with manual ±2 day moon-sighting adjustments."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PrivacyPermissionsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Privacy & Permissions",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AttributionBlock(
                    heading = "Local-Only Worship Data",
                    body = "Your Qaza prayer ledger, Morning & Evening Adhkar progress, Tasbih counts, saved Duas, Ramadan fasting tracker, and Quran bookmarks are stored strictly on your device. VELICHAM has no user accounts, no ads, and no analytics trackers."
                )
                AttributionBlock(
                    heading = "Location (Optional)",
                    body = "Used solely on-device to calculate accurate prayer times, Suhoor/Iftar times, and Qibla direction. You can decline GPS and select any city manually offline."
                )
                AttributionBlock(
                    heading = "Notifications & Exact Alarms (Optional)",
                    body = "Used only when you enable Prayer Adhan alerts, Wudu/Prayer Preparation reminders, Daily Reflections, Adhkar, or Ramadan alerts, and to restore alarms after device restart."
                )
                AttributionBlock(
                    heading = "Internet & Audio Playback",
                    body = "Core prayer times, Qibla, Hijri calendar, Adhkar, Tasbih, Dua Library, Ramadan timetable, and Qaza Tracker work 100% offline. Internet is only used when you choose to download Quran text/translations/audio or stream recitations."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun AttributionBlock(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
