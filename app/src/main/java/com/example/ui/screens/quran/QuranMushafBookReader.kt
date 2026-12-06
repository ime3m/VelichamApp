package com.example.ui.screens.quran

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.domain.model.AppLanguage
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.MushafBookTheme
import com.example.domain.model.MushafPageData
import com.example.domain.model.MushafSurahSection
import com.example.domain.model.QuranReadingLayout
import com.example.domain.model.QuranTextUtils
import com.example.ui.components.VelichamIcons
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.AmiriQuranFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

private const val TAG_BOOK_AYAH_GLOBAL = "book_ayah_global"
private const val HUD_AUTO_HIDE_MS = 5_000L

/**
 * Premium Adaptive Mushaf Book Reading Mode for VELICHAM.
 *
 * - Single authentic 604-page Madani Mushaf page on portrait phones.
 * - Realistic dual-page side-by-side spread on unfolded foldables (Galaxy Z Fold, Pixel Fold),
 *   tablets, and wide landscape displays using Jetpack WindowManager [FoldingFeature] hinge detection.
 * - True Arabic RTL page-turning order (Right = odd page, Left = even page; swipe left-to-right to advance).
 * - Smooth 3D page-turn animation, book-spine crease shadow, pinch/double-tap zoom,
 *   Light/Sepia/Dark reading themes, immersive full-screen mode, and auto-hiding floating toolbar.
 */
