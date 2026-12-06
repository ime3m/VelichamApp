package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AdhanSound
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.notifications.ActiveAdhanPlayback
import com.example.notifications.AdhanPreviewState
import com.example.notifications.PrayerNotificationVisuals
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
internal fun PerPrayerAlertRow(
    prayer: PrayerName,
    formattedTime: String,
    isEnabled: Boolean,
    selectedMode: PrayerAlertMode,
    assignedSound: AdhanSound,
    previewState: AdhanPreviewState,
    onToggle: (Boolean) -> Unit,
    onSelectMode: (PrayerAlertMode) -> Unit,
    onOpenSoundPicker: () -> Unit,
    onToggleQuickPreview: () -> Unit,
    onTestPrayerNotification: () -> Unit,
    activeAdhanPlayback: ActiveAdhanPlayback? = null,
    onStopTestAudio: () -> Unit = {}
) {
    val theme = PrayerNotificationVisuals.themeFor(prayer)
    val accentColor = Color(theme.accentColorInt)
    val isPreviewPlaying = previewState.activeSound == assignedSound
    val isTestPlayingForPrayer = activeAdhanPlayback?.isTest == true && activeAdhanPlayback.prayer == prayer

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Image(
                        painter = painterResource(id = theme.illustrationResId),
                        contentDescription = "${prayer.displayName} notification illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(46.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = prayer.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (prayer == PrayerName.FAJR && assignedSound.supportsFajrWording && isEnabled) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accentColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Fajr Wording",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "$formattedTime · ${selectedMode.displayName}",
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Switch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("detail_prayer_toggle_${prayer.name.lowercase()}")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Alert mode chips (Full Adhan, Short Adhan, Silent, Off)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PrayerAlertMode.entries.forEach { mode ->
                val isModeSelected = selectedMode == mode
                val chipShape = RoundedCornerShape(11.dp)
                Surface(
                    shape = chipShape,
                    color = when {
                        isModeSelected && mode == PrayerAlertMode.OFF -> MaterialTheme.colorScheme.surfaceVariant
                        isModeSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clip(chipShape)
                        .clickable { onSelectMode(mode) }
                        .testTag("prayer_mode_${prayer.name.lowercase()}_${mode.name.lowercase()}")
                ) {
                    Text(
                        text = mode.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isModeSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = when {
                            isModeSelected && mode == PrayerAlertMode.OFF -> MaterialTheme.colorScheme.onSurface
                            isModeSelected -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Dedicated Test notification / Stop test control beside each prayer's alert settings
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when (selectedMode) {
                    PrayerAlertMode.FULL_ADHAN -> "Full Adhan playback with stop button"
                    PrayerAlertMode.SHORT_ADHAN -> "Short Adhan chime notification"
                    PrayerAlertMode.SILENT -> "Silent banner without Adhan audio"
                    PrayerAlertMode.OFF -> "Alerts disabled for ${prayer.displayName}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isTestPlayingForPrayer) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    accentColor.copy(alpha = 0.14f)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        onClick = if (isTestPlayingForPrayer) onStopTestAudio else onTestPrayerNotification
                    )
                    .testTag("test_prayer_${prayer.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isTestPlayingForPrayer) VelichamIcons.StopSquare else VelichamIcons.BellRing,
                        contentDescription = if (isTestPlayingForPrayer) {
                            "Stop ${prayer.displayName} test notification audio"
                        } else {
                            "Send test ${prayer.displayName} notification"
                        },
                        tint = if (isTestPlayingForPrayer) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            accentColor
                        },
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isTestPlayingForPrayer) "Stop test" else "Test notification",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isTestPlayingForPrayer) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            accentColor
                        }
                    )
                }
            }
        }

        // Individual per-prayer Adhan audio selector row
        if (selectedMode == PrayerAlertMode.FULL_ADHAN || selectedMode == PrayerAlertMode.SHORT_ADHAN) {
            Spacer(modifier = Modifier.height(8.dp))
            val soundRowShape = RoundedCornerShape(14.dp)
            Surface(
                shape = soundRowShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(soundRowShape)
                    .clickable(onClick = onOpenSoundPicker)
                    .testTag("prayer_adhan_picker_${prayer.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Volume2,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Adhan · ${assignedSound.displayName}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (prayer == PrayerName.FAJR) {
                                    assignedSound.wordingNote
                                } else {
                                    assignedSound.origin
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPreviewPlaying) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onToggleQuickPreview)
                                .testTag("prayer_preview_${prayer.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isPreviewPlaying) VelichamIcons.StopSquare else VelichamIcons.Play,
                                    contentDescription = if (isPreviewPlaying) {
                                        "Stop ${prayer.displayName} Adhan preview"
                                    } else {
                                        "Preview ${prayer.displayName} Adhan"
                                    },
                                    tint = if (isPreviewPlaying) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPreviewPlaying) "Stop" else "Play",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isPreviewPlaying) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Change",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Icon(
                                    imageVector = VelichamIcons.ChevronRight,
                                    contentDescription = "Choose Adhan for ${prayer.displayName}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PrayerAdhanPickerSheet(
    prayer: PrayerName,
    selectedSound: AdhanSound,
    previewState: AdhanPreviewState,
    onSelectSound: (AdhanSound) -> Unit,
    onTogglePreview: (AdhanSound, Boolean) -> Unit,
    onTestNotification: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = PrayerNotificationVisuals.themeFor(prayer)
    val accentColor = Color(theme.accentColorInt)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 20.dp)
                .testTag("adhan_picker_sheet_${prayer.name.lowercase()}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Image(
                        painter = painterResource(id = theme.illustrationResId),
                        contentDescription = "${prayer.displayName} prayer illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${prayer.displayName} Adhan Sound",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Saved independently for ${prayer.displayName} · 100% offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (prayer == PrayerName.FAJR) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Fajr Adhan includes the authentic phrase \"As-salatu khayrun minan-nawm\" (Prayer is better than sleep). Recordings with Fajr wording are marked below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AdhanSound.entries.forEachIndexed { idx, sound ->
                val isSelected = selectedSound == sound
                val isPlayingShort = previewState.activeSound == sound && !previewState.isFullPreview
                val isPlayingFull = previewState.activeSound == sound && previewState.isFullPreview

                val rowShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { onSelectSound(sound) }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("sheet_adhan_${prayer.name.lowercase()}_${sound.id}"),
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
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = VelichamIcons.Check,
                                    contentDescription = "Selected Adhan",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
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
                                color = if (prayer == PrayerName.FAJR && sound.supportsFajrWording) {
                                    accentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AdhanPreviewChip(
                            label = "Short",
                            isPlaying = isPlayingShort,
                            onClick = { onTogglePreview(sound, false) },
                            modifier = Modifier.testTag("sheet_preview_short_${sound.id}")
                        )
                        AdhanPreviewChip(
                            label = "Full",
                            isPlaying = isPlayingFull,
                            onClick = { onTogglePreview(sound, true) },
                            modifier = Modifier.testTag("sheet_preview_full_${sound.id}")
                        )
                    }
                }

                if (idx < AdhanSound.entries.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onTestNotification,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_test_${prayer.name.lowercase()}")
            ) {
                Icon(
                    imageVector = VelichamIcons.BellRing,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Send Test ${prayer.displayName} Notification",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
internal fun AdhanPreviewChip(
    label: String,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = if (isPlaying) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isPlaying) VelichamIcons.StopSquare else VelichamIcons.Play,
                contentDescription = if (isPlaying) "Stop $label preview" else "Play $label preview",
                tint = if (isPlaying) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (isPlaying) "Stop" else label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaying) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}
