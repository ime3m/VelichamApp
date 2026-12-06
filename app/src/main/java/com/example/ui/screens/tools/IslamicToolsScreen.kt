package com.example.ui.screens.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.data.worship.AdhkarCatalog
import com.example.data.worship.DuaCatalog
import com.example.domain.ramadan.RamadanEngine
import com.example.ui.VelichamUiState
import com.example.ui.WorshipToolsUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright

@Composable
fun IslamicToolsScreen(
    uiState: VelichamUiState,
    worshipState: WorshipToolsUiState,
    onBack: () -> Unit,
    onOpenAdhkar: () -> Unit,
    onOpenTasbih: () -> Unit,
    onOpenDuaLibrary: () -> Unit,
    onOpenRamadan: () -> Unit,
    onOpenQazaTracker: () -> Unit,
    onOpenDailyReminders: () -> Unit,
    onOpenPrayerNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val morningCompleted = remember(worshipState.adhkarCountsToday) {
        AdhkarCatalog.morningAdhkar.count {
            (worshipState.adhkarCountsToday[it.id] ?: 0) >= it.recommendedCount
        }
    }
    val eveningCompleted = remember(worshipState.adhkarCountsToday) {
        AdhkarCatalog.eveningAdhkar.count {
            (worshipState.adhkarCountsToday[it.id] ?: 0) >= it.recommendedCount
        }
    }
    val ramadanSummary = remember(
        uiState.displayedDate,
        uiState.preferences.location,
        uiState.preferences.calculationMethod,
        uiState.preferences.asrSchool,
        uiState.preferences.manualMinuteOffsets,
        uiState.preferences.hijriOffsetDays
    ) {
        RamadanEngine.buildDashboard(
            now = uiState.nowInstant,
            location = uiState.preferences.location,
            method = uiState.preferences.calculationMethod,
            asrSchool = uiState.preferences.asrSchool,
            minuteAdjustments = uiState.preferences.manualMinuteOffsets,
            hijriOffsetDays = uiState.preferences.hijriOffsetDays
        )
    }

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
                .testTag("islamic_tools_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ToolsTopBar(
                title = "Islamic Tools",
                subtitle = "Offline worship, Dhikr & Ramadan companion",
                onBack = onBack,
                backTag = "tools_back_button"
            )

            ToolsHeroBanner(
                hijriDate = uiState.hijriDate.formatted,
                ramadanBadge = if (ramadanSummary.isCurrentlyRamadan) {
                    "Ramadan Day ${ramadanSummary.currentRamadanDay} · ${ramadanSummary.daysUntilEidAlFitr}d to Eid"
                } else {
                    "${ramadanSummary.daysUntilRamadanStart} days until Ramadan ${ramadanSummary.activeHijriYear} AH"
                },
                dailyTasbih = worshipState.tasbih.dailyCount,
                adhkarSummary = "$morningCompleted/${AdhkarCatalog.morningAdhkar.size} AM · $eveningCompleted/${AdhkarCatalog.eveningAdhkar.size} PM"
            )

            ToolFeatureCard(
                icon = VelichamIcons.Sunrise,
                title = "Morning & Evening Adhkar",
                subtitle = "Authentic Sunnah remembrance with counters, references & daily reminders",
                badge = "$morningCompleted/${AdhkarCatalog.morningAdhkar.size} Morning · $eveningCompleted/${AdhkarCatalog.eveningAdhkar.size} Evening",
                onClick = onOpenAdhkar,
                modifier = Modifier.testTag("tool_card_adhkar")
            )

            ToolFeatureCard(
                icon = VelichamIcons.Sparkles,
                title = "Digital Tasbih Counter",
                subtitle = "Ergonomic tap counter with 33/99/100 presets, custom goals & haptics",
                badge = "${worshipState.tasbih.currentCount}/${worshipState.tasbih.targetCount} · Today ${worshipState.tasbih.dailyCount}",
                onClick = onOpenTasbih,
                modifier = Modifier.testTag("tool_card_tasbih")
            )

            ToolFeatureCard(
                icon = VelichamIcons.BookOpen,
                title = "Islamic Dua Library",
                subtitle = "Searchable offline supplications across 13 categories with verified sources",
                badge = "${DuaCatalog.allDuas.size} Authentic Duas · ${worshipState.bookmarkedDuaIds.size} Saved",
                onClick = onOpenDuaLibrary,
                modifier = Modifier.testTag("tool_card_dua_library")
            )

            ToolFeatureCard(
                icon = VelichamIcons.MoonStar,
                title = "Ramadan Mode",
                subtitle = "Suhoor & Iftar countdowns, 30-day timetable, fasting tracker & Quran goals",
                badge = if (ramadanSummary.isCurrentlyRamadan) {
                    "Day ${ramadanSummary.currentRamadanDay} of ${ramadanSummary.totalDaysInRamadan}"
                } else {
                    "In ${ramadanSummary.daysUntilRamadanStart} days · ${ramadanSummary.activeHijriYear} AH"
                },
                onClick = onOpenRamadan,
                modifier = Modifier.testTag("tool_card_ramadan")
            )

            ToolFeatureCard(
                icon = VelichamIcons.CheckCircle,
                title = "Missed Prayer / Qaza Tracker",
                subtitle = "Private local-only Qaza ledger with manual tracking and undo history",
                badge = "${uiState.qazaOverview.totalRemaining} remaining · ${uiState.qazaOverview.totalCompleted} completed",
                onClick = onOpenQazaTracker,
                modifier = Modifier.testTag("tool_card_qaza")
            )

            ToolFeatureCard(
                icon = VelichamIcons.FileText,
                title = "Daily Reflections",
                subtitle = "Curated Quran verses, Hadith & Duas with English & Malayalam meanings",
                badge = "${uiState.allReminders.size} Offline Reminders",
                onClick = onOpenDailyReminders,
                modifier = Modifier.testTag("tool_card_daily_reminders")
            )

            ToolFeatureCard(
                icon = VelichamIcons.BellRing,
                title = "Adhan, Wudu Prep & Diagnostics",
                subtitle = "Per-prayer Adhan audio, Wudu reminders, and scheduling health checks",
                badge = if (uiState.preferences.notificationsEnabled) {
                    "${uiState.preferences.enabledPrayers.size}/5 active"
                } else {
                    "Paused"
                },
                onClick = onOpenPrayerNotifications,
                modifier = Modifier.testTag("tool_card_notifications")
            )

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(24.dp)
            )
        }
    }
}

