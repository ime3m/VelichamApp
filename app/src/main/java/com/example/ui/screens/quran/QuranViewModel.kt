package com.example.ui.screens.quran

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.quran.QuranAudioRuntime
import com.example.data.quran.QuranPreferencesRepository
import com.example.data.quran.db.AyahArabicEntity
import com.example.data.quran.db.AyahSearchHit
import com.example.data.quran.db.AyahTranslationEntity
import com.example.data.quran.db.QuranBookmarkEntity
import com.example.data.quran.db.SurahEntity
import com.example.data.quran.db.TranslationPackageEntity
import com.example.domain.model.AudioPlaybackState
import com.example.domain.model.AyahDisplayItem
import com.example.domain.model.DownloadState
import com.example.domain.model.DownloadedTranslationDisplay
import com.example.domain.model.JuzSummary
import com.example.domain.model.MushafPageData
import com.example.domain.model.MushafSurahSection
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranDisplayMode
import com.example.domain.model.QuranReaderSettings
import com.example.domain.model.QuranReadingLayout
import com.example.domain.model.QuranReciter
import com.example.domain.model.QuranRepeatMode
import com.example.domain.model.TranslationEditionCatalogItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
    val highlightedAyahGlobal: Int? = null,
    val mushafPages: Map<Int, MushafPageData> = emptyMap(),
    val pendingScrollAyah: Int? = null,
    val searchQuery: String = "",
    val ayahSearchHits: List<AyahSearchHit> = emptyList(),
    val isSearching: Boolean = false,
    val playbackState: AudioPlaybackState = AudioPlaybackState(),
    val downloadedAudioKeys: Set<String> = emptySet(),
    val audioStorageBytes: Long = 0L,
    val surahAudioDownloadStates: Map<String, DownloadState> = emptyMap()
)

