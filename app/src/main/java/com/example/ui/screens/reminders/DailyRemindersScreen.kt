package com.example.ui.screens.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.ReminderCategory
import com.example.domain.model.ReminderSyncState
import com.example.ui.VelichamUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import kotlinx.coroutines.launch

private enum class ReminderLibraryFilter(val label: String) {
    ALL("All"),
    QURAN("Quran"),
    HADITH("Hadith"),
    DUA("Duas"),
    SAVED("Saved")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyRemindersScreen(
    uiState: VelichamUiState,
    onBack: () -> Unit,
    onToggleDailyReminder: (Boolean) -> Unit,
    onSetReminderTime: (hour: Int, minute: Int) -> Unit,
    onToggleShowEnglish: (Boolean) -> Unit,
    onToggleShowMalayalam: (Boolean) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onSyncMoreReminders: () -> Unit,
    onSendTestReminder: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenQuranVerse: (surahNumber: Int, ayahNumber: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dailyPrefs = uiState.preferences.dailyReminder
    val reminders = uiState.allReminders
    val todayReminder = uiState.todayReminder ?: reminders.firstOrNull()
    var selectedReminderId by remember { mutableStateOf<String?>(null) }
    val featuredReminder = remember(selectedReminderId, reminders, todayReminder) {
        selectedReminderId?.let { id -> reminders.firstOrNull { it.id == id } } ?: todayReminder
    }
    var selectedFilter by remember { mutableStateOf(ReminderLibraryFilter.ALL) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var copiedBannerId by remember { mutableStateOf<String?>(null) }

    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val filteredLibrary = remember(reminders, selectedFilter) {
        when (selectedFilter) {
            ReminderLibraryFilter.ALL -> reminders
            ReminderLibraryFilter.QURAN -> reminders.filter { it.category == ReminderCategory.QURAN_VERSE }
            ReminderLibraryFilter.HADITH -> reminders.filter { it.category == ReminderCategory.HADITH }
            ReminderLibraryFilter.DUA -> reminders.filter { it.category == ReminderCategory.DAILY_DUA }
            ReminderLibraryFilter.SAVED -> reminders.filter { it.isBookmarked }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("daily_reminders_screen")
        ) {
            // Top App Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("daily_reminders_back_button")
                    ) {
                        Icon(
                            imageVector = VelichamIcons.ArrowLeft,
                            contentDescription = "Back",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Reflections",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${reminders.size} authentic verses, Hadith & Duas offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = VelichamIcons.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            val bottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 20.dp
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPad),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Featured Daily Reflection Card
                if (featuredReminder != null) {
                    item(key = "featured_${featuredReminder.id}") {
                        val isTodayFeatured = todayReminder?.id == featuredReminder.id
                        FeaturedReminderHeroCard(
                            reminder = featuredReminder,
                            isTodayEntry = isTodayFeatured,
                            showEnglish = dailyPrefs.showEnglishMeaning,
                            showMalayalam = dailyPrefs.showMalayalamMeaning,
                            justCopied = copiedBannerId == featuredReminder.id,
                            onResetToToday = { selectedReminderId = null },
                            onToggleBookmark = { onToggleBookmark(featuredReminder.id) },
                            onCopy = {
                                val sb = StringBuilder().apply {
                                    appendLine(featuredReminder.title)
                                    appendLine()
                                    appendLine(featuredReminder.arabicText)
                                    if (dailyPrefs.showEnglishMeaning && featuredReminder.englishMeaning.isNotBlank()) {
                                        appendLine()
                                        appendLine(featuredReminder.englishMeaning)
                                    }
                                    if (dailyPrefs.showMalayalamMeaning && featuredReminder.malayalamMeaning.isNotBlank()) {
                                        appendLine()
                                        appendLine(featuredReminder.malayalamMeaning)
                                    }
                                    appendLine()
                                    append("— ${featuredReminder.sourceReference}")
                                }
                                clipboardManager.setText(AnnotatedString(sb.toString()))
                                copiedBannerId = featuredReminder.id
                            },
                            onOpenInQuran = if (featuredReminder.surahNumber != null && featuredReminder.ayahNumber != null) {
                                { onOpenQuranVerse(featuredReminder.surahNumber, featuredReminder.ayahNumber) }
                            } else {
                                null
                            }
                        )
                    }
                }

                // 2. Notification & Display Preferences Card
                item(key = "preferences_card") {
                    ReminderPreferencesCard(
                        enabled = dailyPrefs.enabled,
                        formattedTime = dailyPrefs.formattedTime,
                        showEnglish = dailyPrefs.showEnglishMeaning,
                        showMalayalam = dailyPrefs.showMalayalamMeaning,
                        hasNotificationPermission = uiState.notificationHealth.hasNotificationPermission,
                        syncState = uiState.reminderSyncState,
                        onToggleEnabled = onToggleDailyReminder,
                        onPickTime = { showTimePickerDialog = true },
                        onToggleShowEnglish = onToggleShowEnglish,
                        onToggleShowMalayalam = onToggleShowMalayalam,
                        onRequestPermission = onRequestNotificationPermission,
                        onSendTest = onSendTestReminder,
                        onSyncMore = onSyncMoreReminders
                    )
                }

                // 3. Offline Library Filter Header
                item(key = "library_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Offline Library",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReminderLibraryFilter.entries.forEach { filter ->
                                val selected = selectedFilter == filter
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) DeepEmerald else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .shadow(
                                            elevation = if (selected) 3.dp else 1.dp,
                                            shape = RoundedCornerShape(16.dp),
                                            ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { selectedFilter = filter }
                                        .testTag("reminder_filter_${filter.name.lowercase()}")
                                ) {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) WarmGoldBright else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredLibrary.isEmpty()) {
                    item(key = "empty_filter") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No reflections in this filter yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredLibrary, key = { it.id }) { item ->
                        val isCurrentlyViewing = featuredReminder?.id == item.id
                        ReminderLibraryRowCard(
                            reminder = item,
                            isSelected = isCurrentlyViewing,
                            showEnglish = dailyPrefs.showEnglishMeaning,
                            showMalayalam = dailyPrefs.showMalayalamMeaning,
                            onSelect = {
                                selectedReminderId = item.id
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                            onToggleBookmark = { onToggleBookmark(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (showTimePickerDialog) {
        val pickerState = rememberTimePickerState(
            initialHour = dailyPrefs.hour.coerceIn(0, 23),
            initialMinute = dailyPrefs.minute.coerceIn(0, 59),
            is24Hour = uiState.preferences.use24HourFormat
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Select Daily Reminder Time",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = pickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetReminderTime(pickerState.hour, pickerState.minute)
                        showTimePickerDialog = false
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FeaturedReminderHeroCard(
    reminder: DailyIslamicReminder,
    isTodayEntry: Boolean,
    showEnglish: Boolean,
    showMalayalam: Boolean,
    justCopied: Boolean,
    onResetToToday: () -> Unit,
    onToggleBookmark: () -> Unit,
    onCopy: () -> Unit,
    onOpenInQuran: (() -> Unit)?
) {
    val cardShape = RoundedCornerShape(24.dp)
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
            .testTag("featured_daily_reminder_card")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = WarmGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (isTodayEntry) "TODAY · ${reminder.category.badgeLabel.uppercase()}" else reminder.category.badgeLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = WarmGoldBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (!isTodayEntry) {
                        Surface(
                            color = CreamWhite.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onResetToToday)
                        ) {
                            Text(
                                text = "Today's Pick",
                                style = MaterialTheme.typography.labelSmall,
                                color = CreamWhite,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (justCopied) VelichamIcons.Check else VelichamIcons.Copy,
                            contentDescription = "Copy reminder text",
                            tint = if (justCopied) WarmGoldBright else CreamWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("featured_reminder_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (reminder.isBookmarked) VelichamIcons.BookmarkFilled else VelichamIcons.Bookmark,
                            contentDescription = if (reminder.isBookmarked) "Remove bookmark" else "Save reminder",
                            tint = if (reminder.isBookmarked) WarmGoldBright else CreamWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = reminder.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CreamWhite
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Authentic Original Arabic Text
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = reminder.arabicText,
                    style = TextStyle(
                        fontFamily = AmiriQuranFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 24.sp,
                        lineHeight = 44.sp,
                        textDirection = TextDirection.Rtl
                    ),
                    textAlign = TextAlign.Right,
                    color = CreamWhite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("featured_reminder_arabic")
                )
            }

            if (showEnglish && reminder.englishMeaning.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = CreamWhite.copy(alpha = 0.16f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "ENGLISH MEANING",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    color = WarmGoldBright
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = reminder.englishMeaning,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 23.sp,
                    color = CreamWhite.copy(alpha = 0.92f),
                    modifier = Modifier.testTag("featured_reminder_english")
                )
            }

            if (showMalayalam && reminder.malayalamMeaning.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                if (!showEnglish) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = CreamWhite.copy(alpha = 0.16f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Text(
                    text = "MALAYALAM MEANING",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.sp,
                    color = WarmGoldBright
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = reminder.malayalamMeaning,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 24.sp,
                    color = CreamWhite.copy(alpha = 0.92f),
                    modifier = Modifier.testTag("featured_reminder_malayalam")
                )
            }

            if (!showEnglish && !showMalayalam) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Arabic-only display enabled. Toggle English or Malayalam meanings below.",
                    style = MaterialTheme.typography.labelMedium,
                    color = CreamWhite.copy(alpha = 0.65f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(
                thickness = 0.5.dp,
                color = CreamWhite.copy(alpha = 0.16f)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.sourceReference,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmGoldBright,
                        modifier = Modifier.testTag("featured_reminder_source")
                    )
                    Text(
                        text = reminder.sourceDetail,
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamWhite.copy(alpha = 0.68f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onOpenInQuran != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        color = WarmGold,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenInQuran)
                            .testTag("open_reminder_in_quran_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = VelichamIcons.BookOpen,
                                contentDescription = null,
                                tint = DeepEmeraldDark,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Read Ayah",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepEmeraldDark
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderPreferencesCard(
    enabled: Boolean,
    formattedTime: String,
    showEnglish: Boolean,
    showMalayalam: Boolean,
    hasNotificationPermission: Boolean,
    syncState: ReminderSyncState,
    onToggleEnabled: (Boolean) -> Unit,
    onPickTime: () -> Unit,
    onToggleShowEnglish: (Boolean) -> Unit,
    onToggleShowMalayalam: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onSendTest: () -> Unit,
    onSyncMore: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Sparkles,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Daily Notification",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (enabled) "Scheduled daily at $formattedTime" else "Disabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("daily_reminder_enable_switch")
                )
            }

            if (enabled && !hasNotificationPermission) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Allow notification permission so daily reflections appear on your lock screen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = onRequestPermission) {
                            Text("Allow")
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

            // Time Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                    .clickable(onClick = onPickTime)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("daily_reminder_time_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = VelichamIcons.Clock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Preferred Time",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap to change daily reminder schedule",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = formattedTime,
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = CreamWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Optional Translations",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show English Meaning",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = showEnglish,
                    onCheckedChange = onToggleShowEnglish,
                    modifier = Modifier.testTag("daily_reminder_english_switch")
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show Malayalam Meaning",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = showMalayalam,
                    onCheckedChange = onToggleShowMalayalam,
                    modifier = Modifier.testTag("daily_reminder_malayalam_switch")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSendTest,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("daily_reminder_preview_button")
                ) {
                    Icon(
                        imageVector = VelichamIcons.BellRing,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview", maxLines = 1)
                }

                Button(
                    onClick = onSyncMore,
                    enabled = syncState !is ReminderSyncState.Syncing,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("daily_reminder_sync_button")
                ) {
                    if (syncState is ReminderSyncState.Syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = CreamWhite
                        )
                    } else {
                        Icon(
                            imageVector = VelichamIcons.DownloadCloud,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download More", maxLines = 1)
                }
            }

            when (syncState) {
                is ReminderSyncState.Success -> {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (syncState.addedCount > 0) {
                            "Downloaded ${syncState.addedCount} additional verified Quranic reminders for offline access."
                        } else {
                            "All available verified Quranic reminders are already saved offline."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                is ReminderSyncState.Failed -> {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = syncState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun ReminderLibraryRowCard(
    reminder: DailyIslamicReminder,
    isSelected: Boolean,
    showEnglish: Boolean,
    showMalayalam: Boolean,
    onSelect: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isSelected) 5.dp else 3.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
            .clip(shape)
            .clickable(onClick = onSelect)
            .testTag("reminder_library_card_${reminder.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = reminder.category.badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }

                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (reminder.isBookmarked) VelichamIcons.BookmarkFilled else VelichamIcons.Bookmark,
                        contentDescription = if (reminder.isBookmarked) "Remove bookmark" else "Bookmark",
                        tint = if (reminder.isBookmarked) WarmGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = reminder.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = reminder.arabicText,
                    style = TextStyle(
                        fontFamily = AmiriQuranFontFamily,
                        fontSize = 19.sp,
                        lineHeight = 33.sp,
                        textDirection = TextDirection.Rtl
                    ),
                    textAlign = TextAlign.Right,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val previewTranslation = when {
                showEnglish && reminder.englishMeaning.isNotBlank() -> reminder.englishMeaning
                showMalayalam && reminder.malayalamMeaning.isNotBlank() -> reminder.malayalamMeaning
                else -> null
            }
            if (previewTranslation != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = previewTranslation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = reminder.sourceReference,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
