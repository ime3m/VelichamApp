package com.example.ui.screens.quran

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.MushafPageData
import com.example.domain.model.MushafSurahSection
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.QuranTextUtils
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.AmiriQuranFontFamily
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepEmeraldDark
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldBright
import com.example.ui.theme.WarmGoldMuted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun QuranMushafReader(
    uiState: QuranUiState,
    onPageSettled: (Int) -> Unit,
    onSelectAyah: (AyahDisplayItem?) -> Unit,
    onPlayAyah: (AyahDisplayItem) -> Unit,
    onToggleBookmark: (AyahDisplayItem, String) -> Unit,
    onOpenPageNavigator: () -> Unit,
    onOpenTranslationSelector: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetIndex = (uiState.activeMushafPage - 1).coerceIn(0, QuranCatalog.TOTAL_MUSHAF_PAGES - 1)
    val pagerState = rememberPagerState(
        initialPage = targetIndex,
        pageCount = { QuranCatalog.TOTAL_MUSHAF_PAGES }
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.activeMushafPage) {
        val desiredIdx = (uiState.activeMushafPage - 1).coerceIn(0, QuranCatalog.TOTAL_MUSHAF_PAGES - 1)
        if (pagerState.currentPage != desiredIdx) {
            pagerState.scrollToPage(desiredIdx)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                onPageSettled(settled + 1)
            }
    }

    val currentPageNumber = pagerState.currentPage + 1
    val currentPageData = uiState.mushafPages[currentPageNumber]
    val selectedAyah = remember(currentPageData, uiState.highlightedAyahGlobal) {
        val targetGlobal = uiState.highlightedAyahGlobal ?: return@remember null
        currentPageData?.ayahs?.firstOrNull { it.globalNumber == targetGlobal }
    }

    val hasPlayer = uiState.playbackState.activeGlobalAyah != null
    val bottomClearance = if (hasPlayer) {
        10.dp
    } else {
        WindowInsets.navigationBars
            .asPaddingValues()
            .calculateBottomPadding() + LocalBottomNavOverlayHeight.current + 10.dp
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("mushaf_reader_container")
    ) {
        // Authentic RTL Pager (Page 1 at right; swipe left-to-right to advance to Page 2..604)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    key = { pageIdx -> pageIdx + 1 },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("mushaf_pager")
                ) { pageIdx ->
                    val pageNumber = pageIdx + 1
                    val pageData = uiState.mushafPages[pageNumber]
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        MushafPageViewport(
                            pageNumber = pageNumber,
                            pageData = pageData,
                            arabicFontSizeSp = uiState.settings.arabicFontSizeSp,
                            translationFontSizeSp = uiState.settings.translationFontSizeSp,
                            showTranslationsPanel = uiState.settings.displayMode != QuranDisplayMode.ARABIC_ONLY,
                            playingGlobalAyah = uiState.playbackState.activeGlobalAyah,
                            isAudioPlaying = uiState.playbackState.isPlaying,
                            isAudioBuffering = uiState.playbackState.isBuffering,
                            highlightedGlobalAyah = uiState.highlightedAyahGlobal,
                            onSelectAyah = onSelectAyah,
                            onPlayAyah = onPlayAyah,
                            onToggleBookmark = { ayah ->
                                val sName = pageData?.surahSections
                                    ?.firstOrNull { it.surahNumber == ayah.surahNumber }
                                    ?.surahEnglishName
                                    ?: "Surah ${ayah.surahNumber}"
                                onToggleBookmark(ayah, sName)
                            }
                        )
                    }
                }
            }

            // Selected Ayah Floating Action Pill
            this@Column.AnimatedVisibility(
                visible = selectedAyah != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                selectedAyah?.let { ayah ->
                    val surahName = currentPageData?.surahSections
                        ?.firstOrNull { it.surahNumber == ayah.surahNumber }
                        ?.surahEnglishName
                        ?: "Surah ${ayah.surahNumber}"
                    val isPlayingThis = uiState.playbackState.activeGlobalAyah == ayah.globalNumber
                    MushafAyahQuickBar(
                        ayah = ayah,
                        surahName = surahName,
                        isPlayingThisAyah = isPlayingThis,
                        isAudioPlaying = isPlayingThis && uiState.playbackState.isPlaying,
                        isAudioBuffering = isPlayingThis && uiState.playbackState.isBuffering,
                        hasTranslationsDownloaded = uiState.downloadedPackages.isNotEmpty(),
                        onPlayPause = { onPlayAyah(ayah) },
                        onToggleBookmark = { onToggleBookmark(ayah, surahName) },
                        onOpenTranslation = onOpenTranslationSelector,
                        onDismiss = { onSelectAyah(null) }
                    )
                }
            }
        }

        // Mushaf Page Footer & Navigation Controls
        MushafPageFooterBar(
            currentPage = currentPageNumber,
            juzNumber = currentPageData?.juzNumber ?: 1,
            onPrevPage = {
                if (pagerState.currentPage > 0) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                }
            },
            onNextPage = {
                if (pagerState.currentPage < QuranCatalog.TOTAL_MUSHAF_PAGES - 1) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            onTapPagePill = onOpenPageNavigator,
            modifier = Modifier.padding(bottom = bottomClearance)
        )
    }
}

