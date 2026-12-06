package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.localization.ProvideAppLanguage
import com.example.ui.components.CrescentStarEmblem
import com.example.ui.components.IslamicGeometricBackdrop
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import java.util.Locale

/**
 * First-launch dual-language onboarding screen built in VELICHAM's emerald, gold, and cream design.
 *
 * Shows BOTH independent preferences on one screen with a single Continue button:
 * 1. App language — preselected to "English (Recommended)" for new users; selectable among all
 *    supported interface languages.
 * 2. Translation language — dynamically built from [TranslationLanguageCatalog], displaying
 *    supported South Indian languages first (മലയാളം, தமிழ், తెలుగు, ಕನ್ನಡ), followed by English
 *    and other languages with reviewed translations, each in its own native script.
 */
@Composable
fun LanguageSelectionScreen(
    onConfirmLanguages: (AppLanguage, TranslationLanguage) -> Unit,
    deviceLocale: Locale = Locale.getDefault(),
    modifier: Modifier = Modifier
) {
    val deviceAppMatch = remember(deviceLocale) { AppLanguage.resolveDeviceMatch(deviceLocale) }
    val deviceTranslationMatch = remember(deviceLocale) {
        TranslationLanguageCatalog.resolveDeviceMatch(deviceLocale)
    }

    // Preselect "English (Recommended)" for App language on fresh installs.
    var selectedAppCode by rememberSaveable {
        mutableStateOf(AppLanguage.ENGLISH.code)
    }
    val selectedAppLanguage = remember(selectedAppCode) {
        AppLanguage.fromCode(selectedAppCode) ?: AppLanguage.ENGLISH
    }

    // Preselect matching device translation language if available, else English.
    var selectedTranslationCode by rememberSaveable(deviceTranslationMatch) {
        mutableStateOf((deviceTranslationMatch ?: TranslationLanguageCatalog.ENGLISH).code)
    }
    val selectedTranslationLanguage = remember(selectedTranslationCode) {
        TranslationLanguageCatalog.fromCode(selectedTranslationCode) ?: TranslationLanguageCatalog.ENGLISH
    }

    var showAppLanguageDialog by remember { mutableStateOf(false) }

    // Order App language chips with English (Recommended) first, followed by South Indian & others.
    val appLanguageOptions = remember {
        buildList {
            add(AppLanguage.ENGLISH)
            AppLanguage.selectableLanguages.forEach { lang ->
                if (lang != AppLanguage.ENGLISH) add(lang)
            }
        }
    }

    val translationSouthIndian = remember { TranslationLanguageCatalog.southIndianLanguages }
    val translationOthers = remember { TranslationLanguageCatalog.otherLanguages }

    // Live-preview screen chrome and RTL direction in the chosen App language without altering Translation language.
    ProvideAppLanguage(language = selectedAppLanguage) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(DeepEmeraldDark, DeepEmerald, EmeraldContainer)
                    )
                )
                .testTag("language_selection_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            IslamicGeometricBackdrop(
                modifier = Modifier.fillMaxSize(),
                lineColor = WarmGold.copy(alpha = 0.07f)
            )

            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
                    .displayCutoutPadding()
            ) {
                // Branded Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CrescentStarEmblem(
                            size = 34.dp,
                            primaryGold = WarmGoldBright,
                            secondaryGold = WarmGold
                        )
                        Text(
                            text = stringResource(R.string.app_full_title),
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = 4.5.sp,
                            color = CreamWhite
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.lang_picker_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = CreamWhite,
                        modifier = Modifier.testTag("lang_picker_title")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = stringResource(R.string.lang_picker_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = CreamWhite.copy(alpha = 0.84f),
                        lineHeight = 18.sp
                    )
                }

                // Single scrollable screen containing BOTH App language and Translation language
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. App Language Card
                    item(key = "app_language_section") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = DeepEmeraldDark.copy(alpha = 0.68f),
                            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_app_language_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.lang_app_language_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmGoldBright
                                        )
                                        Text(
                                            text = stringResource(R.string.lang_app_language_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CreamWhite.copy(alpha = 0.78f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = WarmGold.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { showAppLanguageDialog = true }
                                            .testTag("onboarding_app_language_all_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = if (selectedAppLanguage == AppLanguage.ENGLISH) {
                                                    stringResource(R.string.lang_english_recommended)
                                                } else {
                                                    selectedAppLanguage.nativeName
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = CreamWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.testTag("onboarding_selected_app_language")
                                            )
                                            Icon(
                                                imageVector = VelichamIcons.ChevronRight,
                                                contentDescription = stringResource(R.string.lang_change_app_language),
                                                tint = WarmGoldBright,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                // Direct one-tap pills for all supported interface languages
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_app_language_row"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(items = appLanguageOptions, key = { "app_${it.code}" }) { lang ->
                                        val isSelected = lang == selectedAppLanguage
                                        val isRecommended = lang == AppLanguage.ENGLISH
                                        val label = if (isRecommended) {
                                            stringResource(R.string.lang_english_recommended)
                                        } else {
                                            lang.nativeName
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) CreamWhite else DeepEmerald.copy(alpha = 0.72f),
                                            border = BorderStroke(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) WarmGold else CreamWhite.copy(alpha = 0.22f)
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .semantics { selected = isSelected }
                                                .clickable(role = Role.RadioButton) {
                                                    selectedAppCode = lang.code
                                                }
                                                .testTag("app_language_option_${lang.code}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .heightIn(min = 44.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = VelichamIcons.Check,
                                                        contentDescription = null,
                                                        tint = DeepEmerald,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) DeepEmeraldDark else CreamWhite
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Translation Language Section Header
                    item(key = "translation_language_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .testTag("onboarding_translation_section"),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.lang_translation_language_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = WarmGoldBright
                            )
                            Text(
                                text = stringResource(R.string.lang_translation_language_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = CreamWhite.copy(alpha = 0.80f)
                            )
                        }
                    }

                    if (translationSouthIndian.isNotEmpty()) {
                        item(key = "translation_section_south_indian") {
                            LanguageSectionHeader(
                                title = stringResource(R.string.lang_section_south_indian),
                                modifier = Modifier.testTag("translation_section_south_indian")
                            )
                        }

                        items(items = translationSouthIndian, key = { "tr_${it.code}" }) { language ->
                            FirstLaunchTranslationTile(
                                language = language,
                                isSelected = language == selectedTranslationLanguage,
                                isDeviceLanguage = language == deviceTranslationMatch,
                                onSelect = { selectedTranslationCode = language.code }
                            )
                        }
                    }

                    if (translationOthers.isNotEmpty()) {
                        item(key = "translation_section_other") {
                            Spacer(modifier = Modifier.height(4.dp))
                            LanguageSectionHeader(
                                title = stringResource(R.string.lang_section_other),
                                modifier = Modifier.testTag("translation_section_other")
                            )
                        }

                        items(items = translationOthers, key = { "tr_${it.code}" }) { language ->
                            FirstLaunchTranslationTile(
                                language = language,
                                isSelected = language == selectedTranslationLanguage,
                                isDeviceLanguage = language == deviceTranslationMatch,
                                onSelect = { selectedTranslationCode = language.code }
                            )
                        }
                    }
                }

                // Pinned Single Continue Button
                Surface(
                    color = DeepEmeraldDark.copy(alpha = 0.94f),
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.lang_app_language_title)}: ${selectedAppLanguage.nativeName} · ${stringResource(R.string.lang_translation_language_title)}: ${selectedTranslationLanguage.nativeName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CreamWhite.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("onboarding_selection_summary")
                        )
                        Button(
                            onClick = {
                                onConfirmLanguages(selectedAppLanguage, selectedTranslationLanguage)
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarmGold,
                                contentColor = DeepEmeraldDark
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("language_confirm_button")
                        ) {
                            Text(
                                text = stringResource(R.string.lang_action_continue),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (showAppLanguageDialog) {
                LanguageSelectionDialog(
                    currentLanguage = selectedAppLanguage,
                    onSelectLanguage = { selectedAppCode = it.code },
                    onDismiss = { showAppLanguageDialog = false },
                    deviceLocale = deviceLocale
                )
            }
        }
    }
}

@Composable
private fun LanguageSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = VelichamIcons.Languages,
            contentDescription = null,
            tint = WarmGoldBright,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = WarmGoldBright
        )
    }
}

