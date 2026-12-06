package com.example.ui.screens.quran

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.PreferencesRepository
import com.example.data.quran.QuranAudioRuntime
import com.example.data.quran.QuranPreferencesRepository
import com.example.data.quran.db.AyahArabicEntity
import com.example.data.quran.db.AyahSearchHit
import com.example.data.quran.db.AyahTranslationEntity
import com.example.data.quran.db.QuranBookmarkEntity
import com.example.data.quran.db.SurahEntity
import com.example.data.quran.db.TranslationPackageEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.AudioPlaybackState
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.DownloadState
import com.example.domain.model.DownloadedTranslationDisplay
import com.example.domain.model.JuzSummary
import com.example.domain.model.MushafBookTheme
import com.example.domain.model.MushafPageData
import com.example.domain.model.MushafSurahSection
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.QuranReaderSettings
import com.example.domain.model.QuranReadingLayout
import com.example.domain.model.QuranReciter
import com.example.domain.model.QuranRepeatMode
import com.example.domain.model.TranslationEditionCatalogItem
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class QuranSubPage {
    INDEX,
    READER,
    LANGUAGE_LIBRARY,
    BOOKMARKS,
    AUDIO_SETTINGS
}

data class PendingScrollTarget(
    val surahNumber: Int,
    val ayahNumber: Int,
    val requestId: Long
)

private data class SurahReaderSnapshot(
    val surahNumber: Int?,
    val surahEntity: SurahEntity? = null,
    val arabicAyahs: List<AyahArabicEntity> = emptyList(),
    val translationRows: List<AyahTranslationEntity> = emptyList()
)

data class QuranUiState(
    val isArabicReady: Boolean = false,
    val initError: String? = null,
    val subPage: QuranSubPage = QuranSubPage.INDEX,
    val surahs: List<SurahEntity> = emptyList(),
    val juzSummaries: List<JuzSummary> = emptyList(),
    val settings: QuranReaderSettings = QuranReaderSettings(),
    val downloadedPackages: List<TranslationPackageEntity> = emptyList(),
    val totalTranslationBytes: Long = 0L,
    val translationDownloadStates: Map<String, DownloadState> = emptyMap(),
    val bookmarks: List<QuranBookmarkEntity> = emptyList(),
    val activeSurah: SurahEntity? = null,
    val readerAyahs: List<AyahDisplayItem> = emptyList(),
    val activeMushafPage: Int = 1,
    val mushafJumpRequestId: Long = 0L,
    val highlightedAyahGlobal: Int? = null,
    val mushafPages: Map<Int, MushafPageData> = emptyMap(),
    val pendingScrollTarget: PendingScrollTarget? = null,
    val searchQuery: String = "",
    val ayahSearchHits: List<AyahSearchHit> = emptyList(),
    val isSearching: Boolean = false,
    val playbackState: AudioPlaybackState = AudioPlaybackState(),
    val downloadedAudioKeys: Set<String> = emptySet(),
    val audioStorageBytes: Long = 0L,
    val surahAudioDownloadStates: Map<String, DownloadState> = emptyMap(),
    val inspectedAyahTranslations: Map<Int, List<DownloadedTranslationDisplay>> = emptyMap(),
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val translationLanguage: TranslationLanguage = TranslationLanguageCatalog.ENGLISH,
    val showMeanings: Boolean = true,
    val catalogEditionForTranslationLanguage: TranslationEditionCatalogItem? = null,
    val isTranslationLanguageDownloaded: Boolean = false
) {
    val pendingScrollAyah: Int?
        get() = pendingScrollTarget?.ayahNumber
}