@Composable
private fun MushafPageViewport(
    pageNumber: Int,
    pageData: MushafPageData?,
    arabicFontSizeSp: Float,
    translationFontSizeSp: Float,
    showTranslationsPanel: Boolean,
    playingGlobalAyah: Int?,
    isAudioPlaying: Boolean,
    isAudioBuffering: Boolean,
    highlightedGlobalAyah: Int?,
    onSelectAyah: (AyahDisplayItem?) -> Unit,
    onPlayAyah: (AyahDisplayItem) -> Unit,
    onToggleBookmark: (AyahDisplayItem) -> Unit
) {
    if (pageData == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp))
        }
        return
    }

    val scrollState = rememberScrollState()
    val pageShape = RoundedCornerShape(24.dp)
    val frameOutlineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.38f)
    val innerOutlineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("mushaf_page_$pageNumber"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Authentic Madani Mushaf Parchment Page Frame
        Surface(
            shape = pageShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 5.dp,
                    shape = pageShape,
                    ambientColor = DeepEmeraldDark.copy(alpha = 0.08f),
                    spotColor = DeepEmeraldDark.copy(alpha = 0.10f)
                )
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Fine double-hairline Madani Mushaf ornament border
                Canvas(modifier = Modifier.matchParentSize()) {
                    val outerInset = 7.dp.toPx()
                    val innerInset = 11.dp.toPx()
                    val outerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    val innerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())

                    drawRoundRect(
                        color = frameOutlineColor,
                        topLeft = Offset(outerInset, outerInset),
                        size = Size(size.width - outerInset * 2, size.height - outerInset * 2),
                        cornerRadius = outerRadius,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawRoundRect(
                        color = innerOutlineColor,
                        topLeft = Offset(innerInset, innerInset),
                        size = Size(size.width - innerInset * 2, size.height - innerInset * 2),
                        cornerRadius = innerRadius,
                        style = Stroke(width = 0.6.dp.toPx())
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    // Page Top Header: Juz on Left, Surah Arabic Name on Right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Juz ${pageData.juzNumber}",
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = pageData.primarySurahEnglishName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = pageData.primarySurahArabicName,
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = frameOutlineColor.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Surah Sections within this authentic page
                    pageData.surahSections.forEachIndexed { idx, section ->
                        if (idx > 0) {
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                        if (section.showSurahHeader) {
                            MushafSurahHeaderOrnament(section = section)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        if (section.showBismillah) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = QuranTextUtils.BISMILLAH_STANDARD,
                                    fontFamily = AmiriQuranFontFamily,
                                    fontSize = (arabicFontSizeSp * 0.88f).coerceAtLeast(21f).sp,
                                    lineHeight = (arabicFontSizeSp * 1.55f).sp,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        MushafContinuousArabicBlock(
                            pageNumber = pageNumber,
                            section = section,
                            arabicFontSizeSp = arabicFontSizeSp,
                            playingGlobalAyah = playingGlobalAyah,
                            highlightedGlobalAyah = highlightedGlobalAyah,
                            onTapAyah = { tapped ->
                                onSelectAyah(
                                    if (highlightedGlobalAyah == tapped.globalNumber) null else tapped
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = frameOutlineColor.copy(alpha = 0.45f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Bottom Page Folio Number inside parchment frame
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "﴿ ${QuranTextUtils.toArabicIndicDigits(pageNumber)} ﴾",
                            fontFamily = AmiriFontFamily,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Optional Page Translations Panel (visible when user explicitly selects a translation)
        if (showTranslationsPanel && pageData.ayahs.any { it.translations.isNotEmpty() }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 3.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = DeepEmeraldDark.copy(alpha = 0.05f)
                    )
                    .testTag("mushaf_page_translations_$pageNumber")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Page $pageNumber Translations",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    pageData.ayahs.forEachIndexed { index, ayah ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        val isPlayingThis = playingGlobalAyah == ayah.globalNumber
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isPlayingThis) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .padding(vertical = 4.dp, horizontal = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${ayah.surahNumber}:${ayah.ayahNumberInSurah}",
                                        style = TextStyle(
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onPlayAyah(ayah) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        if (isPlayingThis && isAudioBuffering) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlayingThis && isAudioPlaying) {
                                                    VelichamIcons.Pause
                                                } else {
                                                    VelichamIcons.Play
                                                },
                                                contentDescription = "Play Ayah ${ayah.surahNumber}:${ayah.ayahNumberInSurah}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onToggleBookmark(ayah) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (ayah.isBookmarked) {
                                                VelichamIcons.BookmarkFilled
                                            } else {
                                                VelichamIcons.Bookmark
                                            },
                                            contentDescription = "Bookmark Ayah",
                                            tint = if (ayah.isBookmarked) {
                                                WarmGold
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            ayah.translations.forEach { tr ->
                                val isRtl = tr.direction.equals("rtl", ignoreCase = true)
                                Text(
                                    text = "${tr.languageName} — ${tr.editionName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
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
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MushafSurahHeaderOrnament(section: MushafSurahSection) {
    val bannerShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        DeepEmerald.copy(alpha = 0.12f),
                        WarmGold.copy(alpha = 0.20f),
                        DeepEmerald.copy(alpha = 0.12f)
                    )
                )
            )
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${section.surahNumber}. ${section.surahEnglishName}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = section.surahArabicName,
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "${section.ayahCount} Ayahs",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MushafContinuousArabicBlock(
    pageNumber: Int,
    section: MushafSurahSection,
    arabicFontSizeSp: Float,
    playingGlobalAyah: Int?,
    highlightedGlobalAyah: Int?,
    onTapAyah: (AyahDisplayItem) -> Unit
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val playingHighlightColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    val selectedHighlightColor = WarmGold.copy(alpha = 0.22f)
    val markerColor = if (MaterialTheme.colorScheme.background.red < 0.2f) WarmGoldBright else WarmGoldMuted

    val annotated = buildAnnotatedString {
        section.ayahs.forEachIndexed { index, ayah ->
            val rawOrHeaderClean = if (section.showBismillah && ayah.ayahNumberInSurah == 1) {
                QuranTextUtils.formatAyahTextForMushafSurahHeader(
                    surahNumber = ayah.surahNumber,
                    ayahNumberInSurah = ayah.ayahNumberInSurah,
                    arabicText = ayah.arabicText
                )
            } else {
                ayah.arabicText
            }
            val bgColor = when (ayah.globalNumber) {
                playingGlobalAyah -> playingHighlightColor
                highlightedGlobalAyah -> selectedHighlightColor
                else -> Color.Unspecified
            }

            withLink(
                LinkAnnotation.Clickable(
                    tag = "ayah_${ayah.globalNumber}",
                    styles = TextLinkStyles(
                        style = SpanStyle(background = bgColor)
                    ),
                    linkInteractionListener = { onTapAyah(ayah) }
                )
            ) {
                withStyle(SpanStyle(color = textColor, background = bgColor)) {
                    append(rawOrHeaderClean)
                }
                withStyle(
                    SpanStyle(
                        color = if (ayah.isBookmarked) WarmGold else markerColor,
                        fontSize = (arabicFontSizeSp * 0.84f).sp,
                        background = bgColor
                    )
                ) {
                    append(QuranTextUtils.ayahEndMarker(ayah.ayahNumberInSurah))
                }
            }
            if (index < section.ayahs.lastIndex) {
                append(" ")
            }
        }
    }

    val useCenteredMushafFrame = pageNumber <= 2 || pageNumber >= 603
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(
            text = annotated,
            style = TextStyle(
                fontFamily = AmiriQuranFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = arabicFontSizeSp.sp,
                lineHeight = (arabicFontSizeSp * 2.02f).sp,
                textDirection = TextDirection.Rtl
            ),
            textAlign = if (useCenteredMushafFrame) TextAlign.Center else TextAlign.Justify,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mushaf_arabic_section_${section.surahNumber}_p$pageNumber")
        )
    }
}

@Composable
private fun MushafAyahQuickBar(
    ayah: AyahDisplayItem,
    surahName: String,
    isPlayingThisAyah: Boolean,
    isAudioPlaying: Boolean,
    isAudioBuffering: Boolean,
    hasTranslationsDownloaded: Boolean,
    onPlayPause: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTranslation: () -> Unit,
    onDismiss: () -> Unit
) {
    val barShape = RoundedCornerShape(20.dp)
    Surface(
        shape = barShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = barShape,
                ambientColor = DeepEmeraldDark.copy(alpha = 0.16f)
            )
            .testTag("mushaf_ayah_quick_bar")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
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
                        text = "$surahName · Juz ${ayah.juz}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("mushaf_quick_play")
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
                            .testTag("mushaf_quick_bookmark")
                    ) {
                        Icon(
                            imageVector = if (ayah.isBookmarked) {
                                VelichamIcons.BookmarkFilled
                            } else {
                                VelichamIcons.Bookmark
                            },
                            contentDescription = "Bookmark Ayah",
                            tint = if (ayah.isBookmarked) WarmGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenTranslation,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Languages,
                            contentDescription = if (hasTranslationsDownloaded) {
                                "Select Translation"
                            } else {
                                "Download Translations"
                            },
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = VelichamIcons.Close,
                            contentDescription = "Close Ayah bar",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (ayah.translations.isNotEmpty()) {
                val preview = ayah.translations.first()
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                Text(
                    text = preview.translatedText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MushafPageFooterBar(
    currentPage: Int,
    juzNumber: Int,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onTapPagePill: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = currentPage > 1, onClick = onPrevPage)
                .testTag("mushaf_prev_page_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = VelichamIcons.ChevronLeft,
                    contentDescription = "Previous Mushaf Page",
                    tint = if (currentPage > 1) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Prev",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (currentPage > 1) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onTapPagePill)
                .testTag("mushaf_page_indicator_pill")
        ) {
            Text(
                text = "Page $currentPage / ${QuranCatalog.TOTAL_MUSHAF_PAGES} · Juz $juzNumber",
                style = TextStyle(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = currentPage < QuranCatalog.TOTAL_MUSHAF_PAGES, onClick = onNextPage)
                .testTag("mushaf_next_page_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Next",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (currentPage < QuranCatalog.TOTAL_MUSHAF_PAGES) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    }
                )
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = VelichamIcons.ChevronRight,
                    contentDescription = "Next Mushaf Page",
                    tint = if (currentPage < QuranCatalog.TOTAL_MUSHAF_PAGES) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
