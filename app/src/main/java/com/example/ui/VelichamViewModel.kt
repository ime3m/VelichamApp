package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.location.CityGazetteer
import com.example.data.location.GpsLocationResult
import com.example.data.location.LocationRepository
import com.example.data.preferences.PreferencesRepository
import com.example.data.qaza.QazaOverview
import com.example.data.qaza.QazaRepository
import com.example.data.reminders.DailyReminderRepository
import com.example.domain.hijri.HijriCalendarEngine
import com.example.domain.model.AdhanSound
import com.example.domain.model.AppLanguage
import com.example.domain.model.AsrSchool
import com.example.domain.model.CalculationMethod
import com.example.domain.model.DailyIslamicReminder
import com.example.domain.model.DailyPrayerTimes
import com.example.domain.model.LocationSource
import com.example.domain.model.NextPrayerInfo
import com.example.domain.model.PrayerAlertMode
import com.example.domain.model.PrayerName
import com.example.domain.model.PrayerTimeTarget
import com.example.domain.model.PrepReminderStyle
import com.example.domain.model.ReminderSyncState
import com.example.domain.model.TasbihHapticIntensity
import com.example.domain.model.TasbihSoundCue
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.UserLocation
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.localization.AppLocaleManager
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.AdhanPreviewPlayer
import com.example.notifications.AdhanPreviewState
import com.example.notifications.AdhanSoundHelper
import com.example.notifications.AudioAllowanceReason
import com.example.notifications.DailyReminderScheduler
import com.example.notifications.DailyReminderStateStore
import com.example.notifications.NotificationStateStore
import com.example.notifications.OfflineScheduleSnapshot
import com.example.notifications.PrayerNotificationScheduler
import com.example.notifications.ActiveAdhanPlayback
import com.example.notifications.PrayerChannelsHealth
import com.example.notifications.TestNotificationBlockReason
import com.example.notifications.TestNotificationResult
import com.example.notifications.WorshipReminderScheduler
import com.example.notifications.WorshipReminderStateStore
import com.example.notifications.WorshipScheduledAlert
import com.example.widgets.WidgetUpdateCoordinator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

sealed interface LocationLoadState {
    data object Idle : LocationLoadState
    data object DetectingGps : LocationLoadState
    data class Error(val message: String) : LocationLoadState
}

data class HijriDateSummary(
    val day: Int,
    val monthNumber: Int,
    val monthName: String,
    val year: Int,
    val arabicMonthName: String = ""
) {
    val formatted: String get() = "$day $monthName $year AH"
}

data class TestNotificationFeedback(
    val message: String,
    val isBlocked: Boolean,
    val blockReason: TestNotificationBlockReason? = null,
    val channelId: String? = null,
    val prayer: PrayerName? = null
)

data class NotificationHealthState(
    val hasNotificationPermission: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = true,
    val channelsHealth: PrayerChannelsHealth = PrayerChannelsHealth(),
    val audioAllowanceReason: AudioAllowanceReason = AudioAllowanceReason.ALLOWED,
    val scheduleSnapshot: OfflineScheduleSnapshot = OfflineScheduleSnapshot(),
    val worshipAlerts: List<WorshipScheduledAlert> = emptyList(),
    val nextDailyReminderEpochMs: Long = 0L
)

