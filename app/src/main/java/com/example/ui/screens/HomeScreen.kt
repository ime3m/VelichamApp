package com.example.ui.screens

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.domain.model.DailyPrayerTimes
import com.example.domain.model.DailyReminderPreferences
import com.example.domain.model.LocationSource
import com.example.domain.model.NextPrayerInfo
import com.example.domain.model.PrayerName
import com.example.domain.model.ReminderCategory
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.UserLocation
import com.example.localization.ReligiousTranslationResolver
import com.example.ui.LocationLoadState
import com.example.ui.VelichamUiState
import com.example.ui.components.AnimatedActiveAdhanStatusPill
import com.example.ui.components.CrescentStarEmblem
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: VelichamUiState,
    onOpenLocationPicker: () -> Unit,
    onRequestGps: () -> Unit,
    onDismissError: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onShiftDate: (Long) -> Unit,
    onResetToToday: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit = onOpenSettings,
    onOpenDailyReminders: () -> Unit = {},
    onOpenQazaTracker: () -> Unit = {},
    onOpenIslamicTools: () -> Unit = {},
    onOpenAdhkar: () -> Unit = {},
    onOpenTasbih: () -> Unit = {},
    onOpenDuaLibrary: () -> Unit = {},
    onOpenRamadan: () -> Unit = {},
    onReopenActiveAdhan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val location = uiState.preferences.location
    val scrollState = rememberScrollState()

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
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            ModernLocationHeader(
                location = location,
                isDetectingGps = uiState.locationLoadState is LocationLoadState.DetectingGps,
                onOpenLocationPicker = onOpenLocationPicker,
                onRequestGps = onRequestGps,
                onOpenSettings = onOpenSettings
            )

            AnimatedActiveAdhanStatusPill(
                activePlayback = uiState.activeAdhanPlayback,
                onClick = onReopenActiveAdhan,
                pillTestTag = "home_active_adhan_pill",
                textTestTag = "home_active_adhan_pill_text",
                modifier = Modifier.padding(top = 10.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedVisibility(
                visible = uiState.locationLoadState is LocationLoadState.Error,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val errorMsg = (uiState.locationLoadState as? LocationLoadState.Error)?.message.orEmpty()
                LocationErrorBanner(
                    message = errorMsg,
                    onRetryGps = onRequestGps,
                    onSearchCity = onOpenLocationPicker,
                    onDismiss = onDismissError
                )
            }

            if (uiState.permissionDeniedRecently && location != null) {
                Spacer(modifier = Modifier.height(4.dp))
                PermissionDeclinedBanner(
                    permanentlyDenied = uiState.permissionDeniedPermanently,
                    onOpenAppSettings = onOpenAppSettings,
                    onSearchCity = onOpenLocationPicker
                )
            }

            when {
                !uiState.isReady -> {
                    LoadingStateCard(title = stringResource(R.string.home_loading_preferences))
                }

                location == null && uiState.locationLoadState is LocationLoadState.DetectingGps -> {
                    LoadingStateCard(title = stringResource(R.string.home_detecting_location))
                }

                location == null -> {
                    EmptyLocationCard(
                        permissionDeniedRecently = uiState.permissionDeniedRecently,
                        permissionDeniedPermanently = uiState.permissionDeniedPermanently,
                        onRequestGps = onRequestGps,
                        onOpenLocationPicker = onOpenLocationPicker,
                        onOpenAppSettings = onOpenAppSettings
                    )
                }

                uiState.dailyPrayerTimes != null && uiState.nextPrayer != null -> {
                    HeroCountdownCard(
                        uiState = uiState,
                        nextPrayer = uiState.nextPrayer,
                        onOpenSettings = onOpenSettings
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    DateNavigatorPill(
                        uiState = uiState,
                        onPreviousDay = { onShiftDate(-1L) },
                        onNextDay = { onShiftDate(1L) },
                        onResetToday = onResetToToday
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    CompactPrayerTimesList(
                        dailyTimes = uiState.dailyPrayerTimes,
                        nextPrayer = uiState.nextPrayer,
                        isViewingToday = uiState.selectedDateOffsetDays == 0L,
                        use24Hour = uiState.preferences.use24HourFormat,
                        notificationsEnabled = uiState.preferences.notificationsEnabled,
                        enabledPrayers = uiState.preferences.enabledPrayers,
                        onOpenNotifications = onOpenNotifications
                    )
                }
            }

            if (uiState.todayReminder != null) {
                Spacer(modifier = Modifier.height(14.dp))
                DailyReminderPreviewCard(
                    reminder = uiState.todayReminder,
                    appLanguage = uiState.preferences.appLanguage,
                    translationLanguage = uiState.preferences.translationLanguage,
                    showMeanings = uiState.preferences.showMeanings,
                    onOpenDailyReminders = onOpenDailyReminders
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            IslamicToolsHomeCard(
                onOpenIslamicTools = onOpenIslamicTools,
                onOpenAdhkar = onOpenAdhkar,
                onOpenTasbih = onOpenTasbih,
                onOpenDuaLibrary = onOpenDuaLibrary,
                onOpenRamadan = onOpenRamadan
            )

            Spacer(modifier = Modifier.height(14.dp))
            QazaSummaryHomeCard(
                totalRemaining = uiState.qazaOverview.totalRemaining,
                todayCompleted = uiState.qazaOverview.dailyStats.qazaCompletedCount,
                onOpenQazaTracker = onOpenQazaTracker
            )

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(LocalBottomNavOverlayHeight.current + 14.dp)
            )
        }
    }
}

@Composable
private fun ModernLocationHeader(
    location: UserLocation?,
    isDetectingGps: Boolean,
    onOpenLocationPicker: () -> Unit,
    onRequestGps: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Compact borderless city selector pill
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            modifier = Modifier
                .weight(1f, fill = false)
                .shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(20.dp),
                    ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                    spotColor = DeepEmeraldDark.copy(alpha = 0.08f)
                )
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenLocationPicker)
                .testTag("location_selector_pill")
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = VelichamIcons.MapPin,
                    contentDescription = stringResource(R.string.cd_select_location),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = location?.city ?: stringResource(R.string.location_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = VelichamIcons.ChevronDown,
                            contentDescription = stringResource(R.string.cd_select_location),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = if (location != null) {
                            val badge = if (location.source == LocationSource.GPS) "GPS" else "Manual"
                            "${location.country} · $badge"
                        } else {
                            stringResource(R.string.action_search_city)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Separate minimal GPS and Settings action buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderMinimalAction(
                onClick = onRequestGps,
                enabled = !isDetectingGps,
                modifier = Modifier.testTag("refresh_gps_button")
            ) {
                if (isDetectingGps) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(17.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = VelichamIcons.LocateFixed,
                        contentDescription = stringResource(R.string.cd_refresh_gps),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            HeaderMinimalAction(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("top_settings_button")
            ) {
                Icon(
                    imageVector = VelichamIcons.Sliders,
                    contentDescription = stringResource(R.string.cd_open_settings),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun HeaderMinimalAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .shadow(
                elevation = 4.dp,
                shape = CircleShape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.08f)
            )
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun HeroCountdownCard(
    uiState: VelichamUiState,
    nextPrayer: NextPrayerInfo,
    onOpenSettings: () -> Unit
) {
    val timePattern = if (uiState.preferences.use24HourFormat) "HH:mm" else "h:mm a"
    val timeFormatter = DateTimeFormatter.ofPattern(timePattern, Locale.ENGLISH)
    val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    val zoneAbbrevFormatter = DateTimeFormatter.ofPattern("z", Locale.ENGLISH)

    val formattedPrayerTime = nextPrayer.time.format(timeFormatter)
    val formattedLocalClock = uiState.localDateTimeInLocation.format(timeFormatter)
    val formattedLocalDate = uiState.localDateTimeInLocation.format(dateFormatter)
    val zoneShort = uiState.localDateTimeInLocation.format(zoneAbbrevFormatter)

    val cardShape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = cardShape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.22f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.30f)
            )
            .clip(cardShape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        DeepEmeraldDark,
                        DeepEmerald,
                        Color(0xFF072C21)
                    )
                )
            )
            .testTag("hero_countdown_card")
    ) {
        // Subtle atmospheric warm gold glow on upper right
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        WarmGold.copy(alpha = 0.16f),
                        WarmGold.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.16f),
                    radius = size.width * 0.55f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.16f),
                radius = size.width * 0.55f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.home_next_prayer).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp,
                    color = WarmGoldBright
                )

                Surface(
                    color = CreamWhite.copy(alpha = 0.09f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenSettings)
                ) {
                    Text(
                        text = "${uiState.preferences.calculationMethod.shortName} · ${uiState.preferences.asrSchool.shortName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamWhite.copy(alpha = 0.82f),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = localizedPrayerName(nextPrayer.prayer),
                        style = MaterialTheme.typography.displayMedium,
                        color = CreamWhite,
                        modifier = Modifier.testTag("next_prayer_name")
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formattedPrayerTime,
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = WarmGoldBright
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "IN",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.2.sp,
                        color = CreamWhite.copy(alpha = 0.56f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatDuration(nextPrayer.remaining),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 29.sp,
                            letterSpacing = (-0.5).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = CreamWhite,
                        modifier = Modifier.testTag("next_prayer_countdown")
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            HorizontalDivider(
                thickness = 0.5.dp,
                color = CreamWhite.copy(alpha = 0.14f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$formattedLocalDate  ·  ${uiState.hijriDate.formatted}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CreamWhite.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$formattedLocalClock $zoneShort",
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = WarmGoldBright.copy(alpha = 0.92f)
                )
            }
        }
    }
}

