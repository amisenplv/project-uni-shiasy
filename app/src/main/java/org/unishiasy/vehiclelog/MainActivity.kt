package org.unishiasy.vehiclelog

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.ui.ledger.EntryCategory
import org.unishiasy.vehiclelog.reminders.NotificationChannels
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.unishiasy.vehiclelog.ui.components.FarmoonSplashOverlay
import org.unishiasy.vehiclelog.ui.home.HomeViewModel
import org.unishiasy.vehiclelog.ui.reminders.RemindersViewModel
import org.unishiasy.vehiclelog.ui.reminders.ReminderNotificationOptions
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsViewModel
import org.unishiasy.vehiclelog.ui.settings.CloudSettingsViewModel
import org.unishiasy.vehiclelog.ui.theme.VehicleLogDarkColorScheme
import org.unishiasy.vehiclelog.ui.theme.VehicleLogLightColorScheme
import org.unishiasy.vehiclelog.ui.theme.VehicleLogTheme
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.LocaleContextWrapper
import org.unishiasy.vehiclelog.ui.settings.ThemeMode
import org.unishiasy.vehiclelog.ui.settings.ThemePalette
import org.unishiasy.vehiclelog.ui.theme.resolveColorScheme
import org.unishiasy.vehiclelog.ui.ledger.LedgerHost
import org.unishiasy.vehiclelog.ui.ledger.LedgerViewModel
import org.unishiasy.vehiclelog.ui.tools.ReportsExportViewModel
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleContextWrapper.wrap(newBase))
    }

    private val vehicleViewModel: VehicleViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as VehicleLedgerApplication
                VehicleViewModel(
                    repository = app.container.vehicleRepository,
                    savedStateHandle = createSavedStateHandle(),
                    loadCatalog = app.container::loadVehicleCatalog,
                    deleteManagedPhoto = { uri ->
                        org.unishiasy.vehiclelog.data.VehiclePhotoStorage.deleteManagedPhoto(app.applicationContext, uri)
                    },
                    appLanguage = app.container.appearancePreferences.appLanguage,
                    onVehicleDeleted = { deletedId ->
                        if (app.container.selectedVehiclePreferences.getSelectedVehicleId() == deletedId) {
                            app.container.selectedVehiclePreferences.clearSelectedVehicleId()
                        }
                    },
                    onVehicleCreatedWithOdometer = { vehicleId, kilometers ->
                        app.container.ledgerRepository.createStandaloneReading(
                            id = java.util.UUID.randomUUID(),
                            input = org.unishiasy.vehiclelog.data.OdometerInput(
                                vehicleId = vehicleId,
                                occurredOn = org.unishiasy.vehiclelog.domain.JalaliDates.captureDefaultDate(java.time.Clock.systemUTC()).toString(),
                                kilometers = kilometers,
                            ),
                        )
                    },
                )
            }
        }
    }
    private val ledgerViewModel: LedgerViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as VehicleLedgerApplication
                LedgerViewModel(
                    repository = app.container.ledgerRepository,
                    savedStateHandle = createSavedStateHandle(),
                    appLanguage = app.container.appearancePreferences.appLanguage,
                    calendarSystem = app.container.appearancePreferences.calendarSystem,
                )
            }
        }
    }
    private val homeViewModel: HomeViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as VehicleLedgerApplication
                HomeViewModel(
                    vehicleRepository = app.container.vehicleRepository,
                    ledgerRepository = app.container.ledgerRepository,
                    reminderRepository = app.container.reminderRepository,
                    initialSelectedVehicleId = app.container.selectedVehiclePreferences.getSelectedVehicleId(),
                    onPersistSelectedVehicleId = app.container.selectedVehiclePreferences::setSelectedVehicleId,
                    reminderThresholds = app.container.reminderPreferences.thresholds,
                    appLanguage = app.container.appearancePreferences.appLanguage,
                    calendarSystem = app.container.appearancePreferences.calendarSystem,
                )
            }
        }
    }

    private val remindersViewModel: RemindersViewModel by viewModels {
        viewModelFactory {
            initializer {
                val container = (application as VehicleLedgerApplication).container
                RemindersViewModel(
                    container.reminderRepository,
                    container.ledgerRepository,
                    savedStateHandle = createSavedStateHandle(),
                    reminderThresholds = container.reminderPreferences.thresholds,
                    appLanguage = container.appearancePreferences.appLanguage,
                    calendarSystem = container.appearancePreferences.calendarSystem,
                )
            }
        }
    }

    private val backupSettingsViewModel: BackupSettingsViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as VehicleLedgerApplication
                BackupSettingsViewModel(
                    repository = app.container.backupRepository,
                    resolver = app.contentResolver,
                    savedStateHandle = createSavedStateHandle(),
                    onExportRecorded = { app.container.backupPreferences.recordExport() },
                    onAfterWipe = {
                        org.unishiasy.vehiclelog.data.VehiclePhotoStorage.deleteAllManagedPhotos(app.applicationContext)
                        org.unishiasy.vehiclelog.data.export.ShareExportHelper.deleteAllTempFiles(app.applicationContext)
                        app.container.selectedVehiclePreferences.clearSelectedVehicleId()
                        app.container.backupPreferences.clearExportRecord()
                        app.container.budgetPreferences.clearAll()
                    },
                )
            }
        }
    }

    private val cloudSettingsViewModel: CloudSettingsViewModel by viewModels {
        viewModelFactory {
            initializer {
                val container = (application as VehicleLedgerApplication).container
                CloudSettingsViewModel(checkNotNull(container.cloudRepository))
            }
        }
    }

    private val reportsExportViewModel: ReportsExportViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as VehicleLedgerApplication
                ReportsExportViewModel(
                    exportRepository = app.container.reportExportRepository,
                    vehicleRepository = app.container.vehicleRepository,
                    ledgerRepository = app.container.ledgerRepository,
                    resolver = app.contentResolver,
                    savedStateHandle = createSavedStateHandle(),
                    calendarSystem = app.container.appearancePreferences.calendarSystem,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as VehicleLedgerApplication).container.reconcileReminderSchedule()
    }

    override fun onStop() {
        super.onStop()
        org.unishiasy.vehiclelog.widget.FarmoonSummaryWidgetProvider.requestUpdate(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationDeepLink(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val action = intent?.action ?: return
        val category: EntryCategory? = when (action) {
            ACTION_QUICK_LOG_FUEL -> EntryCategory.Fuel
            ACTION_QUICK_LOG_EXPENSE -> null
            ACTION_QUICK_LOG_INCOME -> EntryCategory.Income
            else -> return
        }
        intent.action = null
        // Do not clobber an open form/draft.
        if (ledgerViewModel.state.value.draft != null || vehicleViewModel.state.value.draft != null) return
        val container = (application as VehicleLedgerApplication).container
        lifecycleScope.launch {
            val vehicles = container.vehicleRepository.observeAll().first()
            if (vehicles.isEmpty()) {
                vehicleViewModel.addVehicle()
                return@launch
            }
            val selectedId = container.selectedVehiclePreferences.getSelectedVehicleId()
            val target = vehicles.firstOrNull { it.id == selectedId } ?: vehicles.first()
            homeViewModel.selectVehicle(target.id)
            remindersViewModel.clearVehicleState()
            if (backupSettingsViewModel.state.value.open) backupSettingsViewModel.back()
            if (ledgerViewModel.state.value.toolsOpen) ledgerViewModel.closeTools()
            ledgerViewModel.openQuickAdd(target, initialCategory = category)
        }
    }

    companion object {
        const val ACTION_QUICK_LOG_FUEL = "org.unishiasy.vehiclelog.action.QUICK_LOG_FUEL"
        const val ACTION_QUICK_LOG_EXPENSE = "org.unishiasy.vehiclelog.action.QUICK_LOG_EXPENSE"
        const val ACTION_QUICK_LOG_INCOME = "org.unishiasy.vehiclelog.action.QUICK_LOG_INCOME"
    }

    private fun handleNotificationDeepLink(intent: Intent?) {
        val vehicleId = intent?.getStringExtra(NotificationChannels.EXTRA_OPEN_REMINDERS_VEHICLE_ID)
            ?.takeIf { it.isNotBlank() } ?: return
        intent.removeExtra(NotificationChannels.EXTRA_OPEN_REMINDERS_VEHICLE_ID)
        val container = (application as VehicleLedgerApplication).container
        lifecycleScope.launch {
            val vehicle = container.vehicleRepository.findById(vehicleId) ?: return@launch
            homeViewModel.selectVehicle(vehicle.id)
            remindersViewModel.open(vehicle)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setOnExitAnimationListener { splashScreenView ->
            splashScreenView.remove()
        }
        val container = (application as VehicleLedgerApplication).container
        var appliedDarkTheme = when (container.appearancePreferences.themeMode.value) {
            ThemeMode.SYSTEM -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        var appliedPalette = container.appearancePreferences.themePalette.value
        val initialDarkTheme = appliedDarkTheme
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { initialDarkTheme },
            navigationBarStyle = SystemBarStyle.auto(
                resolveColorScheme(appliedPalette, false, this).background.toArgb(),
                resolveColorScheme(appliedPalette, true, this).background.toArgb(),
            ) { initialDarkTheme },
        )
        applyWindowTheme(initialDarkTheme, appliedPalette)
        val initialLanguage = container.appearancePreferences.appLanguage.value
        window.decorView.layoutDirection =
            if (initialLanguage == AppLanguage.PERSIAN) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        if (savedInstanceState == null) {
            handleNotificationDeepLink(intent)
            handleShortcutIntent(intent)
        }
        val vehicles = vehicleViewModel
        val ledger = ledgerViewModel
        val home = homeViewModel
        val reminders = remindersViewModel
        val backupSettings = backupSettingsViewModel
        val cloudSettings = if (BuildConfig.LOCAL_CLOUD_ENABLED) cloudSettingsViewModel else null
        val reportsExport = reportsExportViewModel
        setContent {
            val themeMode by container.appearancePreferences.themeMode.collectAsState()
            val themePalette by container.appearancePreferences.themePalette.collectAsState()
            val appLanguage by container.appearancePreferences.appLanguage.collectAsState()
            val calendarSystem by container.appearancePreferences.calendarSystem.collectAsState()
            val vehicleUiState by vehicles.state.collectAsState()
            val isAppReady = vehicleUiState.vehicles != null || vehicleUiState.listFailed
            var showSplash by rememberSaveable { mutableStateOf(savedInstanceState == null) }
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect {
                if (appliedDarkTheme != darkTheme || appliedPalette != themePalette) {
                    applyWindowTheme(darkTheme, themePalette)
                    appliedDarkTheme = darkTheme
                    appliedPalette = themePalette
                }
            }
            VehicleLogTheme(
                themePalette = themePalette,
                appLanguage = appLanguage,
                calendarSystem = calendarSystem,
                darkTheme = darkTheme,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LedgerHost(
                        vehicles = vehicles,
                        ledger = ledger,
                        home = home,
                        reminders = reminders,
                        backupSettings = backupSettings,
                        cloudSettings = cloudSettings,
                        appearancePreferences = container.appearancePreferences,
                        backupPreferences = container.backupPreferences,
                        budgetPreferences = container.budgetPreferences,
                        reportsExport = reportsExport,
                        reminderPreferences = container.reminderPreferences,
                        tripRepository = container.tripRepository,
                        reminderNotifications = container.reminderNotifications,
                        onReconcileNotifications = container::reconcileReminderSchedule,
                    ) {
                        ReminderNotificationOptions(container.reminderNotifications, container::reconcileReminderSchedule)
                    }
                    if (showSplash) {
                        FarmoonSplashOverlay(
                            isReady = isAppReady,
                            darkTheme = darkTheme,
                            onFinished = { showSplash = false },
                            modifier = Modifier.zIndex(10f),
                        )
                    }
                }
            }
        }
    }
    @Suppress("DEPRECATION")
    private fun applyWindowTheme(darkTheme: Boolean, themePalette: ThemePalette) {
        val lightCanvas = resolveColorScheme(themePalette, false, this).background.toArgb()
        val darkCanvas = resolveColorScheme(themePalette, true, this).background.toArgb()
        val canvas = if (darkTheme) darkCanvas else lightCanvas
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
            navigationBarStyle = SystemBarStyle.auto(lightCanvas, darkCanvas) { darkTheme },
        )
        window.setBackgroundDrawable(ColorDrawable(canvas))
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) window.navigationBarColor = canvas
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}
