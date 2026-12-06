package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.worship.DuaCatalog
import com.example.data.worship.FastingStatus
import com.example.domain.ramadan.RamadanDashboardSummary
import com.example.domain.ramadan.RamadanDaySchedule
import com.example.domain.ramadan.RamadanEngine
import com.example.notifications.AdhanSoundHelper
import com.example.ui.VelichamUiState
import com.example.ui.WorshipToolsUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RamadanDashboardScreen(
    uiState: VelichamUiState,
    worshipState: WorshipToolsUiState,
    onBack: () -> Unit,
    onOpenLocationPicker: () -> Unit,
    onSetHijriOffset: (Int) -> Unit,
    onSetSuhoorReminder: (Boolean, Int?) -> Unit,
    onSetIftarReminder: (Boolean) -> Unit,
    onSetLaylatAlQadrReminder: (Boolean) -> Unit,
    onSetFastingStatus: (Int, Int, FastingStatus) -> Unit,
    onUpdateQuranGoal: (Int, Int?, Int?, Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val prefs = uiState.preferences
    val timeFormatter = remember(prefs.use24HourFormat) {
        DateTimeFormatter.ofPattern(if (prefs.use24HourFormat) "HH:mm" else "h:mm a", Locale.ENGLISH)
    }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH) }

    val summary = remember(
        uiState.nowInstant.epochSecond / 60L,
        prefs.location,
        prefs.calculationMethod,
        prefs.asrSchool,
        prefs.manualMinuteOffsets,
        prefs.hijriOffsetDays
    ) {
        RamadanEngine.buildDashboard(
            now = uiState.nowInstant,
            location = prefs.location,
            method = prefs.calculationMethod,
            asrSchool = prefs.asrSchool,
            minuteAdjustments = prefs.manualMinuteOffsets,
            hijriOffsetDays = prefs.hijriOffsetDays
        )
    }

    val tracking = worshipState.ramadanTracking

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
                .testTag("ramadan_dashboard_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ToolsTopBar(
                    title = "Ramadan ${summary.activeHijriYear} AH",
                    subtitle = "Suhoor, Iftar, fasting & Quran progress",
                    onBack = onBack,
                    backTag = "ramadan_back_button"
                )
            }

            item {
                RamadanHeroCard(
                    summary = summary,
                    timeFormatter = timeFormatter,
                    hasLocation = prefs.location != null,
                    onOpenLocationPicker = onOpenLocationPicker
                )
            }

            item {
                // Moon-Sighting Variance Notice & Manual Hijri Offset
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = VelichamIcons.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Moon-Sighting Adjustment (${if (prefs.hijriOffsetDays >= 0) "+${prefs.hijriOffsetDays}" else "${prefs.hijriOffsetDays}"}d)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = summary.moonSightingDisclaimer,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (-2..2).forEach { offset ->
                                val selected = prefs.hijriOffsetDays == offset
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetHijriOffset(offset) }
                                        .testTag("ramadan_hijri_offset_$offset")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (offset > 0) "+$offset" else "$offset",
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
                    }
                }
            }

            item {
                // Ramadan Reminders Card
                RamadanRemindersCard(
                    suhoorEnabled = prefs.ramadanReminder.suhoorEnabled,
                    suhoorMinutesBefore = prefs.ramadanReminder.suhoorMinutesBefore,
                    iftarEnabled = prefs.ramadanReminder.iftarEnabled,
                    laylatEnabled = prefs.ramadanReminder.laylatAlQadrEnabled,
                    onSetSuhoorReminder = onSetSuhoorReminder,
                    onSetIftarReminder = onSetIftarReminder,
                    onSetLaylatReminder = onSetLaylatAlQadrReminder
                )
            }

            item {
                // Daily Fasting Tracker Card
                FastingTrackerCard(
                    hijriYear = summary.activeHijriYear,
                    totalDays = summary.totalDaysInRamadan,
                    fastingByDay = tracking.fastingByDay,
                    fastedCount = tracking.fastedCount,
                    excusedCount = tracking.excusedCount,
                    missedCount = tracking.missedCount,
                    onCycleDay = { day ->
                        val current = tracking.fastingByDay[day] ?: FastingStatus.UNMARKED
                        val next = when (current) {
                            FastingStatus.UNMARKED -> FastingStatus.FASTED
                            FastingStatus.FASTED -> FastingStatus.EXCUSED
                            FastingStatus.EXCUSED -> FastingStatus.MISSED
                            FastingStatus.MISSED -> FastingStatus.UNMARKED
                        }
                        onSetFastingStatus(summary.activeHijriYear, day, next)
                    }
                )
            }

            item {
                // Quran Reading Goal Card
                RamadanQuranGoalCard(
                    hijriYear = summary.activeHijriYear,
                    targetJuz = tracking.targetJuz,
                    completedPages = tracking.completedPages,
                    onUpdateGoal = onUpdateQuranGoal
                )
            }

            item {
                Text(
                    text = "Authentic Ramadan Duas",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(DuaCatalog.ramadanDuas, key = { it.id }) { dua ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = dua.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = dua.arabic,
                                style = TextStyle(
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 23.sp,
                                    lineHeight = 40.sp,
                                    textDirection = TextDirection.Rtl,
                                    textAlign = TextAlign.Right
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = dua.transliteration,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = dua.translation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Source: ${dua.reference}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = "${summary.totalDaysInRamadan}-Day Suhoor & Iftar Timetable",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(summary.scheduleDays, key = { it.ramadanDay }) { day ->
                RamadanScheduleRow(
                    day = day,
                    dateFormatter = dateFormatter,
                    timeFormatter = timeFormatter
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
}

@Composable
private fun RamadanHeroCard(
    summary: RamadanDashboardSummary,
    timeFormatter: DateTimeFormatter,
    hasLocation: Boolean,
    onOpenLocationPicker: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 12.dp, shape = shape, ambientColor = DeepEmeraldDark.copy(alpha = 0.25f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(DeepEmeraldDark, DeepEmerald)))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WarmGold.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.15f),
                    radius = size.width * 0.55f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.15f),
                radius = size.width * 0.55f
            )
        }

        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (summary.isCurrentlyRamadan) {
                        "RAMADAN DAY ${summary.currentRamadanDay} OF ${summary.totalDaysInRamadan}"
                    } else {
                        "RAMADAN ${summary.activeHijriYear} AH IN ${summary.daysUntilRamadanStart} DAYS"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.3.sp,
                    color = WarmGoldBright
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CreamWhite.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "Eid in ${summary.daysUntilEidAlFitr}d",
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamWhite,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!hasLocation) {
                Text(
                    text = "Select your city to compute exact Suhoor (Fajr) & Iftar (Maghrib) times.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamWhite.copy(alpha = 0.88f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenLocationPicker, shape = RoundedCornerShape(14.dp)) {
                    Text("Select City")
                }
            } else {
                Text(
                    text = summary.nextMilestoneLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = CreamWhite.copy(alpha = 0.82f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary.nextMilestoneRemaining?.let {
                        AdhanSoundHelper.formatCompactCountdown(it)
                    } ?: "--",
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = CreamWhite,
                    modifier = Modifier.testTag("ramadan_next_countdown")
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = CreamWhite.copy(alpha = 0.16f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Suhoor Ends (Fajr)", style = MaterialTheme.typography.labelSmall, color = CreamWhite.copy(alpha = 0.7f))
                        Text(
                            text = summary.todaySuhoorEnds?.format(timeFormatter) ?: "--:--",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmGoldBright
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Iftar (Maghrib)", style = MaterialTheme.typography.labelSmall, color = CreamWhite.copy(alpha = 0.7f))
                        Text(
                            text = summary.todayIftar?.format(timeFormatter) ?: "--:--",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmGoldBright
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RamadanRemindersCard(
    suhoorEnabled: Boolean,
    suhoorMinutesBefore: Int,
    iftarEnabled: Boolean,
    laylatEnabled: Boolean,
    onSetSuhoorReminder: (Boolean, Int?) -> Unit,
    onSetIftarReminder: (Boolean) -> Unit,
    onSetLaylatReminder: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Ramadan Alerts", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Suhoor Reminder", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "$suhoorMinutesBefore min before Fajr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = suhoorEnabled,
                    onCheckedChange = { onSetSuhoorReminder(it, null) },
                    modifier = Modifier.testTag("ramadan_suhoor_switch")
                )
            }

            if (suhoorEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        val selected = suhoorMinutesBefore == mins
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetSuhoorReminder(true, mins) }
                                .testTag("ramadan_suhoor_${mins}m")
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${mins}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Iftar Reminder", style = MaterialTheme.typography.titleSmall)
                    Text("Alert at Maghrib time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = iftarEnabled,
                    onCheckedChange = onSetIftarReminder,
                    modifier = Modifier.testTag("ramadan_iftar_switch")
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Last 10 Nights (Odd Nights)", style = MaterialTheme.typography.titleSmall)
                    Text("Gentle reminder on nights 21, 23, 25, 27 & 29", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = laylatEnabled,
                    onCheckedChange = onSetLaylatReminder,
                    modifier = Modifier.testTag("ramadan_laylat_switch")
                )
            }
        }
    }
}

@Composable
private fun FastingTrackerCard(
    hijriYear: Int,
    totalDays: Int,
    fastingByDay: Map<Int, FastingStatus>,
    fastedCount: Int,
    excusedCount: Int,
    missedCount: Int,
    onCycleDay: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Daily Fasting Tracker ($hijriYear AH)", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Fasted: $fastedCount · Excused: $excusedCount · Missed: $missedCount  (Tap a day to cycle)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val rows = (1..totalDays).chunked(6)
            rows.forEach { rowDays ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowDays.forEach { day ->
                        val status = fastingByDay[day] ?: FastingStatus.UNMARKED
                        val bgColor = when (status) {
                            FastingStatus.FASTED -> MaterialTheme.colorScheme.primary
                            FastingStatus.EXCUSED -> MaterialTheme.colorScheme.secondaryContainer
                            FastingStatus.MISSED -> MaterialTheme.colorScheme.errorContainer
                            FastingStatus.UNMARKED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                        val fgColor = when (status) {
                            FastingStatus.FASTED -> MaterialTheme.colorScheme.onPrimary
                            FastingStatus.EXCUSED -> MaterialTheme.colorScheme.onSecondaryContainer
                            FastingStatus.MISSED -> MaterialTheme.colorScheme.onErrorContainer
                            FastingStatus.UNMARKED -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = bgColor,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onCycleDay(day) }
                                .testTag("ramadan_fast_day_$day")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$day",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fgColor
                                )
                                Text(
                                    text = when (status) {
                                        FastingStatus.FASTED -> "✓"
                                        FastingStatus.EXCUSED -> "E"
                                        FastingStatus.MISSED -> "M"
                                        FastingStatus.UNMARKED -> "·"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fgColor.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                    repeat(6 - rowDays.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RamadanQuranGoalCard(
    hijriYear: Int,
    targetJuz: Int,
    completedPages: Int,
    onUpdateGoal: (Int, Int?, Int?, Int?) -> Unit
) {
    val targetPages = (targetJuz * 20).coerceIn(20, 604)
    val progress = (completedPages.toFloat() / targetPages.toFloat()).coerceIn(0f, 1f)
    val approxJuz = (completedPages / 20).coerceIn(0, 30)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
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
                Column {
                    Text("Ramadan Quran Goal", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "$completedPages / $targetPages pages (≈ $approxJuz of $targetJuz Juz)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { onUpdateGoal(hijriYear, (targetJuz - 1).coerceAtLeast(1), null, null) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("-Juz") }
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = { onUpdateGoal(hijriYear, (targetJuz + 1).coerceAtMost(30), null, null) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("+Juz") }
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
                OutlinedButton(
                    onClick = { onUpdateGoal(hijriYear, null, (completedPages - 1).coerceAtLeast(0), null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("-1p") }
                Button(
                    onClick = { onUpdateGoal(hijriYear, null, (completedPages + 1).coerceAtMost(604), null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ramadan_quran_add_1p")
                ) { Text("+1p") }
                Button(
                    onClick = { onUpdateGoal(hijriYear, null, (completedPages + 5).coerceAtMost(604), null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ramadan_quran_add_5p")
                ) { Text("+5p") }
                Button(
                    onClick = { onUpdateGoal(hijriYear, null, (completedPages + 20).coerceAtMost(604), null) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("+1 Juz") }
            }
        }
    }
}

@Composable
private fun RamadanScheduleRow(
    day: RamadanDaySchedule,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (day.isToday) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.2f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Day ${day.ramadanDay}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (day.isOddLastTenNight) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Odd Night",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = day.gregorianDate.format(dateFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                Text("Suhoor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = day.suhoorEndsAt?.format(timeFormatter) ?: "--:--",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                Text("Iftar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = day.iftarAt?.format(timeFormatter) ?: "--:--",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
