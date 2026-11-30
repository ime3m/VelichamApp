package com.example

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.qaza.QazaDatabase
import com.example.data.qaza.QazaRepository
import com.example.domain.model.PrayerName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QazaTrackerTest {

    private lateinit var database: QazaDatabase
    private lateinit var repository: QazaRepository

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(app, QazaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = QazaRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `initializes all five prayers at zero without assuming missed prayers`() = runBlocking {
        repository.ensureInitialized()

        val dateFlow = MutableStateFlow(LocalDate.of(2026, 11, 30))
        val monthFlow = MutableStateFlow(YearMonth.of(2026, 11))
        val overview = repository.observeOverview(dateFlow, monthFlow).first()

        assertEquals(5, overview.balances.size)
        assertEquals(0, overview.totalRemaining)
        assertEquals(0, overview.totalCompleted)
        assertTrue(overview.recentLogs.isEmpty())
    }

    @Test
    fun `records missed prayers, completes qaza with floor clamping, edits manually, and reverts logs`() = runBlocking {
        repository.ensureInitialized()
        val today = LocalDate.of(2026, 11, 30)
        val dateFlow = MutableStateFlow(today)
        val monthFlow = MutableStateFlow(YearMonth.of(2026, 11))

        repository.recordMissedPrayer(PrayerName.FAJR, count = 2, date = today, note = "Slept past alarm")
        repository.recordCompletedQaza(PrayerName.FAJR, count = 1, date = today)
        // Completing another 2 when only 1 remains should clamp remaining to 0 while counting all 3 completed
        repository.recordCompletedQaza(PrayerName.FAJR, count = 2, date = today)

        var overview = repository.observeOverview(dateFlow, monthFlow).first()
        var fajr = overview.balances.first { it.prayer == PrayerName.FAJR }
        assertEquals(0, fajr.remainingCount)
        assertEquals(3, fajr.completedCount)
        assertEquals(2, overview.dailyStats.missedLoggedCount)
        assertEquals(3, overview.dailyStats.qazaCompletedCount)

        // Manual edit to 12 remaining and 5 completed
        repository.setManualCounts(PrayerName.FAJR, newRemaining = 12, newCompleted = 5, date = today)
        overview = repository.observeOverview(dateFlow, monthFlow).first()
        fajr = overview.balances.first { it.prayer == PrayerName.FAJR }
        assertEquals(12, fajr.remainingCount)
        assertEquals(5, fajr.completedCount)

        // Undo the latest manual adjustment log
        val latestManualLog = overview.recentLogs.first()
        repository.deleteLogAndRevert(latestManualLog.id)
        overview = repository.observeOverview(dateFlow, monthFlow).first()
        fajr = overview.balances.first { it.prayer == PrayerName.FAJR }
        assertEquals(0, fajr.remainingCount)
        assertEquals(3, fajr.completedCount)
    }

    @Test
    fun `daily and monthly progress track distinct periods accurately`() = runBlocking {
        repository.ensureInitialized()
        val octDay = LocalDate.of(2026, 10, 15)
        val novDay = LocalDate.of(2026, 11, 30)

        repository.recordMissedPrayer(PrayerName.ASR, count = 3, date = octDay)
        repository.recordCompletedQaza(PrayerName.ASR, count = 2, date = octDay)
        repository.recordMissedPrayer(PrayerName.MAGHRIB, count = 1, date = novDay)
        repository.recordCompletedQaza(PrayerName.MAGHRIB, count = 1, date = novDay)

        val dateFlow = MutableStateFlow(novDay)
        val monthFlow = MutableStateFlow(YearMonth.of(2026, 11))

        val novOverview = repository.observeOverview(dateFlow, monthFlow).first()
        assertEquals(1, novOverview.dailyStats.missedLoggedCount)
        assertEquals(1, novOverview.dailyStats.qazaCompletedCount)
        assertEquals(1, novOverview.monthlyStats.missedLoggedCount)
        assertEquals(1, novOverview.monthlyStats.qazaCompletedCount)

        dateFlow.value = octDay
        monthFlow.value = YearMonth.of(2026, 10)
        val octOverview = repository.observeOverview(dateFlow, monthFlow).first()
        assertEquals(3, octOverview.dailyStats.missedLoggedCount)
        assertEquals(2, octOverview.dailyStats.qazaCompletedCount)
        assertEquals(3, octOverview.monthlyStats.missedLoggedCount)
        assertEquals(2, octOverview.monthlyStats.qazaCompletedCount)
    }

    @Test
    fun `local json backup export and import restores balances and logs`() = runBlocking {
        repository.ensureInitialized()
        val today = LocalDate.of(2026, 11, 30)
        repository.recordMissedPrayer(PrayerName.DHUHR, count = 4, date = today, note = "Travel")
        repository.recordCompletedQaza(PrayerName.DHUHR, count = 1, date = today)

        val exportedJson = repository.exportBackupJson()
        repository.resetAllData()

        val dateFlow = MutableStateFlow(today)
        val monthFlow = MutableStateFlow(YearMonth.of(2026, 11))
        val afterReset = repository.observeOverview(dateFlow, monthFlow).first()
        assertEquals(0, afterReset.totalRemaining)
        assertEquals(0, afterReset.totalCompleted)

        val importResult = repository.importBackupJson(exportedJson)
        assertTrue(importResult.isSuccess)
        assertEquals(2, importResult.getOrThrow())

        val restored = repository.observeOverview(dateFlow, monthFlow).first()
        val dhuhr = restored.balances.first { it.prayer == PrayerName.DHUHR }
        assertEquals(3, dhuhr.remainingCount)
        assertEquals(1, dhuhr.completedCount)
        assertEquals(2, restored.recentLogs.size)
    }
}
