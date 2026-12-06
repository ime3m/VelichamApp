package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.worship.AdhkarCatalog
import com.example.data.worship.AdhkarItem
import com.example.data.worship.AdhkarPeriod
import com.example.domain.model.AdhkarReminderPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.localization.ReligiousTranslationResolver
import com.example.ui.WorshipToolsUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.DeepEmeraldDark
import java.util.Locale

@Composable
fun AdhkarScreen(
    worshipState: WorshipToolsUiState,
    reminderPrefs: AdhkarReminderPreferences,
    onBack: () -> Unit,
    onIncrementAdhkar: (AdhkarItem) -> Unit,
    onResetAdhkarItem: (AdhkarItem) -> Unit,
    onResetPeriod: (AdhkarPeriod) -> Unit,
    onSetMorningReminder: (Boolean, Int?, Int?) -> Unit,
    onSetEveningReminder: (Boolean, Int?, Int?) -> Unit,
    onSendTestReminder: (Boolean) -> Unit,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    translationLanguage: TranslationLanguage =
        TranslationLanguageCatalog.fromAppLanguage(appLanguage) ?: TranslationLanguageCatalog.ENGLISH,
    showMeanings: Boolean = true,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedPeriod by rememberSaveable { mutableStateOf(AdhkarPeriod.MORNING) }
    var showTransliteration by rememberSaveable { mutableStateOf(true) }
    var showRemindersPanel by rememberSaveable { mutableStateOf(false) }
    var confirmResetPeriod by remember { mutableStateOf(false) }
    var editingTimeForMorning by remember { mutableStateOf<Boolean?>(null) }

    val items = remember(selectedPeriod) { AdhkarCatalog.itemsFor(selectedPeriod) }
    val completedCount = items.count {
        (worshipState.adhkarCountsToday[it.id] ?: 0) >= it.recommendedCount
    }
    val progress by animateFloatAsState(
        targetValue = if (items.isEmpty()) 0f else completedCount.toFloat() / items.size,
        label = "adhkar_progress"
    )
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding()
                .testTag("adhkar_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ToolsTopBar(
                    title = stringResource(R.string.adhkar_title),
                    subtitle = stringResource(R.string.adhkar_subtitle),
                    onBack = onBack,
                    backTag = "adhkar_back_button",
                    trailingAction = {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (showRemindersPanel) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showRemindersPanel = !showRemindersPanel }
                                .testTag("adhkar_reminders_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = VelichamIcons.Bell,
                                    contentDescription = "Configure Adhkar reminders",
                                    tint = if (showRemindersPanel) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.adhkar_alerts),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (showRemindersPanel) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                        }
                    }
                )
            }

            item {
                AnimatedVisibility(visible = showRemindersPanel) {
                    AdhkarRemindersCard(
                        prefs = reminderPrefs,
                        onToggleMorning = { onSetMorningReminder(it, null, null) },
                        onToggleEvening = { onSetEveningReminder(it, null, null) },
                        onEditMorningTime = { editingTimeForMorning = true },
                        onEditEveningTime = { editingTimeForMorning = false },
                        onSendTest = onSendTestReminder
                    )
                }
            }

            item {
                // Morning / Evening Segmented Switch
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdhkarPeriod.entries.forEach { period ->
                            val selected = selectedPeriod == period
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedPeriod = period }
                                    .testTag("adhkar_period_${period.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = when (period) {
                                            AdhkarPeriod.MORNING -> stringResource(R.string.adhkar_morning)
                                            AdhkarPeriod.EVENING -> stringResource(R.string.adhkar_evening)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = period.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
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

            item {
                // Progress & Display Options Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 4.dp,
                            shape = RoundedCornerShape(22.dp),
                            ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${selectedPeriod.displayName} Progress",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$completedCount of ${items.size} completed today · Saved offline",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { confirmResetPeriod = true },
                                modifier = Modifier.testTag("adhkar_reset_period_button")
                            ) {
                                Text("Reset")
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DisplayTogglePill(
                                label = stringResource(R.string.translit_toggle),
                                active = showTransliteration,
                                onClick = { showTransliteration = !showTransliteration },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("adhkar_toggle_transliteration")
                            )
                        }
                    }
                }
            }

            if (showMeanings && translationLanguage.code != "en") {
                item(key = "adhkar_translation_availability") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("adhkar_translation_unavailable_notice")
                    ) {
                        Text(
                            text = stringResource(
                                R.string.translation_unavailable_for_lang,
                                translationLanguage.nativeName
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            items(items, key = { it.id }) { item ->
                val currentCount = worshipState.adhkarCountsToday[item.id] ?: 0
                val resolvedTranslation = remember(item.id, translationLanguage, showMeanings) {
                    ReligiousTranslationResolver.resolveWorshipItemTranslation(
                        availableTranslations = mapOf("en" to item.translation),
                        translationLanguage = translationLanguage,
                        showMeanings = showMeanings
                    ).visibleTranslations.firstOrNull()?.text
                }
                AdhkarItemCard(
                    item = item,
                    currentCount = currentCount,
                    showTransliteration = showTransliteration,
                    visibleTranslationText = resolvedTranslation,
                    onTapCount = {
                        if (currentCount < item.recommendedCount) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrementAdhkar(item)
                        }
                    },
                    onResetItem = { onResetAdhkarItem(item) }
                )
            }

            item {
                Spacer(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .height(24.dp)
                )
            }
        }
    }

    if (confirmResetPeriod) {
        AlertDialog(
            onDismissRequest = { confirmResetPeriod = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Reset ${selectedPeriod.displayName} Adhkar?") },
            text = {
                Text("This clears today's repetition counts for ${selectedPeriod.displayName} Adhkar so you can start fresh.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetPeriod(selectedPeriod)
                        confirmResetPeriod = false
                    },
                    modifier = Modifier.testTag("confirm_reset_adhkar_period")
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetPeriod = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    editingTimeForMorning?.let { isMorning ->
        val initHour = if (isMorning) reminderPrefs.morningHour else reminderPrefs.eveningHour
        val initMinute = if (isMorning) reminderPrefs.morningMinute else reminderPrefs.eveningMinute
        SimpleTimePickerDialog(
            title = if (isMorning) "Morning Adhkar Time" else "Evening Adhkar Time",
            initialHour = initHour,
            initialMinute = initMinute,
            onDismiss = { editingTimeForMorning = null },
            onConfirm = { h, m ->
                if (isMorning) {
                    onSetMorningReminder(true, h, m)
                } else {
                    onSetEveningReminder(true, h, m)
                }
                editingTimeForMorning = null
            }
        )
    }
}

@Composable
private fun AdhkarItemCard(
    item: AdhkarItem,
    currentCount: Int,
    showTransliteration: Boolean,
    visibleTranslationText: String?,
    onTapCount: () -> Unit,
    onResetItem: () -> Unit
) {
    val isComplete = currentCount >= item.recommendedCount
    val shape = RoundedCornerShape(22.dp)

    Surface(
        shape = shape,
        color = if (isComplete) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
            .testTag("adhkar_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isComplete) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = if (isComplete) "Done" else "${item.recommendedCount}x",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isComplete) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = item.arabic,
                    style = TextStyle(
                        fontFamily = AmiriFontFamily,
                        fontSize = 24.sp,
                        lineHeight = 42.sp,
                        textDirection = TextDirection.Rtl,
                        textAlign = TextAlign.Right
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (showTransliteration) {
                Text(
                    text = item.transliteration,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (!visibleTranslationText.isNullOrBlank()) {
                Text(
                    text = visibleTranslationText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("adhkar_translation_${item.id}")
                )
            }

            Text(
                text = "Source: ${item.reference}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onTapCount,
                    enabled = !isComplete,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("adhkar_count_btn_${item.id}")
                ) {
                    Icon(
                        imageVector = if (isComplete) VelichamIcons.CheckCircle else VelichamIcons.Plus,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isComplete) {
                            "Completed (${item.recommendedCount}/${item.recommendedCount})"
                        } else {
                            "Tap to Count  ·  $currentCount / ${item.recommendedCount}"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (currentCount > 0) {
                    IconButton(
                        onClick = onResetItem,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .testTag("adhkar_reset_btn_${item.id}")
                    ) {
                        Icon(
                            imageVector = VelichamIcons.RotateCcw,
                            contentDescription = "Reset ${item.title} counter",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdhkarRemindersCard(
    prefs: AdhkarReminderPreferences,
    onToggleMorning: (Boolean) -> Unit,
    onToggleEvening: (Boolean) -> Unit,
    onEditMorningTime: () -> Unit,
    onEditEveningTime: () -> Unit,
    onSendTest: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Daily Adhkar Reminders",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Morning Adhkar", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Scheduled at ${formatClockTime(prefs.morningHour, prefs.morningMinute)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onEditMorningTime) { Text("Time") }
                Switch(
                    checked = prefs.morningEnabled,
                    onCheckedChange = onToggleMorning,
                    modifier = Modifier.testTag("adhkar_morning_reminder_switch")
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Evening Adhkar", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Scheduled at ${formatClockTime(prefs.eveningHour, prefs.eveningMinute)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onEditEveningTime) { Text("Time") }
                Switch(
                    checked = prefs.eveningEnabled,
                    onCheckedChange = onToggleEvening,
                    modifier = Modifier.testTag("adhkar_evening_reminder_switch")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSendTest(true) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Test Morning", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { onSendTest(false) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Test Evening", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun DisplayTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (active) {
                Icon(
                    imageVector = VelichamIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun SimpleTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var hour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Hour", style = MaterialTheme.typography.labelMedium)
                    IconButton(onClick = { hour = (hour + 1) % 24 }) {
                        Icon(VelichamIcons.Plus, contentDescription = "Increase hour")
                    }
                    Text(
                        text = String.format(Locale.ENGLISH, "%02d", hour),
                        style = MaterialTheme.typography.headlineLarge
                    )
                    IconButton(onClick = { hour = (hour + 23) % 24 }) {
                        Icon(VelichamIcons.Minus, contentDescription = "Decrease hour")
                    }
                }
                Text(":", style = MaterialTheme.typography.headlineLarge)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Minute", style = MaterialTheme.typography.labelMedium)
                    IconButton(onClick = { minute = (minute + 5) % 60 }) {
                        Icon(VelichamIcons.Plus, contentDescription = "Increase minute")
                    }
                    Text(
                        text = String.format(Locale.ENGLISH, "%02d", minute),
                        style = MaterialTheme.typography.headlineLarge
                    )
                    IconButton(onClick = { minute = (minute + 55) % 60 }) {
                        Icon(VelichamIcons.Minus, contentDescription = "Decrease minute")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(hour, minute) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatClockTime(hour: Int, minute: Int): String {
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    val amPm = if (hour < 12) "AM" else "PM"
    return String.format(Locale.ENGLISH, "%d:%02d %s", h12, minute, amPm)
}
