package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.hijri.HijriCalendarEngine
import com.example.domain.hijri.HijriDayCell
import com.example.domain.hijri.UpcomingHijriEvent
import com.example.ui.VelichamUiState
import com.example.ui.components.AnimatedActiveAdhanStatusPill
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.computeHijriDate
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WEEKDAY_LABELS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

@Composable
fun HijriCalendarScreen(
    uiState: VelichamUiState,
    onSetHijriOffset: (Int) -> Unit = {},
    onReopenActiveAdhan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val localToday = uiState.localDateTimeInLocation.toLocalDate()
    val offsetDays = uiState.preferences.hijriOffsetDays
    val todayHijri = computeHijriDate(localToday, offsetDays)
    val locationLabel = uiState.preferences.location?.formattedLabel
        ?: uiState.localDateTimeInLocation.zone.id

    var displayedHijriYear by rememberSaveable { mutableIntStateOf(todayHijri.year) }
    var displayedHijriMonth by rememberSaveable { mutableIntStateOf(todayHijri.monthNumber) }
    var selectedDateEpoch by rememberSaveable { mutableStateOf(localToday.toEpochDay()) }

    LaunchedEffect(offsetDays, localToday) {
        val currentMonthGrid = HijriCalendarEngine.buildMonthGrid(
            hijriYear = displayedHijriYear,
            hijriMonth = displayedHijriMonth,
            localToday = localToday,
            offsetDays = offsetDays
        )
        val selectedDate = LocalDate.ofEpochDay(selectedDateEpoch)
        if (currentMonthGrid.days.none { it.gregorianDate == selectedDate }) {
            selectedDateEpoch = currentMonthGrid.days
                .firstOrNull { it.isToday }?.gregorianDate?.toEpochDay()
                ?: currentMonthGrid.days.first().gregorianDate.toEpochDay()
        }
    }

    val monthGrid = remember(displayedHijriYear, displayedHijriMonth, localToday, offsetDays) {
        HijriCalendarEngine.buildMonthGrid(
            hijriYear = displayedHijriYear,
            hijriMonth = displayedHijriMonth,
            localToday = localToday,
            offsetDays = offsetDays
        )
    }

    val selectedCell = remember(monthGrid, selectedDateEpoch) {
        val target = LocalDate.ofEpochDay(selectedDateEpoch)
        monthGrid.days.firstOrNull { it.gregorianDate == target }
            ?: monthGrid.days.firstOrNull { it.isToday }
            ?: monthGrid.days.first()
    }

    val upcomingEvents = remember(localToday, offsetDays) {
        HijriCalendarEngine.upcomingMajorEvents(
            fromGregorianDate = localToday,
            offsetDays = offsetDays,
            limit = 7
        )
    }

    val isViewingCurrentMonth = displayedHijriYear == todayHijri.year &&
        displayedHijriMonth == todayHijri.monthNumber

    val fullDateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH) }
    val shortGregFormatter = remember { DateTimeFormatter.ofPattern("d/M", Locale.ENGLISH) }
    val mediumGregFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH) }

    val heroShape = RoundedCornerShape(24.dp)
    val cardShape = RoundedCornerShape(24.dp)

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
                .testTag("hijri_calendar_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Calendar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Hijri Calendar",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = locationLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isViewingCurrentMonth) {
                    TextButton(
                        onClick = {
                            displayedHijriYear = todayHijri.year
                            displayedHijriMonth = todayHijri.monthNumber
                            selectedDateEpoch = localToday.toEpochDay()
                        },
                        modifier = Modifier.testTag("hijri_jump_today_button")
                    ) {
                        Text("Today")
                    }
                }
            }

            AnimatedActiveAdhanStatusPill(
                activePlayback = uiState.activeAdhanPlayback,
                onClick = onReopenActiveAdhan,
                pillTestTag = "calendar_active_adhan_pill",
                textTestTag = "calendar_active_adhan_pill_text"
            )

            // Hero Card: Today's Hijri Date & Gregorian Date
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 10.dp,
                        shape = heroShape,
                        ambientColor = DeepEmeraldDark.copy(alpha = 0.20f),
                        spotColor = DeepEmeraldDark.copy(alpha = 0.28f)
                    )
                    .clip(heroShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(DeepEmeraldDark, DeepEmerald, Color(0xFF072C21))
                        )
                    )
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TODAY'S ISLAMIC DATE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp,
                            color = WarmGoldBright
                        )
                        if (todayHijri.arabicMonthName.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = todayHijri.arabicMonthName,
                                    fontFamily = AmiriQuranFontFamily,
                                    fontSize = 18.sp,
                                    color = WarmGoldBright
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = todayHijri.formatted,
                        style = MaterialTheme.typography.displayMedium,
                        color = CreamWhite,
                        modifier = Modifier.testTag("hijri_today_formatted")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = localToday.format(fullDateFormatter),
                        style = MaterialTheme.typography.bodyLarge,
                        color = CreamWhite.copy(alpha = 0.80f)
                    )

                    val todayEvents = HijriCalendarEngine.eventsForHijriDate(
                        todayHijri.monthNumber,
                        todayHijri.day
                    )
                    if (todayEvents.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WarmGold.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = todayEvents.joinToString(" · ") { it.title },
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmGoldBright,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Monthly Hijri Calendar Grid
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 5.dp,
                        shape = cardShape,
                        ambientColor = DeepEmeraldDark.copy(alpha = 0.06f),
                        spotColor = DeepEmeraldDark.copy(alpha = 0.09f)
                    ),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    // Month navigation header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                val (prevYear, prevMonth) = HijriCalendarEngine.stepHijriMonth(
                                    displayedHijriYear,
                                    displayedHijriMonth,
                                    deltaMonths = -1
                                )
                                displayedHijriYear = prevYear
                                displayedHijriMonth = prevMonth
                                selectedDateEpoch = HijriCalendarEngine.resolveGregorianDate(
                                    prevYear,
                                    prevMonth,
                                    1,
                                    offsetDays
                                ).toEpochDay()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("hijri_prev_month_button")
                        ) {
                            Icon(
                                imageVector = VelichamIcons.ChevronLeft,
                                contentDescription = "Previous Hijri month",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "${monthGrid.monthName} ${monthGrid.hijriYear} AH",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("hijri_month_title")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${monthGrid.gregorianSpanLabel} · ${monthGrid.arabicMonthName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        IconButton(
                            onClick = {
                                val (nextYear, nextMonth) = HijriCalendarEngine.stepHijriMonth(
                                    displayedHijriYear,
                                    displayedHijriMonth,
                                    deltaMonths = 1
                                )
                                displayedHijriYear = nextYear
                                displayedHijriMonth = nextMonth
                                selectedDateEpoch = HijriCalendarEngine.resolveGregorianDate(
                                    nextYear,
                                    nextMonth,
                                    1,
                                    offsetDays
                                ).toEpochDay()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("hijri_next_month_button")
                        ) {
                            Icon(
                                imageVector = VelichamIcons.ChevronRight,
                                contentDescription = "Next Hijri month",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Weekday header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WEEKDAY_LABELS.forEach { dayName ->
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dayName == "Fri") {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Calendar cells rendered in clean fixed rows of 7
                    val totalSlots = monthGrid.leadingEmptyCells + monthGrid.days.size
                    val rowsCount = (totalSlots + 6) / 7
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (row in 0 until rowsCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (col in 0 until 7) {
                                    val slotIndex = row * 7 + col
                                    val dayIndex = slotIndex - monthGrid.leadingEmptyCells
                                    if (dayIndex in monthGrid.days.indices) {
                                        val cell = monthGrid.days[dayIndex]
                                        val isSelected = cell.gregorianDate == selectedCell.gregorianDate
                                        HijriCalendarDayCellItem(
                                            cell = cell,
                                            isSelected = isSelected,
                                            gregorianLabel = cell.gregorianDate.format(shortGregFormatter),
                                            onClick = {
                                                selectedDateEpoch = cell.gregorianDate.toEpochDay()
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day Details Card
            SelectedHijriDayCard(
                cell = selectedCell,
                formatter = mediumGregFormatter
            )

            // Hijri Date Correction (-2 to +2 days) & Moon Sighting Notice
            HijriAdjustmentCard(
                offsetDays = offsetDays,
                onSelectOffset = onSetHijriOffset
            )

            // Events in Viewed Month (if any)
            if (monthGrid.eventsInMonth.isNotEmpty()) {
                MonthEventsCard(
                    monthName = monthGrid.monthName,
                    events = monthGrid.eventsInMonth,
                    formatter = mediumGregFormatter
                )
            }

            // Upcoming Major Islamic Dates
            UpcomingIslamicDatesCard(
                events = upcomingEvents,
                formatter = mediumGregFormatter
            )

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(LocalBottomNavOverlayHeight.current + 16.dp)
            )
        }
    }
}

@Composable
private fun HijriCalendarDayCellItem(
    cell: HijriDayCell,
    isSelected: Boolean,
    gregorianLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cellShape = RoundedCornerShape(12.dp)
    val bgBrush = when {
        cell.isToday -> Brush.verticalGradient(listOf(DeepEmerald, EmeraldContainer))
        isSelected -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            )
        )
        else -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val borderModifier = when {
        cell.isToday && isSelected -> Modifier.border(2.dp, WarmGoldBright, cellShape)
        isSelected && !cell.isToday -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, cellShape)
        else -> Modifier
    }

    Column(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(cellShape)
            .background(bgBrush)
            .then(borderModifier)
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 2.dp)
            .testTag("hijri_day_${cell.hijriMonth}_${cell.hijriDay}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = cell.hijriDay.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.SemiBold,
            color = when {
                cell.isToday -> CreamWhite
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
        Text(
            text = gregorianLabel,
            fontSize = 10.sp,
            color = when {
                cell.isToday -> CreamWhite.copy(alpha = 0.78f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Spacer(modifier = Modifier.height(2.dp))
        if (cell.hasEvents) {
            Box(
                modifier = Modifier
                    .size(if (cell.hasMajorEvent) 6.dp else 4.dp)
                    .clip(CircleShape)
                    .background(
                        if (cell.isToday) WarmGoldBright
                        else if (cell.hasMajorEvent) WarmGold
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    )
            )
        } else {
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SelectedHijriDayCard(
    cell: HijriDayCell,
    formatter: DateTimeFormatter
) {
    val shape = RoundedCornerShape(22.dp)
    val monthName = HijriCalendarEngine.englishMonthName(cell.hijriMonth)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (cell.isToday) "SELECTED · TODAY" else "SELECTED DATE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${cell.hijriDay} $monthName ${cell.hijriYear} AH",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = cell.gregorianDate.format(formatter),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (cell.events.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                cell.events.forEach { event ->
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (event.isMajor) WarmGold else MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = event.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HijriAdjustmentCard(
    offsetDays: Int,
    onSelectOffset: (Int) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hijri Date Correction",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        offsetDays > 0 -> "+$offsetDays day${if (offsetDays > 1) "s" else ""}"
                        offsetDays < 0 -> "$offsetDays day${if (offsetDays < -1) "s" else ""}"
                        else -> "Standard (0)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (-2..2).forEach { offset ->
                    val selected = offsetDays == offset
                    val chipShape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(chipShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            )
                            .clickable { onSelectOffset(offset) }
                            .testTag("hijri_offset_$offset"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (offset > 0) "+$offset" else offset.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) CreamWhite else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = VelichamIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Islamic dates are calculated using the Umm al-Qura calendar and may vary by ±1–2 days according to local crescent moon sighting and official regional announcements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MonthEventsCard(
    monthName: String,
    events: List<Pair<HijriDayCell, com.example.domain.hijri.HijriEvent>>,
    formatter: DateTimeFormatter
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Observances in $monthName",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            events.forEachIndexed { idx, (cell, event) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${cell.hijriDay} $monthName · ${cell.gregorianDate.format(formatter)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (event.isMajor) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = WarmGold.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "Major",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (idx < events.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingIslamicDatesCard(
    events: List<UpcomingHijriEvent>,
    formatter: DateTimeFormatter
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Upcoming Major Islamic Dates",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            events.forEachIndexed { idx, item ->
                val monthName = HijriCalendarEngine.englishMonthName(item.event.hijriMonth)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.event.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${item.event.hijriDay} $monthName ${item.hijriYear} AH · ${item.gregorianDate.format(formatter)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = when (item.daysUntil) {
                                0L -> "Today"
                                1L -> "Tomorrow"
                                else -> "In ${item.daysUntil}d"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                if (idx < events.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}
