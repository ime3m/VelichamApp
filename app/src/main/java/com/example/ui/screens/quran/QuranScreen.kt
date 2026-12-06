package com.example.ui.screens.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.quran.db.SurahEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.JuzSummary
import com.example.domain.model.QuranCatalog
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import com.example.notifications.ActiveAdhanPlayback
import com.example.ui.components.AnimatedActiveAdhanStatusPill
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright

private enum class IndexBrowseTab(val label: String) {
    SURAHS("Surahs"),
    JUZ("Juz")
}

@Composable
fun QuranScreen(
    modifier: Modifier = Modifier,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    translationLanguage: TranslationLanguage = TranslationLanguageCatalog.ENGLISH,
    initialOpenRequest: Pair<Int, Int>? = null,
    onConsumeInitialOpenRequest: () -> Unit = {},
    onImmersiveModeChange: (Boolean) -> Unit = {},
    activeAdhanPlayback: ActiveAdhanPlayback? = null,
    onReopenActiveAdhan: () -> Unit = {},
    quranViewModel: QuranViewModel = viewModel()
) {
    val uiState by quranViewModel.uiState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var promptedMediaNotif by remember { mutableStateOf(false) }
    val mediaNotifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val playAyahWithNotifPrompt = remember(quranViewModel, context) {
        { ayah: com.example.domain.model.AyahDisplayItem ->
            if (!promptedMediaNotif && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    promptedMediaNotif = true
                    mediaNotifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            quranViewModel.playAyah(ayah)
        }
    }

    androidx.compose.runtime.LaunchedEffect(initialOpenRequest) {
        if (initialOpenRequest != null) {
            quranViewModel.openSurah(initialOpenRequest.first, initialOpenRequest.second)
            onConsumeInitialOpenRequest()
        }
    }

    androidx.compose.runtime.LaunchedEffect(uiState.subPage) {
        if (uiState.subPage != QuranSubPage.READER) {
            onImmersiveModeChange(false)
        }
    }

    when (uiState.subPage) {
        QuranSubPage.INDEX -> QuranIndexView(
            uiState = uiState,
            onOpenSurah = { surahNum, ayahNum -> quranViewModel.openSurah(surahNum, ayahNum) },
            onOpenPage = { pageNum -> quranViewModel.openMushafPage(pageNum) },
            onOpenJuz = { juzNum -> quranViewModel.openJuz(juzNum) },
            onOpenBookMode = { quranViewModel.openMushafBookAtLastRead() },
            onSearchQueryChange = quranViewModel::onSearchQueryChange,
            onOpenBookmarks = { quranViewModel.navigateToSubPage(QuranSubPage.BOOKMARKS) },
            onOpenAudioSettings = { quranViewModel.navigateToSubPage(QuranSubPage.AUDIO_SETTINGS) },
            onRetryInit = quranViewModel::initializeArabicQuran,
            activeAdhanPlayback = activeAdhanPlayback,
            onReopenActiveAdhan = onReopenActiveAdhan,
            modifier = modifier
        )

        QuranSubPage.READER -> QuranReaderScreen(
            uiState = uiState,
            onBack = { quranViewModel.navigateBackToIndex() },
            onClearPendingScroll = quranViewModel::clearPendingScrollTarget,
            onUpdateLastRead = quranViewModel::updateLastReadPosition,
            onOpenLanguageLibrary = { quranViewModel.navigateToSubPage(QuranSubPage.LANGUAGE_LIBRARY) },
            onOpenAudioSettings = { quranViewModel.navigateToSubPage(QuranSubPage.AUDIO_SETTINGS) },
            onSetReadingLayout = quranViewModel::setReadingLayout,
            onSetMushafBookTheme = quranViewModel::setMushafBookTheme,
            onSetDisplayMode = quranViewModel::setDisplayMode,
            onSelectSingleTranslation = quranViewModel::useTranslationInReader,
            onToggleMultiTranslation = quranViewModel::toggleTranslationInReader,
            onSetArabicFontSize = quranViewModel::setArabicFontSize,
            onSetTranslationFontSize = quranViewModel::setTranslationFontSize,
            onSelectReciter = quranViewModel::selectReciter,
            onSearchQueryChange = quranViewModel::onSearchQueryChange,
            onInspectAyah = quranViewModel::loadTranslationsForAyahInspector,
            onDownloadAppLanguageTranslation = quranViewModel::downloadAppLanguageTranslation,
            onToggleBookmark = quranViewModel::toggleBookmark,
            onOpenSurah = { surahNum, ayahNum -> quranViewModel.openSurah(surahNum, ayahNum) },
            onNavigateNextSurah = { quranViewModel.navigateToNextSurah() },
            onNavigatePreviousSurah = { quranViewModel.navigateToPreviousSurah() },
            onOpenMushafPage = { pageNum -> quranViewModel.openMushafPage(pageNum) },
            onOpenJuz = { juzNum -> quranViewModel.openJuz(juzNum) },
            onMushafPageSettled = quranViewModel::onMushafPageSettled,
            onSelectMushafAyah = quranViewModel::selectMushafAyah,
            onSyncToPlayingAyah = quranViewModel::syncReaderToPlayingAyah,
            onPlayAyah = playAyahWithNotifPrompt,
            onTogglePlayPause = quranViewModel::toggleAudioPlayPause,
            onNextAyah = quranViewModel::playNextAyah,
            onPreviousAyah = quranViewModel::playPreviousAyah,
            onStopAudio = quranViewModel::stopAudio,
            onRetryAudio = quranViewModel::retryAudioPlayback,
            onSetRepeatMode = quranViewModel::setRepeatMode,
            onDownloadSurahAudio = { reciter, surahNum ->
                quranViewModel.downloadSurahAudio(surahNum, reciter)
            },
            onDeleteSurahAudio = quranViewModel::deleteSurahAudio,
            onImmersiveModeChange = onImmersiveModeChange,
            activeAdhanPlayback = activeAdhanPlayback,
            onReopenActiveAdhan = onReopenActiveAdhan,
            modifier = modifier
        )

        QuranSubPage.LANGUAGE_LIBRARY -> QuranLanguageLibraryScreen(
            uiState = uiState,
            onBack = { quranViewModel.navigateBackToIndex() },
            onDownload = quranViewModel::downloadTranslation,
            onDelete = quranViewModel::deleteTranslation,
            onUseInReader = { editionId ->
                quranViewModel.useTranslationInReader(editionId)
                quranViewModel.openSurah(
                    uiState.settings.lastReadSurah,
                    uiState.settings.lastReadAyah
                )
            },
            appLanguage = appLanguage,
            translationLanguage = translationLanguage,
            modifier = modifier
        )

        QuranSubPage.BOOKMARKS -> QuranBookmarksScreen(
            uiState = uiState,
            onBack = { quranViewModel.navigateBackToIndex() },
            onOpenBookmark = { s, a -> quranViewModel.openSurah(s, a) },
            onDeleteBookmark = quranViewModel::removeBookmark,
            modifier = modifier
        )

        QuranSubPage.AUDIO_SETTINGS -> QuranAudioSettingsScreen(
            uiState = uiState,
            onBack = { quranViewModel.navigateBackToIndex() },
            onSelectReciter = { reciter -> quranViewModel.selectReciter(reciter.id) },
            onDownloadSurahAudio = { reciter, surahNum ->
                quranViewModel.downloadSurahAudio(surahNum, reciter)
            },
            onDeleteSurahAudio = quranViewModel::deleteSurahAudio,
            onDeleteAllAudio = quranViewModel::deleteAllAudio,
            modifier = modifier
        )
    }
}

@Composable
private fun QuranIndexView(
    uiState: QuranUiState,
    onOpenSurah: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onOpenPage: (pageNumber: Int) -> Unit,
    onOpenJuz: (juzNumber: Int) -> Unit,
    onOpenBookMode: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onRetryInit: () -> Unit,
    activeAdhanPlayback: ActiveAdhanPlayback? = null,
    onReopenActiveAdhan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showJumpDialog by remember { mutableStateOf(false) }
    var browseTab by remember { mutableStateOf(IndexBrowseTab.SURAHS) }

    val filteredSurahs = remember(uiState.surahs, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.surahs
        } else {
            uiState.surahs.filter {
                it.englishName.lowercase().contains(q) ||
                    it.englishMeaning.lowercase().contains(q) ||
                    it.arabicName.contains(q) ||
                    it.surahNumber.toString() == q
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
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("quran_screen")
        ) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Noble Quran",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Arabic Uthmani · 114 Surahs · 6,236 Ayahs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = VelichamIcons.CheckCircle,
                                contentDescription = "Arabic offline",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                AnimatedActiveAdhanStatusPill(
                    activePlayback = activeAdhanPlayback,
                    onClick = onReopenActiveAdhan,
                    pillTestTag = "quran_active_adhan_pill",
                    textTestTag = "quran_active_adhan_pill_text",
                    modifier = Modifier.padding(top = 10.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Quick action pills (borderless tonal surfaces)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuranQuickPill(
                        icon = VelichamIcons.BookOpen,
                        label = "Book Mode",
                        onClick = onOpenBookMode,
                        modifier = Modifier.testTag("open_mushaf_book_chip")
                    )
                    QuranQuickPill(
                        icon = VelichamIcons.AudioLines,
                        label = "Audio",
                        onClick = onOpenAudioSettings,
                        modifier = Modifier.testTag("open_audio_settings_chip")
                    )
                    QuranQuickPill(
                        icon = VelichamIcons.Bookmark,
                        label = "Bookmarks (${uiState.bookmarks.size})",
                        onClick = onOpenBookmarks,
                        modifier = Modifier.testTag("open_bookmarks_chip")
                    )
                    QuranQuickPill(
                        icon = VelichamIcons.LocateFixed,
                        label = "Jump",
                        onClick = { showJumpDialog = true },
                        modifier = Modifier.testTag("jump_surah_ayah_chip")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Last-read gradient hero card
                val heroShape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 10.dp,
                            shape = heroShape,
                            ambientColor = DeepEmeraldDark.copy(alpha = 0.18f),
                            spotColor = DeepEmeraldDark.copy(alpha = 0.24f)
                        )
                        .clip(heroShape)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(DeepEmeraldDark, DeepEmerald, Color(0xFF072C21))
                            )
                        )
                        .clickable {
                            onOpenSurah(uiState.settings.lastReadSurah, uiState.settings.lastReadAyah)
                        }
                        .testTag("continue_reading_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(WarmGold.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = VelichamIcons.BookOpen,
                                    contentDescription = null,
                                    tint = WarmGoldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "CONTINUE READING · ${uiState.settings.readingLayout.label.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 1.2.sp,
                                    color = WarmGoldBright
                                )
                                Text(
                                    text = "${uiState.settings.lastReadSurah}. ${uiState.settings.lastReadSurahName} · Ayah ${uiState.settings.lastReadAyah} · Page ${uiState.settings.lastReadPage}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CreamWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = WarmGold.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Resume",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = WarmGoldBright,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Borderless tonal Search bar
                TextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 2.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .testTag("quran_search_input"),
                    placeholder = {
                        Text("Search Surah, Arabic, or translations...")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = VelichamIcons.Search,
                            contentDescription = "Search Quran",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (uiState.isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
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
                    shape = RoundedCornerShape(20.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    )
                )
            }

            // Content body
            when {
                uiState.initError != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = uiState.initError,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onRetryInit,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("Retry Loading Quran")
                            }
                        }
                    }
                }

                !uiState.isArabicReady && uiState.surahs.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Preparing verified Uthmani Quran (114 Surahs, 6,236 Ayahs)...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> {
                    if (uiState.searchQuery.isBlank()) {
                        // Surahs (114) | Juz (30) Switch
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.68f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IndexBrowseTab.entries.forEach { tab ->
                                    val selected = browseTab == tab
                                    val countLabel = if (tab == IndexBrowseTab.SURAHS) {
                                        "${tab.label} (${QuranCatalog.TOTAL_SURAHS})"
                                    } else {
                                        "${tab.label} (${QuranCatalog.TOTAL_JUZS})"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { browseTab = tab }
                                            .testTag("index_tab_${tab.name.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = countLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val navBottomPadding = WindowInsets.navigationBars
                        .asPaddingValues()
                        .calculateBottomPadding() + LocalBottomNavOverlayHeight.current + 14.dp
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("surah_list"),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 4.dp,
                            bottom = navBottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.searchQuery.isBlank() && browseTab == IndexBrowseTab.JUZ) {
                            items(uiState.juzSummaries, key = { "juz_${it.juzNumber}" }) { juz ->
                                JuzRowCard(
                                    juz = juz,
                                    onClick = { onOpenJuz(juz.juzNumber) }
                                )
                            }
                        } else if (filteredSurahs.isNotEmpty()) {
                            if (uiState.searchQuery.isNotBlank()) {
                                item {
                                    Text(
                                        text = "Matching Surahs (${filteredSurahs.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            items(filteredSurahs, key = { it.surahNumber }) { surah ->
                                val hasOfflineAudio = uiState.downloadedAudioKeys.contains(
                                    "${uiState.settings.selectedReciterId}_${surah.surahNumber}"
                                )
                                SurahRowCard(
                                    surah = surah,
                                    hasOfflineAudio = hasOfflineAudio,
                                    onClick = { onOpenSurah(surah.surahNumber, 1) }
                                )
                            }
                        }

                        if (uiState.searchQuery.trim().length >= 2 && uiState.ayahSearchHits.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Matching Verses (${uiState.ayahSearchHits.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(
                                uiState.ayahSearchHits,
                                key = { "hit_${it.globalNumber}_${it.matchedEditionName ?: "ar"}" }
                            ) { hit ->
                                val hitShape = RoundedCornerShape(20.dp)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(
                                            elevation = 3.dp,
                                            shape = hitShape,
                                            ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
                                        )
                                        .clip(hitShape)
                                        .clickable { onOpenSurah(hit.surahNumber, hit.ayahNumberInSurah) },
                                    shape = hitShape,
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "${hit.surahEnglishName} (${hit.surahNumber}:${hit.ayahNumberInSurah})" +
                                                (hit.matchedEditionName?.let { " · $it" } ?: ""),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                            Text(
                                                text = hit.arabicText,
                                                fontFamily = AmiriFontFamily,
                                                fontSize = 20.sp,
                                                lineHeight = 34.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth(),
                                                textAlign = TextAlign.Right
                                            )
                                        }
                                        if (!hit.matchedTranslationText.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = hit.matchedTranslationText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (uiState.searchQuery.trim().length >= 2 &&
                            filteredSurahs.isEmpty() &&
                            !uiState.isSearching
                        ) {
                            item {
                                Text(
                                    text = "No matching Surahs or offline verses found for \"${uiState.searchQuery}\".",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJumpDialog && uiState.surahs.isNotEmpty()) {
        ReaderNavigatorDialog(
            surahs = uiState.surahs,
            juzSummaries = uiState.juzSummaries,
            currentSurahNumber = uiState.settings.lastReadSurah,
            currentPageNumber = uiState.settings.lastReadPage,
            currentJuzNumber = 1,
            onDismiss = { showJumpDialog = false },
            onJumpSurahAyah = { surahNum, ayahNum -> onOpenSurah(surahNum, ayahNum) },
            onJumpPage = { pageNum -> onOpenPage(pageNum) },
            onJumpJuz = { juzNum -> onOpenJuz(juzNum) }
        )
    }
}

@Composable
private fun QuranQuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SurahRowCard(
    surah: SurahEntity,
    hasOfflineAudio: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.07f)
            )
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("surah_row_${surah.surahNumber}"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = surah.surahNumber.toString(),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = surah.englishName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasOfflineAudio) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = VelichamIcons.CheckCircle,
                                contentDescription = "Surah audio offline",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = "${surah.englishMeaning} · ${surah.revelationType} · ${surah.ayahCount} Ayahs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = surah.arabicName,
                    fontFamily = AmiriFontFamily,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun JuzRowCard(
    juz: JuzSummary,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.05f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.07f)
            )
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("juz_row_${juz.juzNumber}"),
        shape = shape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = juz.juzNumber.toString(),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Juz ${juz.juzNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Starts at ${juz.startSurahEnglishName} ${juz.startSurahNumber}:${juz.startAyahNumber} · Page ${juz.startPage}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = juz.startSurahArabicName,
                    fontFamily = AmiriFontFamily,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
