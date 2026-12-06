package com.example.ui.screens.quran

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.quran.db.QuranBookmarkEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.DownloadState
import com.example.domain.model.DownloadedTranslationDisplay
import com.example.domain.model.MushafBookTheme
import com.example.domain.model.QuranReadingLayout
import com.example.domain.model.QuranTextUtils
import com.example.domain.model.TranslationEditionCatalogItem
import com.example.domain.model.TranslationLanguage
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.WarmGold

/**
 * Minimal frosted vertical floating side toolbar inspired by a physical Mushaf book overlay.
 * Houses Bookmarks, Surah/Juz/Page navigation, Search, Reading settings, and Quran audio playback.
 */
@Composable
fun MushafFloatingSideToolbar(
    visible: Boolean,
    palette: MushafBookPalette,
    isCurrentPageBookmarked: Boolean,
    isAudioPlaying: Boolean,
    isAudioActive: Boolean,
    onBookmarksClick: () -> Unit,
    onNavigateClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAudioClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 2 }),
        exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 2 }),
        modifier = modifier
    ) {
        val pillShape = RoundedCornerShape(28.dp)
        Surface(
            shape = pillShape,
            color = palette.toolbarSurface,
            border = BorderStroke(0.8.dp, palette.toolbarBorder),
            modifier = Modifier
                .shadow(
                    elevation = 10.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.45f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.50f else 0.16f)
                )
                .testTag("mushaf_book_side_toolbar")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SideToolbarActionButton(
                    icon = if (isCurrentPageBookmarked) VelichamIcons.BookmarkFilled else VelichamIcons.Bookmark,
                    contentDescription = "Bookmarks",
                    isActive = isCurrentPageBookmarked,
                    palette = palette,
                    onClick = onBookmarksClick,
                    tag = "book_toolbar_bookmarks"
                )
                SideToolbarActionButton(
                    icon = VelichamIcons.BookOpen,
                    contentDescription = "Surah, Juz and page navigation",
                    isActive = false,
                    palette = palette,
                    onClick = onNavigateClick,
                    tag = "book_toolbar_navigation"
                )
                SideToolbarActionButton(
                    icon = VelichamIcons.Search,
                    contentDescription = "Search Quran",
                    isActive = false,
                    palette = palette,
                    onClick = onSearchClick,
                    tag = "book_toolbar_search"
                )
                SideToolbarActionButton(
                    icon = VelichamIcons.Sliders,
                    contentDescription = "Reading settings",
                    isActive = false,
                    palette = palette,
                    onClick = onSettingsClick,
                    tag = "book_toolbar_settings"
                )
                SideToolbarActionButton(
                    icon = if (isAudioPlaying) VelichamIcons.Pause else VelichamIcons.AudioLines,
                    contentDescription = if (isAudioPlaying) "Pause Quran audio" else "Play Quran recitation",
                    label = if (isAudioPlaying) "Pause" else "Recite",
                    isActive = isAudioActive,
                    palette = palette,
                    onClick = onAudioClick,
                    tag = "book_toolbar_audio"
                )
            }
        }
    }
}

@Composable
private fun SideToolbarActionButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    palette: MushafBookPalette,
    onClick: () -> Unit,
    tag: String,
    label: String? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isActive) palette.toolbarActiveFill else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) palette.toolbarActiveIcon else palette.toolbarIcon,
            modifier = Modifier.size(20.dp)
        )
        if (label != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (isActive) palette.toolbarActiveIcon else palette.metadataInk,
                maxLines = 1
            )
        }
    }
}

/**
 * Minimal auto-hiding top floating HUD pill for Mushaf Book Mode.
 * Displays Back navigation, spread metadata, Light/Sepia/Dark quick theme switch, and reading mode toggle.
 */
