package com.example.ui.screens.tools

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.TasbihHapticIntensity
import com.example.ui.components.VelichamIcons

/**
 * Abstraction for Digital Tasbih tactile feedback so production runs on native Android
 * touch haptics while Robolectric tests can deterministically verify exact tick counts and
 * intensity synchronization.
 */
interface TasbihHapticPerformer {
    fun performTap(intensity: TasbihHapticIntensity)
    fun performCycleComplete(intensity: TasbihHapticIntensity)
}

/**
 * Checks whether the Android device currently has system touch haptic feedback enabled.
 */
fun isSystemTouchFeedbackEnabled(context: Context): Boolean {
    return runCatching {
        @Suppress("DEPRECATION")
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.HAPTIC_FEEDBACK_ENABLED,
            1
        ) != 0
    }.getOrDefault(true)
}

/**
 * Native Android touch-haptic engine for Digital Tasbih.
 *
 * Delivers one short, soft tactile tick per accepted count while strictly respecting:
 * 1. VELICHAM's persisted [TasbihHapticIntensity] preference (`Off`, `Light`, `Medium`, `Strong`)
 * 2. Android's system touch-feedback setting (`Settings.System.HAPTIC_FEEDBACK_ENABLED`)
 * 3. Graceful no-op fallback when vibration hardware is disabled or unavailable.
 */
class AndroidTasbihHapticEngine(
    private val context: Context,
    private val view: View,
    private val fallbackComposeHaptic: HapticFeedback,
    private val touchFeedbackEnabledProvider: () -> Boolean = { isSystemTouchFeedbackEnabled(context) }
) : TasbihHapticPerformer {

    private fun resolveVibrator(): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    override fun performTap(intensity: TasbihHapticIntensity) {
        if (!intensity.isEnabled) return
        if (!touchFeedbackEnabledProvider()) return

        // Prefer native Android tick primitive scaled by user preference on API 30+ hardware.
        if (dispatchNativePrimitiveTick(intensity)) return

        // Next, use native View touch-haptic feedback for light/default crisp ticks so Android's
        // OEM haptic tuning and touch-feedback channel handle the bead tick natively.
        if (intensity == TasbihHapticIntensity.LIGHT) {
            val handled = runCatching {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }.getOrDefault(false)
            if (handled) return
        }

        // For Medium/Strong or devices where View CLOCK_TICK is unsupported, dispatch one calibrated
        // short one-shot pulse or fall back to View / Compose touch haptic (never both).
        dispatchSinglePulseOrFallback(
            durationMs = intensity.tapDurationMs,
            amplitude = intensity.tapAmplitude,
            viewConstant = if (intensity == TasbihHapticIntensity.STRONG) {
                HapticFeedbackConstants.VIRTUAL_KEY
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            },
            fallbackType = if (intensity == TasbihHapticIntensity.STRONG) {
                HapticFeedbackType.LongPress
            } else {
                HapticFeedbackType.TextHandleMove
            }
        )
    }

    override fun performCycleComplete(intensity: TasbihHapticIntensity) {
        if (!intensity.isEnabled) return
        if (!touchFeedbackEnabledProvider()) return

        val confirmConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }

        dispatchSinglePulseOrFallback(
            durationMs = intensity.cycleDurationMs,
            amplitude = intensity.cycleAmplitude,
            viewConstant = confirmConstant,
            fallbackType = HapticFeedbackType.LongPress
        )
    }

    private fun dispatchNativePrimitiveTick(intensity: TasbihHapticIntensity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = resolveVibrator() ?: return@runCatching false
            if (!vibrator.hasVibrator()) return@runCatching false
            if (!vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
                return@runCatching false
            }
            val scale = when (intensity) {
                TasbihHapticIntensity.OFF -> return@runCatching true
                TasbihHapticIntensity.LIGHT -> 0.35f
                TasbihHapticIntensity.MEDIUM -> 0.62f
                TasbihHapticIntensity.STRONG -> 0.92f
            }
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale)
                .compose()
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }

    private fun dispatchSinglePulseOrFallback(
        durationMs: Long,
        amplitude: Int,
        viewConstant: Int,
        fallbackType: HapticFeedbackType
    ) {
        if (durationMs <= 0L) return
        val vibrated = runCatching {
            val vibrator = resolveVibrator() ?: return@runCatching false
            if (!vibrator.hasVibrator()) return@runCatching false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val safeAmplitude = if (vibrator.hasAmplitudeControl()) {
                    amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, safeAmplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
            true
        }.getOrDefault(false)

        if (!vibrated) {
            val viewHandled = runCatching { view.performHapticFeedback(viewConstant) }.getOrDefault(false)
            if (!viewHandled) {
                runCatching { fallbackComposeHaptic.performHapticFeedback(fallbackType) }
            }
        }
    }
}

@Composable
fun hapticIntensityLabel(intensity: TasbihHapticIntensity): String = when (intensity) {
    TasbihHapticIntensity.OFF -> stringResource(R.string.tasbih_haptic_off)
    TasbihHapticIntensity.LIGHT -> stringResource(R.string.tasbih_haptic_light)
    TasbihHapticIntensity.MEDIUM -> stringResource(R.string.tasbih_haptic_medium)
    TasbihHapticIntensity.STRONG -> stringResource(R.string.tasbih_haptic_strong)
}

/**
 * 4-level haptic intensity segmented selector (Off, Light, Medium, Strong)
 * with >=48dp touch targets for Digital Tasbih.
 */
@Composable
fun TasbihHapticIntensitySelector(
    selectedIntensity: TasbihHapticIntensity,
    onSelectIntensity: (TasbihHapticIntensity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (selectedIntensity.isEnabled) VelichamIcons.BellRing else VelichamIcons.BellOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.tasbih_haptic_intensity_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = hapticIntensityLabel(selectedIntensity),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TasbihHapticIntensity.entries.forEach { level ->
                    val isSelected = level == selectedIntensity
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            }
                            .clickable { onSelectIntensity(level) }
                            .testTag("tasbih_haptic_${level.storageKey}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = hapticIntensityLabel(level),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