@Composable
private fun FirstLaunchTranslationTile(
    language: TranslationLanguage,
    isSelected: Boolean,
    isDeviceLanguage: Boolean,
    onSelect: () -> Unit
) {
    val containerColor = if (isSelected) {
        CreamWhite
    } else {
        DeepEmeraldDark.copy(alpha = 0.56f)
    }
    val borderColor = when {
        isSelected -> WarmGold
        isDeviceLanguage -> WarmGoldBright.copy(alpha = 0.65f)
        else -> CreamWhite.copy(alpha = 0.16f)
    }
    val primaryTextColor = if (isSelected) DeepEmeraldDark else CreamWhite
    val secondaryTextColor = if (isSelected) DeepEmerald.copy(alpha = 0.78f) else CreamWhite.copy(alpha = 0.72f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .semantics { selected = isSelected }
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .testTag("translation_language_option_${language.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = language.nativeName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isDeviceLanguage) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = WarmGold.copy(alpha = 0.24f),
                            modifier = Modifier.testTag("translation_device_badge_${language.code}")
                        ) {
                            Text(
                                text = stringResource(R.string.lang_badge_device),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) DeepEmeraldDark else WarmGoldBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (language.nativeName != language.englishName) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = language.englishName,
                        style = MaterialTheme.typography.bodySmall,
                        color = secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) DeepEmerald else CreamWhite.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = VelichamIcons.Check,
                        contentDescription = null,
                        tint = WarmGoldBright,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Reusable App Language switcher dialog opened from Settings → Language → App language
 * (and from onboarding when browsing all interface languages).
 */
@Composable
fun LanguageSelectionDialog(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
    deviceLocale: Locale = Locale.getDefault()
) {
    val deviceMatch = remember(deviceLocale) { AppLanguage.resolveDeviceMatch(deviceLocale) }
    val southIndian = remember { AppLanguage.southIndianLanguages }
    val otherLanguages = remember { AppLanguage.otherSupportedLanguages }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("settings_language_dialog"),
        icon = {
            Icon(
                imageVector = VelichamIcons.Languages,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.settings_language_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.lang_app_language_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "dlg_english_recommended") {
                        SettingsLanguageOptionRow(
                            nativeName = AppLanguage.ENGLISH.nativeName,
                            englishName = AppLanguage.ENGLISH.englishName,
                            code = AppLanguage.ENGLISH.code,
                            testTagPrefix = "settings_language_option",
                            isSelected = currentLanguage == AppLanguage.ENGLISH,
                            badgeText = stringResource(R.string.lang_badge_recommended),
                            onClick = {
                                onSelectLanguage(AppLanguage.ENGLISH)
                                onDismiss()
                            }
                        )
                    }
                    item(key = "dlg_south_indian") {
                        Text(
                            text = stringResource(R.string.lang_section_south_indian),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(items = southIndian, key = { "dlg_${it.code}" }) { lang ->
                        SettingsLanguageOptionRow(
                            nativeName = lang.nativeName,
                            englishName = lang.englishName,
                            code = lang.code,
                            testTagPrefix = "settings_language_option",
                            isSelected = lang == currentLanguage,
                            badgeText = if (lang == deviceMatch) stringResource(R.string.lang_badge_device) else null,
                            onClick = {
                                onSelectLanguage(lang)
                                onDismiss()
                            }
                        )
                    }
                    item(key = "dlg_divider") {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    }
                    item(key = "dlg_other") {
                        Text(
                            text = stringResource(R.string.lang_section_other),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                        )
                    }
                    items(
                        items = otherLanguages.filter { it != AppLanguage.ENGLISH },
                        key = { "dlg_${it.code}" }
                    ) { lang ->
                        SettingsLanguageOptionRow(
                            nativeName = lang.nativeName,
                            englishName = lang.englishName,
                            code = lang.code,
                            testTagPrefix = "settings_language_option",
                            isSelected = lang == currentLanguage,
                            badgeText = if (lang == deviceMatch) stringResource(R.string.lang_badge_device) else null,
                            onClick = {
                                onSelectLanguage(lang)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("settings_language_dialog_close")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

/**
 * Reusable Translation Language switcher dialog opened from Settings → Language → Translation language.
 * Built dynamically from [TranslationLanguageCatalog], with supported South Indian languages first.
 */
@Composable
fun TranslationLanguageSelectionDialog(
    currentLanguage: TranslationLanguage,
    onSelectLanguage: (TranslationLanguage) -> Unit,
    onDismiss: () -> Unit,
    deviceLocale: Locale = Locale.getDefault()
) {
    val deviceMatch = remember(deviceLocale) {
        TranslationLanguageCatalog.resolveDeviceMatch(deviceLocale)
    }
    val southIndian = remember { TranslationLanguageCatalog.southIndianLanguages }
    val otherLanguages = remember { TranslationLanguageCatalog.otherLanguages }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("settings_translation_language_dialog"),
        icon = {
            Icon(
                imageVector = VelichamIcons.BookOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.settings_translation_language_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_language_arabic_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (southIndian.isNotEmpty()) {
                        item(key = "tr_dlg_south_indian") {
                            Text(
                                text = stringResource(R.string.lang_section_south_indian),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(items = southIndian, key = { "tr_dlg_${it.code}" }) { lang ->
                            SettingsLanguageOptionRow(
                                nativeName = lang.nativeName,
                                englishName = lang.englishName,
                                code = lang.code,
                                testTagPrefix = "settings_translation_option",
                                isSelected = lang == currentLanguage,
                                badgeText = if (lang == deviceMatch) stringResource(R.string.lang_badge_device) else null,
                                onClick = {
                                    onSelectLanguage(lang)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    if (otherLanguages.isNotEmpty()) {
                        item(key = "tr_dlg_divider") {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                        }
                        item(key = "tr_dlg_other") {
                            Text(
                                text = stringResource(R.string.lang_section_other),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                            )
                        }
                        items(items = otherLanguages, key = { "tr_dlg_${it.code}" }) { lang ->
                            SettingsLanguageOptionRow(
                                nativeName = lang.nativeName,
                                englishName = lang.englishName,
                                code = lang.code,
                                testTagPrefix = "settings_translation_option",
                                isSelected = lang == currentLanguage,
                                badgeText = if (lang == deviceMatch) stringResource(R.string.lang_badge_device) else null,
                                onClick = {
                                    onSelectLanguage(lang)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("settings_translation_dialog_close")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

/**
 * One-time upgrade confirmation dialog shown only when an existing user had multiple
 * translation languages enabled before upgrading to the single-translation-language model.
 */
@Composable
fun TranslationUpgradeConfirmationDialog(
    candidates: List<TranslationLanguage>,
    currentSelection: TranslationLanguage,
    onConfirmLanguage: (TranslationLanguage) -> Unit
) {
    var showFullCatalog by remember { mutableStateOf(false) }

    if (showFullCatalog) {
        TranslationLanguageSelectionDialog(
            currentLanguage = currentSelection,
            onSelectLanguage = onConfirmLanguage,
            onDismiss = { showFullCatalog = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = {},
        modifier = Modifier.testTag("translation_upgrade_confirm_dialog"),
        icon = {
            Icon(
                imageVector = VelichamIcons.Languages,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.lang_upgrade_confirm_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.lang_upgrade_confirm_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                candidates.forEach { lang ->
                    SettingsLanguageOptionRow(
                        nativeName = lang.nativeName,
                        englishName = lang.englishName,
                        code = lang.code,
                        testTagPrefix = "upgrade_translation_option",
                        isSelected = lang == currentSelection,
                        badgeText = null,
                        onClick = { onConfirmLanguage(lang) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { showFullCatalog = true },
                modifier = Modifier.testTag("upgrade_translation_other_button")
            ) {
                Text(stringResource(R.string.lang_upgrade_other_languages))
            }
        }
    )
}

@Composable
private fun SettingsLanguageOptionRow(
    nativeName: String,
    englishName: String,
    code: String,
    testTagPrefix: String,
    isSelected: Boolean,
    badgeText: String?,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag("${testTagPrefix}_${code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = nativeName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (nativeName != englishName) {
                    Text(
                        text = englishName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = VelichamIcons.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