@Composable
fun QuranMushafBookReader(
    uiState: QuranUiState,
    onBack: () -> Unit,
    onPageSettled: (Int) -> Unit,
    onSelectLayout: (QuranReadingLayout) -> Unit,
    onSelectBookTheme: (MushafBookTheme) -> Unit,
    onOpenNavigator: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLanguageLibrary: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onOpenSurah: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onInspectAyah: (AyahDisplayItem) -> Unit,
    onDownloadAppLanguageTranslation: () -> Unit = {},
    onPlayAyah: (AyahDisplayItem) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextAyah: () -> Unit,
    onPreviousAyah: () -> Unit,
    onStopAudio: () -> Unit,
    onToggleBookmark: (AyahDisplayItem, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = remember(uiState.settings.mushafBookTheme) {
        MushafBookPalettes.forTheme(uiState.settings.mushafBookTheme)
    }
    val hingeMetrics by rememberMushafHingeMetrics()

    // Immersive full-screen system bars handling (cleanly restored when exiting Book Mode)
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(view, context, palette.isDark) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var inspectedAyahGlobal by remember { mutableStateOf<Int?>(null) }

    val anyOverlaySheetOpen = showSearchSheet || showBookmarksSheet || inspectedAyahGlobal != null

    // Auto-hide controls while reading
    LaunchedEffect(controlsVisible, hudInteractionTick, anyOverlaySheetOpen) {
        if (controlsVisible && !anyOverlaySheetOpen) {
            delay(HUD_AUTO_HIDE_MS)
            controlsVisible = false
        }
    }

    fun pokeControls(forceShow: Boolean = true) {
        if (forceShow) controlsVisible = true
        hudInteractionTick++
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backdropColor)
            .testTag("quran_mushaf_book_reader")
    ) {
        val density = LocalDensity.current
        val layoutSpec = remember(maxWidth, maxHeight, constraints.maxWidth, density.density, hingeMetrics) {
            MushafBookLayoutPolicy.resolveLayoutSpec(
                containerWidthDp = maxWidth.value,
                containerHeightDp = maxHeight.value,
                containerWidthPx = constraints.maxWidth,
                density = density.density,
                hinge = hingeMetrics
            )
        }

        val isDualPage = layoutSpec.isDualPage
        val totalSpreads = MushafBookLayoutPolicy.spreadCount(isDualPage)

        // Zoom state (smooth pinch-to-zoom & double-tap zoom)
        var targetZoomScale by remember { mutableFloatStateOf(1f) }
        val animatedZoomScale by animateFloatAsState(
            targetValue = targetZoomScale,
            animationSpec = tween(durationMillis = 180),
            label = "mushaf_book_zoom"
        )
        var panOffset by remember { mutableStateOf(Offset.Zero) }
        val isZoomed = targetZoomScale > 1.02f

        // Re-create pager smoothly when switching between single-page and dual-page (fold/unfold/rotate)
        // anchored at the exact active page so the user never loses their place.
        key(isDualPage) {
            val initialPagerIndex = remember(isDualPage) {
                MushafBookLayoutPolicy.pageToPagerIndex(uiState.activeMushafPage, isDualPage)
            }
            val pagerState = rememberPagerState(
                initialPage = initialPagerIndex,
                pageCount = { totalSpreads }
            )

            // Sync explicit jumps (Surah/Juz/Page navigation, Search, Bookmarks, Audio auto-turn)
            LaunchedEffect(uiState.mushafJumpRequestId, uiState.activeMushafPage, isDualPage) {
                val targetIdx = MushafBookLayoutPolicy.pageToPagerIndex(uiState.activeMushafPage, isDualPage)
                if (pagerState.currentPage != targetIdx) {
                    val distance = abs(pagerState.currentPage - targetIdx)
                    targetZoomScale = 1f
                    panOffset = Offset.Zero
                    if (distance <= 2) {
                        pagerState.animateScrollToPage(targetIdx)
                    } else {
                        pagerState.scrollToPage(targetIdx)
                    }
                }
            }

            // Persist settled reading page automatically & reset zoom on page change
            LaunchedEffect(pagerState, isDualPage) {
                snapshotFlow { pagerState.settledPage }
                    .distinctUntilChanged()
                    .collect { settledIdx ->
                        targetZoomScale = 1f
                        panOffset = Offset.Zero
                        if (!MushafBookLayoutPolicy.spreadContainsPage(
                                settledIdx,
                                uiState.activeMushafPage,
                                isDualPage
                            )
                        ) {
                            val primaryPage = MushafBookLayoutPolicy.pagerIndexToRightPage(settledIdx, isDualPage)
                            onPageSettled(primaryPage)
                        }
                    }
            }

            val currentRightPageNum = MushafBookLayoutPolicy.pagerIndexToRightPage(pagerState.currentPage, isDualPage)
            val currentLeftPageNum = MushafBookLayoutPolicy.pagerIndexToLeftPage(pagerState.currentPage, isDualPage)
            val currentRightPageData = uiState.mushafPages[currentRightPageNum]
            val currentLeftPageData = currentLeftPageNum?.let { uiState.mushafPages[it] }

            val visibleAyahs = remember(currentRightPageData, currentLeftPageData) {
                buildList {
                    currentRightPageData?.ayahs?.let(::addAll)
                    currentLeftPageData?.ayahs?.let(::addAll)
                }
            }
            val primaryAyahOnSpread = currentRightPageData?.ayahs?.firstOrNull()
                ?: currentLeftPageData?.ayahs?.firstOrNull()
            val isSpreadBookmarked = remember(visibleAyahs) {
                visibleAyahs.any { it.isBookmarked }
            }

            val hudTitle = currentRightPageData?.primarySurahEnglishName?.takeIf { it.isNotBlank() }
                ?: uiState.activeSurah?.englishName
                ?: "Noble Quran"
            val hudSubtitle = if (isDualPage && currentLeftPageNum != null) {
                "Pages $currentRightPageNum–$currentLeftPageNum · Juz ${currentRightPageData?.juzNumber ?: 1}"
            } else {
                "Page $currentRightPageNum · Juz ${currentRightPageData?.juzNumber ?: 1}"
            }

            val maxPanX = (constraints.maxWidth * (animatedZoomScale - 1f) * 0.5f).coerceAtLeast(0f)
            val maxPanY = (constraints.maxHeight * (animatedZoomScale - 1f) * 0.5f).coerceAtLeast(0f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(constraints.maxWidth, constraints.maxHeight) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pointerCount = event.changes.count { it.pressed }
                                if (pointerCount >= 2 || targetZoomScale > 1.02f) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val newScale = (targetZoomScale * zoomChange).coerceIn(1f, 2.6f)
                                    targetZoomScale = newScale
                                    if (newScale > 1.02f) {
                                        val limitX = (constraints.maxWidth * (newScale - 1f) * 0.5f).coerceAtLeast(0f)
                                        val limitY = (constraints.maxHeight * (newScale - 1f) * 0.5f).coerceAtLeast(0f)
                                        panOffset = Offset(
                                            x = (panOffset.x + panChange.x).coerceIn(-limitX, limitX),
                                            y = (panOffset.y + panChange.y).coerceIn(-limitY, limitY)
                                        )
                                    } else {
                                        panOffset = Offset.Zero
                                    }
                                    if (pointerCount >= 2 || abs(panChange.x) > 1f || abs(panChange.y) > 1f) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            ) {
                // Authentic Arabic RTL page-turning pager:
                // Swiping left-to-right turns forward to the next page/spread.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        userScrollEnabled = !isZoomed,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = animatedZoomScale
                                scaleY = animatedZoomScale
                                translationX = panOffset.x.coerceIn(-maxPanX, maxPanX)
                                translationY = panOffset.y.coerceIn(-maxPanY, maxPanY)
                            }
                            .testTag("mushaf_book_pager")
                    ) { spreadIdx ->
                        val rightPage = MushafBookLayoutPolicy.pagerIndexToRightPage(spreadIdx, isDualPage)
                        val leftPage = MushafBookLayoutPolicy.pagerIndexToLeftPage(spreadIdx, isDualPage)
                        val pageOffset = (
                            (pagerState.currentPage - spreadIdx) + pagerState.currentPageOffsetFraction
                            ).coerceIn(-1f, 1f)
                        val absOffset = abs(pageOffset)

                        // Explicit LTR inside the spread so Left = even page, Right = odd page deterministically
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        // Smooth physical page-turn tilt & subtle depth scale
                                        cameraDistance = 18f * this.density
                                        rotationY = (pageOffset * 14f).coerceIn(-14f, 14f)
                                        val depthScale = 1f - (absOffset * 0.025f)
                                        scaleX = depthScale
                                        scaleY = depthScale
                                        transformOrigin = if (pageOffset >= 0f) {
                                            TransformOrigin(0.5f, 0.5f)
                                        } else {
                                            TransformOrigin(0.5f, 0.5f)
                                        }
                                    }
                                    .drawWithContent {
                                        drawContent()
                                        if (absOffset > 0.01f) {
                                            drawRect(
                                                color = Color.Black.copy(alpha = absOffset * if (palette.isDark) 0.28f else 0.14f)
                                            )
                                        }
                                    }
                            ) {
                                if (isDualPage && leftPage != null) {
                                    MushafDualPageSpread(
                                        leftPageNumber = leftPage,
                                        rightPageNumber = rightPage,
                                        leftPageData = uiState.mushafPages[leftPage],
                                        rightPageData = uiState.mushafPages[rightPage],
                                        layoutSpec = layoutSpec,
                                        palette = palette,
                                        arabicFontSizeSp = uiState.settings.arabicFontSizeSp,
                                        playingGlobalAyah = uiState.playbackState.activeGlobalAyah,
                                        inspectedGlobalAyah = inspectedAyahGlobal,
                                        onSingleTapPage = {
                                            controlsVisible = !controlsVisible
                                            if (controlsVisible) hudInteractionTick++
                                        },
                                        onDoubleTapPage = {
                                            if (targetZoomScale > 1.05f) {
                                                targetZoomScale = 1f
                                                panOffset = Offset.Zero
                                            } else {
                                                targetZoomScale = 1.85f
                                            }
                                        },
                                        onLongPressAyah = { ayah ->
                                            inspectedAyahGlobal = ayah.globalNumber
                                            onInspectAyah(ayah)
                                        }
                                    )
                                } else {
                                    MushafSingleBookPage(
                                        pageNumber = rightPage,
                                        pageData = uiState.mushafPages[rightPage],
                                        palette = palette,
                                        arabicFontSizeSp = uiState.settings.arabicFontSizeSp,
                                        playingGlobalAyah = uiState.playbackState.activeGlobalAyah,
                                        inspectedGlobalAyah = inspectedAyahGlobal,
                                        onSingleTapPage = {
                                            controlsVisible = !controlsVisible
                                            if (controlsVisible) hudInteractionTick++
                                        },
                                        onDoubleTapPage = {
                                            if (targetZoomScale > 1.05f) {
                                                targetZoomScale = 1f
                                                panOffset = Offset.Zero
                                            } else {
                                                targetZoomScale = 1.85f
                                            }
                                        },
                                        onLongPressAyah = { ayah ->
                                            inspectedAyahGlobal = ayah.globalNumber
                                            onInspectAyah(ayah)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Auto-hiding minimal top HUD bar
                MushafBookTopHudBar(
                    visible = controlsVisible,
                    palette = palette,
                    titleText = hudTitle,
                    subtitleText = hudSubtitle,
                    bookTheme = uiState.settings.mushafBookTheme,
                    zoomScale = animatedZoomScale,
                    onBack = onBack,
                    onResetZoom = {
                        targetZoomScale = 1f
                        panOffset = Offset.Zero
                        pokeControls()
                    },
                    onSelectTheme = { theme ->
                        onSelectBookTheme(theme)
                        pokeControls()
                    },
                    onSelectLayout = onSelectLayout,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )

                // Minimal floating vertical side toolbar (matching reference photo)
                MushafFloatingSideToolbar(
                    visible = controlsVisible,
                    palette = palette,
                    isCurrentPageBookmarked = isSpreadBookmarked,
                    isAudioPlaying = uiState.playbackState.isPlaying,
                    isAudioActive = uiState.playbackState.activeGlobalAyah != null,
                    onBookmarksClick = {
                        pokeControls()
                        showBookmarksSheet = true
                    },
                    onNavigateClick = {
                        pokeControls()
                        onOpenNavigator()
                    },
                    onSearchClick = {
                        pokeControls()
                        showSearchSheet = true
                    },
                    onSettingsClick = {
                        pokeControls()
                        onOpenSettings()
                    },
                    onAudioClick = {
                        pokeControls()
                        if (uiState.playbackState.activeGlobalAyah != null) {
                            onTogglePlayPause()
                        } else {
                            primaryAyahOnSpread?.let(onPlayAyah)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .displayCutoutPadding()
                        .padding(end = 10.dp)
                )

                // Compact floating audio bar at bottom when recitation is active
                AnimatedVisibility(
                    visible = uiState.playbackState.activeGlobalAyah != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    MushafBookMiniAudioPill(
                        palette = palette,
                        surahName = uiState.playbackState.activeSurahName,
                        ayahNumber = uiState.playbackState.activeAyahInSurah,
                        isPlaying = uiState.playbackState.isPlaying,
                        isBuffering = uiState.playbackState.isBuffering,
                        onPrevious = onPreviousAyah,
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNextAyah,
                        onStop = onStopAudio
                    )
                }

                // Long-press Ayah Inspector Sheet (Translation + Bookmark + Audio)
                val inspectedAyah = remember(inspectedAyahGlobal, uiState.mushafPages) {
                    val g = inspectedAyahGlobal ?: return@remember null
                    uiState.mushafPages.values
                        .asSequence()
                        .flatMap { it.ayahs.asSequence() }
                        .firstOrNull { it.globalNumber == g }
                }
                if (inspectedAyah != null) {
                    val surahMeta = uiState.surahs.firstOrNull { it.surahNumber == inspectedAyah.surahNumber }
                    val inspectorTranslations = if (!uiState.showMeanings) {
                        emptyList()
                    } else {
                        uiState.inspectedAyahTranslations[inspectedAyah.globalNumber]
                            ?.takeIf { it.isNotEmpty() }
                            ?: inspectedAyah.translations
                    }
                    val isPlayingInspected = uiState.playbackState.activeGlobalAyah == inspectedAyah.globalNumber &&
                        uiState.playbackState.isPlaying
                    val isBufferingInspected = uiState.playbackState.activeGlobalAyah == inspectedAyah.globalNumber &&
                        uiState.playbackState.isBuffering

                    MushafAyahInspectorSheet(
                        ayah = inspectedAyah,
                        surahEnglishName = surahMeta?.englishName ?: "Surah ${inspectedAyah.surahNumber}",
                        surahArabicName = surahMeta?.arabicName ?: "",
                        translationLanguage = uiState.translationLanguage,
                        showMeanings = uiState.showMeanings,
                        translations = inspectorTranslations,
                        catalogEdition = uiState.catalogEditionForTranslationLanguage,
                        isTranslationLanguageDownloaded = uiState.isTranslationLanguageDownloaded,
                        downloadState = uiState.catalogEditionForTranslationLanguage?.let {
                            uiState.translationDownloadStates[it.editionId]
                        },
                        isPlayingThisAyah = isPlayingInspected,
                        isBufferingThisAyah = isBufferingInspected,
                        onPlayPause = {
                            if (uiState.playbackState.activeGlobalAyah == inspectedAyah.globalNumber) {
                                onTogglePlayPause()
                            } else {
                                onPlayAyah(inspectedAyah)
                            }
                        },
                        onToggleBookmark = {
                            onToggleBookmark(
                                inspectedAyah,
                                surahMeta?.englishName ?: "Surah ${inspectedAyah.surahNumber}"
                            )
                        },
                        onDownloadAppLanguageTranslation = onDownloadAppLanguageTranslation,
                        onDismiss = { inspectedAyahGlobal = null }
                    )
                }

                if (showSearchSheet) {
                    MushafBookSearchSheet(
                        uiState = uiState,
                        onSearchQueryChange = onSearchQueryChange,
                        onSelectSurahAyah = { sNum, aNum -> onOpenSurah(sNum, aNum) },
                        onDismiss = { showSearchSheet = false }
                    )
                }

                if (showBookmarksSheet) {
                    MushafBookBookmarksSheet(
                        bookmarks = uiState.bookmarks,
                        currentPageNumber = currentRightPageNum,
                        primaryAyahOnPage = primaryAyahOnSpread,
                        primarySurahName = currentRightPageData?.primarySurahEnglishName ?: hudTitle,
                        onToggleCurrentPageBookmark = {
                            primaryAyahOnSpread?.let { ayah ->
                                onToggleBookmark(ayah, currentRightPageData?.primarySurahEnglishName ?: hudTitle)
                            }
                        },
                        onOpenBookmark = { sNum, aNum -> onOpenSurah(sNum, aNum) },
                        onDismiss = { showBookmarksSheet = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun MushafDualPageSpread(
    leftPageNumber: Int,
    rightPageNumber: Int,
    leftPageData: MushafPageData?,
    rightPageData: MushafPageData?,
    layoutSpec: MushafBookLayoutSpec,
    palette: MushafBookPalette,
    arabicFontSizeSp: Float,
    playingGlobalAyah: Int?,
    inspectedGlobalAyah: Int?,
    onSingleTapPage: () -> Unit,
    onDoubleTapPage: () -> Unit,
    onLongPressAyah: (AyahDisplayItem) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageSurface)
            .testTag("mushaf_dual_spread_${rightPageNumber}_${leftPageNumber}")
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left Page = Even page (second page in Arabic RTL reading order)
            Box(
                modifier = Modifier
                    .weight(layoutSpec.leftPaneWeight)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.pageSurface,
                                0.90f to palette.pageSurface,
                                1.0f to palette.pageSurfaceInner
                            )
                        )
                    )
            ) {
                MushafBookPageLeaf(
                    pageNumber = leftPageNumber,
                    pageData = leftPageData,
                    isLeftLeafInSpread = true,
                    isDualSpread = true,
                    palette = palette,
                    arabicFontSizeSp = arabicFontSizeSp,
                    playingGlobalAyah = playingGlobalAyah,
                    inspectedGlobalAyah = inspectedGlobalAyah,
                    onSingleTapPage = onSingleTapPage,
                    onDoubleTapPage = onDoubleTapPage,
                    onLongPressAyah = onLongPressAyah
                )
            }

            // Hinge-safe center spine gutter so foldable creases never obscure Quranic text
            Spacer(modifier = Modifier.width(layoutSpec.centerHingeGapDp.dp))

            // Right Page = Odd page (first page in Arabic RTL reading order)
            Box(
                modifier = Modifier
                    .weight(layoutSpec.rightPaneWeight)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.pageSurfaceInner,
                                0.10f to palette.pageSurface,
                                1.0f to palette.pageSurface
                            )
                        )
                    )
            ) {
                MushafBookPageLeaf(
                    pageNumber = rightPageNumber,
                    pageData = rightPageData,
                    isLeftLeafInSpread = false,
                    isDualSpread = true,
                    palette = palette,
                    arabicFontSizeSp = arabicFontSizeSp,
                    playingGlobalAyah = playingGlobalAyah,
                    inspectedGlobalAyah = inspectedGlobalAyah,
                    onSingleTapPage = onSingleTapPage,
                    onDoubleTapPage = onDoubleTapPage,
                    onLongPressAyah = onLongPressAyah
                )
            }
        }

        // Subtle realistic physical book-spine shadow aligned precisely to the hinge split
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("mushaf_book_spine_${rightPageNumber}_${leftPageNumber}")
        ) {
            val spineCenterX = size.width * layoutSpec.leftPaneWeight
            val spineHalfWidthPx = (layoutSpec.spineShadowWidthDp.dp.toPx() * 0.5f).coerceAtLeast(10f)
            val leftStart = (spineCenterX - spineHalfWidthPx).coerceAtLeast(0f)
            val rightEnd = (spineCenterX + spineHalfWidthPx).coerceAtMost(size.width)

            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to palette.spineShadowOuter,
                        0.46f to palette.spineShadowDeep,
                        0.50f to palette.spineCreaseLine,
                        0.54f to palette.spineShadowDeep,
                        1.0f to palette.spineShadowOuter
                    ),
                    startX = leftStart,
                    endX = rightEnd
                ),
                topLeft = Offset(leftStart, 0f),
                size = androidx.compose.ui.geometry.Size(rightEnd - leftStart, size.height)
            )
        }
    }
}