@Composable
private fun DateNavigatorPill(
    uiState: VelichamUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onResetToday: () -> Unit
) {
    val dateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    val isToday = uiState.selectedDateOffsetDays == 0L
    val shape = RoundedCornerShape(20.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.07f)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPreviousDay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("previous_day_button")
            ) {
                Icon(
                    imageVector = VelichamIcons.ChevronLeft,
                    contentDescription = stringResource(R.string.cd_previous_day),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isToday, onClick = onResetToday)
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = if (isToday) {
                        "${stringResource(R.string.home_today)} · ${uiState.displayedDate.format(dateFormatter)}"
                    } else {
                        uiState.displayedDate.format(dateFormatter)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isToday) {
                        uiState.hijriDate.formatted
                    } else {
                        "${uiState.hijriDate.formatted} · ${stringResource(R.string.home_today)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }

            IconButton(
                onClick = onNextDay,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("next_day_button")
            ) {
                Icon(
                    imageVector = VelichamIcons.ChevronRight,
                    contentDescription = stringResource(R.string.cd_next_day),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactPrayerTimesList(
    dailyTimes: DailyPrayerTimes,
    nextPrayer: NextPrayerInfo,
    isViewingToday: Boolean,
    use24Hour: Boolean,
    notificationsEnabled: Boolean,
    enabledPrayers: Set<PrayerName>,
    onOpenNotifications: () -> Unit
) {
    val formatter = DateTimeFormatter.ofPattern(
        if (use24Hour) "HH:mm" else "h:mm a",
        Locale.ENGLISH
    )
    val prayers = dailyTimes.orderedPrayers()
    val containerShape = RoundedCornerShape(24.dp)

    Surface(
        shape = containerShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = containerShape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.09f)
            )
            .testTag("prayer_times_list")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            prayers.forEachIndexed { index, (prayer, time) ->
                val isHighlighted = isViewingToday && !nextPrayer.isTomorrow && nextPrayer.prayer == prayer
                val isNotifActive = notificationsEnabled && enabledPrayers.contains(prayer)
                val nextIndexHighlighted = index + 1 < prayers.size &&
                    isViewingToday && !nextPrayer.isTomorrow &&
                    nextPrayer.prayer == prayers[index + 1].first

                PrayerRowItem(
                    prayer = prayer,
                    formattedTime = time.format(formatter),
                    isNext = isHighlighted,
                    notificationActive = isNotifActive,
                    onClickBell = onOpenNotifications
                )

                if (prayer == PrayerName.FAJR) {
                    if (!isHighlighted) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                    SunriseInlineRow(sunriseTime = dailyTimes.sunrise.format(formatter))
                    if (!nextIndexHighlighted) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                } else if (index < prayers.lastIndex && !isHighlighted && !nextIndexHighlighted) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PrayerRowItem(
    prayer: PrayerName,
    formattedTime: String,
    isNext: Boolean,
    notificationActive: Boolean,
    onClickBell: () -> Unit
) {
    val rowModifier = if (isNext) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = DeepEmeraldDark.copy(alpha = 0.16f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.22f)
            )
            .clip(RoundedCornerShape(18.dp))
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(DeepEmerald, EmeraldContainer)
                )
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    }

    val contentColor = if (isNext) CreamWhite else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isNext) {
        CreamWhite.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = rowModifier.testTag("prayer_card_${prayer.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isNext) {
                            WarmGold.copy(alpha = 0.20f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconForPrayer(prayer),
                    contentDescription = null,
                    tint = if (isNext) WarmGoldBright else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = localizedPrayerName(prayer),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )
                    if (isNext) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = WarmGold.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Next",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = WarmGoldBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = prayer.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = subTextColor
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onClickBell,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (notificationActive) {
                        VelichamIcons.Bell
                    } else {
                        VelichamIcons.BellOff
                    },
                    contentDescription = if (notificationActive) {
                        "${prayer.displayName} alert enabled, tap to configure"
                    } else {
                        "${prayer.displayName} alert muted, tap to configure"
                    },
                    tint = if (notificationActive) {
                        if (isNext) WarmGoldBright else MaterialTheme.colorScheme.secondary
                    } else {
                        if (isNext) CreamWhite.copy(alpha = 0.36f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                    },
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = formattedTime,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 16.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = contentColor,
                modifier = Modifier.testTag("prayer_time_${prayer.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun SunriseInlineRow(sunriseTime: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = VelichamIcons.Sunrise,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.prayer_sunrise),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = sunriseTime,
            style = TextStyle(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyLocationCard(
    permissionDeniedRecently: Boolean,
    permissionDeniedPermanently: Boolean,
    onRequestGps: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onOpenAppSettings: () -> Unit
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
            )
            .testTag("empty_location_card"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CrescentStarEmblem(size = 80.dp)

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.location_empty_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.location_empty_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (permissionDeniedRecently) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = VelichamIcons.MapPinOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.permission_denied_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onRequestGps,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_detect_gps_button"),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(
                    imageVector = VelichamIcons.LocateFixed,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_detect_gps))
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onOpenLocationPicker,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_search_city_button"),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(
                    imageVector = VelichamIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_search_city))
            }

            if (permissionDeniedPermanently) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onOpenAppSettings) {
                    Text(stringResource(R.string.action_open_app_settings))
                }
            }
        }
    }
}

