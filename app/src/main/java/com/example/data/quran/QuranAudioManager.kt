package com.example.data.quran

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.quran.db.AyahArabicEntity
import com.example.domain.model.AudioPlaybackState
import com.example.domain.model.DownloadState
import com.example.domain.model.QuranCatalog
import com.example.domain.model.QuranReciter
import com.example.domain.model.QuranRepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class QuranAudioManager(
    private val context: Context,
    private val quranRepository: QuranRepository,
    private val customPlayerFactory: ((Context) -> ExoPlayer)? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 3, TimeUnit.MINUTES))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private var exoPlayer: ExoPlayer? = null
    private var currentPlaylistSpec: QuranPlaylistSpec? = null
    private var fullSurahAyahs: List<AyahArabicEntity> = emptyList()
    private var currentPlaylistSurahName: String = ""
    private var currentReciter: QuranReciter = QuranCatalog.reciters.first()
    private var currentRepeatMode: QuranRepeatMode = QuranRepeatMode.CONTINUOUS_SURAH
    private var repeatRangeStartAyah: Int? = null
    private var repeatRangeEndAyah: Int? = null
    private val downloadJobs = mutableMapOf<String, Job>()
    private var progressJob: Job? = null

    private val _playbackState = MutableStateFlow(AudioPlaybackState())
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    private val _downloadedAudioKeys = MutableStateFlow<Set<String>>(emptySet())
    val downloadedAudioKeys: StateFlow<Set<String>> = _downloadedAudioKeys.asStateFlow()

    private val _audioStorageBytes = MutableStateFlow(0L)
    val audioStorageBytes: StateFlow<Long> = _audioStorageBytes.asStateFlow()

    private val _surahDownloadStates = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val surahDownloadStates: StateFlow<Map<String, DownloadState>> = _surahDownloadStates.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val playlist = currentPlaylistSpec?.ayahs.orEmpty()
            val player = exoPlayer ?: return
            val targetGlobal = mediaItem?.mediaId?.toIntOrNull()
            val resolvedAyah = targetGlobal?.let { g ->
                playlist.firstOrNull { it.globalNumber == g }
            } ?: playlist.getOrNull(player.currentMediaItemIndex)

            if (resolvedAyah != null) {
                val isOffline = isAyahDownloaded(
                    currentReciter.id,
                    resolvedAyah.surahNumber,
                    resolvedAyah.globalNumber
                )
                val rawDur = player.duration
                val safeDur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else 0L
                val safePos = player.currentPosition.coerceAtLeast(0L)
                _playbackState.update { state ->
                    state.copy(
                        activeGlobalAyah = resolvedAyah.globalNumber,
                        activeSurahNumber = resolvedAyah.surahNumber,
                        activeAyahInSurah = resolvedAyah.ayahNumberInSurah,
                        activeSurahName = currentPlaylistSurahName,
                        reciterId = currentReciter.id,
                        reciterName = currentReciter.name,
                        repeatMode = currentRepeatMode,
                        repeatRangeStartAyah = repeatRangeStartAyah,
                        repeatRangeEndAyah = repeatRangeEndAyah,
                        isPlaying = player.isPlaying,
                        isBuffering = player.playbackState == Player.STATE_BUFFERING && !isOffline,
                        isPlayingOfflineFile = isOffline,
                        currentPositionMs = safePos,
                        durationMs = safeDur,
                        errorMessage = null,
                        canRetry = false
                    )
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    val activeOffline = _playbackState.value.isPlayingOfflineFile
                    _playbackState.update {
                        it.copy(
                            isBuffering = !activeOffline,
                            isPlaying = player.isPlaying
                        )
                    }
                }
                Player.STATE_READY -> {
                    val rawDur = player.duration
                    val safeDur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else 0L
                    _playbackState.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = player.isPlaying,
                            currentPositionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = safeDur,
                            errorMessage = null,
                            canRetry = false
                        )
                    }
                    if (player.isPlaying) {
                        startProgressLoopIfNeeded()
                    }
                }
                Player.STATE_ENDED -> {
                    progressJob?.cancel()
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            currentPositionMs = it.durationMs,
                            canRetry = false
                        )
                    }
                    stopMediaServiceIfReal()
                }
                Player.STATE_IDLE -> {
                    progressJob?.cancel()
                    _playbackState.update {
                        it.copy(isBuffering = false)
                    }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = exoPlayer
            val rawDur = player?.duration ?: C.TIME_UNSET
            val safeDur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else _playbackState.value.durationMs
            val safePos = player?.currentPosition?.coerceAtLeast(0L) ?: _playbackState.value.currentPositionMs
            _playbackState.update {
                it.copy(
                    isPlaying = isPlaying,
                    currentPositionMs = safePos,
                    durationMs = safeDur,
                    errorMessage = if (isPlaying) null else it.errorMessage,
                    canRetry = if (isPlaying) false else it.canRetry
                )
            }
            if (isPlaying) {
                startProgressLoopIfNeeded()
                syncMediaServiceIfReal()
            } else {
                progressJob?.cancel()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            progressJob?.cancel()
            val activeState = _playbackState.value
            val ayahLabel = activeState.activeAyahInSurah?.toString() ?: "selected"
            val msg = if (activeState.isPlayingOfflineFile) {
                "Unable to play cached audio file for Ayah $ayahLabel."
            } else {
                "Stream interrupted at Ayah $ayahLabel. Check your connection and tap Retry, or download Surah audio offline."
            }
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = msg,
                    canRetry = true
                )
            }
        }
    }

    init {
        scope.launch { refreshStorageInventory() }
    }

    private fun startProgressLoopIfNeeded() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val player = exoPlayer ?: break
                if (!player.isPlaying) break
                // Battery & performance guard: only push 400ms UI progress ticks when UI is observing.
                if (_playbackState.subscriptionCount.value > 0) {
                    val rawDur = player.duration
                    val safeDur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else _playbackState.value.durationMs
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    _playbackState.update {
                        if (it.currentPositionMs == pos && it.durationMs == safeDur) {
                            it
                        } else {
                            it.copy(currentPositionMs = pos, durationMs = safeDur)
                        }
                    }
                }
                delay(400L)
            }
        }
    }

    private fun syncMediaServiceIfReal() {
        if (customPlayerFactory == null) {
            QuranMediaSessionService.startOrSync(context)
        }
    }

    private fun stopMediaServiceIfReal() {
        if (customPlayerFactory == null) {
            QuranMediaSessionService.stopIfRunning(context)
        }
    }

    private fun audioRootDir(): File = File(context.filesDir, "quran_audio")

    fun audioKey(reciterId: String, surahNumber: Int): String = "${reciterId}_$surahNumber"

    fun localAyahFile(reciterId: String, surahNumber: Int, globalAyahNumber: Int): File {
        return File(audioRootDir(), "$reciterId/$surahNumber/$globalAyahNumber.mp3")
    }

    fun isAyahDownloaded(reciterId: String, surahNumber: Int, globalAyahNumber: Int): Boolean {
        val file = localAyahFile(reciterId, surahNumber, globalAyahNumber)
        return file.exists() && file.length() > 512L
    }

    internal fun playerInstanceForTesting(): ExoPlayer? = exoPlayer

    @OptIn(UnstableApi::class)
    fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        val built = if (customPlayerFactory != null) {
            customPlayerFactory.invoke(context)
        } else {
            val okHttpDataSourceFactory = OkHttpDataSource.Factory(httpClient)
                .setUserAgent("VelichamAndroid/1.0")
            val dataSourceFactory = DefaultDataSource.Factory(context, okHttpDataSourceFactory)
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 15_000,
                    /* maxBufferMs = */ 60_000,
                    /* bufferForPlaybackMs = */ 500,
                    /* bufferForPlaybackAfterRebufferMs = */ 1_200
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()

            ExoPlayer.Builder(context)
                .setLooper(Looper.getMainLooper())
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .setLoadControl(loadControl)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()
        }

        val audioAttrs = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .setUsage(C.USAGE_MEDIA)
            .build()
        built.setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
        built.pauseAtEndOfMediaItems = false
        built.skipSilenceEnabled = false
        built.addListener(playerListener)
        exoPlayer = built
        return built
    }

    suspend fun refreshStorageInventory() = withContext(Dispatchers.IO) {
        val root = audioRootDir()
        if (!root.exists()) {
            _downloadedAudioKeys.value = emptySet()
            _audioStorageBytes.value = 0L
            return@withContext
        }

        var totalBytes = 0L
        val keys = mutableSetOf<String>()
        root.listFiles()?.forEach { reciterDir ->
            if (reciterDir.isDirectory) {
                reciterDir.listFiles()?.forEach { surahDir ->
                    if (surahDir.isDirectory) {
                        val surahNum = surahDir.name.toIntOrNull()
                        val files = surahDir.listFiles()?.filter { it.isFile && it.length() > 512L }.orEmpty()
                        if (surahNum != null && files.isNotEmpty()) {
                            totalBytes += files.sumOf { it.length() }
                            val expectedCount = quranRepository.getSurah(surahNum)?.ayahCount ?: files.size
                            if (files.size >= expectedCount) {
                                keys.add(audioKey(reciterDir.name, surahNum))
                            }
                        }
                    }
                }
            }
        }
        _downloadedAudioKeys.value = keys
        _audioStorageBytes.value = totalBytes
    }

    fun playAyah(
        surahAyahs: List<AyahArabicEntity>,
        surahEnglishName: String,
        targetAyah: AyahArabicEntity,
        reciter: QuranReciter
    ) {
        if (surahAyahs.isEmpty()) return

        fullSurahAyahs = surahAyahs
        currentPlaylistSurahName = surahEnglishName
        currentReciter = reciter

        val activeState = _playbackState.value
        val player = ensurePlayer()

        // If user taps Play on an Ayah outside an active Repeat Range, switch seamlessly to continuous Surah mode
        if (currentRepeatMode == QuranRepeatMode.REPEAT_RANGE) {
            val activeRange = QuranPlaylistPlanner.normalizeRange(
                surahAyahs,
                repeatRangeStartAyah,
                repeatRangeEndAyah
            )
            if (activeRange == null || targetAyah.ayahNumberInSurah !in activeRange ||
                currentPlaylistSpec?.surahNumber != targetAyah.surahNumber
            ) {
                currentRepeatMode = QuranRepeatMode.CONTINUOUS_SURAH
                repeatRangeStartAyah = null
                repeatRangeEndAyah = null
            }
        }

        if (activeState.activeGlobalAyah == targetAyah.globalNumber &&
            activeState.reciterId == reciter.id &&
            !activeState.canRetry &&
            currentPlaylistSpec != null
        ) {
            togglePlayPause()
            return
        }

        val nextSpec = QuranPlaylistPlanner.buildPlaylistSpec(
            surahAyahs = surahAyahs,
            reciterId = reciter.id,
            repeatMode = currentRepeatMode,
            rangeStartAyah = repeatRangeStartAyah,
            rangeEndAyah = repeatRangeEndAyah
        )
        val targetIndex = QuranPlaylistPlanner.resolveTargetIndex(nextSpec.ayahs, targetAyah.globalNumber)
        val resolvedTarget = nextSpec.ayahs.getOrNull(targetIndex) ?: targetAyah
        val isLocal = isAyahDownloaded(reciter.id, resolvedTarget.surahNumber, resolvedTarget.globalNumber)

        _playbackState.value = AudioPlaybackState(
            activeGlobalAyah = resolvedTarget.globalNumber,
            activeSurahNumber = resolvedTarget.surahNumber,
            activeAyahInSurah = resolvedTarget.ayahNumberInSurah,
            activeSurahName = surahEnglishName,
            reciterId = reciter.id,
            reciterName = reciter.name,
            repeatMode = currentRepeatMode,
            repeatRangeStartAyah = nextSpec.normalizedRange?.first,
            repeatRangeEndAyah = nextSpec.normalizedRange?.last,
            isPlaying = false,
            isBuffering = !isLocal,
            isPlayingOfflineFile = isLocal,
            currentPositionMs = 0L,
            durationMs = 0L,
            errorMessage = null,
            canRetry = false
        )

        val needsReload = QuranPlaylistPlanner.requiresPlaylistReload(currentPlaylistSpec, nextSpec) ||
            player.mediaItemCount != nextSpec.ayahs.size

        player.repeatMode = exoRepeatModeFor(currentRepeatMode)

        if (!needsReload && !activeState.canRetry && player.playbackState != Player.STATE_IDLE) {
            player.seekTo(targetIndex, 0L)
            player.playWhenReady = true
            player.play()
        } else {
            currentPlaylistSpec = nextSpec
            val mediaItems = buildMediaItems(nextSpec.ayahs, reciter)
            player.setMediaItems(mediaItems, targetIndex, 0L)
            player.prepare()
            player.playWhenReady = true
            player.play()
        }
        syncMediaServiceIfReal()
    }

    fun setRepeatMode(
        mode: QuranRepeatMode,
        rangeStartAyah: Int? = null,
        rangeEndAyah: Int? = null
    ) {
        currentRepeatMode = mode
        if (mode == QuranRepeatMode.REPEAT_RANGE && fullSurahAyahs.isNotEmpty()) {
            val fallbackAyah = _playbackState.value.activeAyahInSurah
                ?: fullSurahAyahs.first().ayahNumberInSurah
            val normalized = QuranPlaylistPlanner.normalizeRange(
                surahAyahs = fullSurahAyahs,
                startAyah = rangeStartAyah ?: repeatRangeStartAyah ?: fallbackAyah,
                endAyah = rangeEndAyah ?: repeatRangeEndAyah ?: fullSurahAyahs.last().ayahNumberInSurah
            )
            repeatRangeStartAyah = normalized?.first
            repeatRangeEndAyah = normalized?.last
        } else if (mode != QuranRepeatMode.REPEAT_RANGE) {
            repeatRangeStartAyah = null
            repeatRangeEndAyah = null
        }

        val player = exoPlayer
        val activeGlobal = _playbackState.value.activeGlobalAyah
        if (player == null || fullSurahAyahs.isEmpty() || activeGlobal == null) {
            _playbackState.update {
                it.copy(
                    repeatMode = currentRepeatMode,
                    repeatRangeStartAyah = repeatRangeStartAyah,
                    repeatRangeEndAyah = repeatRangeEndAyah
                )
            }
            return
        }

        val nextSpec = QuranPlaylistPlanner.buildPlaylistSpec(
            surahAyahs = fullSurahAyahs,
            reciterId = currentReciter.id,
            repeatMode = currentRepeatMode,
            rangeStartAyah = repeatRangeStartAyah,
            rangeEndAyah = repeatRangeEndAyah
        )
        val shouldPlay = player.playWhenReady || player.isPlaying
        val needsReload = QuranPlaylistPlanner.requiresPlaylistReload(currentPlaylistSpec, nextSpec)

        player.repeatMode = exoRepeatModeFor(currentRepeatMode)

        if (needsReload && nextSpec.ayahs.isNotEmpty()) {
            val preserveIndex = nextSpec.ayahs.indexOfFirst { it.globalNumber == activeGlobal }
            val startIndex = if (preserveIndex >= 0) preserveIndex else 0
            val startPosMs = if (preserveIndex >= 0) player.currentPosition.coerceAtLeast(0L) else 0L
            val targetAyah = nextSpec.ayahs[startIndex]
            val isOffline = isAyahDownloaded(
                currentReciter.id,
                targetAyah.surahNumber,
                targetAyah.globalNumber
            )

            currentPlaylistSpec = nextSpec
            player.setMediaItems(buildMediaItems(nextSpec.ayahs, currentReciter), startIndex, startPosMs)
            player.prepare()
            player.playWhenReady = shouldPlay
            if (shouldPlay) player.play()

            _playbackState.update {
                it.copy(
                    activeGlobalAyah = targetAyah.globalNumber,
                    activeSurahNumber = targetAyah.surahNumber,
                    activeAyahInSurah = targetAyah.ayahNumberInSurah,
                    isPlayingOfflineFile = isOffline,
                    repeatMode = currentRepeatMode,
                    repeatRangeStartAyah = nextSpec.normalizedRange?.first,
                    repeatRangeEndAyah = nextSpec.normalizedRange?.last
                )
            }
        } else {
            currentPlaylistSpec = nextSpec
            _playbackState.update {
                it.copy(
                    repeatMode = currentRepeatMode,
                    repeatRangeStartAyah = nextSpec.normalizedRange?.first,
                    repeatRangeEndAyah = nextSpec.normalizedRange?.last
                )
            }
        }
    }

    fun switchReciterIfActive(reciter: QuranReciter) {
        currentReciter = reciter
        val activeGlobal = _playbackState.value.activeGlobalAyah
        val player = exoPlayer
        if (activeGlobal == null || player == null || fullSurahAyahs.isEmpty()) {
            _playbackState.update {
                it.copy(reciterId = reciter.id, reciterName = reciter.name)
            }
            return
        }

        val wasPlaying = player.isPlaying || player.playWhenReady
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val nextSpec = QuranPlaylistPlanner.buildPlaylistSpec(
            surahAyahs = fullSurahAyahs,
            reciterId = reciter.id,
            repeatMode = currentRepeatMode,
            rangeStartAyah = repeatRangeStartAyah,
            rangeEndAyah = repeatRangeEndAyah
        )
        val targetIndex = QuranPlaylistPlanner.resolveTargetIndex(nextSpec.ayahs, activeGlobal)
        val targetAyah = nextSpec.ayahs.getOrNull(targetIndex) ?: return
        val isLocal = isAyahDownloaded(reciter.id, targetAyah.surahNumber, targetAyah.globalNumber)

        currentPlaylistSpec = nextSpec
        player.setMediaItems(buildMediaItems(nextSpec.ayahs, reciter), targetIndex, positionMs)
        player.repeatMode = exoRepeatModeFor(currentRepeatMode)
        player.prepare()
        player.playWhenReady = wasPlaying
        if (wasPlaying) player.play()

        _playbackState.update {
            it.copy(
                reciterId = reciter.id,
                reciterName = reciter.name,
                isPlayingOfflineFile = isLocal,
                isBuffering = wasPlaying && !isLocal,
                errorMessage = null,
                canRetry = false
            )
        }
        syncMediaServiceIfReal()
    }

    fun retryPlayback() {
        val player = exoPlayer ?: return
        val playlist = currentPlaylistSpec?.ayahs.orEmpty()
        val activeGlobal = _playbackState.value.activeGlobalAyah ?: return
        val targetIndex = QuranPlaylistPlanner.resolveTargetIndex(playlist, activeGlobal)
        val targetAyah = playlist.getOrNull(targetIndex) ?: return
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val isLocal = isAyahDownloaded(currentReciter.id, targetAyah.surahNumber, targetAyah.globalNumber)

        _playbackState.update {
            it.copy(
                isBuffering = !isLocal,
                isPlayingOfflineFile = isLocal,
                errorMessage = null,
                canRetry = false
            )
        }

        player.setMediaItems(buildMediaItems(playlist, currentReciter), targetIndex, positionMs)
        player.repeatMode = exoRepeatModeFor(currentRepeatMode)
        player.prepare()
        player.playWhenReady = true
        player.play()
        syncMediaServiceIfReal()
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (_playbackState.value.canRetry) {
            retryPlayback()
            return
        }
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                val restartIndex = if (currentRepeatMode == QuranRepeatMode.REPEAT_RANGE) {
                    0
                } else {
                    player.currentMediaItemIndex
                }
                player.seekTo(restartIndex, 0L)
            }
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            }
            player.play()
            syncMediaServiceIfReal()
        }
    }

    fun playNextAyah() {
        val player = exoPlayer ?: return
        val playlist = currentPlaylistSpec?.ayahs.orEmpty()
        if (playlist.isEmpty()) return
        val currentIdx = player.currentMediaItemIndex
        val nextIdx = when {
            currentIdx in 0 until playlist.lastIndex -> currentIdx + 1
            currentRepeatMode == QuranRepeatMode.REPEAT_RANGE -> 0
            else -> return
        }
        player.seekTo(nextIdx, 0L)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
        syncMediaServiceIfReal()
    }

    fun playPreviousAyah() {
        val player = exoPlayer ?: return
        val playlist = currentPlaylistSpec?.ayahs.orEmpty()
        if (playlist.isEmpty()) return
        val currentIdx = player.currentMediaItemIndex
        val prevIdx = when {
            currentIdx > 0 -> currentIdx - 1
            currentRepeatMode == QuranRepeatMode.REPEAT_RANGE -> playlist.lastIndex
            else -> return
        }
        player.seekTo(prevIdx, 0L)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
        syncMediaServiceIfReal()
    }

    fun stopPlayback() {
        progressJob?.cancel()
        exoPlayer?.let { player ->
            runCatching {
                player.stop()
                player.clearMediaItems()
            }
        }
        currentPlaylistSpec = null
        _playbackState.value = AudioPlaybackState(
            reciterId = currentReciter.id,
            reciterName = currentReciter.name,
            repeatMode = currentRepeatMode,
            repeatRangeStartAyah = repeatRangeStartAyah,
            repeatRangeEndAyah = repeatRangeEndAyah
        )
        stopMediaServiceIfReal()
    }

    fun downloadSurahAudio(reciter: QuranReciter, surahNumber: Int) {
        val key = audioKey(reciter.id, surahNumber)
        if (downloadJobs[key]?.isActive == true) return

        downloadJobs[key] = scope.launch {
            _surahDownloadStates.update {
                it + (key to DownloadState.InProgress(0.02f, "Preparing Surah audio..."))
            }

            val result = withContext(Dispatchers.IO) {
                try {
                    val ayahs = quranRepository.getArabicAyahsSync(surahNumber)
                    if (ayahs.isEmpty()) {
                        return@withContext Result.failure<Unit>(IllegalStateException("Surah verses not available."))
                    }

                    val targetDir = File(audioRootDir(), "${reciter.id}/$surahNumber")
                    if (!targetDir.exists()) targetDir.mkdirs()

                    ayahs.forEachIndexed { index, ayah ->
                        val dest = File(targetDir, "${ayah.globalNumber}.mp3")
                        if (!dest.exists() || dest.length() <= 512L) {
                            val req = Request.Builder()
                                .url(reciter.ayahAudioUrl(ayah.globalNumber))
                                .header("User-Agent", "VelichamAndroid/1.0")
                                .build()
                            httpClient.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful) {
                                    return@withContext Result.failure<Unit>(
                                        IllegalStateException("Audio download failed (HTTP ${resp.code}) at Ayah ${ayah.ayahNumberInSurah}.")
                                    )
                                }
                                val body = resp.body
                                    ?: return@withContext Result.failure<Unit>(
                                        IllegalStateException("Empty audio response at Ayah ${ayah.ayahNumberInSurah}.")
                                    )
                                val temp = File(targetDir, "${ayah.globalNumber}.tmp")
                                body.byteStream().use { input ->
                                    FileOutputStream(temp).use { out ->
                                        input.copyTo(out)
                                    }
                                }
                                temp.renameTo(dest)
                            }
                        }

                        val progress = (index + 1).toFloat() / ayahs.size.toFloat()
                        _surahDownloadStates.update {
                            it + (key to DownloadState.InProgress(
                                progress = progress,
                                statusLabel = "Downloaded ${index + 1} / ${ayahs.size} Ayahs"
                            ))
                        }
                    }
                    Result.success(Unit)
                } catch (t: Throwable) {
                    Result.failure(
                        IllegalStateException(
                            t.localizedMessage ?: "Audio download failed. Check your connection."
                        )
                    )
                }
            }

            refreshStorageInventory()
            if (result.isSuccess) {
                _surahDownloadStates.update { it - key }
            } else {
                val msg = result.exceptionOrNull()?.message ?: "Download failed"
                _surahDownloadStates.update { it + (key to DownloadState.Failed(msg)) }
            }
        }
    }

    fun deleteSurahAudio(reciterId: String, surahNumber: Int) {
        val key = audioKey(reciterId, surahNumber)
        downloadJobs[key]?.cancel()
        scope.launch(Dispatchers.IO) {
            val dir = File(audioRootDir(), "$reciterId/$surahNumber")
            if (dir.exists()) dir.deleteRecursively()
            refreshStorageInventory()
            _surahDownloadStates.update { it - key }
        }
    }

    fun deleteAllAudioForReciter(reciterId: String) {
        scope.launch(Dispatchers.IO) {
            val dir = File(audioRootDir(), reciterId)
            if (dir.exists()) dir.deleteRecursively()
            refreshStorageInventory()
        }
    }

    fun deleteAllAudio() {
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        scope.launch(Dispatchers.IO) {
            val root = audioRootDir()
            if (root.exists()) root.deleteRecursively()
            refreshStorageInventory()
            _surahDownloadStates.value = emptyMap()
        }
    }

    fun releasePlayer() {
        progressJob?.cancel()
        exoPlayer?.let { player ->
            runCatching { player.removeListener(playerListener) }
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        exoPlayer = null
        currentPlaylistSpec = null
        stopMediaServiceIfReal()
    }

    private fun buildMediaItems(
        ayahs: List<AyahArabicEntity>,
        reciter: QuranReciter
    ): List<MediaItem> {
        // Strict privacy & minimal media rule: expose ONLY Surah name & Reciter name (no Ayah number/text/duration).
        val surahMetadata = MediaMetadata.Builder()
            .setTitle(QuranMediaNotificationPolicy.sanitizeSurahTitle(currentPlaylistSurahName))
            .setArtist(QuranMediaNotificationPolicy.sanitizeReciterSubtitle(reciter.name))
            .build()
        return ayahs.map { ayah ->
            val localFile = localAyahFile(reciter.id, ayah.surahNumber, ayah.globalNumber)
            val uri = if (localFile.exists() && localFile.length() > 512L) {
                Uri.fromFile(localFile)
            } else {
                Uri.parse(reciter.ayahAudioUrl(ayah.globalNumber))
            }
            MediaItem.Builder()
                .setMediaId(ayah.globalNumber.toString())
                .setUri(uri)
                .setMediaMetadata(surahMetadata)
                .build()
        }
    }

    private fun exoRepeatModeFor(mode: QuranRepeatMode): Int = when (mode) {
        QuranRepeatMode.CONTINUOUS_SURAH -> Player.REPEAT_MODE_OFF
        QuranRepeatMode.REPEAT_AYAH -> Player.REPEAT_MODE_ONE
        QuranRepeatMode.REPEAT_RANGE -> Player.REPEAT_MODE_ALL
    }
}
