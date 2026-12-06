package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val VelichamLightColorScheme = lightColorScheme(
    primary = DeepEmerald,
    onPrimary = CreamWhite,
    primaryContainer = SoftEmeraldTint,
    onPrimaryContainer = DeepEmeraldDark,
    secondary = WarmGoldMuted,
    onSecondary = CreamCard,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = InkDark,
    tertiary = EmeraldContainer,
    onTertiary = CreamWhite,
    background = CreamWhite,
    onBackground = InkDark,
    surface = CreamCard,
    onSurface = InkDark,
    surfaceVariant = CreamElevated,
    onSurfaceVariant = InkMuted,
    outline = CreamBorder,
    outlineVariant = Color(0xFFEBE4D6),
    error = ErrorRedLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = InkDark
)

val VelichamDarkColorScheme = darkColorScheme(
    primary = WarmGoldBright,
    onPrimary = DeepEmeraldDark,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = CreamTextLight,
    secondary = WarmGold,
    onSecondary = DeepEmeraldDark,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = WarmGoldBright,
    tertiary = SoftEmeraldTint,
    onTertiary = DeepEmeraldDark,
    background = NightEmeraldBg,
    onBackground = CreamTextLight,
    surface = NightEmeraldSurface,
    onSurface = CreamTextLight,
    surfaceVariant = NightEmeraldElevated,
    onSurfaceVariant = SageTextMuted,
    outline = NightEmeraldBorder,
    outlineVariant = Color(0xFF173D31),
    error = ErrorRedDark,
    onError = DeepEmeraldDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = CreamTextLight
)

val VelichamShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VelichamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    forceDarkSystemBars: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VelichamDarkColorScheme else VelichamLightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val useDarkBackgroundBars = darkTheme || forceDarkSystemBars
            controller.isAppearanceLightStatusBars = !useDarkBackgroundBars
            controller.isAppearanceLightNavigationBars = !useDarkBackgroundBars
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VelichamTypography,
        shapes = VelichamShapes,
        content = content
    )
}