@Composable
fun MushafBookTopHudBar(
    visible: Boolean,
    palette: MushafBookPalette,
    titleText: String,
    subtitleText: String,
    bookTheme: MushafBookTheme,
    zoomScale: Float,
    onBack: () -> Unit,
    onResetZoom: () -> Unit,
    onSelectTheme: (MushafBookTheme) -> Unit,
    onSelectLayout: (QuranReadingLayout) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier
    ) {
        val pillShape = RoundedCornerShape(24.dp)
        Surface(
            shape = pillShape,
            color = palette.hudSurface,
            border = BorderStroke(0.8.dp, palette.toolbarBorder),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 8.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.42f else 0.10f)
                )
                .testTag("mushaf_book_top_hud")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("book_hud_back")
                ) {
                    Icon(
                        imageVector = VelichamIcons.ArrowLeft,
                        contentDescription = "Back to Surahs",
                        tint = palette.hudText,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.hudText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.hudSecondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (zoomScale > 1.04f) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.toolbarActiveFill,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onResetZoom)
                            .testTag("book_reset_zoom_chip")
                    ) {
                        Text(
                            text = "${(zoomScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.toolbarActiveIcon,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                // Quick Light / Sepia / Dark theme selector dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    MushafBookTheme.entries.forEach { themeOption ->
                        val isSelected = themeOption == bookTheme
                        val swatchColor = when (themeOption) {
                            MushafBookTheme.LIGHT -> Color(0xFFFAF9F4)
                            MushafBookTheme.SEPIA -> Color(0xFFF2E5C9)
                            MushafBookTheme.DARK -> Color(0xFF182024)
                        }
                        Surface(
                            shape = CircleShape,
                            color = swatchColor,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) palette.toolbarActiveIcon else palette.toolbarBorder
                            ),
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable { onSelectTheme(themeOption) }
                                .testTag("book_theme_${themeOption.name.lowercase()}")
                        ) {}
                    }
                }

                // Compact mode switch to Scrolling / Classic Mushaf
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.toolbarActiveFill,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectLayout(QuranReadingLayout.SCROLLING) }
                        .testTag("book_switch_to_scrolling")
                ) {
                    Text(
                        text = "Scroll",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.toolbarActiveIcon,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

/**
 * Modal bottom sheet opened when the user long-presses an Ayah in Mushaf Book Mode.
 * Provides quick access to offline translation(s), bookmarking, and recitation playback.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafAyahInspectorSheet(
    ayah: AyahDisplayItem,
    surahEnglishName: String,
    surahArabicName: String,
    translationLanguage: TranslationLanguage,
    showMeanings: Boolean,
    translations: List<DownloadedTranslationDisplay>,
    catalogEdition: TranslationEditionCatalogItem?,
    isTranslationLanguageDownloaded: Boolean,
    downloadState: DownloadState?,
    isPlayingThisAyah: Boolean,
    isBufferingThisAyah: Boolean,
    onPlayPause: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDownloadAppLanguageTranslation: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("mushaf_book_ayah_inspector"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$surahEnglishName · ${ayah.surahNumber}:${ayah.ayahNumberInSurah}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Page ${ayah.page} · Juz ${ayah.juz} · $surahArabicName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = VelichamIcons.Close,
                        contentDescription = "Close Ayah actions",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Original Arabic verse
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(
                        text = "${ayah.arabicText}${QuranTextUtils.ayahEndMarker(ayah.ayahNumberInSurah)}",
                        style = TextStyle(
                            fontFamily = AmiriQuranFontFamily,
                            fontSize = 24.sp,
                            lineHeight = 46.sp,
                            textDirection = TextDirection.Rtl
                        ),
                        textAlign = TextAlign.Right,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }

            // Primary quick actions: Play, Bookmark, Copy
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayPause,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("book_inspector_play")
                ) {
                    if (isBufferingThisAyah) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlayingThisAyah) VelichamIcons.Pause else VelichamIcons.Play,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPlayingThisAyah) "Pause" else "Recite")
                }

                OutlinedButton(
                    onClick = onToggleBookmark,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("book_inspector_bookmark")
                ) {
                    Icon(
                        imageVector = if (ayah.isBookmarked) VelichamIcons.BookmarkFilled else VelichamIcons.Bookmark,
                        contentDescription = null,
                        tint = if (ayah.isBookmarked) WarmGold else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (ayah.isBookmarked) "Saved" else "Bookmark")
                }

                IconButton(
                    onClick = {
                        clipboard.setText(
                            AnnotatedString("${ayah.arabicText} (${surahEnglishName} ${ayah.surahNumber}:${ayah.ayahNumberInSurah})")
                        )
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .testTag("book_inspector_copy")
                ) {
                    Icon(
                        imageVector = VelichamIcons.Copy,
                        contentDescription = "Copy Ayah",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (showMeanings) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                Text(
                    text = stringResource(R.string.daily_meaning_header, translationLanguage.nativeName),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                if (translations.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        translations.forEach { tr ->
                            val isRtl = tr.direction.equals("rtl", ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "${tr.languageName} — ${tr.editionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    CompositionLocalProvider(
                                        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                                    ) {
                                        Text(
                                            text = tr.translatedText,
                                            style = TextStyle(
                                                fontSize = 15.sp,
                                                lineHeight = 23.sp,
                                                textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr
                                            ),
                                            textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tr.translatorName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else if (!isTranslationLanguageDownloaded) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(
                                if (catalogEdition != null) {
                                    "book_inspector_download_card"
                                } else {
                                    "book_inspector_translation_unavailable"
                                }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (catalogEdition != null) {
                                Text(
                                    text = stringResource(
                                        R.string.translation_quran_download_prompt,
                                        translationLanguage.nativeName
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (downloadState is DownloadState.InProgress) {
                                    LinearProgressIndicator(
                                        progress = { downloadState.progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = stringResource(R.string.translation_quran_downloading),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Button(
                                        onClick = onDownloadAppLanguageTranslation,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("book_inspector_download_translation")
                                    ) {
                                        Text(
                                            stringResource(
                                                R.string.translation_quran_download_action,
                                                translationLanguage.nativeName
                                            )
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.translation_quran_unavailable,
                                        translationLanguage.nativeName
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * In-reader Quran search sheet accessible directly from the floating vertical toolbar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafBookSearchSheet(
    uiState: QuranUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectSurahAyah: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val filteredSurahs = remember(uiState.surahs, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.surahs.take(12)
        } else {
            uiState.surahs.filter {
                it.englishName.lowercase().contains(q) ||
                    it.englishMeaning.lowercase().contains(q) ||
                    it.arabicName.contains(q) ||
                    it.surahNumber.toString() == q
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("mushaf_book_search_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Search Quran",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )

            TextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Surah name, Arabic verse, or translation...") },
                leadingIcon = {
                    Icon(
                        imageVector = VelichamIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (uiState.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = VelichamIcons.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("book_search_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredSurahs.isNotEmpty()) {
                    items(filteredSurahs, key = { "surah_${it.surahNumber}" }) { surah ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onSelectSurahAyah(surah.surahNumber, 1)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${surah.surahNumber}. ${surah.englishName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${surah.englishMeaning} · ${surah.ayahCount} Ayahs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = surah.arabicName,
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 20.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (uiState.searchQuery.trim().length >= 2 && uiState.ayahSearchHits.isNotEmpty()) {
                    items(
                        uiState.ayahSearchHits.take(25),
                        key = { "hit_${it.globalNumber}_${it.matchedEditionName ?: "ar"}" }
                    ) { hit ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onSelectSurahAyah(hit.surahNumber, hit.ayahNumberInSurah)
                                    onDismiss()
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${hit.surahEnglishName} (${hit.surahNumber}:${hit.ayahNumberInSurah})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(
                                        text = hit.arabicText,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 18.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Right,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (!hit.matchedTranslationText.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = hit.matchedTranslationText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Quick Bookmarks bottom sheet for Mushaf Book Mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafBookBookmarksSheet(
    bookmarks: List<QuranBookmarkEntity>,
    currentPageNumber: Int,
    primaryAyahOnPage: AyahDisplayItem?,
    primarySurahName: String,
    onToggleCurrentPageBookmark: () -> Unit,
    onOpenBookmark: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCurrentBookmarked = primaryAyahOnPage?.isBookmarked == true

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("mushaf_book_bookmarks_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Bookmarks",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )

            if (primaryAyahOnPage != null) {
                Button(
                    onClick = onToggleCurrentPageBookmark,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_bookmark_current_page_btn")
                ) {
                    Icon(
                        imageVector = if (isCurrentBookmarked) VelichamIcons.BookmarkFilled else VelichamIcons.Bookmark,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isCurrentBookmarked) {
                            "Remove Bookmark · Page $currentPageNumber"
                        } else {
                            "Bookmark Page $currentPageNumber ($primarySurahName ${primaryAyahOnPage.surahNumber}:${primaryAyahOnPage.ayahNumberInSurah})"
                        }
                    )
                }
            }

            if (bookmarks.isEmpty()) {
                Text(
                    text = "No bookmarks saved yet. Tap above or long-press any Ayah to bookmark it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(bookmarks, key = { it.globalNumber }) { bookmark ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    onOpenBookmark(bookmark.surahNumber, bookmark.ayahNumberInSurah)
                                    onDismiss()
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "${bookmark.surahEnglishName} (${bookmark.surahNumber}:${bookmark.ayahNumberInSurah})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(
                                        text = bookmark.arabicPreview,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 18.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Right,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
