package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.qaza.QazaLogAction
import com.example.data.qaza.QazaLogEntity
import com.example.data.qaza.QazaPrayerBalance
import com.example.domain.model.PrayerName
import com.example.ui.VelichamUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun QazaTrackerScreen(
    uiState: VelichamUiState,
    onBack: () -> Unit,
    onRecordMissed: (PrayerName, Int) -> Unit,
    onRecordCompleted: (PrayerName, Int) -> Unit,
    onSetManualCounts: (PrayerName, Int, Int, String) -> Unit,
    onDeleteLog: (Long) -> Unit,
    onShiftDay: (Long) -> Unit,
    onResetDayToToday: () -> Unit,
    onShiftMonth: (Long) -> Unit,
    onToggleBackupEnabled: (Boolean) -> Unit,
    onExportBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onResetAllData: () -> Unit,
    onClearStatusMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val overview = uiState.qazaOverview
    val backupEnabled = uiState.preferences.qazaBackupEnabled

    var editingBalance by remember { mutableStateOf<QazaPrayerBalance?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var localBackupFeedback by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportBackupJson()
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file.")
                    }
                }
                localBackupFeedback = res.fold(
                    onSuccess = { "Private Qaza backup saved to chosen file." },
                    onFailure = { "Backup export failed: ${it.localizedMessage ?: "error"}" }
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readRes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                            it.readText()
                        } ?: error("Unable to read selected file.")
                    }
                }
                readRes.onSuccess { text ->
                    onImportBackupJson(text)
                }.onFailure { err ->
                    localBackupFeedback = "Import failed: ${err.localizedMessage ?: "error"}"
                }
            }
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
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .testTag("qaza_tracker_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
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
                        .testTag("qaza_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VelichamIcons.ArrowLeft,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Qaza Tracker",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Private on-device missed prayer ledger",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Status / backup feedback banner
            val activeFeedback = uiState.qazaStatusMessage ?: localBackupFeedback
            if (!activeFeedback.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeFeedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                localBackupFeedback = null
                                onClearStatusMessage()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("OK", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Hero Summary Card
            QazaHeroCard(
                totalRemaining = overview.totalRemaining,
                totalCompleted = overview.totalCompleted
            )

            // Daily & Monthly Progress Card
            QazaProgressSummaryCard(
                selectedDate = overview.selectedDate,
                dailyMissed = overview.dailyStats.missedLoggedCount,
                dailyCompleted = overview.dailyStats.qazaCompletedCount,
                selectedMonth = overview.selectedMonth,
                monthlyMissed = overview.monthlyStats.missedLoggedCount,
                monthlyCompleted = overview.monthlyStats.qazaCompletedCount,
                totalRemaining = overview.totalRemaining,
                totalCompleted = overview.totalCompleted,
                onShiftDay = onShiftDay,
                onResetDay = onResetDayToToday,
                onShiftMonth = onShiftMonth
            )

            // Per-prayer rows
            QazaSectionCard(
                icon = VelichamIcons.Clock,
                title = "Obligatory Prayers",
                subtitle = "Log missed prayers, mark Qaza completed, or adjust exact counts"
            ) {
                overview.balances.forEachIndexed { idx, balance ->
                    QazaPrayerRow(
                        balance = balance,
                        onAddCompleted = { onRecordCompleted(balance.prayer, 1) },
                        onAddMissed = { onRecordMissed(balance.prayer, 1) },
                        onEdit = { editingBalance = balance }
                    )
                    if (idx < overview.balances.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }

            // Recent Activity Log with Undo
            QazaSectionCard(
                icon = VelichamIcons.Calendar,
                title = "Recent Entries",
                subtitle = "Tap Undo on any entry to revert counts accurately"
            ) {
                if (overview.recentLogs.isEmpty()) {
                    Text(
                        text = "No entries recorded yet. VELICHAM never assumes a prayer was missed — only prayers you log appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    overview.recentLogs.take(15).forEachIndexed { idx, log ->
                        QazaLogRow(
                            log = log,
                            onUndo = { onDeleteLog(log.id) }
                        )
                        if (idx < minOf(overview.recentLogs.size, 15) - 1) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Privacy & Explicit Backup Card
            QazaSectionCard(
                icon = VelichamIcons.Lock,
                title = "Privacy & Optional Backup",
                subtitle = "Strictly local to your device; never uploaded automatically"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow Manual Backup Export",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Keep off for strict device-only storage, or enable to save/restore an offline JSON copy yourself",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = backupEnabled,
                        onCheckedChange = onToggleBackupEnabled,
                        modifier = Modifier.testTag("qaza_backup_toggle")
                    )
                }

                if (backupEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("velicham_qaza_backup.json") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qaza_export_button")
                        ) {
                            Text("Export JSON", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qaza_import_button")
                        ) {
                            Text("Restore JSON", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                Spacer(modifier = Modifier.height(10.dp))

                TextButton(
                    onClick = { showResetConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("qaza_reset_all_button")
                ) {
                    Icon(
                        imageVector = VelichamIcons.Trash,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear & Reset All Qaza Records")
                }
            }

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(24.dp)
            )
        }
    }

    editingBalance?.let { target ->
        ManualQazaEditDialog(
            balance = target,
            onDismiss = { editingBalance = null },
            onSave = { newRemaining, newCompleted, note ->
                onSetManualCounts(target.prayer, newRemaining, newCompleted, note)
                editingBalance = null
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Reset Qaza Tracker?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "This sets all remaining and completed counts back to 0 and clears your local log history.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllData()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reset All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun QazaHeroCard(
    totalRemaining: Int,
    totalCompleted: Int
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.20f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.28f)
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(DeepEmeraldDark, DeepEmerald, Color(0xFF072C21))
                )
            )
            .testTag("qaza_hero_card")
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "QAZA OVERVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp,
                    color = WarmGoldBright
                )
                Surface(
                    color = CreamWhite.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Lock,
                            contentDescription = "Private local storage",
                            tint = WarmGoldBright,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Private · Local",
                            style = MaterialTheme.typography.labelSmall,
                            color = CreamWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "REMAINING QAZA",
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamWhite.copy(alpha = 0.68f)
                    )
                    Text(
                        text = totalRemaining.toString(),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = CreamWhite,
                        modifier = Modifier.testTag("qaza_total_remaining")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COMPLETED QAZA",
                        style = MaterialTheme.typography.labelSmall,
                        color = CreamWhite.copy(alpha = 0.68f)
                    )
                    Text(
                        text = totalCompleted.toString(),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = WarmGoldBright,
                        modifier = Modifier.testTag("qaza_total_completed")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = CreamWhite.copy(alpha = 0.14f))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Only prayers you record are tracked — VELICHAM never assumes a missed prayer when the app is closed.",
                style = MaterialTheme.typography.labelMedium,
                color = CreamWhite.copy(alpha = 0.80f)
            )
        }
    }
}

@Composable
private fun QazaProgressSummaryCard(
    selectedDate: LocalDate,
    dailyMissed: Int,
    dailyCompleted: Int,
    selectedMonth: YearMonth,
    monthlyMissed: Int,
    monthlyCompleted: Int,
    totalRemaining: Int,
    totalCompleted: Int,
    onShiftDay: (Long) -> Unit,
    onResetDay: () -> Unit,
    onShiftMonth: (Long) -> Unit
) {
    val today = LocalDate.now()
    val dateFmt = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
    val totalVolume = (totalRemaining + totalCompleted).coerceAtLeast(1)
    val lifetimeProgress = if (totalRemaining + totalCompleted == 0) {
        0f
    } else {
        (totalCompleted.toFloat() / totalVolume.toFloat()).coerceIn(0f, 1f)
    }

    QazaSectionCard(
        icon = VelichamIcons.Sparkles,
        title = "Daily & Monthly Progress",
        subtitle = "Review Qaza activity for a chosen day or month"
    ) {
        // Daily selector + metrics
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { onShiftDay(-1L) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = VelichamIcons.ChevronLeft,
                    contentDescription = "Previous day",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = selectedDate != today, onClick = onResetDay)
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = if (selectedDate == today) "Today · ${selectedDate.format(dateFmt)}" else selectedDate.format(dateFmt),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Done: $dailyCompleted · Missed logged: $dailyMissed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { onShiftDay(1L) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = VelichamIcons.ChevronRight,
                    contentDescription = "Next day",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(6.dp))

        // Monthly selector + metrics
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { onShiftMonth(-1L) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = VelichamIcons.ChevronLeft,
                    contentDescription = "Previous month",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = selectedMonth.format(monthFmt),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Done this month: $monthlyCompleted · Missed logged: $monthlyMissed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onShiftMonth(1L) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = VelichamIcons.ChevronRight,
                    contentDescription = "Next month",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { lifetimeProgress },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (totalRemaining + totalCompleted == 0) {
                "Overall completion progress appears once Qaza prayers are logged."
            } else {
                "${(lifetimeProgress * 100).toInt()}% of recorded Qaza completed ($totalCompleted of ${totalRemaining + totalCompleted})"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QazaPrayerRow(
    balance: QazaPrayerBalance,
    onAddCompleted: () -> Unit,
    onAddMissed: () -> Unit,
    onEdit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("qaza_prayer_row_${balance.prayer.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForQazaPrayer(balance.prayer),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = balance.prayer.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Remaining: ${balance.remainingCount} · Done: ${balance.completedCount}",
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 12.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("qaza_count_${balance.prayer.name.lowercase()}")
                    )
                }
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("qaza_edit_${balance.prayer.name.lowercase()}")
            ) {
                Icon(
                    imageVector = VelichamIcons.Edit,
                    contentDescription = "Edit ${balance.prayer.displayName} counts",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onAddCompleted)
                    .testTag("qaza_done_btn_${balance.prayer.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = VelichamIcons.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Complete 1 Qaza",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onAddMissed)
                    .testTag("qaza_missed_btn_${balance.prayer.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = VelichamIcons.Plus,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Log 1 Missed",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QazaLogRow(
    log: QazaLogEntity,
    onUndo: () -> Unit
) {
    val prayerLabel = log.prayer?.displayName ?: log.prayerName
    val changeSummary = buildString {
        if (log.deltaCompleted != 0) {
            append(if (log.deltaCompleted > 0) "+${log.deltaCompleted} done" else "${log.deltaCompleted} done")
        }
        if (log.deltaRemaining != 0) {
            if (isNotEmpty()) append(" · ")
            append(if (log.deltaRemaining > 0) "+${log.deltaRemaining} remaining" else "${log.deltaRemaining} remaining")
        }
        if (isEmpty()) append(log.logAction.label)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$prayerLabel · ${log.logAction.label}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = buildString {
                    append("${log.localDateIso} · $changeSummary")
                    if (log.note.isNotBlank()) append(" (${log.note})")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
            onClick = onUndo,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("qaza_undo_log_${log.id}")
        ) {
            Icon(
                imageVector = VelichamIcons.RotateCcw,
                contentDescription = "Undo entry",
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Undo", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ManualQazaEditDialog(
    balance: QazaPrayerBalance,
    onDismiss: () -> Unit,
    onSave: (newRemaining: Int, newCompleted: Int, note: String) -> Unit
) {
    var remainingText by remember { mutableStateOf(balance.remainingCount.toString()) }
    var completedText by remember { mutableStateOf(balance.completedCount.toString()) }
    var noteText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Edit ${balance.prayer.displayName} Qaza",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Directly adjust remaining missed prayers or total completed Qaza prayers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = remainingText,
                    onValueChange = { v ->
                        if (v.all { it.isDigit() } && v.length <= 6) remainingText = v
                    },
                    label = { Text("Remaining Missed Prayers") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qaza_edit_remaining_input")
                )
                OutlinedTextField(
                    value = completedText,
                    onValueChange = { v ->
                        if (v.all { it.isDigit() } && v.length <= 6) completedText = v
                    },
                    label = { Text("Completed Qaza Prayers") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qaza_edit_completed_input")
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 60) noteText = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rem = remainingText.toIntOrNull()?.coerceAtLeast(0) ?: balance.remainingCount
                    val comp = completedText.toIntOrNull()?.coerceAtLeast(0) ?: balance.completedCount
                    onSave(rem, comp, noteText.ifBlank { "Manual correction" })
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("qaza_edit_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun QazaSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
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
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

private fun iconForQazaPrayer(prayer: PrayerName): ImageVector = when (prayer) {
    PrayerName.FAJR -> VelichamIcons.Sunrise
    PrayerName.DHUHR -> VelichamIcons.Sun
    PrayerName.ASR -> VelichamIcons.SunAfternoon
    PrayerName.MAGHRIB -> VelichamIcons.Sunset
    PrayerName.ISHA -> VelichamIcons.Moon
}