private data class QuranTransient(
    val isArabicReady: Boolean = false,
    val initError: String? = null,
    val subPage: QuranSubPage = QuranSubPage.INDEX,
    val selectedSurahNumber: Int? = null,
    val preloadedSurahSnapshot: SurahReaderSnapshot? = null,
    val activeMushafPage: Int = 1,
    val mushafJumpRequestId: Long = 0L,
    val highlightedAyahGlobal: Int? = null,
    val pendingScrollTarget: PendingScrollTarget? = null,
    val searchQuery: String = "",
    val ayahSearchHits: List<AyahSearchHit> = emptyList(),
    val isSearching: Boolean = false,
    val translationDownloadStates: Map<String, DownloadState> = emptyMap(),
    val inspectedAyahTranslations: Map<Int, List<DownloadedTranslationDisplay>> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class QuranViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = QuranAudioRuntime.getRepository(application)
    private val prefsRepo = QuranPreferencesRepository(application.applicationContext)
    private val appPrefsRepo = PreferencesRepository(application.applicationContext)
    private val audioManager = QuranAudioRuntime.getAudioManager(application)

    private val languagePrefsFlow = appPrefsRepo.preferencesFlow
        .map { Triple(it.appLanguage, it.translationLanguage, it.showMeanings) }
        .distinctUntilChanged()

    private val transient = MutableStateFlow(QuranTransient())
    private var searchJob: Job? = null
    private var surahNavigationJob: Job? = null
    private var mushafSettleJob: Job? = null
    private var requestedSurahNumber: Int? = null
    private var activeScrollingAyah: Pair<Int, Int>? = null
    private var lastSyncedAudioGlobalAyah: Int? = null
    private var lastSyncedAudioSurah: Int? = null
    private var nextNavigationRequestId: Long = 1L
    private val activeTranslationDownloads = mutableMapOf<String, Job>()

    private val mushafWindowPagesFlow = transient
        .map { it.activeMushafPage to it.subPage }
        .distinctUntilChanged()
        .map { (centerPage, subPage) ->
            if (subPage != QuranSubPage.READER) {
                emptyList()
            } else {
                // Preload 10 pages around active page so dual-page spreads and adjacent spreads
                // turn smoothly with zero loading flashes.
                ((centerPage - 4)..(centerPage + 5))
                    .filter { it in 1..QuranCatalog.TOTAL_MUSHAF_PAGES }
            }
        }
        .distinctUntilChanged()

    private val mushafArabicWindowFlow = mushafWindowPagesFlow.flatMapLatest { pages ->
        repo.observeArabicAyahsForPages(pages)
    }

    private val activeEditionIdsFlow = combine(
        languagePrefsFlow,
        repo.downloadedPackages
    ) { (_, translationLanguage, showMeanings), packages ->
        resolveEditionIdsForTranslationLanguage(translationLanguage, showMeanings, packages)
    }.distinctUntilChanged()

    private val scrollingReaderDataFlow = combine(
        transient.map { it.selectedSurahNumber }.distinctUntilChanged(),
        activeEditionIdsFlow
    ) { surahNum, editionIds ->
        surahNum to editionIds
    }.flatMapLatest { (surahNum, editionIds) ->
        if (surahNum == null) {
            flowOf(SurahReaderSnapshot(null))
        } else {
            val arabicFlow = repo.observeArabicAyahs(surahNum)
            val transFlow = if (editionIds.isEmpty()) {
                flowOf(emptyList())
            } else {
                repo.observeTranslationsForSurah(surahNum, editionIds)
            }
            combine(arabicFlow, transFlow) { arabicAyahs, translationRows ->
                SurahReaderSnapshot(
                    surahNumber = surahNum,
                    arabicAyahs = arabicAyahs,
                    translationRows = translationRows
                )
            }
        }
    }

    private val mushafTranslationsWindowFlow = combine(
        mushafWindowPagesFlow,
        activeEditionIdsFlow
    ) { pages, editionIds ->
        pages to editionIds
    }.flatMapLatest { (pages, editionIds) ->
        if (pages.isEmpty() || editionIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            repo.observeTranslationsForPages(pages, editionIds)
        }
    }

    private val catalogFlow = combine(
        repo.allSurahs,
        repo.juzSummaries,
        prefsRepo.settingsFlow,
        repo.downloadedPackages,
        repo.totalTranslationBytes
    ) { surahs, juzs, settings, packages, totalBytes ->
        CatalogBundle(surahs, juzs, settings, packages, totalBytes)
    }

    private val baseDataFlow = combine(
        catalogFlow,
        repo.bookmarks,
        languagePrefsFlow
    ) { catalog, bookmarks, (appLanguage, translationLanguage, showMeanings) ->
        BaseDataBundle(
            surahs = catalog.surahs,
            juzSummaries = catalog.juzSummaries,
            settings = catalog.settings,
            packages = catalog.packages,
            totalBytes = catalog.totalBytes,
            bookmarks = bookmarks,
            appLanguage = appLanguage,
            translationLanguage = translationLanguage,
            showMeanings = showMeanings
        )
    }

    private val mushafReaderDataFlow = combine(
        mushafArabicWindowFlow,
        mushafTranslationsWindowFlow
    ) { arabicAyahs, translationRows ->
        arabicAyahs to translationRows
    }

    private val audioDataFlow = combine(
        audioManager.playbackState,
        audioManager.downloadedAudioKeys,
        audioManager.audioStorageBytes,
        audioManager.surahDownloadStates
    ) { playback, audioKeys, audioBytes, surahDlStates ->
        AudioDataBundle(playback, audioKeys, audioBytes, surahDlStates)
    }

    val uiState: StateFlow<QuranUiState> = combine(
        transient,
        baseDataFlow,
        scrollingReaderDataFlow,
        mushafReaderDataFlow,
        audioDataFlow
    ) { t, base, scrollingData, mushafData, audio ->
        val packagesById = base.packages.associateBy { it.editionId }
        val bookmarkSet = base.bookmarks.map { it.globalNumber }.toSet()
        val surahsByNumber = base.surahs.associateBy { it.surahNumber }
        val activeEditionOrder = resolveEditionIdsForTranslationLanguage(
            translationLanguage = base.translationLanguage,
            showMeanings = base.showMeanings,
            packages = base.packages
        )
        val catalogEditionForTranslationLang = catalogEditionFor(base.translationLanguage)
        val isTranslationLangDownloaded = base.packages.any {
            it.languageCode.equals(base.translationLanguage.code, ignoreCase = true)
        }

        // Atomically resolve Scrolling Reader Ayahs so header & verses always match the same Surah
        val effectiveScrollingData = when {
            t.selectedSurahNumber == null -> SurahReaderSnapshot(null)
            scrollingData.surahNumber == t.selectedSurahNumber &&
                scrollingData.arabicAyahs.isNotEmpty() -> scrollingData
            t.preloadedSurahSnapshot?.surahNumber == t.selectedSurahNumber -> t.preloadedSurahSnapshot
            else -> SurahReaderSnapshot(t.selectedSurahNumber)
        }

        val scrollingTranslationsByGlobal = effectiveScrollingData.translationRows.groupBy { it.globalNumber }
        val displayAyahs = buildDisplayItems(
            arabicAyahs = effectiveScrollingData.arabicAyahs,
            translationsByGlobal = scrollingTranslationsByGlobal,
            activeEditionOrder = activeEditionOrder,
            packagesById = packagesById,
            bookmarkSet = bookmarkSet,
            selectedReciterId = base.settings.selectedReciterId
        )

        // Build Mushaf Pages Window Map
        val mushafTranslationsByGlobal = mushafData.second.groupBy { it.globalNumber }
        val mushafDisplayItems = buildDisplayItems(
            arabicAyahs = mushafData.first,
            translationsByGlobal = mushafTranslationsByGlobal,
            activeEditionOrder = activeEditionOrder,
            packagesById = packagesById,
            bookmarkSet = bookmarkSet,
            selectedReciterId = base.settings.selectedReciterId
        )
        val mushafPagesMap = mushafDisplayItems
            .groupBy { it.page }
            .mapValues { (pageNum, pageAyahs) ->
                buildMushafPageData(pageNum, pageAyahs, surahsByNumber)
            }

        val activeSurahNumberForHeader = if (base.settings.readingLayout.isMushafPageBased) {
            val currentPageData = mushafPagesMap[t.activeMushafPage]
            val focusedAyah = t.highlightedAyahGlobal?.let { g ->
                currentPageData?.ayahs?.firstOrNull { it.globalNumber == g }
            }
            focusedAyah?.surahNumber
                ?: currentPageData?.primarySurahNumber
                ?: t.selectedSurahNumber
        } else {
            t.selectedSurahNumber
        }

        val activeSurahEntity = activeSurahNumberForHeader?.let { num ->
            surahsByNumber[num]
                ?: t.preloadedSurahSnapshot?.takeIf { it.surahNumber == num }?.surahEntity
        }

        QuranUiState(
            isArabicReady = t.isArabicReady,
            initError = t.initError,
            subPage = t.subPage,
            surahs = base.surahs,
            juzSummaries = base.juzSummaries,
            settings = base.settings,
            downloadedPackages = base.packages,
            totalTranslationBytes = base.totalBytes,
            translationDownloadStates = t.translationDownloadStates,
            bookmarks = base.bookmarks,
            activeSurah = activeSurahEntity,
            readerAyahs = displayAyahs,
            activeMushafPage = t.activeMushafPage,
            mushafJumpRequestId = t.mushafJumpRequestId,
            highlightedAyahGlobal = t.highlightedAyahGlobal,
            mushafPages = mushafPagesMap,
            pendingScrollTarget = t.pendingScrollTarget,
            searchQuery = t.searchQuery,
            ayahSearchHits = t.ayahSearchHits,
            isSearching = t.isSearching,
            playbackState = audio.playback,
            downloadedAudioKeys = audio.audioKeys,
            audioStorageBytes = audio.audioBytes,
            surahAudioDownloadStates = audio.surahDlStates,
            inspectedAyahTranslations = t.inspectedAyahTranslations,
            appLanguage = base.appLanguage,
            translationLanguage = base.translationLanguage,
            showMeanings = base.showMeanings,
            catalogEditionForTranslationLanguage = catalogEditionForTranslationLang,
            isTranslationLanguageDownloaded = isTranslationLangDownloaded
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = QuranUiState()
    )

    init {
        initializeArabicQuran()
        // When translation language or Show meanings changes in Settings, invalidate only cached
        // translation snapshots so the reader updates immediately without losing reading position.
        viewModelScope.launch {
            languagePrefsFlow
                .map { (_, translationLanguage, showMeanings) -> translationLanguage to showMeanings }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    transient.update {
                        it.copy(
                            inspectedAyahTranslations = emptyMap(),
                            preloadedSurahSnapshot = null
                        )
                    }
                }
        }
    }

    fun initializeArabicQuran() {
        viewModelScope.launch {
            runCatching {
                repo.ensureArabicQuranLoaded()
            }.onSuccess {
                transient.update { it.copy(isArabicReady = true, initError = null) }
            }.onFailure { err ->
                transient.update {
                    it.copy(
                        isArabicReady = false,
                        initError = err.localizedMessage ?: "Failed to load Arabic Uthmani Quran."
                    )
                }
            }
        }
    }

    fun navigateToNextSurah(): Boolean {
        val current = requestedSurahNumber
            ?: transient.value.selectedSurahNumber
            ?: uiState.value.activeSurah?.surahNumber
            ?: return false
        val target = SurahSwipeGesturePolicy.resolveTargetSurah(current, SurahSwipeDirection.NEXT)
            ?: return false
        openSurah(target, ayahNumber = 1)
        return true
    }

    fun navigateToPreviousSurah(): Boolean {
        val current = requestedSurahNumber
            ?: transient.value.selectedSurahNumber
            ?: uiState.value.activeSurah?.surahNumber
            ?: return false
        val target = SurahSwipeGesturePolicy.resolveTargetSurah(current, SurahSwipeDirection.PREVIOUS)
            ?: return false
        openSurah(target, ayahNumber = 1)
        return true
    }

    fun openSurah(surahNumber: Int, ayahNumber: Int = 1) {
        val safeSurah = surahNumber.coerceIn(1, QuranCatalog.TOTAL_SURAHS)
        val safeAyah = ayahNumber.coerceAtLeast(1)
        requestedSurahNumber = safeSurah
        surahNavigationJob?.cancel()
        surahNavigationJob = viewModelScope.launch {
            val surahEntity = repo.getSurah(safeSurah)
            val surahAyahs = repo.getArabicAyahsSync(safeSurah)
            val targetAyah = surahAyahs.firstOrNull { it.ayahNumberInSurah == safeAyah }
                ?: surahAyahs.firstOrNull()
            val actualAyahNumber = targetAyah?.ayahNumberInSurah ?: 1
            val targetPage = targetAyah?.page ?: 1
            val surahName = surahEntity?.englishName ?: "Surah $safeSurah"

            val currentState = uiState.value
            val activeEditionIds = resolveEditionIdsForTranslationLanguage(
                translationLanguage = currentState.translationLanguage,
                showMeanings = currentState.showMeanings,
                packages = currentState.downloadedPackages
            )
            val translations = if (activeEditionIds.isEmpty()) {
                emptyList()
            } else {
                repo.getTranslationsForSurahSync(safeSurah, activeEditionIds)
            }

            val reqId = nextNavigationRequestId++
            activeScrollingAyah = safeSurah to actualAyahNumber

            transient.update {
                it.copy(
                    subPage = QuranSubPage.READER,
                    selectedSurahNumber = safeSurah,
                    preloadedSurahSnapshot = SurahReaderSnapshot(
                        surahNumber = safeSurah,
                        surahEntity = surahEntity,
                        arabicAyahs = surahAyahs,
                        translationRows = translations
                    ),
                    activeMushafPage = targetPage,
                    mushafJumpRequestId = reqId,
                    highlightedAyahGlobal = if (safeAyah > 1) targetAyah?.globalNumber else null,
                    pendingScrollTarget = PendingScrollTarget(
                        surahNumber = safeSurah,
                        ayahNumber = actualAyahNumber,
                        requestId = reqId
                    )
                )
            }
            prefsRepo.saveLastRead(safeSurah, actualAyahNumber, surahName, targetPage)
        }
    }

    fun openMushafPage(pageNumber: Int, focusGlobalAyah: Int? = null) {
        val safePage = pageNumber.coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES)
        surahNavigationJob?.cancel()
        surahNavigationJob = viewModelScope.launch {
            val pageAyahs = repo.getArabicAyahsForPageSync(safePage)
            val anchor = focusGlobalAyah?.let { g -> pageAyahs.firstOrNull { it.globalNumber == g } }
                ?: pageAyahs.firstOrNull()
            val surahNum = anchor?.surahNumber ?: 1
            val ayahNum = anchor?.ayahNumberInSurah ?: 1
            val surahEntity = repo.getSurah(surahNum)
            val surahName = surahEntity?.englishName ?: "Surah $surahNum"
            val surahAyahs = repo.getArabicAyahsSync(surahNum)
            val currentState = uiState.value
            val activeEditionIds = resolveEditionIdsForTranslationLanguage(
                translationLanguage = currentState.translationLanguage,
                showMeanings = currentState.showMeanings,
                packages = currentState.downloadedPackages
            )
            val translations = if (activeEditionIds.isEmpty()) {
                emptyList()
            } else {
                repo.getTranslationsForSurahSync(surahNum, activeEditionIds)
            }

            val reqId = nextNavigationRequestId++
            requestedSurahNumber = surahNum
            activeScrollingAyah = surahNum to ayahNum

            transient.update {
                it.copy(
                    subPage = QuranSubPage.READER,
                    selectedSurahNumber = surahNum,
                    preloadedSurahSnapshot = SurahReaderSnapshot(
                        surahNumber = surahNum,
                        surahEntity = surahEntity,
                        arabicAyahs = surahAyahs,
                        translationRows = translations
                    ),
                    activeMushafPage = safePage,
                    mushafJumpRequestId = reqId,
                    highlightedAyahGlobal = focusGlobalAyah,
                    pendingScrollTarget = PendingScrollTarget(
                        surahNumber = surahNum,
                        ayahNumber = ayahNum,
                        requestId = reqId
                    )
                )
            }
            prefsRepo.saveLastRead(surahNum, ayahNum, surahName, safePage)
        }
    }

    fun openJuz(juzNumber: Int) {
        val safeJuz = juzNumber.coerceIn(1, QuranCatalog.TOTAL_JUZS)
        viewModelScope.launch {
            val firstAyah = repo.getFirstAyahOfJuz(safeJuz)
            if (firstAyah != null) {
                openSurah(firstAyah.surahNumber, firstAyah.ayahNumberInSurah)
            }
        }
    }

    fun onMushafPageSettled(pageNumber: Int) {
        val safePage = pageNumber.coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES)
        if (transient.value.activeMushafPage == safePage) return

        transient.update { it.copy(activeMushafPage = safePage) }

        mushafSettleJob?.cancel()
        mushafSettleJob = viewModelScope.launch {
            val pageAyahs = repo.getArabicAyahsForPageSync(safePage)
            val currentHighlighted = transient.value.highlightedAyahGlobal
            val highlightedOnPage = currentHighlighted?.let { g ->
                pageAyahs.firstOrNull { it.globalNumber == g }
            }
            val anchor = highlightedOnPage ?: pageAyahs.firstOrNull()
            if (highlightedOnPage == null) {
                transient.update { it.copy(highlightedAyahGlobal = null) }
            }
            if (anchor != null) {
                val surahName = repo.getSurah(anchor.surahNumber)?.englishName
                    ?: "Surah ${anchor.surahNumber}"
                requestedSurahNumber = anchor.surahNumber
                activeScrollingAyah = anchor.surahNumber to anchor.ayahNumberInSurah
                transient.update {
                    it.copy(selectedSurahNumber = anchor.surahNumber)
                }
                prefsRepo.saveLastRead(
                    surahNumber = anchor.surahNumber,
                    ayahNumber = anchor.ayahNumberInSurah,
                    surahName = surahName,
                    pageNumber = safePage
                )
            }
        }
    }

    fun selectMushafAyah(ayah: AyahDisplayItem?) {
        if (ayah == null) {
            transient.update { it.copy(highlightedAyahGlobal = null) }
            return
        }
        requestedSurahNumber = ayah.surahNumber
        activeScrollingAyah = ayah.surahNumber to ayah.ayahNumberInSurah
        transient.update {
            it.copy(
                highlightedAyahGlobal = ayah.globalNumber,
                selectedSurahNumber = ayah.surahNumber
            )
        }
        viewModelScope.launch {
            val surahName = repo.getSurah(ayah.surahNumber)?.englishName ?: "Surah ${ayah.surahNumber}"
            prefsRepo.saveLastRead(
                surahNumber = ayah.surahNumber,
                ayahNumber = ayah.ayahNumberInSurah,
                surahName = surahName,
                pageNumber = ayah.page
            )
        }
    }

    fun setReadingLayout(targetLayout: QuranReadingLayout) {
        val currentState = uiState.value
        val previousLayout = currentState.settings.readingLayout
        if (previousLayout == targetLayout) return

        // Persist the user's selected reading layout independently so rapid page/Surah navigation never cancels it
        viewModelScope.launch {
            prefsRepo.setReadingLayout(targetLayout)
        }

        surahNavigationJob?.cancel()
        surahNavigationJob = viewModelScope.launch {
            when {
                targetLayout.isMushafPageBased && previousLayout.isMushafPageBased -> {
                    // Switching directly between Classic Mushaf and Mushaf Book preserves the exact active page
                    val currentPage = transient.value.activeMushafPage
                        .coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES)
                    val reqId = nextNavigationRequestId++
                    transient.update {
                        it.copy(
                            activeMushafPage = currentPage,
                            mushafJumpRequestId = reqId
                        )
                    }
                }

                targetLayout.isMushafPageBased -> {
                    val activeSurahNum = requestedSurahNumber
                        ?: transient.value.selectedSurahNumber
                        ?: currentState.settings.lastReadSurah
                    val activeAyahNum = activeScrollingAyah
                        ?.takeIf { it.first == activeSurahNum }
                        ?.second
                        ?: if (currentState.settings.lastReadSurah == activeSurahNum) {
                            currentState.settings.lastReadAyah
                        } else {
                            1
                        }
                    val targetAyah = repo.getArabicAyah(activeSurahNum, activeAyahNum)
                        ?: repo.getArabicAyah(activeSurahNum, 1)
                    val targetPage = (targetAyah?.page ?: currentState.settings.lastReadPage)
                        .coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES)
                    val reqId = nextNavigationRequestId++

                    requestedSurahNumber = targetAyah?.surahNumber ?: activeSurahNum
                    activeScrollingAyah = (targetAyah?.surahNumber ?: activeSurahNum) to
                        (targetAyah?.ayahNumberInSurah ?: activeAyahNum)

                    transient.update {
                        it.copy(
                            selectedSurahNumber = targetAyah?.surahNumber ?: activeSurahNum,
                            activeMushafPage = targetPage,
                            mushafJumpRequestId = reqId,
                            highlightedAyahGlobal = targetAyah?.globalNumber?.takeIf { activeAyahNum > 1 }
                        )
                    }
                    if (targetAyah != null) {
                        val surahName = repo.getSurah(targetAyah.surahNumber)?.englishName
                            ?: currentState.settings.lastReadSurahName
                        prefsRepo.saveLastRead(
                            surahNumber = targetAyah.surahNumber,
                            ayahNumber = targetAyah.ayahNumberInSurah,
                            surahName = surahName,
                            pageNumber = targetAyah.page
                        )
                    }
                }

                targetLayout == QuranReadingLayout.SCROLLING -> {
                    val currentPage = transient.value.activeMushafPage
                    val currentPageAyahs = repo.getArabicAyahsForPageSync(currentPage)
                    val selectedOnPage = transient.value.highlightedAyahGlobal?.let { g ->
                        currentPageAyahs.firstOrNull { it.globalNumber == g }
                    }
                    val lastReadOnPage = repo.getArabicAyah(
                        currentState.settings.lastReadSurah,
                        currentState.settings.lastReadAyah
                    )?.takeIf { it.page == currentPage }

                    val anchor = selectedOnPage
                        ?: lastReadOnPage
                        ?: currentPageAyahs.firstOrNull()

                    if (anchor != null) {
                        val surahEntity = repo.getSurah(anchor.surahNumber)
                        val surahName = surahEntity?.englishName ?: "Surah ${anchor.surahNumber}"
                        val surahAyahs = repo.getArabicAyahsSync(anchor.surahNumber)
                        val activeEditionIds = resolveEditionIdsForTranslationLanguage(
                            translationLanguage = currentState.translationLanguage,
                            showMeanings = currentState.showMeanings,
                            packages = currentState.downloadedPackages
                        )
                        val translations = if (activeEditionIds.isEmpty()) {
                            emptyList()
                        } else {
                            repo.getTranslationsForSurahSync(anchor.surahNumber, activeEditionIds)
                        }
                        val reqId = nextNavigationRequestId++

                        requestedSurahNumber = anchor.surahNumber
                        activeScrollingAyah = anchor.surahNumber to anchor.ayahNumberInSurah

                        transient.update {
                            it.copy(
                                selectedSurahNumber = anchor.surahNumber,
                                preloadedSurahSnapshot = SurahReaderSnapshot(
                                    surahNumber = anchor.surahNumber,
                                    surahEntity = surahEntity,
                                    arabicAyahs = surahAyahs,
                                    translationRows = translations
                                ),
                                pendingScrollTarget = PendingScrollTarget(
                                    surahNumber = anchor.surahNumber,
                                    ayahNumber = anchor.ayahNumberInSurah,
                                    requestId = reqId
                                )
                            )
                        }
                        prefsRepo.saveLastRead(
                            surahNumber = anchor.surahNumber,
                            ayahNumber = anchor.ayahNumberInSurah,
                            surahName = surahName,
                            pageNumber = anchor.page
                        )
                    }
                }
            }
        }
    }

    fun openMushafBookAtLastRead() {
        val lastPage = uiState.value.settings.lastReadPage.coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES)
        viewModelScope.launch {
            prefsRepo.setReadingLayout(QuranReadingLayout.MUSHAF_BOOK)
        }
        openMushafPage(lastPage)
    }

    fun setMushafBookTheme(theme: MushafBookTheme) {
        viewModelScope.launch {
            prefsRepo.setMushafBookTheme(theme)
        }
    }

    fun loadTranslationsForAyahInspector(ayah: AyahDisplayItem) {
        viewModelScope.launch {
            val currentState = uiState.value
            val packages = currentState.downloadedPackages
            val orderedIds = resolveEditionIdsForTranslationLanguage(
                translationLanguage = currentState.translationLanguage,
                showMeanings = currentState.showMeanings,
                packages = packages
            )
            if (orderedIds.isEmpty()) {
                transient.update {
                    it.copy(
                        inspectedAyahTranslations = it.inspectedAyahTranslations + (ayah.globalNumber to emptyList())
                    )
                }
                return@launch
            }
            val packagesById = packages.associateBy { it.editionId }
            val rows = repo.getTranslationsForSurahSync(ayah.surahNumber, orderedIds)
                .filter { it.globalNumber == ayah.globalNumber }
                .associateBy { it.editionId }
            val items = orderedIds.mapNotNull { editionId ->
                val pkg = packagesById[editionId] ?: return@mapNotNull null
                val row = rows[editionId] ?: return@mapNotNull null
                DownloadedTranslationDisplay(
                    editionId = pkg.editionId,
                    languageName = pkg.languageName,
                    nativeLanguageName = pkg.nativeLanguageName,
                    translatorName = pkg.translatorName,
                    editionName = pkg.editionName,
                    sourceAttribution = pkg.sourceAttribution,
                    direction = pkg.direction,
                    translatedText = row.translatedText
                )
            }
            transient.update {
                it.copy(
                    inspectedAyahTranslations = it.inspectedAyahTranslations + (ayah.globalNumber to items)
                )
            }
        }
    }

    fun downloadAppLanguageTranslation() {
        val item = catalogEditionFor(uiState.value.translationLanguage) ?: return
        downloadTranslation(item)
    }

    fun syncReaderToPlayingAyah(globalNumber: Int) {
        if (lastSyncedAudioGlobalAyah == globalNumber) return
        val previousAudioSurah = lastSyncedAudioSurah
        lastSyncedAudioGlobalAyah = globalNumber

        viewModelScope.launch {
            val ayah = repo.getArabicAyahByGlobal(globalNumber) ?: return@launch
            lastSyncedAudioSurah = ayah.surahNumber

            val currentViewedSurah = requestedSurahNumber ?: transient.value.selectedSurahNumber
            val userIsOnPlayingSurah = currentViewedSurah == null ||
                currentViewedSurah == ayah.surahNumber ||
                (previousAudioSurah != null && currentViewedSurah == previousAudioSurah)
            if (!userIsOnPlayingSurah) return@launch

            val currentLayout = uiState.value.settings.readingLayout
            val surahName = repo.getSurah(ayah.surahNumber)?.englishName ?: "Surah ${ayah.surahNumber}"
            if (currentLayout.isMushafPageBased) {
                if (transient.value.activeMushafPage != ayah.page ||
                    transient.value.highlightedAyahGlobal != ayah.globalNumber
                ) {
                    val pageChanged = transient.value.activeMushafPage != ayah.page
                    val reqId = if (pageChanged) nextNavigationRequestId++ else transient.value.mushafJumpRequestId
                    requestedSurahNumber = ayah.surahNumber
                    activeScrollingAyah = ayah.surahNumber to ayah.ayahNumberInSurah
                    transient.update {
                        it.copy(
                            activeMushafPage = ayah.page,
                            mushafJumpRequestId = reqId,
                            selectedSurahNumber = ayah.surahNumber,
                            highlightedAyahGlobal = ayah.globalNumber
                        )
                    }
                }
            } else {
                if (transient.value.selectedSurahNumber != ayah.surahNumber) {
                    openSurah(ayah.surahNumber, ayah.ayahNumberInSurah)
                    return@launch
                } else if (transient.value.highlightedAyahGlobal != ayah.globalNumber) {
                    activeScrollingAyah = ayah.surahNumber to ayah.ayahNumberInSurah
                    transient.update {
                        it.copy(highlightedAyahGlobal = ayah.globalNumber)
                    }
                }
            }
            prefsRepo.saveLastRead(
                surahNumber = ayah.surahNumber,
                ayahNumber = ayah.ayahNumberInSurah,
                surahName = surahName,
                pageNumber = ayah.page
            )
        }
    }

    fun clearPendingScrollTarget(requestId: Long) {
        transient.update { state ->
            if (state.pendingScrollTarget?.requestId == requestId) {
                state.copy(pendingScrollTarget = null)
            } else {
                state
            }
        }
    }

    fun updateLastReadPosition(
        surahNumber: Int,
        ayahNumber: Int,
        surahName: String,
        pageNumber: Int? = null
    ) {
        activeScrollingAyah = surahNumber to ayahNumber
        viewModelScope.launch {
            val resolvedPage = pageNumber ?: repo.getArabicAyah(surahNumber, ayahNumber)?.page
            prefsRepo.saveLastRead(surahNumber, ayahNumber, surahName, resolvedPage)
        }
    }

    fun navigateToSubPage(page: QuranSubPage) {
        transient.update { it.copy(subPage = page) }
    }

    fun navigateBackToIndex(): Boolean {
        return if (transient.value.subPage != QuranSubPage.INDEX) {
            transient.update { it.copy(subPage = QuranSubPage.INDEX) }
            true
        } else {
            false
        }
    }

    fun onSearchQueryChange(query: String) {
        transient.update { it.copy(searchQuery = query, isSearching = query.trim().length >= 2) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            transient.update { it.copy(ayahSearchHits = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(220L)
            val hits = repo.searchAyahs(query)
            transient.update { it.copy(ayahSearchHits = hits, isSearching = false) }
        }
    }

    fun setDisplayMode(mode: QuranDisplayMode) {
        viewModelScope.launch {
            prefsRepo.setDisplayMode(mode)
        }
    }

    fun useTranslationInReader(editionId: String) {
        viewModelScope.launch {
            prefsRepo.setSingleActiveTranslation(editionId)
        }
    }

    fun toggleTranslationInReader(editionId: String, enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.toggleTranslationInReader(editionId, enabled)
        }
    }

    fun setArabicFontSize(sizeSp: Float) {
        viewModelScope.launch {
            prefsRepo.setArabicFontSize(sizeSp)
        }
    }

    fun setTranslationFontSize(sizeSp: Float) {
        viewModelScope.launch {
            prefsRepo.setTranslationFontSize(sizeSp)
        }
    }

    fun selectReciter(reciterId: String) {
        viewModelScope.launch {
            prefsRepo.setSelectedReciter(reciterId)
            audioManager.switchReciterIfActive(QuranCatalog.reciterById(reciterId))
        }
    }

    fun downloadTranslation(item: TranslationEditionCatalogItem) {
        if (activeTranslationDownloads[item.editionId]?.isActive == true) return
        activeTranslationDownloads[item.editionId] = viewModelScope.launch {
            transient.update {
                it.copy(
                    translationDownloadStates = it.translationDownloadStates +
                        (item.editionId to DownloadState.InProgress(0.02f, "Starting download..."))
                )
            }
            val result = repo.downloadTranslationPackage(item) { progress, label ->
                transient.update {
                    it.copy(
                        translationDownloadStates = it.translationDownloadStates +
                            (item.editionId to DownloadState.InProgress(progress, label))
                    )
                }
            }
            if (result.isSuccess) {
                transient.update {
                    it.copy(translationDownloadStates = it.translationDownloadStates - item.editionId)
                }
            } else {
                val msg = result.exceptionOrNull()?.message ?: "Download failed."
                transient.update {
                    it.copy(
                        translationDownloadStates = it.translationDownloadStates +
                            (item.editionId to DownloadState.Failed(msg))
                    )
                }
            }
        }
    }

    fun deleteTranslation(editionId: String) {
        activeTranslationDownloads[editionId]?.cancel()
        viewModelScope.launch {
            repo.deleteTranslationPackage(editionId)
            prefsRepo.removeDeletedTranslation(editionId)
            transient.update {
                it.copy(translationDownloadStates = it.translationDownloadStates - editionId)
            }
        }
    }

    fun toggleBookmark(ayah: AyahDisplayItem, surahEnglishName: String) {
        viewModelScope.launch {
            repo.toggleBookmark(
                AyahArabicEntity(
                    globalNumber = ayah.globalNumber,
                    surahNumber = ayah.surahNumber,
                    ayahNumberInSurah = ayah.ayahNumberInSurah,
                    juz = ayah.juz,
                    page = ayah.page,
                    arabicText = ayah.arabicText
                ),
                surahEnglishName = surahEnglishName
            )
        }
    }

    fun removeBookmark(globalNumber: Int) {
        viewModelScope.launch {
            repo.removeBookmark(globalNumber)
        }
    }

    // Audio controls
    fun playAyah(ayah: AyahDisplayItem) {
        lastSyncedAudioGlobalAyah = null
        lastSyncedAudioSurah = ayah.surahNumber
        viewModelScope.launch {
            val surah = repo.getSurah(ayah.surahNumber)
            val allInSurah = repo.getArabicAyahsSync(ayah.surahNumber)
            val target = allInSurah.firstOrNull { it.globalNumber == ayah.globalNumber } ?: return@launch
            val reciter = QuranCatalog.reciterById(uiState.value.settings.selectedReciterId)
            audioManager.playAyah(
                surahAyahs = allInSurah,
                surahEnglishName = surah?.englishName ?: "Surah ${ayah.surahNumber}",
                targetAyah = target,
                reciter = reciter
            )
        }
    }

    fun toggleAudioPlayPause() = audioManager.togglePlayPause()
    fun playNextAyah() = audioManager.playNextAyah()
    fun playPreviousAyah() = audioManager.playPreviousAyah()
    fun stopAudio() {
        lastSyncedAudioGlobalAyah = null
        lastSyncedAudioSurah = null
        audioManager.stopPlayback()
    }
    fun retryAudioPlayback() = audioManager.retryPlayback()

    fun setRepeatMode(
        mode: QuranRepeatMode,
        rangeStartAyah: Int? = null,
        rangeEndAyah: Int? = null
    ) = audioManager.setRepeatMode(
        mode = mode,
        rangeStartAyah = rangeStartAyah,
        rangeEndAyah = rangeEndAyah
    )

    fun downloadSurahAudio(surahNumber: Int, reciter: QuranReciter? = null) {
        val chosenReciter = reciter ?: QuranCatalog.reciterById(uiState.value.settings.selectedReciterId)
        audioManager.downloadSurahAudio(chosenReciter, surahNumber)
    }

    fun deleteSurahAudio(reciterId: String, surahNumber: Int) {
        audioManager.deleteSurahAudio(reciterId, surahNumber)
    }

    fun deleteAllAudio() {
        audioManager.deleteAllAudio()
    }

    override fun onCleared() {
        super.onCleared()
        // Intentionally preserve audioManager ExoPlayer & MediaSessionService across navigation/backgrounding.
    }

    internal companion object {
        fun catalogEditionFor(translationLanguage: TranslationLanguage): TranslationEditionCatalogItem? {
            val preferred = translationLanguage.preferredQuranEditionId
            if (preferred != null) {
                QuranCatalog.translationEditions.firstOrNull { it.editionId == preferred }?.let { return it }
            }
            return QuranCatalog.translationEditions.firstOrNull {
                it.languageCode.equals(translationLanguage.code, ignoreCase = true)
            }
        }

        fun catalogEditionFor(appLanguage: AppLanguage): TranslationEditionCatalogItem? {
            if (appLanguage == AppLanguage.ARABIC) return null
            val mapped = TranslationLanguageCatalog.fromCode(appLanguage.code) ?: return null
            return catalogEditionFor(mapped)
        }

        /**
         * Resolves the single downloaded Quran translation edition matching the active translation language.
         * Never substitutes another language when the selected language is unavailable or not downloaded.
         */
        fun resolveEditionIdsForTranslationLanguage(
            translationLanguage: TranslationLanguage,
            showMeanings: Boolean,
            packages: List<TranslationPackageEntity>
        ): List<String> {
            if (!showMeanings) return emptyList()
            val matching = packages.filter {
                it.languageCode.equals(translationLanguage.code, ignoreCase = true)
            }
            if (matching.isEmpty()) return emptyList()
            val preferredId = translationLanguage.preferredQuranEditionId
            val chosen = preferredId?.let { id -> matching.firstOrNull { it.editionId == id } }
                ?: matching.first()
            return listOf(chosen.editionId)
        }

        fun resolveEditionIdsForAppLanguage(
            appLanguage: AppLanguage,
            showMeanings: Boolean,
            packages: List<TranslationPackageEntity>
        ): List<String> {
            if (!showMeanings || appLanguage == AppLanguage.ARABIC) return emptyList()
            val mapped = TranslationLanguageCatalog.fromCode(appLanguage.code) ?: return emptyList()
            return resolveEditionIdsForTranslationLanguage(mapped, showMeanings, packages)
        }
    }

    private fun buildDisplayItems(
        arabicAyahs: List<AyahArabicEntity>,
        translationsByGlobal: Map<Int, List<AyahTranslationEntity>>,
        activeEditionOrder: List<String>,
        packagesById: Map<String, TranslationPackageEntity>,
        bookmarkSet: Set<Int>,
        selectedReciterId: String
    ): List<AyahDisplayItem> {
        return arabicAyahs.map { ayah ->
            val rowsForAyah = translationsByGlobal[ayah.globalNumber].orEmpty().associateBy { it.editionId }
            val orderedTranslations = activeEditionOrder.mapNotNull { editionId ->
                val pkg = packagesById[editionId] ?: return@mapNotNull null
                val row = rowsForAyah[editionId] ?: return@mapNotNull null
                DownloadedTranslationDisplay(
                    editionId = pkg.editionId,
                    languageName = pkg.languageName,
                    nativeLanguageName = pkg.nativeLanguageName,
                    translatorName = pkg.translatorName,
                    editionName = pkg.editionName,
                    sourceAttribution = pkg.sourceAttribution,
                    direction = pkg.direction,
                    translatedText = row.translatedText
                )
            }
            AyahDisplayItem(
                globalNumber = ayah.globalNumber,
                surahNumber = ayah.surahNumber,
                ayahNumberInSurah = ayah.ayahNumberInSurah,
                juz = ayah.juz,
                page = ayah.page,
                arabicText = ayah.arabicText,
                translations = orderedTranslations,
                isBookmarked = bookmarkSet.contains(ayah.globalNumber),
                isAudioDownloadedForReciter = audioManager.isAyahDownloaded(
                    selectedReciterId,
                    ayah.surahNumber,
                    ayah.globalNumber
                )
            )
        }
    }

    private fun buildMushafPageData(
        pageNumber: Int,
        pageAyahs: List<AyahDisplayItem>,
        surahsByNumber: Map<Int, SurahEntity>
    ): MushafPageData {
        val sections = mutableListOf<MushafSurahSection>()
        var currentGroup = mutableListOf<AyahDisplayItem>()
        var currentSurahNum = -1

        for (ayah in pageAyahs) {
            if (ayah.surahNumber != currentSurahNum && currentGroup.isNotEmpty()) {
                val surahEntity = surahsByNumber[currentSurahNum]
                sections.add(
                    MushafSurahSection(
                        surahNumber = currentSurahNum,
                        surahArabicName = surahEntity?.arabicName ?: "سورة $currentSurahNum",
                        surahEnglishName = surahEntity?.englishName ?: "Surah $currentSurahNum",
                        ayahCount = surahEntity?.ayahCount ?: currentGroup.size,
                        revelationType = surahEntity?.revelationType ?: "",
                        showSurahHeader = currentGroup.first().ayahNumberInSurah == 1,
                        showBismillah = currentGroup.first().ayahNumberInSurah == 1 &&
                            currentSurahNum != 1 &&
                            currentSurahNum != 9,
                        ayahs = currentGroup
                    )
                )
                currentGroup = mutableListOf()
            }
            currentSurahNum = ayah.surahNumber
            currentGroup.add(ayah)
        }
        if (currentGroup.isNotEmpty()) {
            val surahEntity = surahsByNumber[currentSurahNum]
            sections.add(
                MushafSurahSection(
                    surahNumber = currentSurahNum,
                    surahArabicName = surahEntity?.arabicName ?: "سورة $currentSurahNum",
                    surahEnglishName = surahEntity?.englishName ?: "Surah $currentSurahNum",
                    ayahCount = surahEntity?.ayahCount ?: currentGroup.size,
                    revelationType = surahEntity?.revelationType ?: "",
                    showSurahHeader = currentGroup.first().ayahNumberInSurah == 1,
                    showBismillah = currentGroup.first().ayahNumberInSurah == 1 &&
                        currentSurahNum != 1 &&
                        currentSurahNum != 9,
                    ayahs = currentGroup
                )
            )
        }

        val firstAyah = pageAyahs.firstOrNull()
        val primarySurah = firstAyah?.let { surahsByNumber[it.surahNumber] }
        return MushafPageData(
            pageNumber = pageNumber,
            juzNumber = firstAyah?.juz ?: 1,
            primarySurahNumber = primarySurah?.surahNumber ?: (firstAyah?.surahNumber ?: 1),
            primarySurahArabicName = primarySurah?.arabicName ?: "",
            primarySurahEnglishName = primarySurah?.englishName ?: "",
            surahSections = sections,
            ayahs = pageAyahs
        )
    }

    private data class CatalogBundle(
        val surahs: List<SurahEntity>,
        val juzSummaries: List<JuzSummary>,
        val settings: QuranReaderSettings,
        val packages: List<TranslationPackageEntity>,
        val totalBytes: Long
    )

    private data class BaseDataBundle(
        val surahs: List<SurahEntity>,
        val juzSummaries: List<JuzSummary>,
        val settings: QuranReaderSettings,
        val packages: List<TranslationPackageEntity>,
        val totalBytes: Long,
        val bookmarks: List<QuranBookmarkEntity>,
        val appLanguage: AppLanguage,
        val translationLanguage: TranslationLanguage,
        val showMeanings: Boolean
    )

    private data class AudioDataBundle(
        val playback: AudioPlaybackState,
        val audioKeys: Set<String>,
        val audioBytes: Long,
        val surahDlStates: Map<String, DownloadState>
    )
}
