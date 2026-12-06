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
import androidx.compose.ui.res.stringResource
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
import com.example.localization.ProvideAppLanguage
import com.example.localization.findHostActivity
import com.example.notifications.AdhanPlaybackService
import com.example.notifications.DailyReminderReceiver
import com.example.ui.VelichamViewModel
import com.example.ui.WorshipToolsViewModel
import com.example.ui.components.ActiveAdhanPopupOverlay
import com.example.ui.components.FloatingPillNavigationBar
import com.example.ui.components.LocalBottomNavOverlayHeight
import com.example.ui.components.LocationPickerSheet
import com.example.ui.components.VelichamIcons
import com.example.ui.components.VelichamNavItem
import com.example.ui.navigation.VelichamRoutes
import com.example.ui.screens.HijriCalendarScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.PrayerNotificationsScreen
import com.example.ui.screens.QazaTrackerScreen
import com.example.ui.screens.QiblaScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TranslationUpgradeConfirmationDialog
import com.example.ui.screens.quran.QuranScreen
import com.example.ui.screens.reminders.DailyRemindersScreen
import com.example.ui.screens.tools.AdhkarScreen
import com.example.ui.screens.tools.DuaLibraryScreen
import com.example.ui.screens.tools.IslamicToolsScreen
import com.example.ui.screens.tools.RamadanDashboardScreen
import com.example.ui.screens.tools.TasbihScreen
import com.example.ui.theme.VelichamTheme

