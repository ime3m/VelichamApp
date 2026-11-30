package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.notifications.DailyReminderReceiver
import com.example.ui.VelichamViewModel
import com.example.ui.components.FloatingPillNavigationBar
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.LocationPickerSheet
import com.example.ui.components.VelichamIcons
import com.example.ui.components.VelichamNavItem
import com.example.ui.navigation.VelichamRoutes
import com.example.ui.screens.HijriCalendarScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PrayerNotificationsScreen
import com.example.ui.screens.QazaTrackerScreen
import com.example.ui.screens.QiblaScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.quran.QuranScreen
import com.example.ui.screens.reminders.DailyRemindersScreen
import com.example.ui.theme.VelichamTheme

class MainActivity : ComponentActivity() {
    private var pendingNavigationRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingNavigationRoute = intent?.getStringExtra(DailyReminderReceiver.EXTRA_NAVIGATE_ROUTE)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            VelichamApp(
                pendingNavigationRoute = pendingNavigationRoute,
                onConsumePendingNavigationRoute = { pendingNavigationRoute = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val targetRoute = intent.getStringExtra(DailyReminderReceiver.EXTRA_NAVIGATE_ROUTE)
        if (!targetRoute.isNullOrBlank()) {
            pendingNavigationRoute = targetRoute
        }
    }
}

private val navItems = listOf(
    VelichamNavItem(
        route = VelichamRoutes.HOME,
        label = "Prayers",
        selectedIcon = VelichamIcons.Clock,
        unselectedIcon = VelichamIcons.Clock
    ),
    VelichamNavItem(
        route = VelichamRoutes.QIBLA,
        label = "Qibla",
        selectedIcon = VelichamIcons.Compass,
        unselectedIcon = VelichamIcons.Compass
    ),
    VelichamNavItem(
        route = VelichamRoutes.CALENDAR,
        label = "Hijri",
        selectedIcon = VelichamIcons.Calendar,
        unselectedIcon = VelichamIcons.Calendar
    ),
    VelichamNavItem(
        route = VelichamRoutes.QURAN,
        label = "Quran",
        selectedIcon = VelichamIcons.BookOpen,
        unselectedIcon = VelichamIcons.BookOpen
    ),
    VelichamNavItem(
        route = VelichamRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = VelichamIcons.Sliders,
        unselectedIcon = VelichamIcons.Sliders
    )
)

@Composable
fun VelichamApp(
    viewModel: VelichamViewModel = viewModel(),
    pendingNavigationRoute: String? = null,
    onConsumePendingNavigationRoute: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var hasAutoPromptedLocation by rememberSaveable { mutableStateOf(false) }
    var pendingNotificationTarget by remember { mutableStateOf<String?>(null) }
    var pendingQuranOpenRequest by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (coarseGranted || fineGranted) {
            viewModel.detectGpsLocation()
        } else {
            val activity = context as? Activity
            val canShowRationale = activity != null && (
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) || ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
            viewModel.onLocationPermissionDenied(permanentlyDenied = !canShowRationale)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        when (pendingNotificationTarget) {
            "daily" -> viewModel.setDailyReminderEnabled(granted)
            "prep" -> viewModel.setPrepReminderEnabled(granted)
            else -> viewModel.setNotificationsEnabled(granted)
        }
        pendingNotificationTarget = null
        viewModel.refreshNotificationDiagnostics()
    }

    val requestGpsWithPermissionCheck = remember(context, viewModel) {
        {
            if (hasLocationPermission(context)) {
                viewModel.detectGpsLocation()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    )
                )
            }
        }
    }

    val handleNotificationToggle = remember(context, viewModel) {
        { enable: Boolean ->
            if (!enable) {
                viewModel.setNotificationsEnabled(false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.setNotificationsEnabled(true)
                } else {
                    pendingNotificationTarget = "prayer"
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                viewModel.setNotificationsEnabled(true)
            }
        }
    }

    val handlePrepReminderToggle = remember(context, viewModel) {
        { enable: Boolean ->
            if (!enable) {
                viewModel.setPrepReminderEnabled(false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.setPrepReminderEnabled(true)
                } else {
                    pendingNotificationTarget = "prep"
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                viewModel.setPrepReminderEnabled(true)
            }
        }
    }

    val handleDailyReminderToggle = remember(context, viewModel) {
        { enable: Boolean ->
            if (!enable) {
                viewModel.setDailyReminderEnabled(false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.setDailyReminderEnabled(true)
                } else {
                    pendingNotificationTarget = "daily"
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                viewModel.setDailyReminderEnabled(true)
            }
        }
    }

    val openAppSettings = remember(context) {
        {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    val openExactAlarmSettings: () -> Unit = remember(context) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val intent = Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.fromParts("package", context.packageName, null)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }.onFailure { openAppSettings() }
            } else {
                openAppSettings()
            }
            Unit
        }
    }

    val openBatterySettings: () -> Unit = remember(context) {
        {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }.onFailure { openAppSettings() }
            Unit
        }
    }

    val requestNotificationPermissionExplicit = remember(context) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(showSplash, uiState.isReady) {
        if (!showSplash && uiState.isReady && uiState.preferences.location == null && !hasAutoPromptedLocation) {
            hasAutoPromptedLocation = true
            requestGpsWithPermissionCheck()
        }
    }

    VelichamTheme(forceDarkSystemBars = showSplash) {
        AnimatedContent(
            targetState = showSplash,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "splash_transition"
        ) { isSplashVisible ->
            if (isSplashVisible) {
                SplashScreen(onFinished = { showSplash = false })
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route ?: VelichamRoutes.HOME

                val navigateToTab = remember(navController) {
                    { route: String ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }

                LaunchedEffect(pendingNavigationRoute) {
                    if (!pendingNavigationRoute.isNullOrBlank()) {
                        navController.navigate(pendingNavigationRoute) {
                            launchSingleTop = true
                        }
                        onConsumePendingNavigationRoute()
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useNavigationRail = maxWidth >= 600.dp

                        Row(modifier = Modifier.fillMaxSize()) {
                            val showBottomBar = currentRoute != VelichamRoutes.PRAYER_NOTIFICATIONS &&
                                currentRoute != VelichamRoutes.DAILY_REMINDERS &&
                                currentRoute != VelichamRoutes.QAZA_TRACKER
                            if (useNavigationRail && showBottomBar) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                    modifier = Modifier
                                        .statusBarsPadding()
                                        .navigationBarsPadding()
                                ) {
                                    navItems.forEach { item ->
                                        val selected = currentRoute == item.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateToTab(item.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = item.label
                                                )
                                            },
                                            label = { Text(item.label) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("rail_tab_${item.route}")
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) {
                                CompositionLocalProvider(
                                    LocalBottomNavOverlayHeight provides if (!showBottomBar || useNavigationRail) 0.dp else 84.dp
                                ) {
                                    NavHost(
                                        navController = navController,
                                        startDestination = VelichamRoutes.HOME,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        composable(VelichamRoutes.HOME) {
                                            HomeScreen(
                                                uiState = uiState,
                                                onOpenLocationPicker = viewModel::openLocationPicker,
                                                onRequestGps = requestGpsWithPermissionCheck,
                                                onDismissError = viewModel::dismissLocationError,
                                                onOpenAppSettings = openAppSettings,
                                                onShiftDate = viewModel::shiftDisplayedDate,
                                                onResetToToday = viewModel::resetToToday,
                                                onOpenSettings = { navigateToTab(VelichamRoutes.SETTINGS) },
                                                onOpenNotifications = {
                                                    navController.navigate(VelichamRoutes.PRAYER_NOTIFICATIONS) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onOpenDailyReminders = {
                                                    navController.navigate(VelichamRoutes.DAILY_REMINDERS) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onOpenQazaTracker = {
                                                    navController.navigate(VelichamRoutes.QAZA_TRACKER) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            )
                                        }
                                        composable(VelichamRoutes.QIBLA) {
                                            QiblaScreen(
                                                uiState = uiState,
                                                onOpenLocationPicker = viewModel::openLocationPicker,
                                                onRequestGps = requestGpsWithPermissionCheck,
                                                onOpenAppSettings = openAppSettings,
                                                onDismissError = viewModel::dismissLocationError
                                            )
                                        }
                                        composable(VelichamRoutes.CALENDAR) {
                                            HijriCalendarScreen(
                                                uiState = uiState,
                                                onSetHijriOffset = viewModel::setHijriOffsetDays
                                            )
                                        }
                                        composable(VelichamRoutes.QURAN) {
                                            QuranScreen(
                                                initialOpenRequest = pendingQuranOpenRequest,
                                                onConsumeInitialOpenRequest = { pendingQuranOpenRequest = null }
                                            )
                                        }
                                        composable(VelichamRoutes.SETTINGS) {
                                            SettingsScreen(
                                                uiState = uiState,
                                                onRequestGps = requestGpsWithPermissionCheck,
                                                onOpenLocationPicker = viewModel::openLocationPicker,
                                                onSelectCalculationMethod = viewModel::selectCalculationMethod,
                                                onToggleAutoMethod = viewModel::setAutoSelectMethodByCountry,
                                                onSelectAsrSchool = viewModel::selectAsrSchool,
                                                onToggle24HourFormat = viewModel::setUse24HourFormat,
                                                onToggleNotifications = handleNotificationToggle,
                                                onSelectLeadMinutes = viewModel::setNotificationMinutesBefore,
                                                onTogglePrayerNotification = viewModel::togglePrayerNotification,
                                                onOpenPrayerNotifications = {
                                                    navController.navigate(VelichamRoutes.PRAYER_NOTIFICATIONS) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onToggleDailyReminder = handleDailyReminderToggle,
                                                onOpenDailyReminders = {
                                                    navController.navigate(VelichamRoutes.DAILY_REMINDERS) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onTogglePrepReminder = handlePrepReminderToggle,
                                                onOpenQazaTracker = {
                                                    navController.navigate(VelichamRoutes.QAZA_TRACKER) {
                                                        launchSingleTop = true
                                                    }
                                                }
                                            )
                                        }
                                        composable(VelichamRoutes.PRAYER_NOTIFICATIONS) {
                                            PrayerNotificationsScreen(
                                                uiState = uiState,
                                                onBack = { navController.popBackStack() },
                                                onOpenLocationPicker = viewModel::openLocationPicker,
                                                onToggleMasterNotifications = handleNotificationToggle,
                                                onRequestNotificationPermission = requestNotificationPermissionExplicit,
                                                onOpenExactAlarmSettings = openExactAlarmSettings,
                                                onOpenBatterySettings = openBatterySettings,
                                                onOpenAppSettings = openAppSettings,
                                                onSelectLeadMinutes = viewModel::setNotificationMinutesBefore,
                                                onSelectAdhanSound = viewModel::selectAdhanSound,
                                                onToggleAdhanPreview = viewModel::toggleAdhanPreview,
                                                onStopAdhanPreview = viewModel::stopAdhanPreview,
                                                onTogglePrayerNotification = viewModel::togglePrayerNotification,
                                                onSetPrayerAlertMode = viewModel::setPrayerAlertMode,
                                                onSetAllActiveAlertMode = viewModel::setAllActivePrayersAlertMode,
                                                onToggleRespectDnd = viewModel::setRespectDndAndSilentMode,
                                                onResyncSchedule = viewModel::refreshNotificationDiagnostics,
                                                onSendTestNotification = viewModel::sendTestPrayerNotification,
                                                onTogglePrepReminder = handlePrepReminderToggle,
                                                onTogglePrepPrayer = viewModel::setPrepPrayerEnabled,
                                                onSetPrepPrayerMinutes = viewModel::setPrepPrayerMinutes,
                                                onSetAllPrepMinutes = viewModel::setAllPrepMinutes,
                                                onSendTestPrepNotification = viewModel::sendTestPrepNotification
                                            )
                                        }
                                        composable(VelichamRoutes.DAILY_REMINDERS) {
                                            DailyRemindersScreen(
                                                uiState = uiState,
                                                onBack = { navController.popBackStack() },
                                                onToggleDailyReminder = handleDailyReminderToggle,
                                                onSetReminderTime = viewModel::setDailyReminderTime,
                                                onToggleShowEnglish = viewModel::setDailyReminderShowEnglish,
                                                onToggleShowMalayalam = viewModel::setDailyReminderShowMalayalam,
                                                onToggleBookmark = viewModel::toggleReminderBookmark,
                                                onSyncMoreReminders = viewModel::syncMoreDailyReminders,
                                                onSendTestReminder = viewModel::sendTestDailyReminder,
                                                onRequestNotificationPermission = {
                                                    pendingNotificationTarget = "daily"
                                                    requestNotificationPermissionExplicit()
                                                },
                                                onOpenQuranVerse = { surahNum, ayahNum ->
                                                    pendingQuranOpenRequest = surahNum to ayahNum
                                                    navigateToTab(VelichamRoutes.QURAN)
                                                }
                                            )
                                        }
                                        composable(VelichamRoutes.QAZA_TRACKER) {
                                            QazaTrackerScreen(
                                                uiState = uiState,
                                                onBack = { navController.popBackStack() },
                                                onRecordMissed = viewModel::recordMissedPrayer,
                                                onRecordCompleted = viewModel::recordCompletedQaza,
                                                onSetManualCounts = viewModel::setManualQazaCounts,
                                                onDeleteLog = viewModel::deleteQazaLog,
                                                onShiftDay = viewModel::shiftQazaDay,
                                                onResetDayToToday = viewModel::resetQazaDayToToday,
                                                onShiftMonth = viewModel::shiftQazaMonth,
                                                onToggleBackupEnabled = viewModel::setQazaBackupEnabled,
                                                onExportBackupJson = viewModel::exportQazaBackupJson,
                                                onImportBackupJson = viewModel::importQazaBackupJson,
                                                onResetAllData = viewModel::resetQazaData,
                                                onClearStatusMessage = viewModel::clearQazaStatusMessage
                                            )
                                        }
                                    }
                                }

                                if (!useNavigationRail && showBottomBar) {
                                    FloatingPillNavigationBar(
                                        items = navItems,
                                        currentRoute = currentRoute,
                                        onNavigate = navigateToTab,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.isLocationPickerOpen) {
                    LocationPickerSheet(
                        query = uiState.citySearchQuery,
                        results = uiState.citySearchResults,
                        isSearching = uiState.isSearchingCities,
                        currentLocation = uiState.preferences.location,
                        locationLoadState = uiState.locationLoadState,
                        permissionDeniedRecently = uiState.permissionDeniedRecently,
                        permissionDeniedPermanently = uiState.permissionDeniedPermanently,
                        onQueryChange = viewModel::onCitySearchQueryChanged,
                        onSelectLocation = viewModel::selectManualLocation,
                        onRequestGps = requestGpsWithPermissionCheck,
                        onOpenAppSettings = openAppSettings,
                        onDismiss = viewModel::closeLocationPicker
                    )
                }
            }
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return coarse || fine
}