@Composable
private fun MushafSingleBookPage(
    pageNumber: Int,
    pageData: MushafPageData?,
    palette: MushafBookPalette,
    arabicFontSizeSp: Float,
    playingGlobalAyah: Int?,
    inspectedGlobalAyah: Int?,
    onSingleTapPage: () -> Unit,
    onDoubleTapPage: () -> Unit,
    onLongPressAyah: (AyahDisplayItem) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.pageSurface)
            .testTag("mushaf_single_page_$pageNumber")
    ) {
        MushafBookPageLeaf(
            pageNumber = pageNumber,
            pageData = pageData,
            isLeftLeafInSpread = false,
            isDualSpread = false,
            palette = palette,
            arabicFontSizeSp = arabicFontSizeSp,
            playingGlobalAyah = playingGlobalAyah,
            inspectedGlobalAyah = inspectedGlobalAyah,
            onSingleTapPage = onSingleTapPage,
            onDoubleTapPage = onDoubleTapPage,
            onLongPressAyah = onLongPressAyah
        )
    }
}

@Composable
private fun MushafBookPageLeaf(
    pageNumber: Int,
    pageData: MushafPageData?,
    isLeftLeafInSpread: Boolean,
    isDualSpread: Boolean,
    palette: MushafBookPalette,
    arabicFontSizeSp: Float,
    playingGlobalAyah: Int?,
    inspectedGlobalAyah: Int?,
    onSingleTapPage: () -> Unit,
    onDoubleTapPage: () -> Unit,
    onLongPressAyah: (AyahDisplayItem) -> Unit
) {
    val startPad = if (isDualSpread && isLeftLeafInSpread) 18.dp else if (isDualSpread) 10.dp else 18.dp
    val endPad = if (isDualSpread && !isLeftLeafInSpread) 18.dp else if (isDualSpread) 10.dp else 18.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .pointerInput(pageNumber) {
                detectTapGestures(
                    onTap = { onSingleTapPage() },
                    onDoubleTap = { onDoubleTapPage() }
                )
            }
            .padding(start = startPad, end = endPad, top = 12.dp, bottom = 10.dp)
            .testTag("mushaf_book_leaf_$pageNumber")
    ) {
        // Authentic minimal top folio metadata: Surah Arabic name at outer corner, Juz at inner corner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val surahLabel = pageData?.primarySurahArabicName.orEmpty()
            val juzLabel = pageData?.let { "الجزء ${QuranTextUtils.toArabicIndicDigits(it.juzNumber)}" }.orEmpty()

            Text(
                text = if (isLeftLeafInSpread) surahLabel else juzLabel,
                fontFamily = AmiriFontFamily,
                fontSize = if (isDualSpread) 12.sp else 14.sp,
                color = palette.metadataInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isLeftLeafInSpread) juzLabel else surahLabel,
                fontFamily = AmiriFontFamily,
                fontSize = if (isDualSpread) 12.sp else 14.sp,
                color = palette.metadataInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Main Quran Script Area
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (pageData == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = palette.ornamentTint,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                // Scale Arabic typography thoughtfully for dual-page spreads so all verses stay readable and balanced
                val effectiveFontSp = remember(arabicFontSizeSp, isDualSpread, maxWidth, pageData.ayahs.size) {
                    val base = if (isDualSpread) {
                        (arabicFontSizeSp * 0.72f).coerceIn(16f, 26f)
                    } else {
                        (arabicFontSizeSp * 0.90f).coerceIn(20f, 36f)
                    }
                    // Pages 1 & 2 (Al-Fatiha and opening of Al-Baqarah) have generous breathing room in the Madani Mushaf
                    if (pageNumber <= 2) (base + 3f).coerceAtMost(38f) else base
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = if (pageNumber <= 2) Arrangement.Center else Arrangement.Top
                ) {
                    pageData.surahSections.forEachIndexed { idx, section ->
                        if (idx > 0) {
                            Spacer(modifier = Modifier.height(if (isDualSpread) 8.dp else 12.dp))
                        }
                        if (section.showSurahHeader) {
                            MushafBookSurahCartouche(
                                section = section,
                                palette = palette,
                                compact = isDualSpread
                            )
                            Spacer(modifier = Modifier.height(if (isDualSpread) 4.dp else 8.dp))
                        }
                        if (section.showBismillah) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = QuranTextUtils.BISMILLAH_STANDARD,
                                    style = TextStyle(
                                        fontFamily = AmiriQuranFontFamily,
                                        fontSize = (effectiveFontSp * 0.92f).sp,
                                        lineHeight = (effectiveFontSp * 1.70f).sp,
                                        textDirection = TextDirection.Rtl
                                    ),
                                    color = palette.arabicInk,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = if (isDualSpread) 4.dp else 6.dp)
                                )
                            }
                        }

                        MushafBookScriptBlock(
                            section = section,
                            pageNumber = pageNumber,
                            fontSizeSp = effectiveFontSp,
                            palette = palette,
                            playingGlobalAyah = playingGlobalAyah,
                            inspectedGlobalAyah = inspectedGlobalAyah,
                            onSingleTapPage = onSingleTapPage,
                            onDoubleTapPage = onDoubleTapPage,
                            onLongPressAyah = onLongPressAyah
                        )
                    }
                }
            }
        }

        // Authentic centered Arabic-Indic page folio number at bottom
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = QuranTextUtils.toArabicIndicDigits(pageNumber),
            fontFamily = AmiriFontFamily,
            fontSize = if (isDualSpread) 12.sp else 14.sp,
            color = palette.metadataInk,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mushaf_book_folio_$pageNumber")
        )
    }
}

