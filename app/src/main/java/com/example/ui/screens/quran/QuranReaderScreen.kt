package com.example.ui.screens.quran

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.AudioPlaybackState
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.DownloadState
import com.example.domain.model.MushafBookTheme
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.QuranReadingLayout
import com.example.domain.model.QuranReciter
import com.example.domain.model.QuranRepeatMode
import com.example.domain.model.QuranTextUtils
import com.example.notifications.ActiveAdhanPlayback
import com.example.ui.components.AnimatedActiveAdhanStatusPill
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.CreamWhite
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuranReaderScreen(
    uiState: QuranUiState,
    onBack: () -> Unit,
    onClearPendingScroll: (Long) -> Unit,
    onUpdateLastRead: (surahNumber: Int, ayahNumber: Int, surahName: String, pageNumber: Int?) -> Unit,
    onOpenLanguageLibrary: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onSetReadingLayout: (QuranReadingLayout) -> Unit,
    onSetMushafBookTheme: (MushafBookTheme) -> Unit = {},
    onSetDisplayMode: (QuranDisplayMode) -> Unit,
    onSelectSingleTranslation: (String) -> Unit,
    onToggleMultiTranslation: (String, Boolean) -> Unit,
    onSetArabicFontSize: (Float) -> Unit,
    onSetTranslationFontSize: (Float) -> Unit,
    onSelectReciter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onInspectAyah: (AyahDisplayItem) -> Unit = {},
    onDownloadAppLanguageTranslation: () -> Unit = {},
    onToggleBookmark: (AyahDisplayItem, String) -> Unit,
    onOpenSurah: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onNavigateNextSurah: () -> Unit,
    onNavigatePreviousSurah: () -> Unit,
    onOpenMushafPage: (pageNumber: Int) -> Unit,
    onOpenJuz: (juzNumber: Int) -> Unit,
    onMushafPageSettled: (Int) -> Unit,
    onSelectMushafAyah: (AyahDisplayItem?) -> Unit,
    onSyncToPlayingAyah: (Int) -> Unit,
    onPlayAyah: (AyahDisplayItem) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextAyah: () -> Unit,
    onPreviousAyah: () -> Unit,
    onStopAudio: () -> Unit,
    onRetryAudio: () -> Unit,
    onSetRepeatMode: (QuranRepeatMode, Int?, Int?) -> Unit,
    onDownloadSurahAudio: (QuranReciter, Int) -> Unit,
    onDeleteSurahAudio: (String, Int) -> Unit,
    onImmersiveModeChange: (Boolean) -> Unit = {},
    activeAdhanPlayback: ActiveAdhanPlayback? = null,
    onReopenActiveAdhan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val surah = uiState.activeSurah
    val readingLayout = uiState.settings.readingLayout
    val ayahs = uiState.readerAyahs
    val listState = rememberLazyListState()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showRepeatDialog by remember { mutableStateOf(false) }

    val reciter = QuranCatalog.reciterById(uiState.settings.selectedReciterId)
    val surahAudioKey = surah?.let { "${reciter.id}_${it.surahNumber}" }.orEmpty()
    val isSurahAudioDownloaded = uiState.downloadedAudioKeys.contains(surahAudioKey)
    val surahDownloadState = uiState.surahAudioDownloadStates[surahAudioKey] ?: DownloadState.Idle

    // Only notify ViewModel when the playing Ayah ITSELF changes (never when user swipes Surahs)
    LaunchedEffect(uiState.playbackState.activeGlobalAyah) {
        val activeGlobal = uiState.playbackState.activeGlobalAyah ?: return@LaunchedEffect
        onSyncToPlayingAyah(activeGlobal)
    }

    // Auto-scroll to playing Ayah ONLY when the currently displayed Surah matches the playing Surah
    LaunchedEffect(uiState.playbackState.activeGlobalAyah, readingLayout, surah?.surahNumber) {
        val activeGlobal = uiState.playbackState.activeGlobalAyah ?: return@LaunchedEffect
        val activeAudioSurah = uiState.playbackState.activeSurahNumber ?: return@LaunchedEffect
        if (readingLayout == QuranReadingLayout.SCROLLING &&
            surah?.surahNumber == activeAudioSurah &&
            ayahs.firstOrNull()?.surahNumber == activeAudioSurah
        ) {
            val ayahIdx = ayahs.indexOfFirst { it.globalNumber == activeGlobal }
            if (ayahIdx >= 0) {
                val targetLazyIdx = ayahIdx + 1
                val isVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == targetLazyIdx }
                if (!isVisible) {
                    listState.animateScrollToItem(targetLazyIdx)
                }
            }
        }
    }

    // Scrolling mode: apply scroll target ONLY after the matching Surah's Ayahs are loaded
    LaunchedEffect(
        uiState.pendingScrollTarget?.requestId,
        readingLayout,
        surah?.surahNumber,
        ayahs.firstOrNull()?.surahNumber
    ) {
        if (readingLayout != QuranReadingLayout.SCROLLING) return@LaunchedEffect
        val target = uiState.pendingScrollTarget ?: return@LaunchedEffect
        val loadedSurahNum = ayahs.firstOrNull()?.surahNumber
        if (surah?.surahNumber == target.surahNumber &&
            loadedSurahNum == target.surahNumber &&
            ayahs.isNotEmpty()
        ) {
            val idx = ayahs.indexOfFirst { it.ayahNumberInSurah == target.ayahNumber }
            if (target.ayahNumber <= 1 || idx <= 0) {
                listState.scrollToItem(0, 0)
            } else {
                listState.scrollToItem(idx + 1, 0)
            }
            onClearPendingScroll(target.requestId)
        }
    }

    // Track last read Ayah during continuous scrolling (strictly scoped to the active Surah)
    val firstVisibleAyahItem by remember(ayahs) {
        derivedStateOf {
            val idx = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
            ayahs.getOrNull(idx)
        }
    }
    LaunchedEffect(
        firstVisibleAyahItem?.globalNumber,
        surah?.surahNumber,
        readingLayout,
        uiState.pendingScrollTarget?.requestId
    ) {
        val visibleItem = firstVisibleAyahItem
        if (readingLayout == QuranReadingLayout.SCROLLING &&
            surah != null &&
            visibleItem != null &&
            visibleItem.surahNumber == surah.surahNumber &&
            uiState.pendingScrollTarget == null
        ) {
            onUpdateLastRead(
                surah.surahNumber,
                visibleItem.ayahNumberInSurah,
                surah.englishName,
                visibleItem.page
            )
        }
    }

    val isImmersiveBookMode = readingLayout == QuranReadingLayout.MUSHAF_BOOK
    DisposableEffect(isImmersiveBookMode) {
        onImmersiveModeChange(isImmersiveBookMode)
        onDispose {
            onImmersiveModeChange(false)
        }
    }

    val currentMushafPageData = uiState.mushafPages[uiState.activeMushafPage]
    val activePageForHeader = if (readingLayout.isMushafPageBased) {
        uiState.activeMushafPage
    } else {
        firstVisibleAyahItem?.page ?: uiState.settings.lastReadPage
    }
    val activeJuzForHeader = if (readingLayout.isMushafPageBased) {
        currentMushafPageData?.juzNumber ?: 1
    } else {
        firstVisibleAyahItem?.juz ?: 1
    }

    if (isImmersiveBookMode) {
        QuranMushafBookReader(
            uiState = uiState,
            onBack = onBack,
            onPageSettled = onMushafPageSettled,
            onSelectLayout = onSetReadingLayout,
            onSelectBookTheme = onSetMushafBookTheme,
            onOpenNavigator = { showJumpDialog = true },
            onOpenSettings = { showSettingsSheet = true },
            onOpenLanguageLibrary = onOpenLanguageLibrary,
            onSearchQueryChange = onSearchQueryChange,
            onOpenSurah = onOpenSurah,
            onInspectAyah = onInspectAyah,
            onDownloadAppLanguageTranslation = onDownloadAppLanguageTranslation,
            onPlayAyah = onPlayAyah,
            onTogglePlayPause = onTogglePlayPause,
            onNextAyah = onNextAyah,
            onPreviousAyah = onPreviousAyah,
            onStopAudio = onStopAudio,
            onToggleBookmark = onToggleBookmark,
            modifier = modifier.fillMaxSize()
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .testTag("quran_reader_screen")
            ) {
            // Top Reader Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .displayCutoutPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reader_back_button")
                        ) {
                            Icon(
                                imageVector = VelichamIcons.ArrowLeft,
                                contentDescription = "Back to Surahs",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = surah?.let { "${it.surahNumber}. ${it.englishName}" } ?: "Surah",
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("reader_surah_title")
                                )
                                if (surah != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = surah.arabicName,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (surah != null) {
                                Text(
                                    text = "Juz $activeJuzForHeader · Page $activePageForHeader · ${surah.ayahCount} Ayahs",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (surah != null) {
                            IconButton(
                                onClick = { showJumpDialog = true },
                                modifier = Modifier.testTag("reader_jump_ayah_button")
                            ) {
                                Icon(
                                    imageVector = VelichamIcons.LocateFixed,
                                    contentDescription = "Navigate by Surah, Page, or Juz",
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            if (isSurahAudioDownloaded) {
                                IconButton(
                                    onClick = { onDeleteSurahAudio(reciter.id, surah.surahNumber) }
                                ) {
                                    Icon(
                                        imageVector = VelichamIcons.CheckCircle,
                                        contentDescription = "Surah audio downloaded offline (tap to delete)",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            } else if (surahDownloadState !is DownloadState.InProgress) {
                                IconButton(
                                    onClick = { onDownloadSurahAudio(reciter, surah.surahNumber) },
                                    modifier = Modifier.testTag("reader_download_audio_button")
                                ) {
                                    Icon(
                                        imageVector = VelichamIcons.DownloadCloud,
                                        contentDescription = "Download Surah audio offline",
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("reader_settings_button")
                        ) {
                            Icon(
                                imageVector = VelichamIcons.Sliders,
                                contentDescription = "Reader settings",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Mode Switch (Mushaf | Scrolling) + Quick Translation & Stream Actions
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedActiveAdhanStatusPill(
                            activePlayback = activeAdhanPlayback,
                            onClick = onReopenActiveAdhan,
                            pillTestTag = "quran_active_adhan_pill",
                            textTestTag = "quran_active_adhan_pill_text"
                        )

                        ReadingModeSwitchPill(
                            selectedLayout = readingLayout,
                            onSelectLayout = onSetReadingLayout
                        )

                        if (surah != null) {
                            val firstPlayableAyah = if (readingLayout == QuranReadingLayout.MUSHAF) {
                                currentMushafPageData?.ayahs?.firstOrNull() ?: ayahs.firstOrNull()
                            } else {
                                ayahs.firstOrNull()
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(enabled = firstPlayableAyah != null) {
                                            firstPlayableAyah?.let(onPlayAyah)
                                        }
                                        .testTag("reader_play_surah_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = VelichamIcons.Play,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isSurahAudioDownloaded) "Play Offline" else "Stream",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (surahDownloadState is DownloadState.InProgress) {
                        LinearProgressIndicator(
                            progress = { surahDownloadState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${reciter.name}: ${surahDownloadState.statusLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    } else if (surahDownloadState is DownloadState.Failed) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = surahDownloadState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Translation-language-aware status banner when meanings are enabled
            if (uiState.showMeanings &&
                !uiState.isTranslationLanguageDownloaded
            ) {
                val edition = uiState.catalogEditionForTranslationLanguage
                val dlState = edition?.let { uiState.translationDownloadStates[it.editionId] }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                        .testTag(
                            if (edition != null) {
                                "quran_translation_download_banner"
                            } else {
                                "quran_translation_unavailable_notice"
                            }
                        )
                ) {
                    if (edition != null) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.translation_quran_download_prompt,
                                        uiState.translationLanguage.nativeName
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                if (dlState !is DownloadState.InProgress) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = onDownloadAppLanguageTranslation,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("quran_download_app_language_button")
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.translation_quran_download_action,
                                                uiState.translationLanguage.nativeName
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (dlState is DownloadState.InProgress) {
                                LinearProgressIndicator(
                                    progress = { dlState.progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = stringResource(R.string.translation_quran_downloading),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else if (dlState is DownloadState.Failed) {
                                Text(
                                    text = dlState.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(
                                R.string.translation_quran_unavailable,
                                uiState.translationLanguage.nativeName
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Reader Viewport: Traditional Mushaf Mode OR Modern Continuous Scrolling Mode
            if (readingLayout == QuranReadingLayout.MUSHAF) {
                QuranMushafReader(
                    uiState = uiState,
                    onPageSettled = onMushafPageSettled,
                    onSelectAyah = onSelectMushafAyah,
                    onPlayAyah = onPlayAyah,
                    onToggleBookmark = onToggleBookmark,
                    onOpenPageNavigator = { showJumpDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                if (ayahs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    val hasPlayer = uiState.playbackState.activeGlobalAyah != null
                    val listBottomPadding = if (hasPlayer) {
                        12.dp
                    } else {
                        WindowInsets.navigationBars
                            .asPaddingValues()
                            .calculateBottomPadding() + LocalBottomNavOverlayHeight.current + 14.dp
                    }
                    val currentSurahNum = surah?.surahNumber ?: ayahs.first().surahNumber

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .surahSwipeNavigation(
                                enabled = surah != null,
                                canSwipePrevious = currentSurahNum > 1,
                                canSwipeNext = currentSurahNum < QuranCatalog.TOTAL_SURAHS,
                                onNavigateNext = onNavigateNextSurah,
                                onNavigatePrevious = onNavigatePreviousSurah
                            )
                            .testTag("reader_scrolling_viewport")
                    ) {
                        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("reader_ayah_list"),
                                contentPadding = PaddingValues(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = 14.dp,
                                    bottom = listBottomPadding
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Index 0: Surah Banner Header
                                if (surah != null) {
                                    item(key = "surah_header_${surah.surahNumber}") {
                                        ScrollingSurahHeaderCard(
                                            surahNumber = surah.surahNumber,
                                            arabicName = surah.arabicName,
                                            englishName = surah.englishName,
                                            englishMeaning = surah.englishMeaning,
                                            revelationType = surah.revelationType,
                                            ayahCount = surah.ayahCount
                                        )
                                    }
                                }

                                itemsIndexed(
                                    items = ayahs,
                                    key = { _, item ->
                                        "ayah_${item.surahNumber}_${item.ayahNumberInSurah}_${item.globalNumber}"
                                    }
                                ) { _, ayah ->
                                    val isPlayingThisAyah =
                                        uiState.playbackState.activeGlobalAyah == ayah.globalNumber &&
                                            uiState.playbackState.activeSurahNumber == ayah.surahNumber
                                    AyahReaderCard(
                                        ayah = ayah,
                                        arabicFontSizeSp = uiState.settings.arabicFontSizeSp,
                                        translationFontSizeSp = uiState.settings.translationFontSizeSp,
                                        isPlayingThisAyah = isPlayingThisAyah,
                                        isAudioPlaying = isPlayingThisAyah && uiState.playbackState.isPlaying,
                                        isAudioBuffering = isPlayingThisAyah && uiState.playbackState.isBuffering,
                                        onPlayPause = { onPlayAyah(ayah) },
                                        onToggleBookmark = {
                                            onToggleBookmark(
                                                ayah,
                                                surah?.englishName ?: "Surah ${ayah.surahNumber}"
                                            )
                                        }
                                    )
                                }

                                // Surah Continuation Footer (Previous / Next Surah)
                                if (surah != null) {
                                    item(key = "surah_footer_${surah.surahNumber}") {
                                        SurahContinuationFooter(
                                            surahNumber = surah.surahNumber,
                                            onPreviousSurah = onNavigatePreviousSurah,
                                            onNextSurah = onNavigateNextSurah
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Mini Audio Player Bar
            if (uiState.playbackState.activeGlobalAyah != null) {
                MiniAudioPlayerBar(
                    playbackState = uiState.playbackState,
                    onTogglePlayPause = onTogglePlayPause,
                    onPrevious = onPreviousAyah,
                    onNext = onNextAyah,
                    onStop = onStopAudio,
                    onRetry = onRetryAudio,
                    onOpenRepeatPicker = { showRepeatDialog = true }
                )
            }
        }
    }
    }

    if (showSettingsSheet) {
        ReaderSettingsSheet(
            uiState = uiState,
            onDismiss = { showSettingsSheet = false },
            onOpenAudioSettings = {
                showSettingsSheet = false
                onOpenAudioSettings()
            },
            onSetReadingLayout = onSetReadingLayout,
            onSetMushafBookTheme = onSetMushafBookTheme,
            onSetArabicFontSize = onSetArabicFontSize,
            onSetTranslationFontSize = onSetTranslationFontSize,
            onSelectReciter = onSelectReciter
        )
    }

    if (showJumpDialog && uiState.surahs.isNotEmpty()) {
        ReaderNavigatorDialog(
            surahs = uiState.surahs,
            juzSummaries = uiState.juzSummaries,
            currentSurahNumber = surah?.surahNumber ?: uiState.settings.lastReadSurah,
            currentPageNumber = activePageForHeader,
            currentJuzNumber = activeJuzForHeader,
            onDismiss = { showJumpDialog = false },
            onJumpSurahAyah = { sNum, aNum -> onOpenSurah(sNum, aNum) },
            onJumpPage = { pNum -> onOpenMushafPage(pNum) },
            onJumpJuz = { jNum -> onOpenJuz(jNum) }
        )
    }

    if (showRepeatDialog) {
        val activeSurahNumber = uiState.playbackState.activeSurahNumber ?: surah?.surahNumber ?: 1
        val maxAyahInActiveSurah = uiState.surahs
            .firstOrNull { it.surahNumber == activeSurahNumber }
            ?.ayahCount ?: (surah?.ayahCount ?: 1)
        AudioRepeatModeDialog(
            playbackState = uiState.playbackState,
            maxAyahInSurah = maxAyahInActiveSurah,
            onSelectMode = { mode, startAyah, endAyah ->
                onSetRepeatMode(mode, startAyah, endAyah)
                showRepeatDialog = false
            },
            onDismiss = { showRepeatDialog = false }
        )
    }
}

@Composable
private fun ReadingModeSwitchPill(
    selectedLayout: QuranReadingLayout,
    onSelectLayout: (QuranReadingLayout) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reading_mode_toggle")
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuranReadingLayout.entries.forEach { layout ->
                val isSelected = selectedLayout == layout
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) DeepEmerald else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "mode_pill_bg"
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) WarmGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "mode_pill_fg"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .clickable { onSelectLayout(layout) }
                        .padding(vertical = 8.dp)
                        .testTag("reading_layout_${layout.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (layout) {
                                QuranReadingLayout.MUSHAF_BOOK -> VelichamIcons.BookOpen
                                QuranReadingLayout.MUSHAF -> VelichamIcons.FileText
                                QuranReadingLayout.SCROLLING -> VelichamIcons.AudioLines
                            },
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = layout.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) CreamWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollingSurahHeaderCard(
    surahNumber: Int,
    arabicName: String,
    englishName: String,
    englishMeaning: String,
    revelationType: String,
    ayahCount: Int
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.16f)
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(DeepEmeraldDark, DeepEmerald, Color(0xFF072C21))
                )
            )
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "SURAH $surahNumber · ${revelationType.uppercase()} · $ayahCount AYAHS",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.1.sp,
                color = WarmGoldBright
            )
            Spacer(modifier = Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = arabicName,
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = CreamWhite
                )
            }
            Text(
                text = "$englishName — $englishMeaning",
                style = MaterialTheme.typography.titleMedium,
                color = CreamWhite.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun SurahContinuationFooter(
    surahNumber: Int,
    onPreviousSurah: () -> Unit,
    onNextSurah: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (surahNumber > 1) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onPreviousSurah)
                    .testTag("reader_prev_surah_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = VelichamIcons.ChevronLeft,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Previous Surah",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        if (surahNumber < QuranCatalog.TOTAL_SURAHS) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onNextSurah)
                    .testTag("reader_next_surah_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Next Surah",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = VelichamIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AyahReaderCard(
    ayah: AyahDisplayItem,
    arabicFontSizeSp: Float,
    translationFontSizeSp: Float,
    isPlayingThisAyah: Boolean,
    isAudioPlaying: Boolean,
    isAudioBuffering: Boolean,
    onPlayPause: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val cardShape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isPlayingThisAyah) 6.dp else 3.dp,
                shape = cardShape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.06f)
            )
            .testTag("ayah_card_${ayah.surahNumber}_${ayah.ayahNumberInSurah}"),
        shape = cardShape,
        color = if (isPlayingThisAyah) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surface
        }
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${ayah.surahNumber}:${ayah.ayahNumberInSurah}",
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Juz ${ayah.juz} · Page ${ayah.page}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ayah.isAudioDownloadedForReciter) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = VelichamIcons.CheckCircle,
                            contentDescription = "Audio downloaded offline",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("play_ayah_${ayah.surahNumber}_${ayah.ayahNumberInSurah}")
                    ) {
                        if (isAudioBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (isAudioPlaying) VelichamIcons.Pause else VelichamIcons.Play,
                                contentDescription = if (isAudioPlaying) "Pause Ayah" else "Play Ayah",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("bookmark_ayah_${ayah.surahNumber}_${ayah.ayahNumberInSurah}")
                    ) {
                        Icon(
                            imageVector = if (ayah.isBookmarked) VelichamIcons.BookmarkFilled else VelichamIcons.Bookmark,
                            contentDescription = if (ayah.isBookmarked) "Remove bookmark" else "Bookmark Ayah",
                            tint = if (ayah.isBookmarked) WarmGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Verified Arabic Uthmani Text (Strict RTL rendering with Amiri Quran typography)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = "${ayah.arabicText}${QuranTextUtils.ayahEndMarker(ayah.ayahNumberInSurah)}",
                    style = TextStyle(
                        fontFamily = AmiriQuranFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = arabicFontSizeSp.sp,
                        lineHeight = (arabicFontSizeSp * 1.95f).sp,
                        textDirection = TextDirection.Rtl
                    ),
                    textAlign = TextAlign.Right,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("arabic_text_${ayah.surahNumber}_${ayah.ayahNumberInSurah}")
                )
            }

            if (ayah.translations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ayah.translations.forEach { tr ->
                        val isRtl = tr.direction.equals("rtl", ignoreCase = true)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${tr.languageName} — ${tr.editionName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                Text(
                                    text = tr.translatedText,
                                    style = TextStyle(
                                        fontSize = translationFontSizeSp.sp,
                                        lineHeight = (translationFontSizeSp * 1.55f).sp,
                                        textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr
                                    ),
                                    textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                                    color = MaterialTheme.colorScheme.onSurface,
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

@Composable
private fun MiniAudioPlayerBar(
    playbackState: AudioPlaybackState,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onOpenRepeatPicker: () -> Unit
) {
    val bottomNavOverlay = LocalBottomNavOverlayHeight.current
    val shape = RoundedCornerShape(24.dp)

    val repeatBadgeText = when (playbackState.repeatMode) {
        QuranRepeatMode.CONTINUOUS_SURAH -> "Surah"
        QuranRepeatMode.REPEAT_AYAH -> "Repeat Ayah"
        QuranRepeatMode.REPEAT_RANGE -> {
            val s = playbackState.repeatRangeStartAyah
            val e = playbackState.repeatRangeEndAyah
            if (s != null && e != null) "Loop $s-$e" else "Range"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = if (bottomNavOverlay > 0.dp) bottomNavOverlay else 10.dp
            )
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.24f),
                spotColor = DeepEmeraldDark.copy(alpha = 0.32f)
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(DeepEmeraldDark, DeepEmerald, Color(0xFF072C21))
                )
            )
            .testTag("mini_audio_player")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (playbackState.errorMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = playbackState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGoldBright,
                        modifier = Modifier.weight(1f)
                    )
                    if (playbackState.canRetry) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = WarmGold,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onRetry)
                                .testTag("audio_retry_button")
                        ) {
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = DeepEmeraldDark,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${playbackState.activeSurahName} · Ayah ${playbackState.activeAyahInSurah ?: ""}",
                            style = MaterialTheme.typography.titleMedium,
                            color = CreamWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = WarmGold.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (playbackState.isPlayingOfflineFile) "Offline" else "Stream",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGoldBright,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = playbackState.reciterName,
                            style = MaterialTheme.typography.bodySmall,
                            color = CreamWhite.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = if (playbackState.repeatMode != QuranRepeatMode.CONTINUOUS_SURAH) {
                                WarmGold.copy(alpha = 0.28f)
                            } else {
                                CreamWhite.copy(alpha = 0.12f)
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onOpenRepeatPicker)
                                .testTag("audio_repeat_mode_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (playbackState.repeatMode == QuranRepeatMode.REPEAT_AYAH) {
                                        VelichamIcons.RepeatOne
                                    } else {
                                        VelichamIcons.Repeat
                                    },
                                    contentDescription = "Repeat mode",
                                    tint = if (playbackState.repeatMode != QuranRepeatMode.CONTINUOUS_SURAH) {
                                        WarmGoldBright
                                    } else {
                                        CreamWhite.copy(alpha = 0.85f)
                                    },
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = repeatBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (playbackState.repeatMode != QuranRepeatMode.CONTINUOUS_SURAH) {
                                        WarmGoldBright
                                    } else {
                                        CreamWhite.copy(alpha = 0.85f)
                                    }
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevious) {
                        Icon(
                            imageVector = VelichamIcons.SkipBack,
                            contentDescription = "Previous Ayah",
                            tint = CreamWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = WarmGold,
                        modifier = Modifier.size(40.dp)
                    ) {
                        IconButton(onClick = onTogglePlayPause) {
                            if (playbackState.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = DeepEmeraldDark
                                )
                            } else {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) VelichamIcons.Pause else VelichamIcons.Play,
                                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                    tint = DeepEmeraldDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onNext) {
                        Icon(
                            imageVector = VelichamIcons.SkipForward,
                            contentDescription = "Next Ayah",
                            tint = CreamWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onStop) {
                        Icon(
                            imageVector = VelichamIcons.Close,
                            contentDescription = "Stop audio",
                            tint = CreamWhite.copy(alpha = 0.75f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            if (playbackState.durationMs > 0L || playbackState.isPlaying || playbackState.isBuffering) {
                val safeDuration = playbackState.durationMs.coerceAtLeast(1L)
                val progressFraction = (playbackState.currentPositionMs.toFloat() / safeDuration.toFloat())
                    .coerceIn(0f, 1f)
                Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progressFraction },
                    color = WarmGoldBright,
                    trackColor = CreamWhite.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .testTag("mini_audio_progress_bar")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatAudioTimeMs(playbackState.currentPositionMs),
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = CreamWhite.copy(alpha = 0.68f)
                    )
                    Text(
                        text = if (playbackState.durationMs > 0L) {
                            formatAudioTimeMs(playbackState.durationMs)
                        } else {
                            "--:--"
                        },
                        style = TextStyle(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = CreamWhite.copy(alpha = 0.68f)
                    )
                }
            }
        }
    }
}

private fun formatAudioTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(java.util.Locale.ENGLISH, "%02d:%02d", mins, secs)
}

@Composable
private fun AudioRepeatModeDialog(
    playbackState: AudioPlaybackState,
    maxAyahInSurah: Int,
    onSelectMode: (QuranRepeatMode, Int?, Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val activeAyah = (playbackState.activeAyahInSurah ?: 1).coerceIn(1, maxAyahInSurah.coerceAtLeast(1))
    var selectedMode by remember { mutableStateOf(playbackState.repeatMode) }
    var startText by remember {
        mutableStateOf((playbackState.repeatRangeStartAyah ?: activeAyah).toString())
    }
    var endText by remember {
        mutableStateOf(
            (playbackState.repeatRangeEndAyah ?: minOf(activeAyah + 4, maxAyahInSurah.coerceAtLeast(1))).toString()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Recitation Playback Mode",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuranRepeatMode.entries.forEach { mode ->
                    val isSelected = selectedMode == mode
                    val subtitle = when (mode) {
                        QuranRepeatMode.CONTINUOUS_SURAH -> "Plays consecutive Ayahs seamlessly through the Surah"
                        QuranRepeatMode.REPEAT_AYAH -> "Repeats the current Ayah continuously"
                        QuranRepeatMode.REPEAT_RANGE -> "Loops a chosen Ayah range (1–$maxAyahInSurah)"
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedMode = mode }
                            .testTag("repeat_option_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = VelichamIcons.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedMode == QuranRepeatMode.REPEAT_RANGE) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = startText,
                            onValueChange = { value ->
                                if (value.all { it.isDigit() } && value.length <= 3) {
                                    startText = value
                                }
                            },
                            label = { Text("Start Ayah") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("repeat_range_start_input")
                        )
                        OutlinedTextField(
                            value = endText,
                            onValueChange = { value ->
                                if (value.all { it.isDigit() } && value.length <= 3) {
                                    endText = value
                                }
                            },
                            label = { Text("End Ayah") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("repeat_range_end_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startVal = startText.toIntOrNull()?.coerceIn(1, maxAyahInSurah.coerceAtLeast(1))
                    val endVal = endText.toIntOrNull()?.coerceIn(1, maxAyahInSurah.coerceAtLeast(1))
                    onSelectMode(selectedMode, startVal, endVal)
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