@Composable
private fun LoadingStateCard(title: String) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
            )
            .testTag("loading_state_card"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LocationErrorBanner(
    message: String,
    onRetryGps: () -> Unit,
    onSearchCity: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .testTag("location_error_banner")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRetryGps,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSearchCity,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.settings_search_city), style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.action_close), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PermissionDeclinedBanner(
    permanentlyDenied: Boolean,
    onOpenAppSettings: () -> Unit,
    onSearchCity: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.permission_denied_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = if (permanentlyDenied) onOpenAppSettings else onSearchCity,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    if (permanentlyDenied) {
                        stringResource(R.string.action_open_app_settings)
                    } else {
                        stringResource(R.string.settings_search_city)
                    }
                )
            }
        }
    }
}

@Composable
private fun DailyReminderPreviewCard(
    reminder: DailyIslamicReminder,
    appLanguage: AppLanguage,
    translationLanguage: TranslationLanguage,
    showMeanings: Boolean,
    onOpenDailyReminders: () -> Unit
) {
    val resolved = ReligiousTranslationResolver.resolveDailyReflection(
        reminder = reminder,
        translationLanguage = translationLanguage,
        showMeanings = showMeanings
    )
    val categoryLabel = when (reminder.category) {
        ReminderCategory.QURAN_VERSE -> stringResource(R.string.category_quran_verse)
        ReminderCategory.HADITH -> stringResource(R.string.category_hadith)
        ReminderCategory.DAILY_DUA -> stringResource(R.string.category_daily_dua)
    }
    val shape = RoundedCornerShape(24.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.09f)
            )
            .clip(shape)
            .clickable(onClick = onOpenDailyReminders)
            .testTag("home_daily_reminder_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Sparkles,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "${stringResource(R.string.home_daily_reflection)} · $categoryLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = com.example.sharing.ShareLocalizationHelper.resolveReminderDisplayTitle(
                                reminder = reminder,
                                appLanguage = appLanguage
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = VelichamIcons.ChevronRight,
                    contentDescription = stringResource(R.string.home_daily_reflection),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = reminder.arabicText,
                    style = TextStyle(
                        fontFamily = AmiriQuranFontFamily,
                        fontSize = 20.sp,
                        lineHeight = 35.sp,
                        textDirection = TextDirection.Rtl
                    ),
                    textAlign = TextAlign.Right,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val previewTranslation = resolved.visibleTranslations.firstOrNull()
            if (previewTranslation != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = previewTranslation.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (resolved.unavailableSelectedLanguage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        R.string.translation_unavailable_for_lang,
                        resolved.unavailableSelectedLanguage.nativeName
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = reminder.sourceReference,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun QazaSummaryHomeCard(
    totalRemaining: Int,
    todayCompleted: Int,
    onOpenQazaTracker: () -> Unit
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
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.09f)
            )
            .clip(shape)
            .clickable(onClick = onOpenQazaTracker)
            .testTag("home_qaza_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VelichamIcons.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.home_qaza_tracker),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (totalRemaining == 0 && todayCompleted == 0) {
                            "Private on-device log · Tap to record or update"
                        } else {
                            "$totalRemaining remaining · $todayCompleted completed today"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = VelichamIcons.ChevronRight,
                contentDescription = "Open Qaza tracker",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun IslamicToolsHomeCard(
    onOpenIslamicTools: () -> Unit,
    onOpenAdhkar: () -> Unit,
    onOpenTasbih: () -> Unit,
    onOpenDuaLibrary: () -> Unit,
    onOpenRamadan: () -> Unit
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
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.09f)
            )
            .testTag("home_islamic_tools_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenIslamicTools)
                    .testTag("home_open_islamic_tools_hub"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = VelichamIcons.LayoutGrid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.home_islamic_tools),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = listOf(
                                stringResource(R.string.tool_adhkar),
                                stringResource(R.string.tool_tasbih),
                                stringResource(R.string.tool_duas),
                                stringResource(R.string.tool_ramadan)
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = VelichamIcons.ChevronRight,
                    contentDescription = stringResource(R.string.home_islamic_tools),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeToolShortcutPill(
                    icon = VelichamIcons.Sunrise,
                    label = stringResource(R.string.tool_adhkar),
                    onClick = onOpenAdhkar,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_shortcut_adhkar")
                )
                HomeToolShortcutPill(
                    icon = VelichamIcons.Sparkles,
                    label = stringResource(R.string.tool_tasbih),
                    onClick = onOpenTasbih,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_shortcut_tasbih")
                )
                HomeToolShortcutPill(
                    icon = VelichamIcons.BookOpen,
                    label = stringResource(R.string.tool_duas),
                    onClick = onOpenDuaLibrary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_shortcut_duas")
                )
                HomeToolShortcutPill(
                    icon = VelichamIcons.MoonStar,
                    label = stringResource(R.string.tool_ramadan),
                    onClick = onOpenRamadan,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_shortcut_ramadan")
                )
            }
        }
    }
}

@Composable
private fun HomeToolShortcutPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun localizedPrayerName(prayer: PrayerName): String = when (prayer) {
    PrayerName.FAJR -> stringResource(R.string.prayer_fajr)
    PrayerName.DHUHR -> stringResource(R.string.prayer_dhuhr)
    PrayerName.ASR -> stringResource(R.string.prayer_asr)
    PrayerName.MAGHRIB -> stringResource(R.string.prayer_maghrib)
    PrayerName.ISHA -> stringResource(R.string.prayer_isha)
}

private fun iconForPrayer(prayer: PrayerName): ImageVector = when (prayer) {
    PrayerName.FAJR -> VelichamIcons.Sunrise
    PrayerName.DHUHR -> VelichamIcons.Sun
    PrayerName.ASR -> VelichamIcons.SunAfternoon
    PrayerName.MAGHRIB -> VelichamIcons.Sunset
    PrayerName.ISHA -> VelichamIcons.Moon
}

private fun formatDuration(duration: Duration): String {
    val totalSeconds = duration.seconds.coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.ENGLISH, "%02d:%02d:%02d", hours, minutes, seconds)
}