private data class QuranTransient(
    val isArabicReady: Boolean = false,
    val initError: String? = null,
    val subPage: QuranSubPage = QuranSubPage.INDEX,
    val selectedSurahNumber: Int? = null,
    val activeMushafPage: Int = 1,
    val highlightedAyahGlobal: Int? = null,
    val pendingScrollAyah: Int? = null,
    val searchQuery: String = "",
    val ayahSearchHits: List<AyahSearchHit> = emptyList(),
    val isSearching: Boolean = false,
    val translationDownloadStates: Map<String, DownloadState> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class QuranViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = QuranAudioRuntime.getRepository(application)
    private val prefsRepo = QuranPreferencesRepository(application.applicationContext)
    private val audioManager = QuranAudioRuntime.getAudioManager(application)

    private val transient = MutableStateFlow(QuranTransient())
    private var searchJob: Job? = null
    private val activeTranslationDownloads = mutableMapOf<String, Job>()

    private val selectedSurahFlow = transient
        .map { it.selectedSurahNumber }
        .distinctUntilChanged()
        .flatMapLatest { surahNum ->
            if (surahNum == null) flowOf(emptyList()) else repo.observeArabicAyahs(surahNum)
        }

    private val mushafWindowPagesFlow = transient
        .map { it.activeMushafPage to it.subPage }
        .distinctUntilChanged()
        .map { (centerPage, subPage) ->
            if (subPage != QuranSubPage.READER) {
                emptyList()
            } else {
                ((centerPage - 1)..(centerPage + 1))
                    .filter { it in 1..QuranCatalog.TOTAL_MUSHAF_PAGES }
            }
        }
        .distinctUntilChanged()

    private val mushafArabicWindowFlow = mushafWindowPagesFlow.flatMapLatest { pages ->
        repo.observeArabicAyahsForPages(pages)
    }

    private val activeEditionIdsFlow = combine(
        prefsRepo.settingsFlow,
        repo.downloadedPackages
    ) { settings, packages ->
        resolveRequestedEditionIds(settings, packages)
    }.distinctUntilChanged()

    private val activeSurahTranslationsFlow = combine(
        transient.map { it.selectedSurahNumber }.distinctUntilChanged(),
        activeEditionIdsFlow
    ) { surahNum, editionIds ->
        surahNum to editionIds
    }.flatMapLatest { (surahNum, editionIds) ->
        if (surahNum == null || editionIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            repo.observeTranslationsForSurah(surahNum, editionIds)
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
        repo.bookmarks
    ) { catalog, bookmarks ->
        BaseDataBundle(
            surahs = catalog.surahs,
            juzSummaries = catalog.juzSummaries,
            settings = catalog.settings,
            packages = catalog.packages,
            totalBytes = catalog.totalBytes,
            bookmarks = bookmarks
        )
    }

    private val scrollingReaderDataFlow = combine(
        selectedSurahFlow,
        activeSurahTranslationsFlow
    ) { arabicAyahs, translationRows ->
        arabicAyahs to translationRows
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
        val activeEditionOrder = resolveActiveEditionOrder(base.settings, packagesById)

        // Build Scrolling Reader Ayahs
        val scrollingTranslationsByGlobal = scrollingData.second.groupBy { it.globalNumber }
        val displayAyahs = buildDisplayItems(
            arabicAyahs = scrollingData.first,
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

        val activeSurahNumberForHeader = if (base.settings.readingLayout == QuranReadingLayout.MUSHAF) {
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

        val activeSurahEntity = activeSurahNumberForHeader?.let { surahsByNumber[it] }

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
            highlightedAyahGlobal = t.highlightedAyahGlobal,
            mushafPages = mushafPagesMap,
            pendingScrollAyah = t.pendingScrollAyah,
            searchQuery = t.searchQuery,
            ayahSearchHits = t.ayahSearchHits,
            isSearching = t.isSearching,
            playbackState = audio.playback,
            downloadedAudioKeys = audio.audioKeys,
            audioStorageBytes = audio.audioBytes,
            surahAudioDownloadStates = audio.surahDlStates
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = QuranUiState()
    )

    init {
        initializeArabicQuran()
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

    fun openSurah(surahNumber: Int, ayahNumber: Int = 1) {
        val safeSurah = surahNumber.coerceIn(1, QuranCatalog.TOTAL_SURAHS)
        val safeAyah = ayahNumber.coerceAtLeast(1)
        viewModelScope.launch {
            val targetAyah = repo.getArabicAyah(safeSurah, safeAyah)
                ?: repo.getArabicAyah(safeSurah, 1)
            val targetPage = targetAyah?.page ?: 1
            val surahName = repo.getSurah(safeSurah)?.englishName ?: "Surah $safeSurah"

            transient.update {
                it.copy(
                    subPage = QuranSubPage.READER,
                    selectedSurahNumber = safeSurah,
                    activeMushafPage = targetPage,
                    highlightedAyahGlobal = targetAyah?.globalNumber,
                    pendingScrollAyah = safeAyah
                )
            }
            prefsRepo.saveLastRead(safeSurah, safeAyah, surahName, targetPage)
        }
    }

    fun openMushafPage(pageNumber: Int, focusGlobalAyah: Int? = null) {
        val safePage = pageNumber.coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES)
        viewModelScope.launch {
            val pageAyahs = repo.getArabicAyahsForPageSync(safePage)
            val anchor = focusGlobalAyah?.let { g -> pageAyahs.firstOrNull { it.globalNumber == g } }
                ?: pageAyahs.firstOrNull()
            val surahNum = anchor?.surahNumber ?: 1
            val ayahNum = anchor?.ayahNumberInSurah ?: 1
            val surahName = repo.getSurah(surahNum)?.englishName ?: "Surah $surahNum"

            transient.update {
                it.copy(
                    subPage = QuranSubPage.READER,
                    selectedSurahNumber = surahNum,
                    activeMushafPage = safePage,
                    highlightedAyahGlobal = focusGlobalAyah,
                    pendingScrollAyah = ayahNum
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

        viewModelScope.launch {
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
        if (currentState.settings.readingLayout == targetLayout) return

        viewModelScope.launch {
            when (targetLayout) {
                QuranReadingLayout.MUSHAF -> {
                    val playingGlobal = currentState.playbackState.activeGlobalAyah
                    val targetAyah = playingGlobal?.let { repo.getArabicAyahByGlobal(it) }
                        ?: repo.getArabicAyah(
                            currentState.settings.lastReadSurah,
                            currentState.settings.lastReadAyah
                        )
                    val targetPage = targetAyah?.page ?: currentState.settings.lastReadPage
                    transient.update {
                        it.copy(
                            activeMushafPage = targetPage.coerceIn(1, QuranCatalog.TOTAL_MUSHAF_PAGES),
                            highlightedAyahGlobal = targetAyah?.globalNumber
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

                QuranReadingLayout.SCROLLING -> {
                    val currentPage = transient.value.activeMushafPage
                    val currentPageAyahs = repo.getArabicAyahsForPageSync(currentPage)
                    val playingOnPage = currentState.playbackState.activeGlobalAyah?.let { g ->
                        currentPageAyahs.firstOrNull { it.globalNumber == g }
                    }
                    val selectedOnPage = transient.value.highlightedAyahGlobal?.let { g ->
                        currentPageAyahs.firstOrNull { it.globalNumber == g }
                    }
                    val lastReadOnPage = repo.getArabicAyah(
                        currentState.settings.lastReadSurah,
                        currentState.settings.lastReadAyah
                    )?.takeIf { it.page == currentPage }

                    val anchor = playingOnPage
                        ?: selectedOnPage
                        ?: lastReadOnPage
                        ?: currentPageAyahs.firstOrNull()

                    if (anchor != null) {
                        val surahName = repo.getSurah(anchor.surahNumber)?.englishName
                            ?: "Surah ${anchor.surahNumber}"
                        transient.update {
                            it.copy(
                                selectedSurahNumber = anchor.surahNumber,
                                pendingScrollAyah = anchor.ayahNumberInSurah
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
            prefsRepo.setReadingLayout(targetLayout)
        }
    }

    fun syncReaderToPlayingAyah(globalNumber: Int) {
        viewModelScope.launch {
            val ayah = repo.getArabicAyahByGlobal(globalNumber) ?: return@launch
            val currentLayout = uiState.value.settings.readingLayout
            val surahName = repo.getSurah(ayah.surahNumber)?.englishName ?: "Surah ${ayah.surahNumber}"
            if (currentLayout == QuranReadingLayout.MUSHAF) {
                if (transient.value.activeMushafPage != ayah.page ||
                    transient.value.highlightedAyahGlobal != ayah.globalNumber
                ) {
                    transient.update {
                        it.copy(
                            activeMushafPage = ayah.page,
                            selectedSurahNumber = ayah.surahNumber,
                            highlightedAyahGlobal = ayah.globalNumber
                        )
                    }
                }
            } else {
                if (transient.value.selectedSurahNumber != ayah.surahNumber) {
                    transient.update {
                        it.copy(
                            selectedSurahNumber = ayah.surahNumber,
                            highlightedAyahGlobal = ayah.globalNumber,
                            pendingScrollAyah = ayah.ayahNumberInSurah
                        )
                    }
                } else if (transient.value.highlightedAyahGlobal != ayah.globalNumber) {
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

    fun clearPendingScrollAyah() {
        transient.update { it.copy(pendingScrollAyah = null) }
    }

    fun updateLastReadPosition(
        surahNumber: Int,
        ayahNumber: Int,
        surahName: String,
        pageNumber: Int? = null
    ) {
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
    fun stopAudio() = audioManager.stopPlayback()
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

    private fun resolveRequestedEditionIds(
        settings: QuranReaderSettings,
        packages: List<TranslationPackageEntity>
    ): List<String> {
        if (settings.displayMode == QuranDisplayMode.ARABIC_ONLY) return emptyList()
        val downloadedIds = packages.map { it.editionId }.toSet()
        return when (settings.displayMode) {
            QuranDisplayMode.ARABIC_ONLY -> emptyList()
            QuranDisplayMode.ARABIC_SINGLE_TRANSLATION -> {
                val chosen = settings.activeTranslationIds.firstOrNull { it in downloadedIds }
                    ?: packages.firstOrNull()?.editionId
                listOfNotNull(chosen)
            }
            QuranDisplayMode.ARABIC_MULTI_TRANSLATIONS -> {
                val multi = settings.activeTranslationIds.filter { it in downloadedIds }
                if (multi.isNotEmpty()) multi else listOfNotNull(packages.firstOrNull()?.editionId)
            }
        }
    }

    private fun resolveActiveEditionOrder(
        settings: QuranReaderSettings,
        packagesById: Map<String, TranslationPackageEntity>
    ): List<String> {
        return when (settings.displayMode) {
            QuranDisplayMode.ARABIC_ONLY -> emptyList()
            QuranDisplayMode.ARABIC_SINGLE_TRANSLATION -> {
                val first = settings.activeTranslationIds.firstOrNull { packagesById.containsKey(it) }
                    ?: packagesById.keys.firstOrNull()
                listOfNotNull(first)
            }
            QuranDisplayMode.ARABIC_MULTI_TRANSLATIONS -> {
                val orderedCatalogIds = QuranCatalog.translationEditions.map { it.editionId }
                val selected = orderedCatalogIds.filter {
                    settings.activeTranslationIds.contains(it) && packagesById.containsKey(it)
                }
                selected.ifEmpty { listOfNotNull(packagesById.keys.firstOrNull()) }
            }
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
        val bookmarks: List<QuranBookmarkEntity>
    )

    private data class AudioDataBundle(
        val playback: AudioPlaybackState,
        val audioKeys: Set<String>,
        val audioBytes: Long,
        val surahDlStates: Map<String, DownloadState>
    )
}
