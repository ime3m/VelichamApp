package com.example.ui.screens.reminders

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.ReminderCategory
import com.example.domain.model.ReminderSyncState
import com.example.domain.model.TranslationLanguageCatalog
import com.example.localization.ReligiousTranslationResolver
import com.example.localization.ResolvedReflectionTranslations
import com.example.sharing.ReflectionShareFormatter
import com.example.sharing.ReflectionShareOptions
import com.example.sharing.SavedGalleryImage
import com.example.sharing.ShareLocalizationHelper
import com.example.sharing.VelichamShareContent
import com.example.sharing.VelichamShareContentFactory
import com.example.ui.VelichamUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.components.VelichamShareSheetHost
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import kotlinx.coroutines.launch

private enum class ReminderLibraryFilter(val labelRes: Int) {
    ALL(R.string.filter_all),
    QURAN(R.string.filter_quran),
    HADITH(R.string.filter_hadith),
    DUA(R.string.filter_duas),
    SAVED(R.string.filter_saved)
}

@Composable
private fun ReminderCategory.localizedDisplayName(): String = when (this) {
    ReminderCategory.QURAN_VERSE -> stringResource(R.string.category_quran_verse)
    ReminderCategory.HADITH -> stringResource(R.string.category_hadith)
    ReminderCategory.DAILY_DUA -> stringResource(R.string.category_daily_dua)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyRemindersScreen(
    uiState: VelichamUiState,
    onBack: () -> Unit,
    onToggleDailyReminder: (Boolean) -> Unit,
    onSetReminderTime: (hour: Int, minute: Int) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onSyncMoreReminders: () -> Unit,
    onSendTestReminder: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenQuranVerse: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onLaunchShareIntent: ((Intent) -> Unit)? = null,
    onSaveImageOverride: (suspend (Context, VelichamShareContent) -> SavedGalleryImage)? = null,
    modifier: Modifier = Modifier
) {
    val appLanguage = uiState.preferences.appLanguage
    val translationLanguage = uiState.preferences.translationLanguage
    val showMeanings = uiState.preferences.showMeanings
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
    var shareTargetReminderId by remember { mutableStateOf<String?>(null) }
    var shareTargetFallback by remember { mutableStateOf<DailyIslamicReminder?>(null) }

    val activeShareReminder = remember(shareTargetReminderId, shareTargetFallback, reminders) {
        val targetId = shareTargetReminderId ?: return@remember null
        reminders.firstOrNull { it.id == targetId } ?: shareTargetFallback
    }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val openShareSheet: (DailyIslamicReminder) -> Unit = { target ->
        shareTargetReminderId = target.id
        shareTargetFallback = target
    }

    val activeShareContent = remember(activeShareReminder, appLanguage, translationLanguage, showMeanings) {
        activeShareReminder?.let { target ->
            VelichamShareContentFactory.fromDailyReminder(
                context = context,
                reminder = target,
                appLanguage = appLanguage,
                translationLanguage = translationLanguage,
                showMeanings = showMeanings
            )
        }
    }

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
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.daily_reflections_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.daily_reflections_subtitle, reminders.size),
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
                                text = stringResource(R.string.daily_reflections_verified),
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
                    .weight(1f)
                    .testTag("daily_reminders_lazy_column"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPad),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Featured Daily Reflection Card
                if (featuredReminder != null) {
                    item(key = "featured_${featuredReminder.id}") {
                        val isTodayFeatured = todayReminder?.id == featuredReminder.id
                        val featuredResolved = remember(featuredReminder, translationLanguage, showMeanings) {
                            ReligiousTranslationResolver.resolveDailyReflection(
                                reminder = featuredReminder,
                                translationLanguage = translationLanguage,
                                showMeanings = showMeanings
                            )
                        }
                        FeaturedReminderHeroCard(
                            reminder = featuredReminder,
                            isTodayEntry = isTodayFeatured,
                            appLanguage = appLanguage,
                            showMeanings = showMeanings,
                            resolvedTranslations = featuredResolved,
                            justCopied = copiedBannerId == featuredReminder.id,
                            onResetToToday = { selectedReminderId = null },
                            onToggleBookmark = { onToggleBookmark(featuredReminder.id) },
                            onShare = { openShareSheet(featuredReminder) },
                            onCopy = {
                                val text = ReflectionShareFormatter.formatAsPlainText(
                                    reminder = featuredReminder,
                                    options = ReflectionShareOptions(
                                        includeEnglish = featuredResolved.visibleTranslations.any {
                                            it.language == TranslationLanguageCatalog.ENGLISH
                                        },
                                        includeMalayalam = featuredResolved.visibleTranslations.any {
                                            it.language == TranslationLanguageCatalog.MALAYALAM
                                        },
                                        visibleTranslations = featuredResolved.visibleTranslations,
                                        appLanguage = appLanguage
                                    ),
                                    context = context
                                )
                                clipboardManager.setText(AnnotatedString(text))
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

                // 2. Notification Preferences Card
                item(key = "preferences_card") {
                    ReminderPreferencesCard(
                        enabled = dailyPrefs.enabled,
                        formattedTime = dailyPrefs.formattedTime,
                        hasNotificationPermission = uiState.notificationHealth.hasNotificationPermission,
                        syncState = uiState.reminderSyncState,
                        onToggleEnabled = onToggleDailyReminder,
                        onPickTime = { showTimePickerDialog = true },
                        onRequestPermission = onRequestNotificationPermission,
                        onSendTest = onSendTestReminder,
                        onSyncMore = onSyncMoreReminders
                    )
                }

                // 3. Offline Library Filter Header
                item(key = "library_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.daily_offline_library),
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
                                        text = stringResource(filter.labelRes),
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
                                text = stringResource(R.string.daily_empty_filter),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredLibrary, key = { it.id }) { item ->
                        val isCurrentlyViewing = featuredReminder?.id == item.id
                        val rowResolved = remember(item, translationLanguage, showMeanings) {
                            ReligiousTranslationResolver.resolveDailyReflection(
                                reminder = item,
                                translationLanguage = translationLanguage,
                                showMeanings = showMeanings
                            )
                        }
                        ReminderLibraryRowCard(
                            reminder = item,
                            appLanguage = appLanguage,
                            isSelected = isCurrentlyViewing,
                            previewTranslation = rowResolved.visibleTranslations.firstOrNull()?.text,
                            onSelect = {
                                selectedReminderId = item.id
                                scope.launch { listState.animateScrollToItem(0) }
                            },
                            onToggleBookmark = { onToggleBookmark(item.id) },
                            onShare = { openShareSheet(item) }
                        )
                    }
                }
            }
        }

        VelichamShareSheetHost(
            activeContent = activeShareContent,
            onDismiss = {
                shareTargetReminderId = null
                shareTargetFallback = null
            },
            sheetTestTag = "reflection_share_bottom_sheet",
            onLaunchShareIntent = onLaunchShareIntent,
            onSaveImageOverride = onSaveImageOverride,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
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
    appLanguage: AppLanguage,
    showMeanings: Boolean,
    resolvedTranslations: ResolvedReflectionTranslations,
    justCopied: Boolean,
    onResetToToday: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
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
                        val badgeLabel = reminder.category.localizedDisplayName()
                        Text(
                            text = if (isTodayEntry) {
                                "${stringResource(R.string.home_today)} · $badgeLabel"
                            } else {
                                badgeLabel
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = WarmGoldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                                text = stringResource(R.string.daily_todays_pick),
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (justCopied) VelichamIcons.Check else VelichamIcons.Copy,
                            contentDescription = "Copy reminder text",
                            tint = if (justCopied) WarmGoldBright else CreamWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("featured_reminder_share_button")
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Share,
                            contentDescription = stringResource(R.string.share_button_cd, reminder.title),
                            tint = CreamWhite.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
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

            val displayTitle = ShareLocalizationHelper.resolveReminderDisplayTitle(reminder, appLanguage)
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CreamWhite
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Authentic Original Arabic Text — always preserved verbatim with diacritics in RTL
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

            // Visible reviewed translations (in selected-language priority order, never duplicated)
            val context = LocalContext.current
            resolvedTranslations.visibleTranslations.forEachIndexed { idx, translation ->
                Spacer(modifier = Modifier.height(14.dp))
                if (idx == 0) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = CreamWhite.copy(alpha = 0.16f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                val headerLabel = ShareLocalizationHelper.resolveMeaningHeading(
                    context = context,
                    translationLanguage = translation.language,
                    appLanguage = appLanguage
                )
                Text(
                    text = headerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 0.8.sp,
                    color = WarmGoldBright
                )
                Spacer(modifier = Modifier.height(4.dp))
                val itemTag = when (translation.language.code) {
                    "en" -> "featured_reminder_english"
                    "ml" -> "featured_reminder_malayalam"
                    else -> "featured_reminder_${translation.language.code}"
                }
                Text(
                    text = translation.text,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = if (translation.language.requiresSystemScriptTypeface) 24.sp else 23.sp,
                    color = CreamWhite.copy(alpha = 0.92f),
                    modifier = Modifier.testTag(itemTag)
                )
            }

            // Brief localized availability notice when a reviewed translation is not yet available
            val unavailableLang = resolvedTranslations.unavailableSelectedLanguage
            if (unavailableLang != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = CreamWhite.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_translation_unavailable_notice")
                ) {
                    Text(
                        text = stringResource(
                            R.string.translation_unavailable_for_lang,
                            unavailableLang.nativeName
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamWhite.copy(alpha = 0.88f),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else if (!showMeanings && resolvedTranslations.visibleTranslations.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.daily_arabic_only_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = CreamWhite.copy(alpha = 0.68f),
                    modifier = Modifier.testTag("reflection_arabic_only_hint")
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
                                text = stringResource(R.string.daily_read_ayah),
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
    hasNotificationPermission: Boolean,
    syncState: ReminderSyncState,
    onToggleEnabled: (Boolean) -> Unit,
    onPickTime: () -> Unit,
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
                            text = stringResource(R.string.daily_notif_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (enabled) {
                                stringResource(R.string.daily_notif_scheduled, formattedTime)
                            } else {
                                stringResource(R.string.daily_notif_disabled)
                            },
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
                            text = stringResource(R.string.permission_notif_banner_daily),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = onRequestPermission) {
                            Text(stringResource(R.string.permission_allow))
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
                            text = stringResource(R.string.daily_preferred_time),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.daily_preferred_time_desc),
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
                    Text(stringResource(R.string.daily_preview_button), maxLines = 1)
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
                    Text(stringResource(R.string.daily_download_more), maxLines = 1)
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
    appLanguage: AppLanguage,
    isSelected: Boolean,
    previewTranslation: String?,
    onSelect: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit
) {
    val displayTitle = ShareLocalizationHelper.resolveReminderDisplayTitle(reminder, appLanguage)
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
                        text = reminder.category.localizedDisplayName(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .testTag("reminder_library_share_${reminder.id}")
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Share,
                            contentDescription = stringResource(R.string.share_button_cd, displayTitle),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .testTag("reminder_library_bookmark_${reminder.id}")
                    ) {
                        Icon(
                            imageVector = if (reminder.isBookmarked) VelichamIcons.BookmarkFilled else VelichamIcons.Bookmark,
                            contentDescription = if (reminder.isBookmarked) "Remove bookmark" else "Bookmark",
                            tint = if (reminder.isBookmarked) WarmGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = displayTitle,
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

            if (!previewTranslation.isNullOrBlank()) {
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