@Composable
internal fun ToolsTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    backTag: String,
    trailingAction: (@Composable () -> Unit)? = null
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
                    .testTag(backTag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = VelichamIcons.ArrowLeft,
                    contentDescription = "Navigate back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingAction != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailingAction()
        }
    }
}

@Composable
private fun ToolsHeroBanner(
    hijriDate: String,
    ramadanBadge: String,
    dailyTasbih: Int,
    adhkarSummary: String
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(DeepEmeraldDark, DeepEmerald)
                )
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WarmGold.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.9f, size.height * 0.18f),
                    radius = size.width * 0.5f
                ),
                center = Offset(size.width * 0.9f, size.height * 0.18f),
                radius = size.width * 0.5f
            )
        }
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = hijriDate.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                color = WarmGoldBright
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Daily Worship & Remembrance",
                style = MaterialTheme.typography.headlineMedium,
                color = CreamWhite
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = ramadanBadge,
                style = MaterialTheme.typography.bodyMedium,
                color = CreamWhite.copy(alpha = 0.84f)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatPill(
                    label = "Adhkar Today",
                    value = adhkarSummary,
                    modifier = Modifier.weight(1f)
                )
                HeroStatPill(
                    label = "Tasbih Today",
                    value = "$dailyTasbih Dhikr",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CreamWhite.copy(alpha = 0.10f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CreamWhite.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = WarmGoldBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolFeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = VelichamIcons.ChevronRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