class MainActivity : ComponentActivity() {
    private var pendingNavigationRoute by mutableStateOf<String?>(null)
    private var openedForActiveAdhan by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            VelichamApp(
                pendingNavigationRoute = pendingNavigationRoute,
                onConsumePendingNavigationRoute = { pendingNavigationRoute = null },
                openedForActiveAdhan = openedForActiveAdhan,
                onConsumeOpenedForActiveAdhan = { openedForActiveAdhan = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val targetRoute = intent.getStringExtra(DailyReminderReceiver.EXTRA_NAVIGATE_ROUTE)
        if (!targetRoute.isNullOrBlank()) {
            pendingNavigationRoute = targetRoute
        }
        if (intent.getBooleanExtra(AdhanPlaybackService.EXTRA_OPEN_ADHAN_CARD, false)) {
            AdhanPlaybackService.reopenCardForCurrentSession()
            if (AdhanPlaybackService.activePlayback.value != null) {
                openedForActiveAdhan = true
            }
        }
    }
}

@Composable
private fun rememberLocalizedNavItems(): List<VelichamNavItem> {
    val prayersLabel = stringResource(R.string.nav_prayers)
    val qiblaLabel = stringResource(R.string.nav_qibla)
    val calendarLabel = stringResource(R.string.nav_calendar)
    val quranLabel = stringResource(R.string.nav_quran)
    val settingsLabel = stringResource(R.string.nav_settings)
    return remember(prayersLabel, qiblaLabel, calendarLabel, quranLabel, settingsLabel) {
        listOf(
            VelichamNavItem(
                route = VelichamRoutes.HOME,
                label = prayersLabel,
                selectedIcon = VelichamIcons.Clock,
                unselectedIcon = VelichamIcons.Clock
            ),
            VelichamNavItem(
                route = VelichamRoutes.QIBLA,
                label = qiblaLabel,
                selectedIcon = VelichamIcons.Compass,
                unselectedIcon = VelichamIcons.Compass
            ),
            VelichamNavItem(
                route = VelichamRoutes.CALENDAR,
                label = calendarLabel,
                selectedIcon = VelichamIcons.Calendar,
                unselectedIcon = VelichamIcons.Calendar
            ),
            VelichamNavItem(
                route = VelichamRoutes.QURAN,
                label = quranLabel,
                selectedIcon = VelichamIcons.BookOpen,
                unselectedIcon = VelichamIcons.BookOpen
            ),
            VelichamNavItem(
                route = VelichamRoutes.SETTINGS,
                label = settingsLabel,
                selectedIcon = VelichamIcons.Sliders,
                unselectedIcon = VelichamIcons.Sliders
            )
        )
    }
}

@Composable
fun VelichamApp(
    viewModel: VelichamViewModel = viewModel(),
    worshipViewModel: WorshipToolsViewModel = viewModel(),
    pendingNavigationRoute: String? = null,
    onConsumePendingNavigationRoute: () -> Unit = {},
    openedForActiveAdhan: Boolean = false,
    onConsumeOpenedForActiveAdhan: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val worshipState by worshipViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSplash by rememberSaveable { mutableStateOf(!openedForActiveAdhan) }
    var hasAutoPromptedLocation by rememberSaveable { mutableStateOf(false) }
    var pendingNotificationTarget by remember { mutableStateOf<String?>(null) }
    var pendingQuranOpenRequest by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(openedForActiveAdhan) {
        if (openedForActiveAdhan) {
            showSplash = false
            onConsumeOpenedForActiveAdhan()
        }
    }

    LaunchedEffect(uiState.localDateTimeInLocation.toLocalDate(), uiState.preferences.hijriOffsetDays) {
        worshipViewModel.syncDateContext(
            localDate = uiState.localDateTimeInLocation.toLocalDate(),
            hijriOffsetDays = uiState.preferences.hijriOffsetDays
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val coarseGranted = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (coarseGranted || fineGranted) {
            viewModel.detectGpsLocation()
        } else {
            val activity = context.findHostActivity()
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
            "jumuah" -> viewModel.setJumuahReminderEnabled(granted)
            "adhkar_am" -> viewModel.setAdhkarMorningReminder(granted)
            "adhkar_pm" -> viewModel.setAdhkarEveningReminder(granted)
            "ramadan_suhoor" -> viewModel.setRamadanSuhoorReminder(granted)
            "ramadan_iftar" -> viewModel.setRamadanIftarReminder(granted)
            "ramadan_laylat" -> viewModel.setRamadanLaylatAlQadrReminder(granted)
            "permission_only" -> Unit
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

    val handleJumuahReminderToggle = remember(context, viewModel) {
        { enable: Boolean ->
            if (!enable) {
                viewModel.setJumuahReminderEnabled(false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.setJumuahReminderEnabled(true)
                } else {
                    pendingNotificationTarget = "jumuah"
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                viewModel.setJumuahReminderEnabled(true)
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

    val ensureNotifPermThen = remember(context) {
        { target: String, onGranted: () -> Unit ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    onGranted()
                } else {
                    pendingNotificationTarget = target
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                onGranted()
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

    val openNotificationSettings: () -> Unit = remember(context) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }.onFailure { openAppSettings() }
            } else {
                openAppSettings()
            }
            Unit
        }
    }

    val openChannelSettings: (String?) -> Unit = remember(context) {
        { channelId ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !channelId.isNullOrBlank()) {
                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }.onFailure { openNotificationSettings() }
            } else {
                openNotificationSettings()
            }
            Unit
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
                if (pendingNotificationTarget == null) {
                    pendingNotificationTarget = "permission_only"
                }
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

    LaunchedEffect(showSplash, uiState.isReady, uiState.preferences.hasCompletedLanguagePicker) {
        if (
            !showSplash &&
            uiState.isReady &&
            uiState.preferences.hasCompletedLanguagePicker &&
            uiState.preferences.location == null &&
            !hasAutoPromptedLocation
        ) {
            hasAutoPromptedLocation = true
            requestGpsWithPermissionCheck()
        }
    }

    val showFirstLaunchLanguagePicker = !showSplash && uiState.isReady && !uiState.preferences.hasCompletedLanguagePicker

    ProvideAppLanguage(language = uiState.preferences.appLanguage) {
        VelichamTheme(forceDarkSystemBars = showSplash || showFirstLaunchLanguagePicker) {
            AnimatedContent(
                targetState = when {
                    showSplash -> "splash"
                    showFirstLaunchLanguagePicker -> "language_picker"
                    else -> "main"
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "startup_transition"
            ) { stage ->
                when (stage) {
                    "splash" -> {
                        SplashScreen(onFinished = { showSplash = false })
                    }

                    "language_picker" -> {
                        LanguageSelectionScreen(
                            onConfirmLanguages = { selectedApp, selectedTranslation ->
                                viewModel.confirmInitialLanguages(
                                    appLanguage = selectedApp,
                                    translationLanguage = selectedTranslation
                                )
                            }
                        )
                    }

                    else -> {
                        val navItems = rememberLocalizedNavItems()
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

                        var isQuranImmersive by remember { mutableStateOf(false) }
                        LaunchedEffect(currentRoute) {
                            if (currentRoute != VelichamRoutes.QURAN) {
                                isQuranImmersive = false
                            }
                        }

                        Row(modifier = Modifier.fillMaxSize()) {
                            val showBottomBar = !isQuranImmersive &&
                                currentRoute != VelichamRoutes.PRAYER_NOTIFICATIONS &&
                                currentRoute != VelichamRoutes.DAILY_REMINDERS &&
                                currentRoute != VelichamRoutes.QAZA_TRACKER &&
                                currentRoute != VelichamRoutes.ISLAMIC_TOOLS &&
                                currentRoute != VelichamRoutes.ADHKAR &&
                                currentRoute != VelichamRoutes.TASBIH &&
                                currentRoute != VelichamRoutes.DUA_LIBRARY &&
                                currentRoute != VelichamRoutes.RAMADAN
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
                                                onReopenActiveAdhan = viewModel::reopenActiveAdhanCard,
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
                                                },
                                                onOpenIslamicTools = {
                                                    navController.navigate(VelichamRoutes.ISLAMIC_TOOLS) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onOpenAdhkar = {
                                                    navController.navigate(VelichamRoutes.ADHKAR) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onOpenTasbih = {
                                                    navController.navigate(VelichamRoutes.TASBIH) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onOpenDuaLibrary = {
                                                    navController.navigate(VelichamRoutes.DUA_LIBRARY) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onOpenRamadan = {
                                                    navController.navigate(VelichamRoutes.RAMADAN) {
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
                                                onDismissError = viewModel::dismissLocationError,
                                                onReopenActiveAdhan = viewModel::reopenActiveAdhanCard
                                            )
                                        }
                                        composable(VelichamRoutes.CALENDAR) {
                                            HijriCalendarScreen(
                                                uiState = uiState,
                                                onSetHijriOffset = viewModel::setHijriOffsetDays,
                                                onReopenActiveAdhan = viewModel::reopenActiveAdhanCard
                                            )
                                        }
                                        composable(VelichamRoutes.QURAN) {
                                            QuranScreen(
                                                appLanguage = uiState.preferences.appLanguage,
                                                translationLanguage = uiState.preferences.translationLanguage,
                                                initialOpenRequest = pendingQuranOpenRequest,
                                                onConsumeInitialOpenRequest = { pendingQuranOpenRequest = null },
                                                onImmersiveModeChange = { immersive ->
                                                    isQuranImmersive = immersive
                                                },
                                                activeAdhanPlayback = uiState.activeAdhanPlayback,
                                                onReopenActiveAdhan = viewModel::reopenActiveAdhanCard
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
                                                },
                                                onOpenIslamicTools = {
                                                    navController.navigate(VelichamRoutes.ISLAMIC_TOOLS) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onSetManualMinuteOffset = viewModel::setManualMinuteOffset,
                                                onResetManualMinuteOffsets = viewModel::resetManualMinuteOffsets,
                                                onOpenNotificationSettings = openNotificationSettings,
                                                onOpenChannelSettings = openChannelSettings,
                                                onOpenExactAlarmSettings = openExactAlarmSettings,
                                                onSelectAppLanguage = { lang ->
                                                    viewModel.selectAppLanguage(lang, isFirstLaunch = false)
                                                },
                                                onSelectTranslationLanguage = viewModel::selectTranslationLanguage,
                                                onToggleShowMeanings = viewModel::setShowMeanings,
                                                onReopenActiveAdhan = viewModel::reopenActiveAdhanCard
                                            )
                                        }
                                        composable(VelichamRoutes.PRAYER_NOTIFICATIONS) {
                                            PrayerNotificationsScreen(
                                                uiState = uiState,
                                                onBack = { navController.popBackStack() },
                                                onOpenLocationPicker = viewModel::openLocationPicker,
                                                onToggleMasterNotifications = handleNotificationToggle,
                                                onRequestNotificationPermission = requestNotificationPermissionExplicit,
                                                onOpenNotificationSettings = openNotificationSettings,
                                                onOpenChannelSettings = openChannelSettings,
                                                onOpenExactAlarmSettings = openExactAlarmSettings,
                                                onOpenBatterySettings = openBatterySettings,
                                                onOpenAppSettings = openAppSettings,
                                                onSelectLeadMinutes = viewModel::setNotificationMinutesBefore,
                                                onSelectAdhanSound = viewModel::selectAdhanSound,
                                                onSelectPrayerAdhanSound = viewModel::selectPrayerAdhanSound,
                                                onToggleAdhanPreview = viewModel::toggleAdhanPreview,
                                                onStopAdhanPreview = viewModel::stopAdhanPreview,
                                                onTogglePrayerNotification = viewModel::togglePrayerNotification,
                                                onSetPrayerAlertMode = viewModel::setPrayerAlertMode,
                                                onSetAllActiveAlertMode = viewModel::setAllActivePrayersAlertMode,
                                                onToggleRespectDnd = viewModel::setRespectDndAndSilentMode,
                                                onResyncSchedule = viewModel::refreshNotificationDiagnostics,
                                                onSendTestNotification = { viewModel.sendTestPrayerNotification() },
                                                onSendTestPrayerNotification = { prayer ->
                                                    viewModel.sendTestPrayerNotification(prayer)
                                                },
                                                onStopTestAudio = viewModel::stopTestNotificationAudio,
                                                onDismissTestFeedback = viewModel::clearTestNotificationFeedback,
                                                onTogglePrepReminder = handlePrepReminderToggle,
                                                onTogglePrepPrayer = viewModel::setPrepPrayerEnabled,
                                                onSetPrepPrayerMinutes = viewModel::setPrepPrayerMinutes,
                                                onSetAllPrepMinutes = viewModel::setAllPrepMinutes,
                                                onSelectPrepStyle = viewModel::setPrepReminderStyle,
                                                onSendTestPrepNotification = viewModel::sendTestPrepNotification,
                                                onToggleJumuahReminder = handleJumuahReminderToggle,
                                                onSetJumuahKhutbahTime = viewModel::setJumuahKhutbahTime,
                                                onSetJumuahMinutesBefore = viewModel::setJumuahMinutesBefore,
                                                onSendTestJumuahNotification = viewModel::sendTestJumuahNotification
                                            )
                                        }
                                        composable(VelichamRoutes.DAILY_REMINDERS) {
                                            DailyRemindersScreen(
                                                uiState = uiState,
                                                onBack = { navController.popBackStack() },
                                                onToggleDailyReminder = handleDailyReminderToggle,
                                                onSetReminderTime = viewModel::setDailyReminderTime,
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
                                        composable(VelichamRoutes.ISLAMIC_TOOLS) {
                                            IslamicToolsScreen(
                                                uiState = uiState,
                                                worshipState = worshipState,
                                                onBack = { navController.popBackStack() },
                                                onOpenAdhkar = {
                                                    navController.navigate(VelichamRoutes.ADHKAR) { launchSingleTop = true }
                                                },
                                                onOpenTasbih = {
                                                    navController.navigate(VelichamRoutes.TASBIH) { launchSingleTop = true }
                                                },
                                                onOpenDuaLibrary = {
                                                    navController.navigate(VelichamRoutes.DUA_LIBRARY) { launchSingleTop = true }
                                                },
                                                onOpenRamadan = {
                                                    navController.navigate(VelichamRoutes.RAMADAN) { launchSingleTop = true }
                                                },
                                                onOpenQazaTracker = {
                                                    navController.navigate(VelichamRoutes.QAZA_TRACKER) { launchSingleTop = true }
                                                },
                                                onOpenDailyReminders = {
                                                    navController.navigate(VelichamRoutes.DAILY_REMINDERS) { launchSingleTop = true }
                                                },
                                                onOpenPrayerNotifications = {
                                                    navController.navigate(VelichamRoutes.PRAYER_NOTIFICATIONS) { launchSingleTop = true }
                                                }
                                            )
                                        }
                                        composable(VelichamRoutes.ADHKAR) {
                                            AdhkarScreen(
                                                worshipState = worshipState,
                                                reminderPrefs = uiState.preferences.adhkarReminder,
                                                onBack = { navController.popBackStack() },
                                                onIncrementAdhkar = worshipViewModel::incrementAdhkar,
                                                onResetAdhkarItem = worshipViewModel::resetAdhkarItem,
                                                onResetPeriod = worshipViewModel::resetAdhkarPeriod,
                                                onSetMorningReminder = { enabled, hour, minute ->
                                                    if (enabled) {
                                                        ensureNotifPermThen("adhkar_am") {
                                                            viewModel.setAdhkarMorningReminder(true, hour, minute)
                                                        }
                                                    } else {
                                                        viewModel.setAdhkarMorningReminder(false, hour, minute)
                                                    }
                                                },
                                                onSetEveningReminder = { enabled, hour, minute ->
                                                    if (enabled) {
                                                        ensureNotifPermThen("adhkar_pm") {
                                                            viewModel.setAdhkarEveningReminder(true, hour, minute)
                                                        }
                                                    } else {
                                                        viewModel.setAdhkarEveningReminder(false, hour, minute)
                                                    }
                                                },
                                                onSendTestReminder = viewModel::sendTestAdhkarReminder,
                                                appLanguage = uiState.preferences.appLanguage,
                                                translationLanguage = uiState.preferences.translationLanguage,
                                                showMeanings = uiState.preferences.showMeanings
                                            )
                                        }
                                        composable(VelichamRoutes.TASBIH) {
                                            TasbihScreen(
                                                worshipState = worshipState,
                                                onBack = { navController.popBackStack() },
                                                onTapTasbih = worshipViewModel::tapTasbih,
                                                onUndoTasbih = worshipViewModel::undoTasbih,
                                                onResetTasbih = worshipViewModel::resetTasbihCurrentCount,
                                                onSelectPhrase = worshipViewModel::selectTasbihPhrase,
                                                onSetTarget = worshipViewModel::setTasbihTarget,
                                                hapticIntensity = uiState.preferences.tasbihHapticIntensity,
                                                onSetHapticIntensity = viewModel::setTasbihHapticIntensity,
                                                soundCue = uiState.preferences.tasbihSoundCue,
                                                onSetSoundCue = viewModel::setTasbihSoundCue,
                                                cycleMilestoneEnabled = uiState.preferences.tasbihCycleMilestoneEnabled,
                                                onSetCycleMilestoneEnabled = viewModel::setTasbihCycleMilestoneEnabled,
                                                appLanguage = uiState.preferences.appLanguage,
                                                translationLanguage = uiState.preferences.translationLanguage,
                                                showMeanings = uiState.preferences.showMeanings
                                            )
                                        }
                                        composable(VelichamRoutes.DUA_LIBRARY) {
                                            DuaLibraryScreen(
                                                worshipState = worshipState,
                                                onBack = { navController.popBackStack() },
                                                onToggleBookmark = worshipViewModel::toggleDuaBookmark,
                                                appLanguage = uiState.preferences.appLanguage,
                                                translationLanguage = uiState.preferences.translationLanguage,
                                                showMeanings = uiState.preferences.showMeanings
                                            )
                                        }
                                        composable(VelichamRoutes.RAMADAN) {
                                            RamadanDashboardScreen(
                                                uiState = uiState,
                                                worshipState = worshipState,
                                                onBack = { navController.popBackStack() },
                                                onOpenLocationPicker = viewModel::openLocationPicker,
                                                onSetHijriOffset = viewModel::setHijriOffsetDays,
                                                onSetSuhoorReminder = { enabled, mins ->
                                                    if (enabled) {
                                                        ensureNotifPermThen("ramadan_suhoor") {
                                                            viewModel.setRamadanSuhoorReminder(true, mins)
                                                        }
                                                    } else {
                                                        viewModel.setRamadanSuhoorReminder(false, mins)
                                                    }
                                                },
                                                onSetIftarReminder = { enabled ->
                                                    if (enabled) {
                                                        ensureNotifPermThen("ramadan_iftar") {
                                                            viewModel.setRamadanIftarReminder(true)
                                                        }
                                                    } else {
                                                        viewModel.setRamadanIftarReminder(false)
                                                    }
                                                },
                                                onSetLaylatAlQadrReminder = { enabled ->
                                                    if (enabled) {
                                                        ensureNotifPermThen("ramadan_laylat") {
                                                            viewModel.setRamadanLaylatAlQadrReminder(true)
                                                        }
                                                    } else {
                                                        viewModel.setRamadanLaylatAlQadrReminder(false)
                                                    }
                                                },
                                                onSetFastingStatus = worshipViewModel::setRamadanFastingStatus,
                                                onUpdateQuranGoal = worshipViewModel::updateRamadanQuranGoal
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

                        if (
                            uiState.isReady &&
                            uiState.preferences.hasCompletedLanguagePicker &&
                            uiState.preferences.needsTranslationConfirmation &&
                            uiState.preferences.pendingTranslationCandidates.isNotEmpty()
                        ) {
                            TranslationUpgradeConfirmationDialog(
                                candidates = uiState.preferences.pendingTranslationCandidates,
                                currentSelection = uiState.preferences.translationLanguage,
                                onConfirmLanguage = viewModel::selectTranslationLanguage
                            )
                        }

                        ActiveAdhanPopupOverlay(
                            activePlayback = uiState.activeAdhanPlayback,
                            onStopAdhan = viewModel::stopActiveAdhan,
                            onKeepListening = viewModel::keepListeningActiveAdhan
                        )
                    }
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
