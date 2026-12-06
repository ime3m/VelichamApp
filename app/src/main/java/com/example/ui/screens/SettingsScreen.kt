package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.PrayerName
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.TranslationLanguage
import com.example.ui.VelichamUiState
import com.example.ui.components.AnimatedActiveAdhanStatusPill
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.EmeraldContainer
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: VelichamUiState,
    onRequestGps: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onSelectCalculationMethod: (CalculationMethod) -> Unit,
    onToggleAutoMethod: (Boolean) -> Unit,
    onSelectAsrSchool: (AsrSchool) -> Unit,
    onToggle24HourFormat: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSelectLeadMinutes: (Int) -> Unit,
    onTogglePrayerNotification: (PrayerName, Boolean) -> Unit,
    onOpenPrayerNotifications: () -> Unit,
    onToggleDailyReminder: (Boolean) -> Unit = {},
    onOpenDailyReminders: () -> Unit = {},
    onTogglePrepReminder: (Boolean) -> Unit = {},
    onOpenQazaTracker: () -> Unit = {},
    onOpenIslamicTools: () -> Unit = {},
    onSetManualMinuteOffset: (PrayerTimeTarget, Int) -> Unit = { _, _ -> },
    onResetManualMinuteOffsets: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenChannelSettings: (String?) -> Unit = {},
    onOpenExactAlarmSettings: () -> Unit = {},
    onSelectAppLanguage: (AppLanguage) -> Unit = {},
    onSelectTranslationLanguage: (TranslationLanguage) -> Unit = {},
    onToggleShowMeanings: (Boolean) -> Unit = {},
    onReopenActiveAdhan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val location = prefs.location
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showTranslationLanguageDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showAdjustmentsDialog by remember { mutableStateOf(false) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("settings_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("settings_title")
            )

            AnimatedActiveAdhanStatusPill(
                activePlayback = uiState.activeAdhanPlayback,
                onClick = onReopenActiveAdhan,
                pillTestTag = "settings_active_adhan_pill",
                textTestTag = "settings_active_adhan_pill_text"
            )

            // 0. Language Section (Settings -> Language: independent App language, Translation language, Show meanings)
            SettingsSectionCard(
                icon = VelichamIcons.Languages,
                title = stringResource(R.string.settings_language_title)
            ) {
                // App language
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .clickable { showLanguageDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_language_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.lang_app_language_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = prefs.appLanguage.nativeName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("settings_language_value")
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.lang_app_language_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = stringResource(R.string.settings_language_dialog_title),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Translation language
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f))
                        .clickable { showTranslationLanguageDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_translation_language_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.lang_translation_language_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = prefs.translationLanguage.nativeName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("settings_translation_language_value")
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.lang_translation_language_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = stringResource(R.string.settings_translation_language_dialog_title),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_show_meanings_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_show_meanings_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_show_meanings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = prefs.showMeanings,
                        onCheckedChange = onToggleShowMeanings,
                        modifier = Modifier.testTag("settings_show_meanings_switch")
                    )
                }
            }

            // 1. Location Section
            SettingsSectionCard(
                icon = VelichamIcons.MapPin,
                title = stringResource(R.string.settings_location_title)
            ) {
                if (location != null) {
                    Text(
                        text = location.formattedLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = String.format(
                            Locale.ENGLISH,
                            "%.4f°, %.4f° · %s (%s)",
                            location.latitude,
                            location.longitude,
                            location.timeZoneId,
                            location.source.label
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = stringResource(R.string.settings_no_location),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TonalActionPill(
                        icon = VelichamIcons.LocateFixed,
                        label = stringResource(R.string.settings_use_gps),
                        onClick = onRequestGps,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_gps_button")
                    )
                    TonalActionPill(
                        icon = VelichamIcons.Search,
                        label = stringResource(R.string.settings_search_city),
                        onClick = onOpenLocationPicker,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_search_city_button")
                    )
                }
            }

            // 2. Calculation Method & Asr School
            SettingsSectionCard(
                icon = VelichamIcons.Compass,
                title = stringResource(R.string.settings_prayer_calc_title)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_auto_method),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.settings_auto_method_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = prefs.autoSelectMethodByCountry,
                        onCheckedChange = onToggleAutoMethod,
                        modifier = Modifier.testTag("auto_method_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showMethodDialog = true }
                        .padding(vertical = 4.dp)
                        .testTag("calculation_method_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Calculation Method",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = prefs.calculationMethod.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = prefs.calculationMethod.regionSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "Choose calculation method",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Asr Juristic School",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AsrSchool.entries.forEach { school ->
                        val selected = prefs.asrSchool == school
                        val itemShape = RoundedCornerShape(16.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (selected) {
                                        Modifier
                                            .shadow(
                                                elevation = 3.dp,
                                                shape = itemShape,
                                                ambientColor = DeepEmeraldDark.copy(alpha = 0.14f)
                                            )
                                            .clip(itemShape)
                                            .background(
                                                brush = Brush.horizontalGradient(
                                                    colors = listOf(DeepEmerald, EmeraldContainer)
                                                )
                                            )
                                    } else {
                                        Modifier
                                            .clip(itemShape)
                                            .background(Color.Transparent)
                                    }
                                )
                                .clickable { onSelectAsrSchool(school) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("asr_school_${school.name.lowercase()}")
                        ) {
                            Column {
                                Text(
                                    text = school.shortName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) CreamWhite else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (school == AsrSchool.SHAFI) "1x shadow" else "2x shadow (Hanafi)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        CreamWhite.copy(alpha = 0.80f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                val nonZeroOffsets = prefs.manualMinuteOffsets.filterValues { it != 0 }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showAdjustmentsDialog = true }
                        .padding(vertical = 4.dp)
                        .testTag("manual_adjustments_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Manual Minute Adjustments",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (nonZeroOffsets.isEmpty()) {
                                "0m offset · Tap to fine-tune individual prayer times"
                            } else {
                                nonZeroOffsets.entries.joinToString(" · ") { (k, v) ->
                                    "${k.displayName} ${if (v > 0) "+$v" else "$v"}m"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "Adjust prayer minutes",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 3. Time Format
            SettingsSectionCard(
                icon = VelichamIcons.Clock,
                title = "Time Format"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "24-Hour Clock",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (prefs.use24HourFormat) {
                                "Displaying times as 17:45"
                            } else {
                                "Displaying times as 5:45 PM"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.use24HourFormat,
                        onCheckedChange = onToggle24HourFormat,
                        modifier = Modifier.testTag("time_format_24h_switch")
                    )
                }
            }

            // 4. Notification & Adhan Preferences
            SettingsSectionCard(
                icon = VelichamIcons.Bell,
                title = "Prayer Notifications"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Prayer Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Schedule offline Adhan & pre-prayer reminders",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.notificationsEnabled,
                        onCheckedChange = onToggleNotifications,
                        modifier = Modifier.testTag("notifications_master_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wudu Preparation Reminder",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (prefs.prepReminderEnabled) {
                                "${prefs.prepEnabledPrayers.size}/5 prayers active before prayer time"
                            } else {
                                "Independent reminder to perform Wudu before prayer"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.prepReminderEnabled,
                        onCheckedChange = onTogglePrepReminder,
                        modifier = Modifier.testTag("settings_prep_reminder_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .clickable(onClick = onOpenPrayerNotifications)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("open_prayer_notifications_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Adhan, Jumu'ah & Per-Prayer Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val health = uiState.notificationHealth
                        val anyAlertsActive = prefs.notificationsEnabled ||
                            prefs.prepReminderEnabled ||
                            prefs.jumuahReminder.enabled
                        val notifReady = health.hasNotificationPermission &&
                            health.channelsHealth.areAppNotificationsEnabled
                        val channelsReady = health.channelsHealth.allActiveChannelsEnabled
                        val healthIssue = anyAlertsActive && (
                            !notifReady || !channelsReady || !health.canScheduleExactAlarms
                            )
                        val nextAlert = health.scheduleSnapshot.scheduledAlerts
                            .firstOrNull { it.triggerEpochMs > uiState.nowInstant.toEpochMilli() }
                        val zone = prefs.location?.zoneId ?: java.time.ZoneId.systemDefault()
                        val nextFmt = java.time.format.DateTimeFormatter.ofPattern(
                            if (prefs.use24HourFormat) "EEE, MMM d · HH:mm" else "EEE, MMM d · h:mm a",
                            java.util.Locale.ENGLISH
                        )
                        val nextLine = if (anyAlertsActive && nextAlert != null) {
                            val title = if (nextAlert.isJumuahReminder) {
                                "Jumu'ah"
                            } else {
                                nextAlert.prayer.displayName
                            }
                            val timeStr = java.time.Instant.ofEpochMilli(nextAlert.triggerEpochMs)
                                .atZone(zone)
                                .format(nextFmt)
                            "Next: $title · $timeStr"
                        } else if (prefs.jumuahReminder.enabled) {
                            "Jumu'ah active · ${prefs.enabledPrayers.size}/5 prayers"
                        } else {
                            "${prefs.enabledPrayers.size}/5 prayers · ${
                                if (prefs.hasCustomPerPrayerAdhans()) "Custom Adhans"
                                else prefs.adhanSoundFor(PrayerName.DHUHR).displayName
                            }"
                        }
                        val permSummary = buildString {
                            append(if (notifReady) "Notif: On" else "Notif: Off")
                            append(" · ")
                            append(if (channelsReady) "Channels: On" else "Channels: Muted")
                            append(" · ")
                            append(if (health.canScheduleExactAlarms) "Exact: On" else "Exact: Off")
                        }
                        Text(
                            text = nextLine,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = permSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (healthIssue) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "Open prayer notifications settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                val notifHealth = uiState.notificationHealth
                val notifBlocked = !notifHealth.hasNotificationPermission ||
                    !notifHealth.channelsHealth.areAppNotificationsEnabled
                val channelBlocked = !notifHealth.channelsHealth.allActiveChannelsEnabled
                val exactBlocked = !notifHealth.canScheduleExactAlarms
                if (notifBlocked || channelBlocked || exactBlocked) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_notif_action_shortcuts"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (notifBlocked) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenNotificationSettings)
                                    .testTag("settings_shortcut_notif")
                            ) {
                                Text(
                                    text = "Notification Settings",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        } else if (channelBlocked) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onOpenChannelSettings(notifHealth.channelsHealth.primaryBlockedChannelId)
                                    }
                                    .testTag("settings_shortcut_channel")
                            ) {
                                Text(
                                    text = "Channel Settings",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                        if (exactBlocked) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenExactAlarmSettings)
                                    .testTag("settings_shortcut_exact_alarm")
                            ) {
                                Text(
                                    text = "Exact Alarm Settings",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (prefs.notificationsEnabled) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Pre-Prayer Reminder",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 5, 10, 15, 30).forEach { minutes ->
                            val selected = prefs.notificationMinutesBefore == minutes
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectLeadMinutes(minutes) }
                            ) {
                                Text(
                                    text = if (minutes == 0) "Off" else "${minutes}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Quick Prayer Toggles",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    PrayerName.entries.forEachIndexed { idx, prayer ->
                        val enabled = prefs.enabledPrayers.contains(prayer)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = prayer.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = enabled,
                                onCheckedChange = { onTogglePrayerNotification(prayer, it) },
                                modifier = Modifier.testTag("notif_toggle_${prayer.name.lowercase()}")
                            )
                        }
                        if (idx < PrayerName.entries.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }

            // 5. Daily Islamic Reminders
            SettingsSectionCard(
                icon = VelichamIcons.Sparkles,
                title = "Daily Islamic Reminders"
            ) {
                val dailyPrefs = prefs.dailyReminder
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Reflection Notification",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Authentic Quran verses, Hadith & Duas at your chosen time",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = dailyPrefs.enabled,
                        onCheckedChange = onToggleDailyReminder,
                        modifier = Modifier.testTag("settings_daily_reminder_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .clickable(onClick = onOpenDailyReminders)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("open_daily_reminders_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Schedule, Translations & Library",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val langSummary = if (prefs.showMeanings) {
                            prefs.translationLanguage.nativeName
                        } else {
                            AppLanguage.ARABIC.nativeName
                        }
                        Text(
                            text = "${dailyPrefs.formattedTime} · $langSummary · ${uiState.allReminders.size} offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "Open daily Islamic reminders",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 6. Missed Prayer / Qaza Tracker
            SettingsSectionCard(
                icon = VelichamIcons.CheckCircle,
                title = "Missed Prayer / Qaza Tracker"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .clickable(onClick = onOpenQazaTracker)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("open_qaza_tracker_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Private Qaza Ledger & Progress",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${uiState.qazaOverview.totalRemaining} remaining · ${uiState.qazaOverview.totalCompleted} completed · On-device only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "Open Qaza tracker",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 7. Islamic Tools & Ramadan
            SettingsSectionCard(
                icon = VelichamIcons.LayoutGrid,
                title = "Islamic Tools & Ramadan"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .clickable(onClick = onOpenIslamicTools)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_open_islamic_tools_button"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Adhkar, Tasbih, Duas & Ramadan Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "100% offline worship tools & Ramadan timetable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "Open Islamic Tools",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // 8. Sources, Licensing & Privacy
            SettingsSectionCard(
                icon = VelichamIcons.ShieldCheck,
                title = "Sources & Privacy"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showSourcesDialog = true }
                        .padding(vertical = 6.dp)
                        .testTag("settings_sources_attribution_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sources, Licensing & Attribution",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Quran text, translators, audio, Hadith & open fonts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "View sources and attribution",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showPrivacyDialog = true }
                        .padding(vertical = 6.dp)
                        .testTag("settings_privacy_permissions_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Privacy & Permissions Disclosure",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Local-only storage, zero trackers & permission details",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = "View privacy and permissions disclosure",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(LocalBottomNavOverlayHeight.current + 14.dp)
            )
        }
    }

    if (showMethodDialog) {
        AlertDialog(
            onDismissRequest = { showMethodDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Calculation Method",
                    style = MaterialTheme.typography.headlineLarge
                )
            },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(CalculationMethod.entries) { method ->
                        val isSelected = prefs.calculationMethod == method
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectCalculationMethod(method)
                                    showMethodDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("method_option_${method.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = method.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = method.regionSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = VelichamIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMethodDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showAdjustmentsDialog) {
        ManualPrayerAdjustmentsDialog(
            offsets = prefs.manualMinuteOffsets,
            onAdjust = onSetManualMinuteOffset,
            onResetAll = onResetManualMinuteOffsets,
            onDismiss = { showAdjustmentsDialog = false }
        )
    }

    if (showSourcesDialog) {
        SourcesAttributionDialog(onDismiss = { showSourcesDialog = false })
    }

    if (showLanguageDialog) {
        LanguageSelectionDialog(
            currentLanguage = prefs.appLanguage,
            onSelectLanguage = onSelectAppLanguage,
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showTranslationLanguageDialog) {
        TranslationLanguageSelectionDialog(
            currentLanguage = prefs.translationLanguage,
            onSelectLanguage = onSelectTranslationLanguage,
            onDismiss = { showTranslationLanguageDialog = false }
        )
    }

    if (showPrivacyDialog) {
        PrivacyPermissionsDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@Composable
private fun TonalActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.08f)
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
