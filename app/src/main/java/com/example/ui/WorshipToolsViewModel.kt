package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.worship.AdhkarItem
import com.example.data.worship.AdhkarPeriod
import com.example.data.worship.FastingStatus
import com.example.data.worship.RamadanTrackingOverview
import com.example.data.worship.TasbihOverview
import com.example.data.worship.TasbihPresetPhrase
import com.example.data.worship.WorshipToolsRepository
import com.example.domain.hijri.HijriCalendarEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class WorshipToolsUiState(
    val adhkarCountsToday: Map<String, Int> = emptyMap(),
    val tasbih: TasbihOverview = TasbihOverview(),
    val bookmarkedDuaIds: Set<String> = emptySet(),
    val ramadanTracking: RamadanTrackingOverview = RamadanTrackingOverview(),
    val lastTasbihCycleCompletedAtMs: Long = 0L
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorshipToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = WorshipToolsRepository(application.applicationContext)
    private val activeDateFlow = MutableStateFlow(LocalDate.now())
    private val activeRamadanYearFlow = MutableStateFlow(
        computeActiveRamadanYear(LocalDate.now(), 0)
    )
    private val lastCycleCompletedFlow = MutableStateFlow(0L)

    val uiState: StateFlow<WorshipToolsUiState> = combine(
        activeDateFlow.flatMapLatest { repo.observeAdhkarCounts(it) },
        activeDateFlow.flatMapLatest { repo.observeTasbihOverview(it) },
        repo.observeBookmarkedDuaIds(),
        activeRamadanYearFlow.flatMapLatest { repo.observeRamadanTracking(it) },
        lastCycleCompletedFlow
    ) { adhkarCounts, tasbih, bookmarks, ramadanTracking, lastCycleMs ->
        WorshipToolsUiState(
            adhkarCountsToday = adhkarCounts,
            tasbih = tasbih,
            bookmarkedDuaIds = bookmarks,
            ramadanTracking = ramadanTracking,
            lastTasbihCycleCompletedAtMs = lastCycleMs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WorshipToolsUiState()
    )

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
        }
    }

    fun syncDateContext(localDate: LocalDate, hijriOffsetDays: Int) {
        if (activeDateFlow.value != localDate) {
            activeDateFlow.value = localDate
        }
        val year = computeActiveRamadanYear(localDate, hijriOffsetDays)
        if (activeRamadanYearFlow.value != year) {
            activeRamadanYearFlow.value = year
        }
    }

    // ---- Adhkar ----
    fun incrementAdhkar(item: AdhkarItem) {
        viewModelScope.launch {
            repo.incrementAdhkar(item, activeDateFlow.value)
        }
    }

    fun resetAdhkarItem(item: AdhkarItem) {
        viewModelScope.launch {
            repo.resetAdhkarItem(item, activeDateFlow.value)
        }
    }

    fun resetAdhkarPeriod(period: AdhkarPeriod) {
        viewModelScope.launch {
            repo.resetAdhkarPeriod(period, activeDateFlow.value)
        }
    }

    // ---- Tasbih ----
    fun tapTasbih() {
        viewModelScope.launch {
            val justCompleted = repo.tapTasbih(activeDateFlow.value)
            if (justCompleted) {
                lastCycleCompletedFlow.value = System.currentTimeMillis()
            }
        }
    }

    fun undoTasbih() {
        viewModelScope.launch {
            repo.undoTasbih(activeDateFlow.value)
        }
    }

    fun resetTasbihCurrentCount() {
        viewModelScope.launch {
            repo.resetTasbihCurrentCount()
        }
    }

    fun selectTasbihPhrase(preset: TasbihPresetPhrase) {
        viewModelScope.launch {
            repo.selectTasbihPhrase(preset)
        }
    }

    fun setTasbihTarget(target: Int) {
        viewModelScope.launch {
            repo.setTasbihTarget(target)
        }
    }

    // ---- Dua Bookmarks ----
    fun toggleDuaBookmark(duaId: String) {
        viewModelScope.launch {
            repo.toggleDuaBookmark(duaId)
        }
    }

    // ---- Ramadan Tracking ----
    fun setRamadanFastingStatus(hijriYear: Int, hijriDay: Int, status: FastingStatus) {
        viewModelScope.launch {
            repo.setRamadanFastingStatus(hijriYear, hijriDay, status)
        }
    }

    fun updateRamadanQuranGoal(
        hijriYear: Int,
        targetJuz: Int? = null,
        completedPages: Int? = null,
        completedJuz: Int? = null
    ) {
        viewModelScope.launch {
            repo.updateRamadanQuranGoal(
                hijriYear = hijriYear,
                targetJuz = targetJuz,
                completedPages = completedPages,
                completedJuz = completedJuz
            )
        }
    }

    private fun computeActiveRamadanYear(date: LocalDate, hijriOffsetDays: Int): Int {
        val h = HijriCalendarEngine.computeAdjustedHijriDate(date, hijriOffsetDays)
        return if (h.monthNumber <= 9) h.year else h.year + 1
    }
}
