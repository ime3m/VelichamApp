package com.example

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.worship.AdhkarCatalog
import com.example.data.worship.AdhkarPeriod
import com.example.data.worship.DuaCatalog
import com.example.data.worship.DuaCategory
import com.example.data.worship.FastingStatus
import com.example.data.worship.WorshipToolsDatabase
import com.example.data.worship.WorshipToolsRepository
import com.example.domain.model.AdhkarReminderPreferences
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.LocationSource
import com.example.domain.model.RamadanReminderPreferences
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.domain.ramadan.RamadanEngine
import com.example.notifications.WorshipAlertKind
import com.example.notifications.WorshipReminderScheduler
import com.example.notifications.WorshipReminderStateStore
import com.example.widgets.PrayerWidgetSnapshotBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorshipToolsAndRamadanTest {

    private lateinit var app: Application
    private lateinit var db: WorshipToolsDatabase
    private lateinit var repo: WorshipToolsRepository

    private val kuwait = UserLocation(
        city = "Kuwait City",
        country = "Kuwait",
        countryCode = "KW",
        latitude = 29.3759,
        longitude = 47.9774,
        timeZoneId = "Asia/Kuwait",
        source = LocationSource.MANUAL
    )

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, WorshipToolsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = WorshipToolsRepository(db.worshipDao())
        WorshipReminderStateStore.clearAllForTesting(app)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `adhkar catalog and repository persist daily counts and reset period cleanly`() = runTest {
        assertTrue(AdhkarCatalog.morningAdhkar.size >= 8)
        assertTrue(AdhkarCatalog.eveningAdhkar.size >= 8)
        assertTrue(AdhkarCatalog.morningAdhkar.all { it.reference.isNotBlank() && it.arabic.isNotBlank() })

        val today = LocalDate.of(2026, 11, 30)
        val item = AdhkarCatalog.morningAdhkar.first { it.recommendedCount == 3 }

        repo.incrementAdhkar(item, today)
        repo.incrementAdhkar(item, today)
        assertEquals(2, repo.observeAdhkarCounts(today).first()[item.id])

        // Exceeding target clamps at recommendedCount
        repo.incrementAdhkar(item, today)
        repo.incrementAdhkar(item, today)
        assertEquals(3, repo.observeAdhkarCounts(today).first()[item.id])

        // Resetting morning period clears today's morning items
        repo.resetAdhkarPeriod(AdhkarPeriod.MORNING, today)
        assertEquals(null, repo.observeAdhkarCounts(today).first()[item.id])
    }

    @Test
    fun `tasbih counter tracks taps, cycles, undo, reset, and all-time totals`() = runTest {
        val today = LocalDate.of(2026, 11, 30)
        repo.ensureInitialized()
        repo.setTasbihTarget(3)

        assertFalse(repo.incrementTasbih(today))
        assertFalse(repo.incrementTasbih(today))
        assertTrue(repo.incrementTasbih(today)) // hits target 3 -> cycle completed

        val afterCycle = repo.observeTasbihOverview(today).first()
        assertEquals(3, afterCycle.currentCount)
        assertEquals(3, afterCycle.dailyCount)
        assertEquals(1, afterCycle.completedCyclesToday)
        assertEquals(3L, afterCycle.totalAllTime)

        repo.undoTasbih(today)
        val afterUndo = repo.observeTasbihOverview(today).first()
        assertEquals(2, afterUndo.currentCount)
        assertEquals(2, afterUndo.dailyCount)
        assertEquals(2L, afterUndo.totalAllTime)

        repo.resetTasbihCurrentCount()
        val afterReset = repo.observeTasbihOverview(today).first()
        assertEquals(0, afterReset.currentCount)
        assertEquals(2L, afterReset.totalAllTime)
    }

    @Test
    fun `dua library covers all required categories and toggles bookmarks offline`() = runTest {
        val presentCategories = DuaCatalog.allDuas.map { it.category }.toSet()
        assertEquals(DuaCategory.entries.toSet(), presentCategories)
        assertTrue(DuaCatalog.allDuas.all { it.reference.isNotBlank() && it.arabic.isNotBlank() })

        val duaId = DuaCatalog.allDuas.first().id
        repo.toggleDuaBookmark(duaId)
        assertTrue(repo.observeBookmarkedDuaIds().first().contains(duaId))
        repo.toggleDuaBookmark(duaId)
        assertFalse(repo.observeBookmarkedDuaIds().first().contains(duaId))
    }

    @Test
    fun `ramadan engine and tracking compute suhoor iftar schedule and fasting progress`() = runTest {
        val now = ZonedDateTime.of(2026, 3, 5, 10, 0, 0, 0, kuwait.zoneId).toInstant()
        val summary = RamadanEngine.buildDashboard(
            now = now,
            location = kuwait,
            method = CalculationMethod.KUWAIT,
            asrSchool = AsrSchool.SHAFI,
            minuteAdjustments = emptyMap(),
            hijriOffsetDays = 0
        )

        assertTrue(summary.totalDaysInRamadan in 29..30)
        assertEquals(summary.totalDaysInRamadan, summary.scheduleDays.size)
        assertNotNull(summary.todaySuhoorEnds)
        assertNotNull(summary.todayIftar)
        assertTrue(summary.moonSightingDisclaimer.contains("moon sighting"))

        val year = summary.activeHijriYear
        repo.setRamadanFastingStatus(year, 1, FastingStatus.FASTED)
        repo.setRamadanFastingStatus(year, 2, FastingStatus.EXCUSED)
        repo.setRamadanFastingStatus(year, 3, FastingStatus.MISSED)
        repo.updateRamadanQuranGoal(year, targetJuz = 30, completedPages = 45)

        val tracking = repo.observeRamadanTracking(year).first()
        assertEquals(1, tracking.fastedCount)
        assertEquals(1, tracking.excusedCount)
        assertEquals(1, tracking.missedCount)
        assertEquals(30, tracking.targetJuz)
        assertEquals(45, tracking.completedPages)
    }

    @Test
    fun `worship reminder scheduler schedules adhkar and ramadan alerts reliably`() {
        val now = ZonedDateTime.of(2026, 2, 20, 4, 0, 0, 0, kuwait.zoneId).toInstant()
        val prefs = UserPreferences(
            location = kuwait,
            calculationMethod = CalculationMethod.KUWAIT,
            adhkarReminder = AdhkarReminderPreferences(
                morningEnabled = true,
                morningHour = 6,
                morningMinute = 30,
                eveningEnabled = true,
                eveningHour = 17,
                eveningMinute = 30
            ),
            ramadanReminder = RamadanReminderPreferences(
                suhoorEnabled = true,
                suhoorMinutesBefore = 30,
                iftarEnabled = true,
                laylatAlQadrEnabled = true
            )
        )

        val scheduler = WorshipReminderScheduler(app)
        scheduler.syncAll(prefs, reason = "unit_test", forceReschedule = true, now = now)

        val scheduled = WorshipReminderStateStore.loadScheduled(app)
        assertTrue(scheduled.any { it.kind == WorshipAlertKind.MORNING_ADHKAR })
        assertTrue(scheduled.any { it.kind == WorshipAlertKind.EVENING_ADHKAR })
        assertTrue(scheduled.any { it.kind == WorshipAlertKind.RAMADAN_SUHOOR })
        assertTrue(scheduled.any { it.kind == WorshipAlertKind.RAMADAN_IFTAR })
    }

    @Test
    fun `prayer widget snapshot builds offline data for configured and unconfigured states`() {
        val unconfigured = PrayerWidgetSnapshotBuilder.buildFromPreferences(UserPreferences(location = null))
        assertFalse(unconfigured.isConfigured)
        assertTrue(unconfigured.prayerRows.isEmpty())

        val now = ZonedDateTime.of(2026, 11, 30, 10, 0, 0, 0, kuwait.zoneId).toInstant()
        val configured = PrayerWidgetSnapshotBuilder.buildFromPreferences(
            preferences = UserPreferences(
                location = kuwait,
                calculationMethod = CalculationMethod.KUWAIT,
                asrSchool = AsrSchool.SHAFI
            ),
            now = now
        )
        assertTrue(configured.isConfigured)
        assertEquals(5, configured.prayerRows.size)
        assertEquals("Kuwait City", configured.locationLabel)
        assertEquals(1, configured.prayerRows.count { it.isNext })
        assertTrue(configured.hijriDate.contains("AH"))
    }
}
