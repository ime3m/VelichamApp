package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AdhanSound
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.PrepReminderStyle
import com.example.notifications.ActiveAdhanPlayback
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.AudioAllowanceReason
import com.example.notifications.PrayerChannelsHealth
import com.example.notifications.TestNotificationBlockReason
import com.example.ui.TestNotificationFeedback
import com.example.ui.VelichamUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun PrayerNotificationsScreen(
    uiState: VelichamUiState,
    onBack: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onToggleMasterNotifications: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit = {},
    onOpenChannelSettings: (String?) -> Unit = {},
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSelectLeadMinutes: (Int) -> Unit,
    onSelectAdhanSound: (AdhanSound) -> Unit,
    onSelectPrayerAdhanSound: (PrayerName, AdhanSound) -> Unit = { _, _ -> },
    onToggleAdhanPreview: (AdhanSound, Boolean) -> Unit,
    onStopAdhanPreview: () -> Unit,
    onTogglePrayerNotification: (PrayerName, Boolean) -> Unit,
    onSetPrayerAlertMode: (PrayerName, PrayerAlertMode) -> Unit,
    onSetAllActiveAlertMode: (PrayerAlertMode) -> Unit,
    onToggleRespectDnd: (Boolean) -> Unit,
    onResyncSchedule: () -> Unit,
    onSendTestNotification: () -> Unit,
    onSendTestPrayerNotification: (PrayerName) -> Unit = { onSendTestNotification() },
    onStopTestAudio: () -> Unit = {},
    onDismissTestFeedback: () -> Unit = {},
    onTogglePrepReminder: (Boolean) -> Unit = {},
    onTogglePrepPrayer: (PrayerName, Boolean) -> Unit = { _, _ -> },
    onSetPrepPrayerMinutes: (PrayerName, Int) -> Unit = { _, _ -> },
    onSetAllPrepMinutes: (Int) -> Unit = {},
    onSelectPrepStyle: (PrepReminderStyle) -> Unit = {},
    onSendTestPrepNotification: () -> Unit = {},
    onToggleJumuahReminder: (Boolean) -> Unit = {},
    onSetJumuahKhutbahTime: (Int, Int) -> Unit = { _, _ -> },
    onSetJumuahMinutesBefore: (Int) -> Unit = {},
    onSendTestJumuahNotification: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    DisposableEffect(Unit) {
        onDispose { onStopAdhanPreview() }
    }

    val prefs = uiState.preferences
    val health = uiState.notificationHealth
    val location = prefs.location
    var activePickerPrayer by remember { mutableStateOf<PrayerName?>(null) }
    val timeFormatter = DateTimeFormatter.ofPattern(
        if (prefs.use24HourFormat) "HH:mm" else "h:mm a",
        Locale.ENGLISH
    )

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
                .testTag("prayer_notifications_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header
            NotificationsTopBar(
                onBack = onBack,
                onSendTest = onSendTestNotification
            )

            // Hero Summary & Master Toggle Card
            NotificationsHeroCard(
                uiState = uiState,
                onToggleMaster = onToggleMasterNotifications,
                onOpenLocationPicker = onOpenLocationPicker
            )

            // Permissions & Reliability Diagnostics Card
            PermissionsReliabilityCard(
                notificationsEnabled = prefs.notificationsEnabled,
                hasNotifPerm = health.hasNotificationPermission,
                channelsHealth = health.channelsHealth,
                canExactAlarm = health.canScheduleExactAlarms,
                ignoringBattery = health.isIgnoringBatteryOptimizations,
                audioReason = health.audioAllowanceReason,
                respectDnd = prefs.respectDndAndSilentMode,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onOpenChannelSettings = onOpenChannelSettings,
                onOpenAppSettings = onOpenAppSettings,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onOpenBatterySettings = onOpenBatterySettings,
                onToggleRespectDnd = onToggleRespectDnd
            )

            // Pre-Prayer Reminder Timing (Off, 5, 10, 15, 30 min)
            NotifSectionCard(
                icon = VelichamIcons.Clock,
                title = "Pre-Prayer Reminder",
                subtitle = "Notify ahead of each active prayer with remaining time"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 5, 10, 15, 30).forEach { minutes ->
                        val selected = prefs.notificationMinutesBefore == minutes
                        val chipShape = RoundedCornerShape(16.dp)
                        Surface(
                            shape = chipShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(chipShape)
                                .clickable { onSelectLeadMinutes(minutes) }
                                .testTag("lead_minutes_$minutes")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (minutes == 0) "Off" else "${minutes}m",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = if (minutes == 0) "At time" else "before",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.80f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Independent Wudu & Prayer Preparation Reminder Card
            NotifSectionCard(
                icon = VelichamIcons.Droplets,
                title = "Wudu & Prayer Preparation",
                subtitle = "Independent alert reminding you to perform Wudu before prayer"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Wudu Preparation Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (prefs.prepReminderEnabled) {
                                "${prefs.prepEnabledPrayers.size} prayers · Independent of Adhan toggle"
                            } else {
                                "Works independently even if prayer Adhan alerts are off"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = prefs.prepReminderEnabled,
                        onCheckedChange = onTogglePrepReminder,
                        modifier = Modifier.testTag("prep_reminder_master_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSendTestPrepNotification,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("test_prep_notification_button")
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Droplets,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Wudu Alert", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (prefs.prepReminderEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Preparation Reminder Style",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrepReminderStyle.entries.forEach { style ->
                            val selected = prefs.prepReminderStyle == style
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectPrepStyle(style) }
                                    .testTag("prep_style_${style.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = style.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }

                    val hasConflictShift = health.scheduleSnapshot.scheduledAlerts.any { it.isPrepConflictAdjusted }
                    if (hasConflictShift) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Smart overlap guard active: preparation alerts matching your pre-prayer timing are shifted 5 minutes earlier so alerts never collide.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Set All Prayers Timing",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5, 10, 15, 20, 30).forEach { mins ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSetAllPrepMinutes(mins) }
                                    .testTag("prep_all_${mins}m")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${mins}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    PrayerName.entries.forEachIndexed { idx, prayer ->
                        val isPrayerPrepOn = prefs.prepEnabledPrayers.contains(prayer)
                        val minsForPrayer = prefs.prepMinutesFor(prayer)

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prayer.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isPrayerPrepOn) {
                                            "Wudu reminder ${minsForPrayer} min before ${prayer.displayName}"
                                        } else {
                                            "Muted for ${prayer.displayName}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = isPrayerPrepOn,
                                    onCheckedChange = { onTogglePrepPrayer(prayer, it) },
                                    modifier = Modifier.testTag("prep_toggle_${prayer.name.lowercase()}")
                                )
                            }

                            if (isPrayerPrepOn) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(5, 10, 15, 20, 30).forEach { mins ->
                                        val selected = minsForPrayer == mins
                                        val chipShape = RoundedCornerShape(10.dp)
                                        Surface(
                                            shape = chipShape,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(chipShape)
                                                .clickable { onSetPrepPrayerMinutes(prayer, mins) }
                                                .testTag("prep_min_${prayer.name.lowercase()}_$mins")
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${mins}m",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (idx < PrayerName.entries.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Per-Prayer Toggles, Visual Themes, Alert Modes & Individual Adhan Sounds
            NotifSectionCard(
                icon = VelichamIcons.Bell,
                title = "Daily Prayer Alerts & Adhan",
                subtitle = "Unique icon, mode, individual Adhan sound & test alert per prayer"
            ) {
                // Quick Bulk Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        PrayerAlertMode.FULL_ADHAN,
                        PrayerAlertMode.SHORT_ADHAN,
                        PrayerAlertMode.SILENT
                    ).forEach { mode ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetAllActiveAlertMode(mode) }
                                .testTag("apply_all_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = "All ${mode.shortLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                val activeTestPlayback = uiState.activeAdhanPlayback?.takeIf { it.isTest }
                val testFeedback = uiState.testNotificationFeedback
                if (activeTestPlayback != null || testFeedback != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    TestNotificationStatusBanner(
                        activeTestPlayback = activeTestPlayback,
                        feedback = testFeedback,
                        onEnableMasterAlerts = { onToggleMasterNotifications(true) },
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onOpenChannelSettings = onOpenChannelSettings,
                        onStopTestAudio = onStopTestAudio,
                        onDismissFeedback = onDismissTestFeedback
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val todayTimes = uiState.dailyPrayerTimes
                PrayerName.entries.forEachIndexed { idx, prayer ->
                    val mode = prefs.prayerAlertModes[prayer] ?: PrayerAlertMode.SHORT_ADHAN
                    val prayerEnabled = mode != PrayerAlertMode.OFF
                    val formattedTime = todayTimes?.timeFor(prayer)?.format(timeFormatter) ?: "--:--"
                    val assignedSound = prefs.adhanSoundFor(prayer)

                    PerPrayerAlertRow(
                        prayer = prayer,
                        formattedTime = formattedTime,
                        isEnabled = prayerEnabled,
                        selectedMode = mode,
                        assignedSound = assignedSound,
                        previewState = uiState.adhanPreviewState,
                        onToggle = { enabled -> onTogglePrayerNotification(prayer, enabled) },
                        onSelectMode = { chosen -> onSetPrayerAlertMode(prayer, chosen) },
                        onOpenSoundPicker = { activePickerPrayer = prayer },
                        onToggleQuickPreview = {
                            onToggleAdhanPreview(
                                assignedSound,
                                mode == PrayerAlertMode.FULL_ADHAN
                            )
                        },
                        onTestPrayerNotification = { onSendTestPrayerNotification(prayer) },
                        activeAdhanPlayback = uiState.activeAdhanPlayback,
                        onStopTestAudio = onStopTestAudio
                    )

                    if (idx < PrayerName.entries.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }

            // Optional Friday Jumu'ah Khutbah Reminder Card
            JumuahReminderCard(
                jumuah = prefs.jumuahReminder,
                location = location,
                use24HourFormat = prefs.use24HourFormat,
                nowInstant = uiState.nowInstant,
                onToggleEnabled = onToggleJumuahReminder,
                onSetKhutbahTime = onSetJumuahKhutbahTime,
                onSetMinutesBefore = onSetJumuahMinutesBefore,
                onSendTestJumuah = onSendTestJumuahNotification
            )

            // Offline Adhan Library & Apply-to-All Card
            NotifSectionCard(
                icon = VelichamIcons.Volume2,
                title = "Offline Adhan Library",
                subtitle = "Preview verified offline recordings or tap any reciter to apply to all prayers"
            ) {
                val allSameSound = !prefs.hasCustomPerPrayerAdhans()
                val unifiedSound = prefs.adhanSoundFor(PrayerName.DHUHR)

                AdhanSound.entries.forEachIndexed { idx, sound ->
                    val isSelected = allSameSound && unifiedSound == sound
                    val isPlayingShort = uiState.adhanPreviewState.activeSound == sound &&
                        !uiState.adhanPreviewState.isFullPreview
                    val isPlayingFull = uiState.adhanPreviewState.activeSound == sound &&
                        uiState.adhanPreviewState.isFullPreview

                    AdhanSoundRow(
                        sound = sound,
                        isSelected = isSelected,
                        isPlayingShort = isPlayingShort,
                        isPlayingFull = isPlayingFull,
                        onSelect = { onSelectAdhanSound(sound) },
                        onToggleShortPreview = { onToggleAdhanPreview(sound, false) },
                        onToggleFullPreview = { onToggleAdhanPreview(sound, true) }
                    )

                    if (idx < AdhanSound.entries.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            // Offline Schedule Cache & Diagnostics Card
            OfflineScheduleCard(
                uiState = uiState,
                locationConfigured = location != null,
                onResyncSchedule = onResyncSchedule
            )

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(24.dp)
            )
        }
    }

    val pickerPrayer = activePickerPrayer
    if (pickerPrayer != null) {
        PrayerAdhanPickerSheet(
            prayer = pickerPrayer,
            selectedSound = prefs.adhanSoundFor(pickerPrayer),
            previewState = uiState.adhanPreviewState,
            onSelectSound = { chosen ->
                onSelectPrayerAdhanSound(pickerPrayer, chosen)
            },
            onTogglePreview = onToggleAdhanPreview,
            onTestNotification = {
                onSendTestPrayerNotification(pickerPrayer)
            },
            onDismiss = {
                onStopAdhanPreview()
                activePickerPrayer = null
            }
        )
    }
}

@Composable
private fun NotificationsTopBar(
    onBack: () -> Unit,
    onSendTest: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
                    )
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable(onClick = onBack)
                    .testTag("notifications_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = VelichamIcons.ArrowLeft,
                    contentDescription = "Back to settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Prayer Alerts",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Adhan, reminders & timing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onSendTest)
                .testTag("test_notification_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = VelichamIcons.BellRing,
                    contentDescription = "Send test prayer notification",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Test",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
private fun NotificationsHeroCard(
    uiState: VelichamUiState,
    onToggleMaster: (Boolean) -> Unit,
    onOpenLocationPicker: () -> Unit
) {
    val prefs = uiState.preferences
    val location = prefs.location
    val enabledCount = prefs.enabledPrayers.size
    val cardShape = RoundedCornerShape(24.dp)

    val nextAlert = uiState.notificationHealth.scheduleSnapshot.scheduledAlerts
        .firstOrNull { it.triggerEpochMs > uiState.nowInstant.toEpochMilli() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = cardShape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.22f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.28f)
            )
            .clip(cardShape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(DeepEmeraldDark, DeepEmerald, Color(0xFF072C21))
                )
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        WarmGold.copy(alpha = 0.16f),
                        WarmGold.copy(alpha = 0.03f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.2f),
                    radius = size.width * 0.55f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.2f),
                radius = size.width * 0.55f
            )
        }

        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (prefs.notificationsEnabled) "ADHAN ALERTS ACTIVE" else "ALERTS PAUSED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                        color = WarmGoldBright
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Daily Prayer Notifications",
                        style = MaterialTheme.typography.titleLarge,
                        color = CreamWhite
                    )
                }
                Switch(
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = onToggleMaster,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = DeepEmeraldDark,
                        checkedTrackColor = WarmGoldBright,
                        uncheckedThumbColor = CreamWhite,
                        uncheckedTrackColor = CreamWhite.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier.testTag("notifications_detail_master_switch")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = CreamWhite.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(12.dp))

            if (location == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select a city to schedule prayer times",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CreamWhite.copy(alpha = 0.84f),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenLocationPicker,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmGoldBright,
                            contentColor = DeepEmeraldDark
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Pick City", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                val zone = location.zoneId
                val nextFormatter = DateTimeFormatter.ofPattern(
                    if (prefs.use24HourFormat) "EEE, MMM d · HH:mm" else "EEE, MMM d · h:mm a",
                    Locale.ENGLISH
                )
                Text(
                    text = "${location.formattedLabel} · ${location.timeZoneId} · ${prefs.calculationMethod.shortName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamWhite.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                val anyAlertsActive = prefs.notificationsEnabled ||
                    prefs.prepReminderEnabled ||
                    prefs.jumuahReminder.enabled
                val nextSummary = if (anyAlertsActive && nextAlert != null) {
                    val remaining = Duration.between(
                        uiState.nowInstant,
                        Instant.ofEpochMilli(nextAlert.triggerEpochMs)
                    ).coerceAtLeast(Duration.ZERO)
                    val triggerFormatted = Instant.ofEpochMilli(nextAlert.triggerEpochMs)
                        .atZone(zone)
                        .format(nextFormatter)
                    val label = when {
                        nextAlert.isJumuahReminder -> "Jumu'ah Reminder"
                        nextAlert.isWuduPrep -> "${nextAlert.prayer.displayName} Wudu prep"
                        nextAlert.isPrePrayer -> "${nextAlert.prayer.displayName} reminder"
                        else -> "${nextAlert.prayer.displayName} (${nextAlert.alertMode.shortLabel})"
                    }
                    "Next alert: $label · $triggerFormatted (${AdhanSoundHelper.formatCompactCountdown(remaining)})"
                } else if (prefs.notificationsEnabled) {
                    val soundLabel = if (prefs.hasCustomPerPrayerAdhans()) {
                        "Custom per-prayer Adhan"
                    } else {
                        prefs.adhanSoundFor(PrayerName.DHUHR).displayName
                    }
                    "$enabledCount of 5 prayers enabled · $soundLabel"
                } else if (prefs.jumuahReminder.enabled) {
                    "Friday Jumu'ah reminder active (${prefs.jumuahReminder.minutesBefore}m before ${prefs.jumuahReminder.formattedKhutbahTime(prefs.use24HourFormat)})"
                } else if (prefs.prepReminderEnabled) {
                    "Wudu preparation alerts active (${prefs.prepEnabledPrayers.size}/5 prayers)"
                } else {
                    "Enable above or turn on Jumu'ah / Wudu alerts below"
                }
                Text(
                    text = nextSummary,
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmGoldBright.copy(alpha = 0.96f),
                    modifier = Modifier.testTag("hero_next_scheduled_alert")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hero_permission_status_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val health = uiState.notificationHealth
                val notifReady = health.hasNotificationPermission && health.channelsHealth.areAppNotificationsEnabled
                HeroStatusPill(
                    label = if (notifReady) "Notif: On" else "Notif: Needed",
                    isReady = notifReady,
                    modifier = Modifier.testTag("hero_notif_perm_pill")
                )
                HeroStatusPill(
                    label = if (health.channelsHealth.allActiveChannelsEnabled) "Channels: On" else "Channels: Muted",
                    isReady = health.channelsHealth.allActiveChannelsEnabled,
                    modifier = Modifier.testTag("hero_channels_pill")
                )
                HeroStatusPill(
                    label = if (health.canScheduleExactAlarms) "Exact: On" else "Exact: Off",
                    isReady = health.canScheduleExactAlarms,
                    modifier = Modifier.testTag("hero_exact_alarm_pill")
                )
            }
        }
    }
}

@Composable
private fun HeroStatusPill(
    label: String,
    isReady: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isReady) {
            CreamWhite.copy(alpha = 0.16f)
        } else {
            WarmGoldBright.copy(alpha = 0.24f)
        },
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isReady) CreamWhite else WarmGoldBright,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TestNotificationStatusBanner(
    activeTestPlayback: ActiveAdhanPlayback?,
    feedback: TestNotificationFeedback?,
    onEnableMasterAlerts: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenChannelSettings: (String?) -> Unit,
    onStopTestAudio: () -> Unit,
    onDismissFeedback: () -> Unit
) {
    val isBlocked = feedback?.isBlocked == true && activeTestPlayback == null
    val containerColor = when {
        activeTestPlayback != null -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        isBlocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
    }
    val contentColor = when {
        activeTestPlayback != null -> MaterialTheme.colorScheme.onPrimaryContainer
        isBlocked -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val bannerMessage = when {
        activeTestPlayback != null ->
            "Test audio playing · ${activeTestPlayback.prayer.displayName} (${activeTestPlayback.sound.displayName})"
        feedback != null -> feedback.message
        else -> return
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("test_notification_feedback_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (activeTestPlayback != null) VelichamIcons.Volume2 else VelichamIcons.BellRing,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = bannerMessage,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = contentColor,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeTestPlayback != null || (feedback != null && !feedback.isBlocked)) {
                    OutlinedButton(
                        onClick = onStopTestAudio,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("stop_test_audio_button")
                    ) {
                        Icon(
                            imageVector = VelichamIcons.StopSquare,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (activeTestPlayback != null) "Stop Test Audio" else "Stop / Dismiss Test",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                when (feedback?.blockReason) {
                    TestNotificationBlockReason.MASTER_ALERTS_OFF -> {
                        OutlinedButton(
                            onClick = onEnableMasterAlerts,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Enable Alerts", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    TestNotificationBlockReason.PERMISSION_DENIED -> {
                        OutlinedButton(
                            onClick = onOpenNotificationSettings,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Notification Settings", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    TestNotificationBlockReason.CHANNEL_BLOCKED -> {
                        OutlinedButton(
                            onClick = { onOpenChannelSettings(feedback.channelId) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Channel Settings", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    else -> Unit
                }
                if (activeTestPlayback == null && feedback != null) {
                    TextButton(
                        onClick = onDismissFeedback,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Dismiss", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsReliabilityCard(
    notificationsEnabled: Boolean,
    hasNotifPerm: Boolean,
    channelsHealth: PrayerChannelsHealth,
    canExactAlarm: Boolean,
    ignoringBattery: Boolean,
    audioReason: AudioAllowanceReason,
    respectDnd: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenChannelSettings: (String?) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleRespectDnd: (Boolean) -> Unit
) {
    val notifReady = hasNotifPerm && channelsHealth.areAppNotificationsEnabled
    NotifSectionCard(
        icon = VelichamIcons.ShieldCheck,
        title = "Reliability & System Permissions",
        subtitle = "Ensures timely Adhan even when closed or after restart"
    ) {
        PermissionRowItem(
            title = "Notification Permission",
            explanation = when {
                notifReady -> "Allowed — VELICHAM can display prayer & Adhan alerts."
                !hasNotifPerm -> "Required on Android 13+ so prayer reminders can appear in your notification shade."
                else -> "VELICHAM notifications are turned off in Android settings."
            },
            isReady = notifReady,
            actionLabel = if (!hasNotifPerm) "Allow" else "Notification Settings",
            secondaryActionLabel = if (!hasNotifPerm) "Settings" else null,
            onAction = if (!hasNotifPerm) onRequestNotificationPermission else onOpenNotificationSettings,
            onSecondaryAction = onOpenNotificationSettings,
            modifier = Modifier.testTag("perm_row_notifications")
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(10.dp))

        PermissionRowItem(
            title = "Notification Channels",
            explanation = if (channelsHealth.allActiveChannelsEnabled) {
                "All active prayer, Adhan & reminder channels are enabled."
            } else if (!channelsHealth.areAppNotificationsEnabled) {
                "App notifications are disabled in Android settings."
            } else {
                "Muted in Android settings: ${channelsHealth.blockedChannelNames.joinToString(", ")}"
            },
            isReady = channelsHealth.allActiveChannelsEnabled,
            actionLabel = "Channel Settings",
            onAction = { onOpenChannelSettings(channelsHealth.primaryBlockedChannelId) },
            modifier = Modifier.testTag("perm_row_channels")
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(10.dp))

        PermissionRowItem(
            title = "Exact Prayer Timing",
            explanation = if (canExactAlarm) {
                "Exact alarms granted — Adhan triggers precisely at the prayer minute."
            } else {
                "Without Alarms & Reminders access, Android may delay alerts by several minutes during Doze."
            },
            isReady = canExactAlarm,
            actionLabel = "Grant Exact",
            onAction = onOpenExactAlarmSettings,
            modifier = Modifier.testTag("perm_row_exact_alarm")
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(10.dp))

        PermissionRowItem(
            title = "Battery Optimization",
            explanation = if (ignoringBattery) {
                "Unrestricted — background Adhan alarms won't be throttled by battery saver."
            } else {
                "Battery optimization is active. Setting VELICHAM to Unrestricted prevents missed Adhan after reboot or idle."
            },
            isReady = ignoringBattery,
            actionLabel = "Battery Settings",
            onAction = onOpenBatterySettings,
            modifier = Modifier.testTag("perm_row_battery")
        )

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Respect Do Not Disturb & Silent",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val statusText = when {
                    !respectDnd -> "Audio follows Adhan setting regardless of ringer mode"
                    audioReason == AudioAllowanceReason.DND_ACTIVE -> "DND is active now — Adhan audio will stay silent"
                    audioReason == AudioAllowanceReason.RINGER_SILENT -> "Phone is on Silent — Adhan audio muted automatically"
                    audioReason == AudioAllowanceReason.RINGER_VIBRATE -> "Phone is on Vibrate — Adhan audio muted automatically"
                    else -> "Device sound normal — pauses audio automatically in DND/Silent"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = respectDnd,
                onCheckedChange = onToggleRespectDnd,
                modifier = Modifier.testTag("respect_dnd_switch")
            )
        }
    }
}

@Composable
private fun PermissionRowItem(
    title: String,
    explanation: String,
    isReady: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isReady) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
            ) {
                Text(
                    text = if (isReady) "Ready" else "Review",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isReady) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AnimatedVisibility(visible = !isReady, enter = fadeIn(), exit = fadeOut()) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    TextButton(
                        onClick = onSecondaryAction,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(secondaryActionLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdhanSoundRow(
    sound: AdhanSound,
    isSelected: Boolean,
    isPlayingShort: Boolean,
    isPlayingFull: Boolean,
    onSelect: () -> Unit,
    onToggleShortPreview: () -> Unit,
    onToggleFullPreview: () -> Unit
) {
    val rowShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    Color.Transparent
                }
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("adhan_sound_${sound.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = VelichamIcons.Check,
                        contentDescription = "Selected Adhan sound",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = sound.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (sound.supportsFajrWording) {
                        "${sound.origin} · Fajr Wording"
                    } else {
                        sound.origin
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AdhanPreviewChip(
                label = "Short",
                isPlaying = isPlayingShort,
                onClick = onToggleShortPreview,
                modifier = Modifier.testTag("preview_short_${sound.id}")
            )
            AdhanPreviewChip(
                label = "Full",
                isPlaying = isPlayingFull,
                onClick = onToggleFullPreview,
                modifier = Modifier.testTag("preview_full_${sound.id}")
            )
        }
    }
}

@Composable
private fun OfflineScheduleCard(
    uiState: VelichamUiState,
    locationConfigured: Boolean,
    onResyncSchedule: () -> Unit
) {
    val snapshot = uiState.notificationHealth.scheduleSnapshot
    val prefs = uiState.preferences
    val upcoming = snapshot.scheduledAlerts.filter { it.triggerEpochMs > uiState.nowInstant.toEpochMilli() }

    NotifSectionCard(
        icon = VelichamIcons.HardDrive,
        title = "Offline Schedule Cache",
        subtitle = "Works without internet and survives reboots & timezone changes"
    ) {
        val anyAlertsEnabled = prefs.notificationsEnabled ||
            prefs.prepReminderEnabled ||
            prefs.jumuahReminder.enabled
        val zone = prefs.location?.zoneId ?: ZoneId.systemDefault()
        val statusSummary = when {
            !locationConfigured -> "Waiting for location to generate prayer schedule."
            !anyAlertsEnabled -> "Alerts paused. Enable Prayer Alerts, Jumu'ah, or Wudu Preparation to schedule."
            else -> {
                val timingType = if (snapshot.usedExactAlarms) "Exact timing" else "Standard timing"
                "${upcoming.size} upcoming alerts queued · $timingType · ${zone.id} · v${snapshot.scheduleVersion}"
            }
        }

        Text(
            text = statusSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (upcoming.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            val dtFormatter = DateTimeFormatter.ofPattern(
                if (prefs.use24HourFormat) "EEE HH:mm" else "EEE h:mm a",
                Locale.ENGLISH
            )
            upcoming.take(6).forEach { item ->
                val triggerLocal = Instant.ofEpochMilli(item.triggerEpochMs).atZone(zone)
                val lineText = if (item.isJumuahReminder) {
                    "• Jumu'ah Reminder (${item.leadMinutes}m before ${item.formattedPrayerTime} Khutbah) at ${triggerLocal.format(dtFormatter)}"
                } else {
                    val kind = when {
                        item.isWuduPrep -> {
                            val base = "${prefs.prepReminderStyle.displayName} ${item.leadMinutes}m before"
                            if (item.isPrepConflictAdjusted) "$base · auto-spaced" else base
                        }
                        item.isPrePrayer -> "${item.leadMinutes}m reminder"
                        else -> item.alertMode.shortLabel
                    }
                    "• ${item.prayer.displayName} ($kind) at ${triggerLocal.format(dtFormatter)}"
                }
                Text(
                    text = lineText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val nowMs = uiState.nowInstant.toEpochMilli()
        val dtFormatter = DateTimeFormatter.ofPattern(
            if (prefs.use24HourFormat) "EEE HH:mm" else "EEE h:mm a",
            Locale.ENGLISH
        )
        val nextDaily = uiState.notificationHealth.nextDailyReminderEpochMs.takeIf { it > nowMs }
        val nextWorship = uiState.notificationHealth.worshipAlerts.firstOrNull { it.triggerEpochMs > nowMs }
        if (nextDaily != null || nextWorship != null) {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(8.dp))
            if (nextDaily != null) {
                val dailyLocal = Instant.ofEpochMilli(nextDaily).atZone(zone)
                Text(
                    text = "• Daily Reflection at ${dailyLocal.format(dtFormatter)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (nextWorship != null) {
                val worshipLocal = Instant.ofEpochMilli(nextWorship.triggerEpochMs).atZone(zone)
                Text(
                    text = "• ${nextWorship.title} at ${worshipLocal.format(dtFormatter)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onResyncSchedule,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("resync_schedule_button")
        ) {
            Icon(
                imageVector = VelichamIcons.RefreshCcw,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Recalculate & Resync Alarms")
        }
    }
}

@Composable
private fun NotifSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}
