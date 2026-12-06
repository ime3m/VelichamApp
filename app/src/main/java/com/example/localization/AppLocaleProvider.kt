package com.example.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.domain.model.AppLanguage

/**
 * Provides an in-app localized [LocalContext], [LocalConfiguration], and [LocalLayoutDirection]
 * for [language] so every `stringResource(...)` call and RTL layout responds instantaneously
 * without Activity recreation flicker.
 */
@Composable
fun ProvideAppLanguage(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current

    val localizedConfig = remember(baseConfiguration, language) {
        AppLocaleManager.buildLocalizedConfiguration(baseConfiguration, language)
    }
    val localizedContext = remember(baseContext, language) {
        AppLocaleManager.createLocalizedContext(baseContext, language)
    }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides layoutDirection,
        content = content
    )
}