data class VelichamUiState(
    val isReady: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val nowInstant: Instant = Instant.now(),
    val selectedDateOffsetDays: Long = 0L,
    val displayedDate: LocalDate = LocalDate.now(),
    val localDateTimeInLocation: ZonedDateTime = ZonedDateTime.now(),
    val hijriDate: HijriDateSummary = computeHijriDate(LocalDate.now()),
    val dailyPrayerTimes: DailyPrayerTimes? = null,
    val nextPrayer: NextPrayerInfo? = null,
    val qiblaBearingDegrees: Double? = null,
    val kaabaDistanceKm: Double? = null,
    val locationLoadState: LocationLoadState = LocationLoadState.Idle,
    val permissionDeniedRecently: Boolean = false,
    val permissionDeniedPermanently: Boolean = false,
    val isLocationPickerOpen: Boolean = false,
    val citySearchQuery: String = "",
    val citySearchResults: List<UserLocation> = CityGazetteer.search("").map { it.toUserLocation(LocationSource.MANUAL) },
    val isSearchingCities: Boolean = false,
    val notificationHealth: NotificationHealthState = NotificationHealthState(),
    val adhanPreviewState: AdhanPreviewState = AdhanPreviewState(),
    val activeAdhanPlayback: ActiveAdhanPlayback? = null,
    val testNotificationFeedback: TestNotificationFeedback? = null,
    val todayReminder: DailyIslamicReminder? = null,
    val allReminders: List<DailyIslamicReminder> = emptyList(),
    val reminderSyncState: ReminderSyncState = ReminderSyncState.Idle,
    val qazaOverview: QazaOverview = QazaOverview(),
    val qazaStatusMessage: String? = null
)

fun computeHijriDate(
    gregorianDate: LocalDate,
    offsetDays: Int = 0
): HijriDateSummary = HijriCalendarEngine.computeAdjustedHijriDate(gregorianDate, offsetDays)

private data class TransientState(
    val nowInstant: Instant = Instant.now(),
    val selectedDateOffsetDays: Long = 0L,
    val locationLoadState: LocationLoadState = LocationLoadState.Idle,
    val permissionDeniedRecently: Boolean = false,
    val permissionDeniedPermanently: Boolean = false,
    val isLocationPickerOpen: Boolean = false,
    val citySearchQuery: String = "",
    val citySearchResults: List<UserLocation> = CityGazetteer.search("").map { it.toUserLocation(LocationSource.MANUAL) },
    val isSearchingCities: Boolean = false,
    val notificationHealth: NotificationHealthState = NotificationHealthState(),
    val testNotificationFeedback: TestNotificationFeedback? = null,
    val reminderSyncState: ReminderSyncState = ReminderSyncState.Idle
)

class VelichamViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferencesRepo = PreferencesRepository(appContext)
    private val locationRepo = LocationRepository(appContext)
    private val notificationScheduler = PrayerNotificationScheduler(appContext)
    private val dailyReminderScheduler = DailyReminderScheduler(appContext)
    private val worshipReminderScheduler = WorshipReminderScheduler(appContext)
    private val dailyReminderRepo = DailyReminderRepository(appContext)
    private val qazaRepo = QazaRepository(appContext)
    private val adhanPreviewPlayer = AdhanPreviewPlayer(appContext)

    private val isPrefsLoaded = MutableStateFlow(false)
    private val prefsFlow = MutableStateFlow(UserPreferences())
    private val transient = MutableStateFlow(
        TransientState(notificationHealth = readNotificationHealth(UserPreferences()))
    )
    private val qazaSelectedDateFlow = MutableStateFlow(LocalDate.now())
    private val qazaSelectedMonthFlow = MutableStateFlow(YearMonth.now())
    private val qazaStatusFlow = MutableStateFlow<String?>(null)

    private var searchJob: Job? = null
    private var gpsJob: Job? = null
    private var lastKnownNotifPerm: Boolean? = null
    private var lastKnownExactAlarm: Boolean? = null
    private var lastKnownChannelsOk: Boolean? = null

    private val remindersAndAudioFlow = combine(
        adhanPreviewPlayer.state,
        AdhanPlaybackService.activePlayback,
        dailyReminderRepo.observeReminders()
    ) { previewState, activePlayback, reminders ->
        Triple(previewState, activePlayback, reminders)
    }

    private val qazaBundleFlow = combine(
        qazaRepo.observeOverview(qazaSelectedDateFlow, qazaSelectedMonthFlow),
        qazaStatusFlow
    ) { overview, status ->
        overview to status
    }

    val uiState: StateFlow<VelichamUiState> = combine(
        isPrefsLoaded,
        prefsFlow,
        transient,
        remindersAndAudioFlow,
        qazaBundleFlow
    ) { loaded, prefs, ui, (previewState, activePlayback, reminders), (qazaOverview, qazaStatus) ->
        val location = prefs.location
        val zone: ZoneId = location?.zoneId ?: ZoneId.systemDefault()
        val localNow = ui.nowInstant.atZone(zone)
        val displayedDate = localNow.toLocalDate().plusDays(ui.selectedDateOffsetDays)

        val dailyTimes = location?.let { loc ->
            PrayerTimeCalculator.calculateDailyTimes(
                date = displayedDate,
                location = loc,
                method = prefs.calculationMethod,
                asrSchool = prefs.asrSchool,
                minuteAdjustments = prefs.manualMinuteOffsets
            )
        }

        val nextPrayer = location?.let { loc ->
            PrayerTimeCalculator.computeNextPrayer(
                now = ui.nowInstant,
                location = loc,
                method = prefs.calculationMethod,
                asrSchool = prefs.asrSchool,
                minuteAdjustments = prefs.manualMinuteOffsets
            )
        }

        val qibla = location?.let { loc ->
            PrayerTimeCalculator.calculateQiblaBearing(loc.latitude, loc.longitude)
        }
        val kaabaDistance = location?.let { loc ->
            PrayerTimeCalculator.calculateDistanceToKaabaKm(loc.latitude, loc.longitude)
        }

        val todayReminder = if (reminders.isEmpty()) {
            null
        } else {
            val todayEpoch = localNow.toLocalDate().toEpochDay()
            val idx = Math.floorMod(todayEpoch, reminders.size.toLong()).toInt()
            reminders[idx]
        }

        VelichamUiState(
            isReady = loaded,
            preferences = prefs,
            nowInstant = ui.nowInstant,
            selectedDateOffsetDays = ui.selectedDateOffsetDays,
            displayedDate = displayedDate,
            localDateTimeInLocation = localNow,
            hijriDate = computeHijriDate(displayedDate, prefs.hijriOffsetDays),
            dailyPrayerTimes = dailyTimes,
            nextPrayer = nextPrayer,
            qiblaBearingDegrees = qibla,
            kaabaDistanceKm = kaabaDistance,
            locationLoadState = ui.locationLoadState,
            permissionDeniedRecently = ui.permissionDeniedRecently,
            permissionDeniedPermanently = ui.permissionDeniedPermanently,
            isLocationPickerOpen = ui.isLocationPickerOpen,
            citySearchQuery = ui.citySearchQuery,
            citySearchResults = ui.citySearchResults,
            isSearchingCities = ui.isSearchingCities,
            notificationHealth = ui.notificationHealth,
            adhanPreviewState = previewState,
            activeAdhanPlayback = activePlayback,
            testNotificationFeedback = ui.testNotificationFeedback,
            todayReminder = todayReminder,
            allReminders = reminders,
            reminderSyncState = ui.reminderSyncState,
            qazaOverview = qazaOverview,
            qazaStatusMessage = qazaStatus
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = VelichamUiState()
    )

    init {
        viewModelScope.launch {
            dailyReminderRepo.ensureOfflineSeeded()
        }
        viewModelScope.launch {
            qazaRepo.ensureInitialized()
        }

        viewModelScope.launch {
            preferencesRepo.preferencesFlow.collect { prefs ->
                AppLocaleManager.saveLanguageSync(appContext, prefs.appLanguage)
                AppLocaleManager.saveTranslationLanguageSync(appContext, prefs.translationLanguage)
                AppLocaleManager.saveShowMeaningsSync(appContext, prefs.showMeanings)
                prefsFlow.value = prefs
                isPrefsLoaded.value = true
                notificationScheduler.syncSchedule(prefs, reason = "preferences_updated")
                dailyReminderScheduler.syncDailySchedule(
                    preferences = prefs.dailyReminder,
                    reason = "daily_prefs_updated"
                )
                worshipReminderScheduler.syncAll(prefs, reason = "preferences_updated")
                WidgetUpdateCoordinator.refreshAllWidgets(appContext)
                updateNotificationHealthState(prefs)
            }
        }

        viewModelScope.launch {
            AdhanPlaybackService.activePlayback.collect { playback ->
                if (playback != null) {
                    adhanPreviewPlayer.stop()
                }
            }
        }

        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                transient.update { it.copy(nowInstant = Instant.now()) }
            }
        }
    }

    fun onAppForegrounded() {
        val prefs = prefsFlow.value
        val currentHealth = readNotificationHealth(prefs)
        val permissionChanged = (lastKnownNotifPerm != null && lastKnownNotifPerm != currentHealth.hasNotificationPermission) ||
            (lastKnownExactAlarm != null && lastKnownExactAlarm != currentHealth.canScheduleExactAlarms) ||
            (lastKnownChannelsOk != null && lastKnownChannelsOk != currentHealth.channelsHealth.allActiveChannelsEnabled)
        lastKnownNotifPerm = currentHealth.hasNotificationPermission
        lastKnownExactAlarm = currentHealth.canScheduleExactAlarms
        lastKnownChannelsOk = currentHealth.channelsHealth.allActiveChannelsEnabled

        if (isPrefsLoaded.value) {
            val syncReason = if (permissionChanged) "permission_state_changed" else "foreground_check"
            notificationScheduler.syncSchedule(
                preferences = prefs,
                reason = syncReason,
                forceReschedule = permissionChanged
            )
            dailyReminderScheduler.syncDailySchedule(
                preferences = prefs.dailyReminder,
                reason = syncReason,
                forceReschedule = permissionChanged
            )
            worshipReminderScheduler.syncAll(
                preferences = prefs,
                reason = syncReason,
                forceReschedule = permissionChanged
            )
            WidgetUpdateCoordinator.refreshAllWidgets(appContext)
            updateNotificationHealthState(prefs)
        } else {
            transient.update { it.copy(notificationHealth = currentHealth) }
        }
    }

    fun refreshNotificationDiagnostics() {
        val prefs = prefsFlow.value
        val currentHealth = readNotificationHealth(prefs)
        lastKnownNotifPerm = currentHealth.hasNotificationPermission
        lastKnownExactAlarm = currentHealth.canScheduleExactAlarms
        lastKnownChannelsOk = currentHealth.channelsHealth.allActiveChannelsEnabled
        if (isPrefsLoaded.value) {
            notificationScheduler.syncSchedule(
                preferences = prefs,
                reason = "diagnostics_refresh",
                forceReschedule = true
            )
            dailyReminderScheduler.syncDailySchedule(
                preferences = prefs.dailyReminder,
                reason = "diagnostics_refresh",
                forceReschedule = true
            )
            worshipReminderScheduler.syncAll(
                preferences = prefs,
                reason = "diagnostics_refresh",
                forceReschedule = true
            )
        }
        updateNotificationHealthState(prefs)
    }

    private fun updateNotificationHealthState(prefs: UserPreferences) {
        val health = readNotificationHealth(prefs)
        lastKnownNotifPerm = health.hasNotificationPermission
        lastKnownExactAlarm = health.canScheduleExactAlarms
        lastKnownChannelsOk = health.channelsHealth.allActiveChannelsEnabled
        transient.update { it.copy(notificationHealth = health) }
    }

    private fun readNotificationHealth(prefs: UserPreferences): NotificationHealthState {
        val runtimeNotifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val channelsHealth = AdhanSoundHelper.inspectPrayerChannelsHealth(appContext, prefs)
        val hasNotifPerm = runtimeNotifPerm && channelsHealth.areAppNotificationsEnabled
        val canExact = notificationScheduler.canScheduleExactAlarms()
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: true
        val allowance = AdhanSoundHelper.evaluateAudioAllowance(
            appContext,
            respectDndAndSilent = prefs.respectDndAndSilentMode
        )
        val snapshot = NotificationStateStore.loadSnapshot(appContext)
        val worshipAlerts = WorshipReminderStateStore.loadScheduled(appContext)
        val dailyNext = if (prefs.dailyReminder.enabled) {
            DailyReminderStateStore.scheduledTriggerEpochMs(appContext)
        } else {
            0L
        }

        return NotificationHealthState(
            hasNotificationPermission = hasNotifPerm,
            canScheduleExactAlarms = canExact,
            isIgnoringBatteryOptimizations = ignoringBattery,
            channelsHealth = channelsHealth,
            audioAllowanceReason = allowance.reason,
            scheduleSnapshot = snapshot,
            worshipAlerts = worshipAlerts,
            nextDailyReminderEpochMs = dailyNext
        )
    }

    fun detectGpsLocation() {
        gpsJob?.cancel()
        gpsJob = viewModelScope.launch {
            transient.update {
                it.copy(
                    locationLoadState = LocationLoadState.DetectingGps,
                    permissionDeniedRecently = false,
                    permissionDeniedPermanently = false
                )
            }
            when (val result = locationRepo.detectCurrentGpsLocation()) {
                is GpsLocationResult.Success -> {
                    preferencesRepo.saveLocation(result.location)
                    transient.update {
                        it.copy(
                            locationLoadState = LocationLoadState.Idle,
                            selectedDateOffsetDays = 0L,
                            isLocationPickerOpen = false
                        )
                    }
                }

                is GpsLocationResult.Error -> {
                    transient.update {
                        it.copy(locationLoadState = LocationLoadState.Error(result.message))
                    }
                }
            }
        }
    }

    fun onLocationPermissionDenied(permanentlyDenied: Boolean) {
        transient.update {
            it.copy(
                locationLoadState = LocationLoadState.Idle,
                permissionDeniedRecently = true,
                permissionDeniedPermanently = permanentlyDenied
            )
        }
    }

    fun dismissLocationError() {
        transient.update { it.copy(locationLoadState = LocationLoadState.Idle) }
    }

    fun openLocationPicker() {
        transient.update { it.copy(isLocationPickerOpen = true) }
    }

    fun closeLocationPicker() {
        transient.update { it.copy(isLocationPickerOpen = false) }
    }

    fun onCitySearchQueryChanged(query: String) {
        transient.update { it.copy(citySearchQuery = query, isSearchingCities = true) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(180L)
            val results = locationRepo.searchCities(query)
            transient.update {
                it.copy(
                    citySearchResults = results,
                    isSearchingCities = false
                )
            }
        }
    }

    fun selectManualLocation(location: UserLocation) {
        viewModelScope.launch {
            preferencesRepo.saveLocation(location.copy(source = LocationSource.MANUAL))
            transient.update {
                it.copy(
                    isLocationPickerOpen = false,
                    locationLoadState = LocationLoadState.Idle,
                    permissionDeniedRecently = false,
                    selectedDateOffsetDays = 0L
                )
            }
        }
    }

    fun shiftDisplayedDate(deltaDays: Long) {
        transient.update { it.copy(selectedDateOffsetDays = it.selectedDateOffsetDays + deltaDays) }
    }

    fun resetToToday() {
        transient.update { it.copy(selectedDateOffsetDays = 0L) }
    }

    fun selectCalculationMethod(method: CalculationMethod) {
        viewModelScope.launch {
            preferencesRepo.setCalculationMethod(method = method, autoSelect = false)
        }
    }

    fun setAutoSelectMethodByCountry(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setAutoSelectMethodByCountry(
                enabled = enabled,
                currentLocation = prefsFlow.value.location
            )
        }
    }

    fun selectAsrSchool(school: AsrSchool) {
        viewModelScope.launch {
            preferencesRepo.setAsrSchool(school)
        }
    }

    fun setUse24HourFormat(use24Hour: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setUse24HourFormat(use24Hour)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setNotificationsEnabled(enabled)
            if (!enabled) {
                AdhanPlaybackService.stopIfRunning(appContext)
            }
        }
    }

    fun setNotificationMinutesBefore(minutes: Int) {
        viewModelScope.launch {
            preferencesRepo.setNotificationMinutesBefore(minutes)
        }
    }

    fun togglePrayerNotification(prayer: PrayerName, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.togglePrayerNotification(prayer, enabled)
        }
    }

    fun setPrayerAlertMode(prayer: PrayerName, mode: PrayerAlertMode) {
        viewModelScope.launch {
            preferencesRepo.setPrayerAlertMode(prayer, mode)
        }
    }

    fun setAllActivePrayersAlertMode(mode: PrayerAlertMode) {
        viewModelScope.launch {
            preferencesRepo.setAllActivePrayersAlertMode(mode)
        }
    }

    fun selectAdhanSound(sound: AdhanSound) {
        viewModelScope.launch {
            preferencesRepo.setSelectedAdhanSound(sound)
        }
    }

    fun selectPrayerAdhanSound(prayer: PrayerName, sound: AdhanSound) {
        viewModelScope.launch {
            preferencesRepo.setPrayerAdhanSound(prayer, sound)
        }
    }

    fun setRespectDndAndSilentMode(respect: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setRespectDndAndSilentMode(respect)
        }
    }

    fun toggleAdhanPreview(sound: AdhanSound, full: Boolean) {
        adhanPreviewPlayer.togglePreview(sound, full)
    }

    fun stopAdhanPreview() {
        adhanPreviewPlayer.stop()
    }

    fun sendTestPrayerNotification(prayer: PrayerName? = null) {
        // Stop any in-app preview audio so it never overlaps test notification audio
        adhanPreviewPlayer.stop()
        val prefs = prefsFlow.value
        val result = notificationScheduler.triggerTestNotification(
            preferences = prefs,
            prayerOverride = prayer
        )
        val feedback = when (result) {
            is TestNotificationResult.Launched -> TestNotificationFeedback(
                message = result.message,
                isBlocked = false,
                prayer = result.prayer
            )
            is TestNotificationResult.Blocked -> TestNotificationFeedback(
                message = result.message,
                isBlocked = true,
                blockReason = result.reason,
                channelId = result.channelId,
                prayer = result.prayer
            )
        }
        transient.update {
            it.copy(
                notificationHealth = readNotificationHealth(prefs),
                testNotificationFeedback = feedback
            )
        }
    }

    fun stopTestNotificationAudio() {
        adhanPreviewPlayer.stop()
        notificationScheduler.stopAllTestPlaybackAndNotifications()
        transient.update {
            it.copy(
                testNotificationFeedback = TestNotificationFeedback(
                    message = "Test notification audio stopped.",
                    isBlocked = false
                )
            )
        }
    }

    fun stopActiveAdhan() {
        adhanPreviewPlayer.stop()
        AdhanPlaybackService.stopPlayback(appContext)
    }

    fun keepListeningActiveAdhan() {
        AdhanPlaybackService.dismissCardForCurrentSession()
    }

    fun reopenActiveAdhanCard() {
        AdhanPlaybackService.reopenCardForCurrentSession()
    }

    fun clearTestNotificationFeedback() {
        transient.update { it.copy(testNotificationFeedback = null) }
    }

    // Wudu Prayer Preparation Reminder controls
    fun setPrepReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setPrepReminderEnabled(enabled)
        }
    }

    fun setPrepPrayerEnabled(prayer: PrayerName, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setPrepPrayerEnabled(prayer, enabled)
        }
    }

    fun setPrepPrayerMinutes(prayer: PrayerName, minutes: Int) {
        viewModelScope.launch {
            preferencesRepo.setPrepPrayerMinutes(prayer, minutes)
        }
    }

    fun setAllPrepMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepo.setAllPrepMinutes(minutes)
        }
    }

    fun sendTestPrepNotification() {
        notificationScheduler.triggerTestPrepNotification(prefsFlow.value)
    }

    // Optional Friday Jumu'ah Khutbah Reminder controls
    fun setJumuahReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setJumuahReminderEnabled(enabled)
        }
    }

    fun setJumuahKhutbahTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            preferencesRepo.setJumuahKhutbahTime(hour, minute)
        }
    }

    fun setJumuahMinutesBefore(minutesBefore: Int) {
        viewModelScope.launch {
            preferencesRepo.setJumuahMinutesBefore(minutesBefore)
        }
    }

    fun sendTestJumuahNotification() {
        notificationScheduler.triggerTestJumuahNotification(prefsFlow.value)
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setDailyReminderEnabled(enabled)
        }
    }

    fun setDailyReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            preferencesRepo.setDailyReminderTime(hour, minute)
        }
    }

    fun setDailyReminderShowEnglish(show: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setDailyReminderShowEnglish(show)
        }
    }

    fun setDailyReminderShowMalayalam(show: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setDailyReminderShowMalayalam(show)
        }
    }

    fun setDailyReminderShowSelectedLanguage(show: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setDailyReminderShowSelectedLanguage(show)
        }
    }

    fun confirmInitialLanguages(
        appLanguage: AppLanguage,
        translationLanguage: TranslationLanguage
    ) {
        viewModelScope.launch {
            preferencesRepo.setInitialLanguages(
                appLanguage = appLanguage,
                translationLanguage = translationLanguage
            )
            val localizedCtx = AppLocaleManager.createLocalizedContext(appContext, appLanguage)
            AdhanSoundHelper.ensureAllChannels(localizedCtx)
        }
    }

    fun selectAppLanguage(language: AppLanguage, isFirstLaunch: Boolean = false) {
        viewModelScope.launch {
            preferencesRepo.setAppLanguage(language = language, isFirstLaunchSelection = isFirstLaunch)
            val localizedCtx = AppLocaleManager.createLocalizedContext(appContext, language)
            AdhanSoundHelper.ensureAllChannels(localizedCtx)
        }
    }

    fun selectTranslationLanguage(language: TranslationLanguage) {
        viewModelScope.launch {
            preferencesRepo.setTranslationLanguage(language)
        }
    }

    fun setShowMeanings(show: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setShowMeanings(show)
        }
    }

    fun setTasbihHapticIntensity(intensity: TasbihHapticIntensity) {
        viewModelScope.launch {
            preferencesRepo.setTasbihHapticIntensity(intensity)
        }
    }

    fun setTasbihSoundCue(cue: TasbihSoundCue) {
        viewModelScope.launch {
            preferencesRepo.setTasbihSoundCue(cue)
        }
    }

    fun setTasbihCycleMilestoneEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setTasbihCycleMilestoneEnabled(enabled)
        }
    }

    fun toggleReminderBookmark(reminderId: String) {
        viewModelScope.launch {
            dailyReminderRepo.toggleBookmark(reminderId)
        }
    }

    fun syncMoreDailyReminders() {
        if (transient.value.reminderSyncState is ReminderSyncState.Syncing) return
        viewModelScope.launch {
            transient.update { it.copy(reminderSyncState = ReminderSyncState.Syncing) }
            val result = dailyReminderRepo.syncVerifiedQuranPack()
            transient.update {
                it.copy(
                    reminderSyncState = result.fold(
                        onSuccess = { added -> ReminderSyncState.Success(added) },
                        onFailure = { err ->
                            ReminderSyncState.Failed(
                                err.localizedMessage ?: "Unable to download verified reminders."
                            )
                        }
                    )
                )
            }
        }
    }

    fun dismissReminderSyncMessage() {
        transient.update { it.copy(reminderSyncState = ReminderSyncState.Idle) }
    }

    fun sendTestDailyReminder() {
        dailyReminderScheduler.triggerTestReminder(prefsFlow.value.dailyReminder)
    }

    fun setHijriOffsetDays(offset: Int) {
        viewModelScope.launch {
            preferencesRepo.setHijriOffsetDays(offset)
        }
    }

    fun setManualMinuteOffset(target: PrayerTimeTarget, offsetMinutes: Int) {
        viewModelScope.launch {
            preferencesRepo.setManualMinuteOffset(target, offsetMinutes)
        }
    }

    fun resetManualMinuteOffsets() {
        viewModelScope.launch {
            preferencesRepo.resetManualMinuteOffsets()
        }
    }

    fun setPrepReminderStyle(style: PrepReminderStyle) {
        viewModelScope.launch {
            preferencesRepo.setPrepReminderStyle(style)
        }
    }

    fun setAdhkarMorningReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        viewModelScope.launch {
            preferencesRepo.setAdhkarMorningReminder(enabled, hour, minute)
        }
    }

    fun setAdhkarEveningReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        viewModelScope.launch {
            preferencesRepo.setAdhkarEveningReminder(enabled, hour, minute)
        }
    }

    fun sendTestAdhkarReminder(isMorning: Boolean) {
        worshipReminderScheduler.triggerTestAdhkarReminder(isMorning)
    }

    fun setRamadanSuhoorReminder(enabled: Boolean, minutesBefore: Int? = null) {
        viewModelScope.launch {
            preferencesRepo.setRamadanSuhoorReminder(enabled, minutesBefore)
        }
    }

    fun setRamadanIftarReminder(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setRamadanIftarReminder(enabled)
        }
    }

    fun setRamadanLaylatAlQadrReminder(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setRamadanLaylatAlQadrReminder(enabled)
        }
    }

    // Missed Prayer / Qaza Tracker controls (strictly private local Room DB)
    fun recordMissedPrayer(prayer: PrayerName, count: Int = 1) {
        viewModelScope.launch {
            qazaRepo.recordMissedPrayer(prayer, count, qazaSelectedDateFlow.value)
        }
    }

    fun recordCompletedQaza(prayer: PrayerName, count: Int = 1) {
        viewModelScope.launch {
            qazaRepo.recordCompletedQaza(prayer, count, qazaSelectedDateFlow.value)
        }
    }

    fun setManualQazaCounts(prayer: PrayerName, remaining: Int, completed: Int, note: String = "") {
        viewModelScope.launch {
            qazaRepo.setManualCounts(prayer, remaining, completed, qazaSelectedDateFlow.value, note)
        }
    }

    fun deleteQazaLog(logId: Long) {
        viewModelScope.launch {
            qazaRepo.deleteLogAndRevert(logId)
        }
    }

    fun shiftQazaDay(deltaDays: Long) {
        qazaSelectedDateFlow.update { it.plusDays(deltaDays) }
    }

    fun resetQazaDayToToday() {
        qazaSelectedDateFlow.value = LocalDate.now()
    }

    fun shiftQazaMonth(deltaMonths: Long) {
        qazaSelectedMonthFlow.update { it.plusMonths(deltaMonths) }
    }

    fun resetQazaData() {
        viewModelScope.launch {
            qazaRepo.resetAllData()
            qazaStatusFlow.value = "All local Qaza records cleared."
        }
    }

    fun setQazaBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setQazaBackupEnabled(enabled)
        }
    }

    suspend fun exportQazaBackupJson(): String = qazaRepo.exportBackupJson()

    fun importQazaBackupJson(rawJson: String) {
        viewModelScope.launch {
            val result = qazaRepo.importBackupJson(rawJson)
            qazaStatusFlow.value = result.fold(
                onSuccess = { count -> "Restored local Qaza ledger ($count log entries)." },
                onFailure = { err -> "Could not restore backup: ${err.localizedMessage ?: "invalid JSON"}" }
            )
        }
    }

    fun clearQazaStatusMessage() {
        qazaStatusFlow.value = null
    }

    override fun onCleared() {
        adhanPreviewPlayer.stop()
        super.onCleared()
    }
}
