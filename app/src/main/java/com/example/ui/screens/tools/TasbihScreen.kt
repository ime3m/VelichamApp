package com.example.ui.screens.tools

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.worship.DuaCatalog
import com.example.data.worship.TasbihPresetPhrase
import com.example.domain.model.AppLanguage
import com.example.domain.model.TasbihHapticIntensity
import com.example.domain.model.TasbihSoundCue
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.localization.ReligiousTranslationResolver
import com.example.ui.WorshipToolsUiState
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGoldBright

/**
 * Checks whether the Android device has animations turned off (reduced motion).
 */
fun isReducedMotionEnabled(context: Context): Boolean {
    val scale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)
    return scale == 0f
}

@Composable
fun TasbihScreen(
    worshipState: WorshipToolsUiState,
    onBack: () -> Unit,
    onTapTasbih: () -> Unit,
    onUndoTasbih: () -> Unit,
    onResetTasbih: () -> Unit,
    onSelectPhrase: (TasbihPresetPhrase) -> Unit,
    onSetTarget: (Int) -> Unit,
    hapticIntensity: TasbihHapticIntensity = TasbihHapticIntensity.MEDIUM,
    onSetHapticIntensity: (TasbihHapticIntensity) -> Unit = {},
    soundCue: TasbihSoundCue = TasbihSoundCue.OFF,
    onSetSoundCue: (TasbihSoundCue) -> Unit = {},
    cycleMilestoneEnabled: Boolean = true,
    onSetCycleMilestoneEnabled: (Boolean) -> Unit = {},
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    translationLanguage: TranslationLanguage =
        TranslationLanguageCatalog.fromAppLanguage(appLanguage) ?: TranslationLanguageCatalog.ENGLISH,
    showMeanings: Boolean = true,
    hapticPerformer: TasbihHapticPerformer? = null,
    audioPerformer: TasbihAudioPerformer? = null,
    reducedMotionOverride: Boolean? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val tasbih = worshipState.tasbih
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    var sessionCompletedRounds by rememberSaveable { mutableIntStateOf(0) }
    var showMilestoneBanner by rememberSaveable { mutableStateOf(false) }
    var lastSeenCycleCompletedAtMs by rememberSaveable {
        mutableLongStateOf(worshipState.lastTasbihCycleCompletedAtMs)
    }
    var showResetDialog by remember { mutableStateOf(false) }
    var showCustomTargetDialog by remember { mutableStateOf(false) }

    val effectiveHapticPerformer = remember(hapticPerformer, context, view, haptic) {
        hapticPerformer ?: AndroidTasbihHapticEngine(context, view, haptic)
    }
    val ownedAudioEngine = remember(audioPerformer, context, view) {
        if (audioPerformer == null) AndroidTasbihAudioEngine(context, view) else null
    }
    DisposableEffect(ownedAudioEngine) {
        onDispose { ownedAudioEngine?.release() }
    }
    val effectiveAudioPerformer: TasbihAudioPerformer = audioPerformer ?: ownedAudioEngine!!

    val reducedMotion = remember(context, reducedMotionOverride) {
        reducedMotionOverride ?: isReducedMotionEnabled(context)
    }

    val selectedPreset = remember(tasbih.phraseKey) {
        DuaCatalog.tasbihPresets.firstOrNull { it.key == tasbih.phraseKey }
            ?: DuaCatalog.tasbihPresets.first()
    }

    val resolvedClassicTranslation = remember(tasbih.meaning, translationLanguage, showMeanings) {
        ReligiousTranslationResolver.resolveWorshipItemTranslation(
            availableTranslations = mapOf("en" to tasbih.meaning),
            translationLanguage = translationLanguage,
            showMeanings = showMeanings
        )
    }
    val classicVisibleMeaning = resolvedClassicTranslation.visibleTranslations.firstOrNull()?.text

    LaunchedEffect(worshipState.lastTasbihCycleCompletedAtMs) {
        val completedAt = worshipState.lastTasbihCycleCompletedAtMs
        if (completedAt > 0L && completedAt != lastSeenCycleCompletedAtMs) {
            lastSeenCycleCompletedAtMs = completedAt
            sessionCompletedRounds += 1
            effectiveHapticPerformer.performCycleComplete(hapticIntensity)
            if (cycleMilestoneEnabled) {
                showMilestoneBanner = true
                effectiveAudioPerformer.playCycleChime(soundCue)
            }
        }
    }

    val handleSelectHapticIntensity: (TasbihHapticIntensity) -> Unit = { intensity ->
        onSetHapticIntensity(intensity)
        if (intensity.isEnabled) {
            effectiveHapticPerformer.performTap(intensity)
        }
    }

    val handleSelectSoundCue: (TasbihSoundCue) -> Unit = { cue ->
        onSetSoundCue(cue)
        if (cue.isEnabled) {
            effectiveAudioPerformer.playTap(cue)
        }
    }

    // Single count event delivering strictly one soft haptic tick per accepted count
    val handleCountTap: () -> Unit = {
        if (showMilestoneBanner) {
            showMilestoneBanner = false
        }
        effectiveHapticPerformer.performTap(hapticIntensity)
        effectiveAudioPerformer.playTap(soundCue)
        onTapTasbih()
    }

    val safeTarget = tasbih.targetCount.coerceAtLeast(1)
    val progressFraction by animateFloatAsState(
        targetValue = (tasbih.currentCount.toFloat() / safeTarget).coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) tween(durationMillis = 0) else spring(stiffness = 280f),
        label = "tasbih_ring_progress"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.95f else 1f,
        animationSpec = if (reducedMotion) tween(durationMillis = 0) else spring(stiffness = 650f, dampingRatio = 0.65f),
        label = "tasbih_tap_scale"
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
                .testTag("tasbih_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ToolsTopBar(
                title = stringResource(R.string.tasbih_title),
                subtitle = stringResource(R.string.tasbih_subtitle),
                onBack = onBack,
                backTag = "tasbih_back_button"
            )

            // Phrase Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DuaCatalog.tasbihPresets.forEach { preset ->
                    val selected = preset.key == tasbih.phraseKey
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPhrase(preset) }
                            .testTag("tasbih_phrase_${preset.key}")
                    ) {
                        Text(
                            text = preset.transliteration,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // Active Dhikr Banner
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(
                            text = tasbih.arabicPhrase,
                            style = TextStyle(
                                fontFamily = AmiriFontFamily,
                                fontSize = 30.sp,
                                lineHeight = 46.sp,
                                textDirection = TextDirection.Rtl,
                                textAlign = TextAlign.Center
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("tasbih_arabic_text")
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tasbih.transliteration,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("tasbih_transliteration_text")
                    )
                    val subtitleLine = if (!classicVisibleMeaning.isNullOrBlank()) {
                        "$classicVisibleMeaning · ${selectedPreset.reference}"
                    } else {
                        selectedPreset.reference
                    }
                    Text(
                        text = subtitleLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("tasbih_meaning_text")
                    )
                }
            }

            // Optional round-completion milestone summary banner
            AnimatedVisibility(
                visible = showMilestoneBanner && cycleMilestoneEnabled,
                enter = fadeIn(animationSpec = tween(if (reducedMotion) 0 else 220)),
                exit = fadeOut(animationSpec = tween(if (reducedMotion) 0 else 180))
            ) {
                TasbihMilestoneBanner(
                    phraseTransliteration = tasbih.transliteration,
                    targetCount = safeTarget,
                    sessionRoundsCompleted = sessionCompletedRounds,
                    todayCyclesCompleted = tasbih.completedCyclesToday,
                    dailyCount = tasbih.dailyCount,
                    onDismiss = { showMilestoneBanner = false }
                )
            }

            // Ergonomic Circular Tap Surface
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .size(264.dp)
                    .scale(buttonScale)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = DeepEmeraldDark.copy(alpha = 0.25f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(DeepEmerald, DeepEmeraldDark)
                        )
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = handleCountTap
                    )
                    .testTag("tasbih_tap_circle")
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = CreamWhite.copy(alpha = 0.14f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = WarmGoldBright,
                        startAngle = -90f,
                        sweepAngle = 360f * progressFraction,
                        useCenter = false,
                        style = stroke
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (tasbih.currentCount >= safeTarget) {
                            stringResource(R.string.tasbih_cycle_complete)
                        } else {
                            stringResource(R.string.tasbih_tap_to_count)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.4.sp,
                        color = WarmGoldBright,
                        modifier = Modifier.testTag("tasbih_status_label")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${tasbih.currentCount}",
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 62.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = CreamWhite,
                        modifier = Modifier.testTag("tasbih_current_count")
                    )
                    Text(
                        text = stringResource(R.string.tasbih_target_format, safeTarget),
                        style = MaterialTheme.typography.titleMedium,
                        color = CreamWhite.copy(alpha = 0.78f),
                        modifier = Modifier.testTag("tasbih_target_label")
                    )
                }
            }

            // Target Presets (33, 99, 100, Custom)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(33, 99, 100).forEach { target ->
                    val selected = tasbih.targetCount == target
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSetTarget(target) }
                            .testTag("tasbih_target_$target")
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$target",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
                val isCustom = tasbih.targetCount !in setOf(33, 99, 100)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCustom) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    modifier = Modifier
                        .weight(1.2f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showCustomTargetDialog = true }
                        .testTag("tasbih_target_custom")
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isCustom) "${tasbih.targetCount}" else stringResource(R.string.tasbih_custom_target),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCustom) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            // Undo, Reset & Feedback Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onUndoTasbih,
                    enabled = tasbih.currentCount > 0,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tasbih_undo_button")
                ) {
                    Icon(VelichamIcons.Minus, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.tasbih_undo))
                }
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    enabled = tasbih.currentCount > 0,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("tasbih_reset_button")
                ) {
                    Icon(VelichamIcons.RotateCcw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.tasbih_reset))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FeedbackToggleChip(
                    icon = if (hapticIntensity.isEnabled) VelichamIcons.BellRing else VelichamIcons.BellOff,
                    label = stringResource(
                        R.string.tasbih_haptic_status_format,
                        hapticIntensityLabel(hapticIntensity)
                    ),
                    active = hapticIntensity.isEnabled,
                    onClick = { handleSelectHapticIntensity(hapticIntensity.next()) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tasbih_vibration_toggle")
                )
                FeedbackToggleChip(
                    icon = if (soundCue.isEnabled) VelichamIcons.Volume2 else VelichamIcons.VolumeX,
                    label = stringResource(
                        R.string.tasbih_sound_status_format,
                        soundCueLabel(soundCue)
                    ),
                    active = soundCue.isEnabled,
                    onClick = { handleSelectSoundCue(soundCue.next()) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tasbih_sound_toggle")
                )
            }

            // Haptic, Audio Cue & Cycle Milestone Preferences Card (Persisted in DataStore)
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
                    .testTag("tasbih_preferences_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TasbihHapticIntensitySelector(
                        selectedIntensity = hapticIntensity,
                        onSelectIntensity = handleSelectHapticIntensity
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    TasbihSoundCueSelector(
                        selectedCue = soundCue,
                        onSelectCue = handleSelectSoundCue
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    TasbihCycleMilestoneToggle(
                        enabled = cycleMilestoneEnabled,
                        onToggle = { enabled ->
                            onSetCycleMilestoneEnabled(enabled)
                            if (!enabled) showMilestoneBanner = false
                        }
                    )
                }
            }

            // Daily & All-Time Progress Stats Card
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TasbihStatColumn(
                        label = stringResource(R.string.tasbih_today),
                        value = "${tasbih.dailyCount}",
                        modifier = Modifier.weight(1f)
                    )
                    TasbihStatColumn(
                        label = stringResource(R.string.tasbih_cycles_today),
                        value = "${tasbih.completedCyclesToday}",
                        modifier = Modifier.weight(1f)
                    )
                    TasbihStatColumn(
                        label = stringResource(R.string.tasbih_all_time),
                        value = "${tasbih.totalAllTime}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(24.dp)
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.tasbih_reset_dialog_title)) },
            text = {
                Text(stringResource(R.string.tasbih_reset_dialog_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetTasbih()
                        showResetDialog = false
                    },
                    modifier = Modifier.testTag("tasbih_confirm_reset")
                ) {
                    Text(stringResource(R.string.tasbih_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showCustomTargetDialog) {
        var input by remember { mutableStateOf(tasbih.targetCount.toString()) }
        val parsed = input.toIntOrNull()
        AlertDialog(
            onDismissRequest = { showCustomTargetDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.tasbih_custom_target_title)) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.all { ch -> ch.isDigit() } && it.length <= 5) input = it },
                    label = { Text(stringResource(R.string.tasbih_custom_target_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tasbih_custom_target_input")
                )
            },
            confirmButton = {
                TextButton(
                    enabled = parsed != null && parsed in 1..10_000,
                    onClick = {
                        onSetTarget(parsed!!)
                        showCustomTargetDialog = false
                    },
                    modifier = Modifier.testTag("tasbih_custom_target_save")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTargetDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun FeedbackToggleChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TasbihStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