@Composable
private fun MushafBookSurahCartouche(
    section: MushafSurahSection,
    palette: MushafBookPalette,
    compact: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.ornamentFill,
        border = BorderStroke(0.9.dp, palette.ornamentBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 2.dp else 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 7.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = section.surahArabicName,
                    fontFamily = AmiriFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 16.sp else 20.sp,
                    color = palette.ornamentTint,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun MushafBookScriptBlock(
    section: MushafSurahSection,
    pageNumber: Int,
    fontSizeSp: Float,
    palette: MushafBookPalette,
    playingGlobalAyah: Int?,
    inspectedGlobalAyah: Int?,
    onSingleTapPage: () -> Unit,
    onDoubleTapPage: () -> Unit,
    onLongPressAyah: (AyahDisplayItem) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val ayahsByGlobal = remember(section.ayahs) {
        section.ayahs.associateBy { it.globalNumber }
    }
    var textLayoutResult by remember(section.surahNumber, pageNumber) {
        mutableStateOf<TextLayoutResult?>(null)
    }

    val annotated = remember(section, playingGlobalAyah, inspectedGlobalAyah, palette) {
        buildAnnotatedString {
            section.ayahs.forEachIndexed { idx, ayah ->
                val isPlaying = playingGlobalAyah == ayah.globalNumber
                val isInspected = inspectedGlobalAyah == ayah.globalNumber
                val displayText = if (section.showBismillah && idx == 0) {
                    QuranTextUtils.formatAyahTextForMushafSurahHeader(
                        surahNumber = ayah.surahNumber,
                        ayahNumberInSurah = ayah.ayahNumberInSurah,
                        arabicText = ayah.arabicText
                    )
                } else {
                    ayah.arabicText
                }
                val marker = QuranTextUtils.ayahEndMarker(ayah.ayahNumberInSurah)
                val highlightBg = when {
                    isPlaying -> palette.playingHighlight
                    isInspected -> palette.inspectedHighlight
                    else -> Color.Unspecified
                }

                pushStringAnnotation(tag = TAG_BOOK_AYAH_GLOBAL, annotation = ayah.globalNumber.toString())
                withStyle(
                    SpanStyle(
                        color = palette.arabicInk,
                        background = highlightBg
                    )
                ) {
                    append(displayText)
                }
                withStyle(
                    SpanStyle(
                        color = if (ayah.isBookmarked) palette.bookmarkedMarkerTint else palette.ayahMarkerInk,
                        background = highlightBg
                    )
                ) {
                    append(marker)
                }
                pop()
                if (idx < section.ayahs.lastIndex) {
                    append(" ")
                }
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(
            text = annotated,
            onTextLayout = { textLayoutResult = it },
            style = TextStyle(
                fontFamily = AmiriQuranFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.92f).sp,
                textDirection = TextDirection.Rtl
            ),
            textAlign = if (pageNumber <= 2) TextAlign.Center else TextAlign.Justify,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(annotated, ayahsByGlobal) {
                    detectTapGestures(
                        onTap = { onSingleTapPage() },
                        onDoubleTap = { onDoubleTapPage() },
                        onLongPress = { offset ->
                            val layout = textLayoutResult ?: return@detectTapGestures
                            val charOffset = layout.getOffsetForPosition(offset)
                            val hit = annotated
                                .getStringAnnotations(TAG_BOOK_AYAH_GLOBAL, charOffset, charOffset)
                                .firstOrNull()
                                ?.item
                                ?.toIntOrNull()
                                ?.let { ayahsByGlobal[it] }
                                ?: section.ayahs.firstOrNull()
                            if (hit != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPressAyah(hit)
                            }
                        }
                    )
                }
        )
    }
}

@Composable
private fun MushafBookMiniAudioPill(
    palette: MushafBookPalette,
    surahName: String,
    ayahNumber: Int?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        shape = shape,
        color = palette.hudSurface,
        border = BorderStroke(0.8.dp, palette.toolbarBorder),
        modifier = Modifier
            .shadow(elevation = 10.dp, shape = shape)
            .testTag("mushaf_book_mini_audio_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(modifier = Modifier.padding(end = 6.dp)) {
                Text(
                    text = surahName.ifBlank { "Recitation" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.hudText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ayahNumber != null) {
                    Text(
                        text = "Ayah $ayahNumber",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.hudSecondaryText
                    )
                }
            }

            IconButton(onClick = onPrevious, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = VelichamIcons.SkipBack,
                    contentDescription = "Previous Ayah",
                    tint = palette.hudText,
                    modifier = Modifier.size(16.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = palette.toolbarActiveIcon,
                modifier = Modifier.size(38.dp)
            ) {
                IconButton(onClick = onTogglePlayPause) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.pageSurface
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) VelichamIcons.Pause else VelichamIcons.Play,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = palette.pageSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = VelichamIcons.SkipForward,
                    contentDescription = "Next Ayah",
                    tint = palette.hudText,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onStop, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = VelichamIcons.Close,
                    contentDescription = "Stop recitation",
                    tint = palette.hudSecondaryText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
