package org.unishiasy.vehiclelog.ui.ledger

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.graphics.graphicsLayer
import org.unishiasy.vehiclelog.ui.components.FarmoonEaseOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.math.BigInteger
import java.time.LocalDate
import java.time.LocalTime
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.components.EmptyStateCard
import org.unishiasy.vehiclelog.ui.components.FarmoonSnackbarHost
import org.unishiasy.vehiclelog.ui.components.LedgerFilterChip
import org.unishiasy.vehiclelog.ui.components.SkeletonCard
import org.unishiasy.vehiclelog.ui.components.categoryBadgeColors
import org.unishiasy.vehiclelog.ui.components.categoryIconRes
import org.unishiasy.vehiclelog.ui.components.rememberAnimationsEnabled
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import org.unishiasy.vehiclelog.ui.theme.SectionCardShape
import org.unishiasy.vehiclelog.data.EntrySaveResult
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.allowsUnpricedEntry
import org.unishiasy.vehiclelog.data.parseFuelVolumeMl
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.TomanParseResult
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.components.CircularIconBadge
import org.unishiasy.vehiclelog.ui.components.DismissibleHeading
import org.unishiasy.vehiclelog.ui.components.HeaderCloseButton
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.AppBottomDock
import org.unishiasy.vehiclelog.ui.components.StatusPill
import org.unishiasy.vehiclelog.ui.components.StickyFormFooter
import org.unishiasy.vehiclelog.ui.components.NewEntryFab
import org.unishiasy.vehiclelog.ui.components.LedgerFabContentClearance
import org.unishiasy.vehiclelog.ui.components.EntrySelectorSheet
import org.unishiasy.vehiclelog.ui.components.JalaliDatePickerDialog
import org.unishiasy.vehiclelog.ui.components.EntryTimePickerDialog
import org.unishiasy.vehiclelog.ui.components.MainTab
import org.unishiasy.vehiclelog.ui.components.numericVisualTransformation
import org.unishiasy.vehiclelog.ui.components.TomanVisualTransformation
import org.unishiasy.vehiclelog.ui.home.HomeScreen
import org.unishiasy.vehiclelog.ui.home.HomeViewModel
import org.unishiasy.vehiclelog.ui.reminders.ReminderThreshold
import org.unishiasy.vehiclelog.ui.reminders.RemindersScreen
import org.unishiasy.vehiclelog.ui.reminders.RemindersViewModel
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.AppearancePreferences
import org.unishiasy.vehiclelog.ui.settings.BackupPreferences
import org.unishiasy.vehiclelog.ui.settings.BudgetPreferences
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsScreen
import org.unishiasy.vehiclelog.ui.settings.BackupSettingsViewModel
import org.unishiasy.vehiclelog.ui.settings.CloudSettingsViewModel
import org.unishiasy.vehiclelog.ui.settings.ReminderPreferences
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes
import org.unishiasy.vehiclelog.ui.tools.ReportsExportScreen
import org.unishiasy.vehiclelog.ui.tools.ReportsExportViewModel
import org.unishiasy.vehiclelog.ui.tools.ToolsHubScreen
import org.unishiasy.vehiclelog.ui.tools.TripCalculatorScreen
import org.unishiasy.vehiclelog.ui.vehicle.VehicleScreen
import org.unishiasy.vehiclelog.ui.vehicle.VehicleViewModel

internal fun inferCategoryFromReminderTitle(title: String): EntryCategory? {
    val normalized = title.trim().lowercase(java.util.Locale.ROOT)
        .replace('ي', 'ی')
        .replace('ك', 'ک')
    return when {
        normalized.contains("روغن") || normalized.contains("oil") -> EntryCategory.OilChange
        normalized.contains("بیمه") || normalized.contains("insurance") || normalized.contains("policy") -> EntryCategory.Insurance
        normalized.contains("کارواش") || normalized.contains("واش") || normalized.contains("wash") -> EntryCategory.Wash
        listOf("لنت", "فیلتر", "شمع", "تسمه", "باتری", "لاستیک", "قطعه", "part", "filter", "pad", "spark", "belt", "battery", "tire", "tyre")
            .any { normalized.contains(it) } -> EntryCategory.Parts
        listOf("تعمیر", "جلوبندی", "مکانیک", "سرویس", "repair", "service", "mechanic", "brake", "suspension")
            .any { normalized.contains(it) } -> EntryCategory.Repair
        else -> null
    }
}

@Composable
internal fun LedgerHost(
    vehicles: VehicleViewModel,
    ledger: LedgerViewModel,
    home: HomeViewModel? = null,
    reminders: RemindersViewModel? = null,
    backupSettings: BackupSettingsViewModel? = null,
    cloudSettings: CloudSettingsViewModel? = null,
    appearancePreferences: AppearancePreferences? = null,
    backupPreferences: BackupPreferences? = null,
    budgetPreferences: BudgetPreferences? = null,
    reportsExport: ReportsExportViewModel? = null,
    reminderPreferences: ReminderPreferences? = null,
    tripRepository: org.unishiasy.vehiclelog.data.TripRepository? = null,
    reminderNotifications: org.unishiasy.vehiclelog.reminders.ReminderNotifications? = null,
    onReconcileNotifications: () -> Unit = {},
    reminderNotificationOptions: @Composable () -> Unit = {},
) {
    val screenStateHolder = rememberSaveableStateHolder()
    if (backupSettings != null) {
        val settings by backupSettings.state.collectAsStateWithLifecycle()
        if (settings.open) {
            screenStateHolder.SaveableStateProvider("settings") {
                BackupSettingsScreen(
                    state = settings,
                    viewModel = backupSettings,
                    cloudSettings = cloudSettings,
                    appearancePreferences = appearancePreferences,
                    notificationOptions = reminderNotificationOptions,
                    backupPreferences = backupPreferences,
                    reminderPreferences = reminderPreferences,
                )
            }
            return
        }
    }

    val state by ledger.state.collectAsStateWithLifecycle()
    val homeEntrySaved by ledger.homeEntrySaved.collectAsStateWithLifecycle()
    val vehicle = state.vehicle
    val vehicleState by vehicles.state.collectAsStateWithLifecycle()
    val homeState = home?.state?.collectAsStateWithLifecycle()?.value
    val reminderState = reminders?.state?.collectAsStateWithLifecycle()?.value
    val reminderVehicle = reminderState?.vehicle

    val currentVehicle = vehicle ?: reminderVehicle ?: homeState?.selectedVehicle
    val exportVehicleId = currentVehicle?.id
    if (reportsExport != null && (exportVehicleId != null || vehicleState.vehicles?.isEmpty() == true)) {
        LaunchedEffect(reportsExport, exportVehicleId) {
            reportsExport.setVehicleId(exportVehicleId)
        }
    }
    if (state.reportsExportOpen && reportsExport != null && vehicleState.vehicles?.isEmpty() != true) {
        ReportsExportScreen(
            viewModel = reportsExport,
            onBack = ledger::closeReportsExport,
        )
        return
    }
    val entryFabFocus = remember { FocusRequester() }
    var restoreEntryFabFocus by remember { mutableStateOf(false) }
    var showEntrySelector by rememberSaveable { mutableStateOf(false) }
    val entryFab: @Composable (Boolean) -> Unit = { scrolling ->
        AnimatedVisibility(
            visible = !scrolling,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            LaunchedEffect(restoreEntryFabFocus, scrolling) {
                if (restoreEntryFabFocus && !scrolling) {
                    entryFabFocus.requestFocus()
                    restoreEntryFabFocus = false
                }
            }
            NewEntryFab(
                onClick = { if (!scrolling) showEntrySelector = true },
                modifier = Modifier.focusRequester(entryFabFocus).testTag("entryFab"),
            )
        }
    }
    var reminderAddTrigger by rememberSaveable { mutableIntStateOf(0) }

    if (showEntrySelector && currentVehicle != null) {
        EntrySelectorSheet(
            vehicleLabel = currentVehicle.displayLabel,
            onDismiss = {
                showEntrySelector = false
                restoreEntryFabFocus = true
            },
            onSelectFuel = {
                showEntrySelector = false
                ledger.openQuickAdd(currentVehicle, EntryCategory.Fuel)
            },
            onSelectExpense = {
                showEntrySelector = false
                ledger.openQuickAdd(currentVehicle, initialCategory = null)
            },
            onSelectInsurance = {
                showEntrySelector = false
                ledger.openQuickAdd(currentVehicle, EntryCategory.Insurance)
            },
            onSelectIncome = {
                showEntrySelector = false
                ledger.openQuickAdd(currentVehicle, EntryCategory.Income)
            },
            onSelectOdometer = if (home != null) {
                {
                    showEntrySelector = false
                    home.openOdometerSheet()
                }
            } else null,
            onSelectReminder = if (reminders != null) {
                {
                    showEntrySelector = false
                    reminders.open(currentVehicle)
                }
            } else null,
        )
    }

    val activeTab = when {
        state.toolsOpen -> MainTab.TOOLS
        vehicle != null && state.draft == null && state.dashboard == null -> MainTab.HISTORY
        reminderVehicle != null -> null
        else -> MainTab.HOME
    }

    val vehicleSaved = !vehicleState.managingList &&
        vehicleState.draft == null &&
        (vehicleState.saveResult is VehicleSaveResult.Created || vehicleState.saveResult is VehicleSaveResult.Updated)

    LaunchedEffect(vehicleState.saveResult) {
        val result = vehicleState.saveResult
        if (result is VehicleSaveResult.Created) {
            home?.selectVehicle(result.id)
        } else if (result is VehicleSaveResult.Deleted) {
            if (state.vehicle?.id == result.id) ledger.clearVehicleState()
            if (reminderState?.vehicle?.id == result.id) reminders.clearVehicleState()
            if (reportsExport?.state?.value?.vehicleId == result.id) reportsExport.setVehicleId(null)
            home?.clearSelectionIfMatches(result.id)
        }
    }

    var hadVehicles by remember { mutableStateOf(false) }
    LaunchedEffect(vehicleState.vehicles) {
        val list = vehicleState.vehicles
        if (list != null) {
            if (list.isNotEmpty()) {
                hadVehicles = true
            } else if (hadVehicles) {
                hadVehicles = false
                if (state.vehicle != null || state.toolsOpen || state.reportsExportOpen) ledger.clearVehicleState()
                if (reminderState?.vehicle != null) reminders.clearVehicleState()
                if (reportsExport?.state?.value?.vehicleId != null) reportsExport.setVehicleId(null)
                home?.clearSelectionIfMatches(null)
            }
        }
    }

    val showHome = home != null &&
        vehicleState.draft == null &&
        !vehicleState.managingList &&
        vehicleState.vehicles?.isNotEmpty() == true

    val hostContext = LocalContext.current
    val storeRatingPrefs = remember(hostContext) {
        org.unishiasy.vehiclelog.ui.settings.StoreRatingPreferences(hostContext)
    }
    var showStoreRatingDialog by rememberSaveable { mutableStateOf(false) }
    val homeEntriesCount = homeState?.allHistory?.size ?: 0
    LaunchedEffect(homeEntrySaved, homeEntriesCount) {
        if (homeEntrySaved && storeRatingPrefs.shouldShowPrompt(homeEntriesCount)) {
            showStoreRatingDialog = true
        }
    }
    if (showStoreRatingDialog) {
        val detectedStore = remember(hostContext) {
            org.unishiasy.vehiclelog.ui.settings.detectInstallerStore(hostContext)
        }
        org.unishiasy.vehiclelog.ui.settings.StoreRatingDialog(
            detectedStore = detectedStore,
            onDismiss = {
                storeRatingPrefs.markPromptShown()
                showStoreRatingDialog = false
            },
        )
    }

    val overlaySheetOpen = showEntrySelector ||
        state.inspectingEntryId != null ||
        homeState?.odometerDraft != null

    val dockComposable: @Composable () -> Unit = {
        if (showHome && !overlaySheetOpen) {
            AppBottomDock(
                activeTab = activeTab,
                onSelectTab = { tab ->
                    when (tab) {
                        MainTab.HOME -> {
                            if (state.toolsOpen) ledger.closeTools()
                            if (vehicle != null) ledger.back()
                            if (reminderVehicle != null) reminders.back()
                        }
                        MainTab.HISTORY -> {
                            if (state.toolsOpen) ledger.closeTools()
                            if (reminderVehicle != null) reminders.back()
                            if (vehicle == null && currentVehicle != null) {
                                ledger.openVehicle(currentVehicle, initialEntries = homeState?.allHistory)
                            }
                        }
                        MainTab.TOOLS -> {
                            if (vehicle != null) ledger.back()
                            if (reminderVehicle != null) reminders.back()
                            ledger.openTools()
                        }
                    }
                },
            )
        }
    }

    val showingHistoryAsTopTab = showHome && vehicle != null && state.draft == null && state.dashboard == null

    if (vehicle != null && !showingHistoryAsTopTab) {
        val draft = state.draft
        val dashboard = state.dashboard
        BackHandler(enabled = draft == null, onBack = ledger::back)
        Surface(Modifier.fillMaxSize()) {
            if (dashboard != null) {
                screenStateHolder.SaveableStateProvider("dashboard:${vehicle.id}") {
                    MonthlyDashboardScreen(
                        vehicle = vehicle,
                        state = dashboard,
                        onSelect = ledger::selectDashboardMonth,
                        onRetry = ledger::retryDashboard,
                        onBack = ledger::back,
                        onSelectTab = ledger::selectDashboardTab,
                        onSelectTimeframe = ledger::selectDashboardTimeframe,
                        onOpenExport = if (reportsExport != null) ledger::openReportsExport else null,
                        onAddEntry = {
                            ledger.back()
                            ledger.openQuickAdd(vehicle, EntryCategory.Fuel)
                        },
                    )
                }
            } else if (draft == null) {
                screenStateHolder.SaveableStateProvider("history:${vehicle.id}") {
                    HistoryView(
                        vehicle, state, ledger,
                        bottomBar = dockComposable,
                        floatingActionButton = entryFab,
                        onQuickAddEntry = { showEntrySelector = true },
                    )
                }
            } else {
                key(draft.id) {
                    EntryFormScreen(
                        vehicle = vehicle,
                        draft = draft,
                        state = state,
                        ledger = ledger,
                        allVehicles = vehicleState.vehicles.orEmpty(),
                        onSwitchVehicle = { selected ->
                            ledger.switchDraftVehicle(selected)
                            home?.selectVehicle(selected.id)
                        },
                    )
                }
            }
        }

        state.inspectingEntryId?.let { inspectedId ->
            val inspected = state.entries?.firstOrNull { it.id == inspectedId }
            if (inspected != null) {
                EntryDetailSheet(
                    entry = inspected,
                    onEdit = { ledger.editFromDetail(inspected.id) },
                    onDelete = { ledger.deleteFromDetail(inspected.id) },
                    onDismiss = ledger::dismissEntryDetail,
                )
            }
        }

        state.entryPendingDeletion?.let {
            DeleteConfirmationDialog(
                deleting = state.deleting,
                onConfirm = ledger::confirmDelete,
                onDismiss = ledger::cancelDelete,
            )
        }
        return
    }

    if (showHome) {
        val hostScope = rememberCoroutineScope()
        if (state.tripLogOpen && currentVehicle != null && tripRepository != null) {
            BackHandler(onBack = ledger::closeTripLog)
            val vehicleTrips by remember(tripRepository, currentVehicle.id) {
                tripRepository.observeForVehicle(currentVehicle.id)
            }.collectAsStateWithLifecycle(initialValue = emptyList())
            org.unishiasy.vehiclelog.ui.tools.TripLogScreen(
                vehicle = currentVehicle,
                trips = vehicleTrips,
                averageConsumptionL100Km = homeState?.fuelSummary?.averageConsumptionL100Km,
                latestUnitPriceRialsPerLiter = homeState?.fuelSummary?.latestUnitPriceRialsPerLiter,
                onSaveTrip = tripRepository::upsert,
                onDeleteTrip = tripRepository::delete,
                onBack = ledger::closeTripLog,
            )
            return
        }
        if (state.tripCalculatorOpen) {
            BackHandler(onBack = ledger::closeTripCalculator)
            val calcOriginDefault = stringResource(R.string.trip_calc_default_origin)
            TripCalculatorScreen(
                initialConsumption = homeState?.fuelSummary?.averageConsumptionL100Km,
                initialRatePerLiterToman = homeState?.fuelSummary?.latestUnitPriceRialsPerLiter
                    ?.takeIf { it > 0L }
                    ?.let { it / 10L },
                onBack = ledger::closeTripCalculator,
                onSaveToTripLog = if (currentVehicle != null && tripRepository != null) {
                    { distKm, costRials ->
                        hostScope.launch {
                            tripRepository.upsert(
                                org.unishiasy.vehiclelog.data.local.TripEntity(
                                    id = java.util.UUID.randomUUID().toString(),
                                    vehicleId = currentVehicle.id,
                                    occurredOn = JalaliDates.captureDefaultDate(java.time.Clock.systemUTC()).toString(),
                                    origin = calcOriginDefault,
                                    destination = currentVehicle.displayLabel,
                                    distanceKm = distKm,
                                    purpose = "intercity",
                                    estimatedFuelCostRials = costRials,
                                    notes = null,
                                    createdAtEpochMillis = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                } else null,
            )
            return
        }

        val observedVehicleId = reminderVehicle?.id ?: homeState?.selectedVehicle?.id
        if (reminders != null && observedVehicleId != null) {
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            LaunchedEffect(lifecycle, observedVehicleId, reminderState?.loadAttempt) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    reminders.observe(observedVehicleId)
                }
            }
            if (reminderVehicle != null) {
                BackHandler(onBack = reminders::back)
                screenStateHolder.SaveableStateProvider("reminders:${reminderVehicle.id}") {
                    RemindersScreen(
                        vehicle = reminderVehicle,
                        state = checkNotNull(reminderState),
                        viewModel = reminders,
                        notificationOptions = reminderNotificationOptions,
                        bottomBar = {},
                        newReminderRequestCount = reminderAddTrigger,
                        onNewReminder = { reminderAddTrigger++ },
                        reminderNotifications = reminderNotifications,
                        onReconcileNotifications = onReconcileNotifications,
                        onLogExpense = { completedReminder ->
                            val inferred = inferCategoryFromReminderTitle(completedReminder.title)
                            reminders.back()
                            ledger.openQuickAdd(reminderVehicle, initialCategory = inferred)
                        },
                    )
                }
                return
            }
        }

        if (state.toolsOpen) {
            BackHandler(onBack = ledger::closeTools)
        } else if (showingHistoryAsTopTab) {
            BackHandler(onBack = ledger::back)
        }

        val homeReminders = reminderState?.takeIf { it.observedVehicleId == homeState?.selectedVehicle?.id }
        val bannerDismissedAt by (backupPreferences?.bannerDismissedAtEpochMillis ?: remember {
            kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)
        }).collectAsStateWithLifecycle()
        val lastBackupEpoch by (backupPreferences?.lastExportEpochMillis ?: remember {
            kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)
        }).collectAsStateWithLifecycle()
        val backupCadence by (backupPreferences?.reminderCadence ?: remember {
            kotlinx.coroutines.flow.MutableStateFlow(org.unishiasy.vehiclelog.ui.settings.BackupReminderCadence.BIWEEKLY)
        }).collectAsStateWithLifecycle()
        val hasHomeEntries = homeState?.recentHistory?.isNotEmpty() == true
        val showStaleBackupBanner = backupPreferences != null &&
            backupCadence != org.unishiasy.vehiclelog.ui.settings.BackupReminderCadence.OFF &&
            (bannerDismissedAt == null || !backupPreferences.isBannerDismissed()) &&
            hasHomeEntries &&
            (lastBackupEpoch == null || backupPreferences.isBackupStale())

        val targetTab = activeTab ?: MainTab.HOME
        val animationsEnabled = rememberAnimationsEnabled()
        val persistentDockActive = showHome && !overlaySheetOpen
        val persistentDockClearance = if (persistentDockActive) 84.dp else 0.dp
        var activeTabScrolling by remember(targetTab) { mutableStateOf(false) }
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = targetTab,
                animationSpec = tween(durationMillis = if (animationsEnabled) 150 else 0, easing = FarmoonEaseOut),
                label = "mainTabCrossfade",
            ) { tab ->
                when (tab) {
                    MainTab.TOOLS -> {
                        screenStateHolder.SaveableStateProvider("tools") {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding()
                                    .padding(bottom = persistentDockClearance),
                            ) {
                                ToolsHubScreen(
                                    currentVehicle = currentVehicle,
                                    onOpenTripCalculator = ledger::openTripCalculator,
                                    onOpenVehicleManagement = vehicles::openManagement,
                                    onOpenReports = {
                                        if (currentVehicle != null) {
                                            ledger.openDashboardForVehicle(currentVehicle)
                                        }
                                    },
                                    onOpenSettings = {
                                        backupSettings?.open()
                                    },
                                    bottomBar = {},
                                    onOpenReportsExport = if (reportsExport != null) ledger::openReportsExport else null,
                                    onOpenTripLog = if (currentVehicle != null && tripRepository != null) ledger::openTripLog else null,
                                    onOpenReminders = if (currentVehicle != null && reminders != null) {
                                        { reminders.open(currentVehicle) }
                                    } else null,
                                )
                            }
                        }
                    }
                    MainTab.HISTORY -> {
                        val historyVehicle = vehicle ?: currentVehicle
                        if (historyVehicle != null) {
                            screenStateHolder.SaveableStateProvider("history:${historyVehicle.id}") {
                                HistoryView(
                                    historyVehicle, state, ledger,
                                    bottomBar = {},
                                    floatingActionButton = { _ -> },
                                    extraBottomClearance = persistentDockClearance,
                                    onScrollInProgressChange = { if (targetTab == MainTab.HISTORY) activeTabScrolling = it },
                                    onQuickAddEntry = { showEntrySelector = true },
                                )
                            }
                        }
                    }
                    MainTab.HOME -> {
                        screenStateHolder.SaveableStateProvider("home:${homeState?.selectedVehicle?.id.orEmpty()}") {
                            HomeScreen(
                                viewModel = home,
                                state = checkNotNull(homeState),
                                onOpenHistory = { v -> ledger.openVehicle(v, initialEntries = homeState.allHistory) },
                                onOpenDashboard = ledger::openDashboardForVehicle,
                                onAddVehicle = vehicles::addVehicle,
                                onEditVehicle = vehicles::editVehicle,
                                onOpenReminders = reminders?.let { it::open },
                                dueReminders = homeReminders?.list?.due,
                                remindersFailed = homeReminders?.loadFailed == true,
                                onRetryReminders = reminders?.let { it::retry },
                                onOpenSettings = backupSettings?.let { it::open },
                                onManageVehicles = vehicles::openManagement,
                                onOpenEntry = ledger::openEntryFromHome,
                                showVehicleSavedBanner = vehicleSaved,
                                onDismissVehicleSaved = vehicles::clearSaveResult,
                                showEntrySavedBanner = homeEntrySaved,
                                onDismissEntrySaved = ledger::consumeHomeEntrySaved,
                                onQuickAddEntry = currentVehicle?.let { { showEntrySelector = true } },
                                showStaleBackupBanner = showStaleBackupBanner,
                                onDismissStaleBackup = { backupPreferences?.dismissReminderBanner() },
                                budgetPreferences = budgetPreferences,
                                extraBottomClearance = persistentDockClearance,
                                onScrollInProgressChange = { if (targetTab == MainTab.HOME) activeTabScrolling = it },
                                bottomBar = {},
                                floatingActionButton = { _ -> },
                                onOpenCharts = homeState.selectedVehicle?.let { selected ->
                                    { ledger.openDashboardForVehicle(selected, initialTab = DashboardTab.CHARTS) }
                                },
                            )
                        }
                    }
                }
            }
            if (persistentDockActive) {
                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    dockComposable()
                }
                if (targetTab != MainTab.TOOLS && currentVehicle != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 16.dp, bottom = 84.dp),
                    ) {
                        entryFab(activeTabScrolling)
                    }
                }
            }
        }

        if (showingHistoryAsTopTab) {
            state.inspectingEntryId?.let { inspectedId ->
                val inspected = state.entries?.firstOrNull { it.id == inspectedId }
                if (inspected != null) {
                    EntryDetailSheet(
                        entry = inspected,
                        onEdit = { ledger.editFromDetail(inspected.id) },
                        onDelete = { ledger.deleteFromDetail(inspected.id) },
                        onDismiss = ledger::dismissEntryDetail,
                    )
                }
            }

            state.entryPendingDeletion?.let {
                DeleteConfirmationDialog(
                    deleting = state.deleting,
                    onConfirm = ledger::confirmDelete,
                    onDismiss = ledger::cancelDelete,
                )
            }
        }
    } else {
        VehicleScreen(vehicles, ledger::openVehicle, backupSettings?.let { it::open })
    }
}

private data class HistoryDisplayItem(
    val entry: HistoryEntry,
    val monthKey: String? = null,
    val monthHeader: String? = null,
    val monthSummary: String? = null,
)

@Composable
private fun HistoryView(
    vehicle: VehicleEntity,
    state: LedgerUiState,
    ledger: LedgerViewModel,
    listState: LazyListState = rememberLazyListState(),
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable (Boolean) -> Unit,
    extraBottomClearance: androidx.compose.ui.unit.Dp = 0.dp,
    onScrollInProgressChange: (Boolean) -> Unit = {},
    onQuickAddEntry: (() -> Unit)? = null,
) {
    LaunchedEffect(listState.isScrollInProgress) {
        onScrollInProgressChange(listState.isScrollInProgress)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val transientResult = state.result
    val transientText = when (transientResult) {
        EntrySaveResult.Saved -> stringResource(if (state.lastActionWasDelete) R.string.ledger_deleted else R.string.ledger_saved)
        EntrySaveResult.NotFound -> stringResource(R.string.ledger_not_found)
        EntrySaveResult.StorageFailure -> stringResource(R.string.ledger_storage_failure)
        else -> null
    }
    val transientIsError = transientResult == EntrySaveResult.NotFound || transientResult == EntrySaveResult.StorageFailure
    LaunchedEffect(transientResult, state.lastActionWasDelete, transientText) {
        val text = transientText
        if (transientResult != null && text != null) {
            try {
                snackbarHostState.showSnackbar(
                    message = text,
                    duration = SnackbarDuration.Short,
                )
            } finally {
                ledger.consumeTransientResult()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.dock_history),
                subtitleVehicle = vehicle,
                // Keep back arrow for compatibility with HomeScreenTest asserting R.string.ledger_back.
                onBack = ledger::back,
                actions = {
                    FilledTonalButton(
                        onClick = ledger::openDashboard,
                        enabled = !state.openingEntry && !state.deleting,
                        shape = VehicleLogShapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .heightIn(min = 48.dp)
                            .testTag("ledgerOpenDashboard"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_chart),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                },
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = { floatingActionButton(listState.isScrollInProgress) },
        floatingActionButtonPosition = FabPosition.End,
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = paddingValues.calculateEndPadding(layoutDirection),
                )
                .consumeWindowInsets(paddingValues),
        ) {
            val language = LocalAppLanguage.current
            val calendarSystem = LocalCalendarSystem.current
            var searchQuery by rememberSaveable(vehicle.id) { mutableStateOf("") }
            var selectedCategoryKey by rememberSaveable(vehicle.id) { mutableStateOf<String?>(null) }
            var showCalendarView by rememberSaveable(vehicle.id) { mutableStateOf(false) }
            var calendarMonthOffset by rememberSaveable(vehicle.id, calendarSystem) { mutableIntStateOf(0) }
            var selectedCalendarDate by rememberSaveable(vehicle.id) { mutableStateOf<String?>(null) }
            val todayDate = ledger.todayDate()
            val todayIso = todayDate.toString()
            val latestEntryMonth = remember(state.entries, calendarSystem) {
                state.entries?.firstOrNull()?.occurredOn?.let { iso ->
                    runCatching { LocalDate.parse(iso) }.getOrNull()?.let { AppCalendar.monthOf(it, calendarSystem) }
                }
            }
            val baseCalendarMonth = remember(latestEntryMonth, todayDate, calendarSystem) {
                latestEntryMonth ?: AppCalendar.monthOf(todayDate, calendarSystem)
            }
            val displayedCalendarMonth = remember(baseCalendarMonth, calendarMonthOffset, calendarSystem) {
                baseCalendarMonth?.let { base ->
                    if (calendarMonthOffset == 0) base
                    else shiftHistoryCalendarMonth(base, calendarMonthOffset, calendarSystem) ?: base
                }
            }
            var selectedTypeFilter by rememberSaveable(vehicle.id) { mutableStateOf("ALL") }
            val hasAnyIncome = remember(state.entries) {
                state.entries?.any { it.category == "income" } == true
            }
            val typeFilteredEntries = remember(state.entries, selectedTypeFilter, hasAnyIncome) {
                val list = state.entries ?: return@remember null
                if (!hasAnyIncome || selectedTypeFilter == "ALL") {
                    list
                } else if (selectedTypeFilter == "INCOME") {
                    list.filter { it.category == "income" }
                } else {
                    list.filter { it.category != "income" }
                }
            }
            val filterState = HistoryFilterState(query = searchQuery, categoryKey = selectedCategoryKey)
            val categoryLabels = EntryCategory.entries.associate { it.key to stringResource(it.label) }
            val fallbackGroupLabel = stringResource(R.string.history_month_other)
            val monthGroups = remember(
                typeFilteredEntries, searchQuery, selectedCategoryKey, categoryLabels, fallbackGroupLabel, calendarSystem, language,
            ) {
                typeFilteredEntries?.let { entries ->
                    filterAndGroupHistory(
                        entries, filterState, categoryLabels, fallbackGroupLabel, calendarSystem, language,
                    )
                }.orEmpty()
            }
            val expensePrefixFmt = stringResource(R.string.history_month_expense_prefix, "%s")
            val displayItems = remember(monthGroups, language, expensePrefixFmt) {
                monthGroups.flatMap { group ->
                    val isIncomeOnly = group.entries.isNotEmpty() && group.entries.all { it.category == "income" }
                    val summary = if (group.totalRials > BigInteger.ZERO) {
                        val raw = Money.formatTomanTotal(group.totalRials, language)
                        if (isIncomeOnly) "+$raw" else expensePrefixFmt.replace("%s", raw)
                    } else null
                    group.entries.mapIndexed { idx, entry ->
                        HistoryDisplayItem(
                            entry = entry,
                            monthKey = if (idx == 0) group.monthKey else null,
                            monthHeader = if (idx == 0) group.headerLabel else null,
                            monthSummary = if (idx == 0) summary else null,
                        )
                    }
                }
            }

            if (state.entries != null && state.entries.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth().testTag("historySearchInput"),
                        placeholder = { Text(stringResource(R.string.history_search_hint)) },
                        singleLine = true,
                        shape = VehicleLogShapes.medium,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.ContentOrRtl),
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(48.dp).testTag("historySearchClear"),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = stringResource(R.string.history_search_clear),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else null,
                    )
                    if (hasAnyIncome) {
                        val typeHaptics = rememberFarmoonHaptics()
                        val semanticColors = LocalVehicleLogSemanticColors.current
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("historyTypeFilterBar"),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(
                                    "ALL" to R.string.history_type_all,
                                    "EXPENSES" to R.string.history_type_expenses,
                                    "INCOME" to R.string.history_type_income,
                                ).forEach { (typeKey, labelRes) ->
                                    val isSelected = selectedTypeFilter == typeKey
                                    val activeBg = when {
                                        !isSelected -> Color.Transparent
                                        typeKey == "INCOME" -> semanticColors.onSuccess
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    val activeFg = when {
                                        !isSelected -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onPrimary
                                    }
                                    val pillBg by animateColorAsState(
                                        targetValue = activeBg,
                                        animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                                        label = "historyTypeBg:$typeKey",
                                    )
                                    val pillFg by animateColorAsState(
                                        targetValue = activeFg,
                                        animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                                        label = "historyTypeFg:$typeKey",
                                    )
                                    Surface(
                                        selected = isSelected,
                                        onClick = {
                                            typeHaptics.tick()
                                            selectedTypeFilter = typeKey
                                            if (typeKey == "INCOME") {
                                                selectedCategoryKey = null
                                            } else if (typeKey == "EXPENSES" && selectedCategoryKey == "income") {
                                                selectedCategoryKey = null
                                            }
                                        },
                                        shape = CircleShape,
                                        color = pillBg,
                                        contentColor = pillFg,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("historyTypeFilter:$typeKey"),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = stringResource(labelRes),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (!hasAnyIncome || selectedTypeFilter != "INCOME") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LedgerFilterChip(
                                selected = selectedCategoryKey == null,
                                onClick = { selectedCategoryKey = null },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("historyFilterAll"),
                                shape = CircleShape,
                                label = { Text(stringResource(R.string.history_filter_all)) },
                            )
                            for (cat in EntryCategory.entries) {
                                if (hasAnyIncome && cat == EntryCategory.Income) continue
                                LedgerFilterChip(
                                    selected = selectedCategoryKey == cat.key,
                                    onClick = {
                                        selectedCategoryKey = if (selectedCategoryKey == cat.key) null else cat.key
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("historyFilter:${cat.key}"),
                                    shape = CircleShape,
                                    label = { Text(stringResource(cat.label)) },
                                )
                            }
                        }
                    }
                }
            }

            // Recent records grouped by Jalali month.
            if (state.entries == null && !state.listFailed) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(if (state.openingEntry) R.string.ledger_loading_entry else R.string.ledger_loading_recent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SkeletonCard(lineCount = 3)
                    SkeletonCard(lineCount = 2)
                    SkeletonCard(lineCount = 2)
                }
            } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .testTag("ledgerHistoryList"),
                contentPadding = PaddingValues(
                    top = 16.dp,
                    bottom = paddingValues.calculateBottomPadding() + extraBottomClearance + 16.dp + LedgerFabContentClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!state.listFailed && !state.entries.isNullOrEmpty()) {
                    item(key = "historyViewModeToggle") {
                        HistoryViewModeToggle(
                            showCalendar = showCalendarView,
                            onSelect = { showCal ->
                                showCalendarView = showCal
                                if (!showCal) selectedCalendarDate = null
                            },
                        )
                    }
                }
                when {
                    state.listFailed -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ResultMessage(EntrySaveResult.StorageFailure)
                                OutlinedButton(ledger::retryList, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.vehicle_retry))
                                }
                            }
                        }
                    }
                    state.entries.isNullOrEmpty() -> {
                        item {
                            EmptyStateCard(
                                iconRes = R.drawable.ic_receipt,
                                message = stringResource(R.string.ledger_empty),
                                actionLabel = onQuickAddEntry?.let { stringResource(R.string.empty_cta_log_first_entry) },
                                actionTestTag = "historyEmptyAddEntry",
                                onAction = onQuickAddEntry,
                            )
                        }
                        item(key = "historyEmptyExample") {
                            val (exampleBg, exampleTint) = categoryBadgeColors("fuel")
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { alpha = 0.65f }
                                    .testTag("historyEmptyExampleCard"),
                                shape = VehicleLogShapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(exampleBg),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_fuel),
                                                    contentDescription = null,
                                                    tint = exampleTint,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = stringResource(R.string.ledger_fuel),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                )
                                                Text(
                                                    text = stringResource(
                                                        R.string.dashboard_toman,
                                                        Money.formatTomanInput(1_200_000L, language),
                                                    ),
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                )
                                            }
                                        }
                                        StatusPill(
                                            text = stringResource(R.string.history_example_badge),
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.history_example_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    showCalendarView && displayedCalendarMonth != null -> {
                        val filteredEntries = monthGroups.flatMap { it.entries }
                        val canGoPrevCal = baseCalendarMonth != null &&
                            shiftHistoryCalendarMonth(baseCalendarMonth, calendarMonthOffset - 1, calendarSystem) != null
                        val canGoNextCal = baseCalendarMonth != null &&
                            shiftHistoryCalendarMonth(baseCalendarMonth, calendarMonthOffset + 1, calendarSystem) != null
                        item(key = "historyCalendar") {
                            HistoryCalendarCard(
                                month = displayedCalendarMonth,
                                entries = filteredEntries,
                                selectedDateIso = selectedCalendarDate,
                                todayIso = todayIso,
                                canGoPrev = canGoPrevCal,
                                canGoNext = canGoNextCal,
                                onPrevMonth = {
                                    calendarMonthOffset -= 1
                                    selectedCalendarDate = null
                                },
                                onNextMonth = {
                                    calendarMonthOffset += 1
                                    selectedCalendarDate = null
                                },
                                onSelectDate = { selectedCalendarDate = it },
                            )
                        }
                        val calendarVisibleEntries = if (selectedCalendarDate != null) {
                            filteredEntries.filter { it.occurredOn == selectedCalendarDate }
                        } else {
                            filteredEntries.filter { entry ->
                                val d = runCatching { LocalDate.parse(entry.occurredOn) }.getOrNull()
                                d != null && AppCalendar.monthOf(d, calendarSystem) == displayedCalendarMonth
                            }
                        }
                        if (calendarVisibleEntries.isEmpty()) {
                            item(key = "historyCalendarEmpty") {
                                OutlinedCard(
                                    modifier = Modifier.fillMaxWidth().testTag("historyCalendarEmpty"),
                                    shape = SectionCardShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    colors = CardDefaults.outlinedCardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    ),
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (selectedCalendarDate != null) R.string.history_calendar_empty_day
                                            else R.string.history_calendar_empty_month,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            }
                        } else {
                            items(calendarVisibleEntries, key = { "cal:${it.id}" }) { entry ->
                                HistoryRecordRow(entry) { ledger.inspectEntry(entry.id) }
                            }
                        }
                    }
                    displayItems.isEmpty() -> {
                        item {
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth().testTag("historyFilterEmpty"),
                                shape = SectionCardShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularIconBadge(
                                        painter = painterResource(R.drawable.ic_receipt),
                                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        stringResource(R.string.history_filter_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            searchQuery = ""
                                            selectedCategoryKey = null
                                            selectedTypeFilter = "ALL"
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("historyClearFilters"),
                                        shape = VehicleLogShapes.medium,
                                    ) {
                                        Text(stringResource(R.string.history_filter_reset))
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (state.openingEntry) {
                            item {
                                Text(
                                    stringResource(R.string.ledger_loading_entry),
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        }
                        items(
                            items = displayItems,
                            key = { it.entry.id },
                        ) { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.monthHeader != null && item.monthKey != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                        Text(
                                            text = item.monthHeader,
                                            modifier = Modifier
                                                .semantics { heading() }
                                                .testTag("historyMonthHeader:${item.monthKey}"),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.weight(1f),
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                        )
                                        if (item.monthSummary != null) {
                                            Text(
                                                text = stringResource(R.string.dashboard_toman, item.monthSummary),
                                                modifier = Modifier.testTag("historyMonthSummary:${item.monthKey}"),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 4.dp)
                                            .width(2.dp)
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.outlineVariant),
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        HistoryRecordRow(item.entry) { ledger.inspectEntry(item.entry.id) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
        FarmoonSnackbarHost(
            hostState = snackbarHostState,
            snackbarTestTag = "historyResultSnackbar",
            isError = transientIsError,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = 16.dp,
                    end = 84.dp,
                    bottom = paddingValues.calculateBottomPadding() + extraBottomClearance + 16.dp + LedgerFabContentClearance,
                ),
        )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryRecordRow(entry: HistoryEntry, onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val category = EntryCategory.entries.firstOrNull { it.key == entry.category }
    val categoryLabel = stringResource((category ?: EntryCategory.Other).label)
    val displayTitle = formatEntryDisplayTitle(entry.category, entry.notes, categoryLabel)
    val date = formatEntryDate(entry.occurredOn, entry.occurredAtMinute, calendarSystem, language)
    val mileage = entry.linkedOdometerKm?.let {
        stringResource(R.string.ledger_kilometers, "\u2066${it.toLocaleGroupedDigits(language)}\u2069")
    } ?: if (category?.let { allowsUnpricedEntry(it.key) } == true) {
        stringResource(R.string.ledger_no_recorded_mileage)
    } else null
    val isIncomeEntry = entry.category == "income"
    val amount = entry.amountRials?.let {
        val base = stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
        if (isIncomeEntry) "+$base" else base
    } ?: stringResource(R.string.ledger_unpriced)
    val semanticColors = LocalVehicleLogSemanticColors.current

    val iconRes = categoryIconRes(entry.category)
    val (badgeBackground, badgeIconTint) = categoryBadgeColors(entry.category)

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("ledgerRecent:${entry.id}"),
        shape = SectionCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header Row: Category-tinted Icon Badge, Category Title, Date, Linked Odometer, and Amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularIconBadge(
                    painter = painterResource(iconRes),
                    backgroundColor = badgeBackground,
                    iconColor = badgeIconTint,
                    contentDescription = categoryLabel,
                    modifier = Modifier.size(40.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = date,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = amount,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isIncomeEntry) semanticColors.onSuccess else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        if (mileage != null) {
                            Text(
                                text = mileage,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.End,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Compact secondary metadata footer (liters/rate, station, full-tank pill, or income details)
            val hasIncomeMetadata = isIncomeEntry && (
                !entry.incomeSource.isNullOrBlank() ||
                    (entry.workMinutes != null && entry.workMinutes > 0) ||
                    (entry.tripCount != null && entry.tripCount > 0)
                )
            val hasFuelTypeBadge = entry.category == "fuel" && !entry.fuelType.isNullOrBlank() && entry.fuelType != "regular"
            val hasMetadata = entry.fuelVolumeMl != null || !entry.stationName.isNullOrBlank() || entry.isFullTank || hasIncomeMetadata || hasFuelTypeBadge
            if (hasMetadata) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasIncomeMetadata) {
                        val incomeParts = buildList {
                            entry.incomeSource?.takeIf { it.isNotBlank() }?.let { src ->
                                add(stringResource(incomeSourceLabelRes(src)))
                            }
                            entry.workMinutes?.takeIf { it > 0 }?.let { mins ->
                                val h = java.math.BigDecimal.valueOf(mins.toLong())
                                    .divide(java.math.BigDecimal.valueOf(60L), 1, java.math.RoundingMode.HALF_UP)
                                    .stripTrailingZeros()
                                    .toPlainString()
                                val hText = if (language == AppLanguage.PERSIAN) {
                                    AppFormatters.formatDigits(h.replace('.', '٫'), language)
                                } else h
                                add(stringResource(R.string.income_hours_short, hText))
                            }
                            entry.tripCount?.takeIf { it > 0 }?.let { trips ->
                                add(stringResource(R.string.income_trips_short, AppFormatters.formatDigits(trips, language)))
                            }
                        }
                        if (incomeParts.isNotEmpty()) {
                            Text(
                                text = incomeParts.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("entryIncomeMeta:${entry.id}"),
                            )
                        }
                    }
                    if (entry.fuelVolumeMl != null) {
                        val plain = java.math.BigDecimal.valueOf(entry.fuelVolumeMl, 3).stripTrailingZeros().toPlainString()
                        val liters = if (language == AppLanguage.PERSIAN) {
                            AppFormatters.formatDigits(plain.replace('.', '٫'), language)
                        } else {
                            plain
                        }
                        val rate = Money.formatFuelUnitCost(entry.amountRials, entry.fuelVolumeMl, language)
                        val breakdownText = if (rate != null) {
                            stringResource(R.string.ledger_fuel_rate_breakdown, liters, rate)
                        } else {
                            stringResource(R.string.ledger_liters, liters)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_drop),
                                contentDescription = null,
                                tint = badgeIconTint,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = breakdownText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (!entry.stationName.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_pin),
                                contentDescription = null,
                                tint = badgeIconTint,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = entry.stationName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (entry.isFullTank) {
                        StatusPill(
                            text = stringResource(R.string.ledger_full_tank),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("entryFullTank:${entry.id}"),
                        )
                    }
                    if (entry.category == "fuel" && !entry.fuelType.isNullOrBlank() && entry.fuelType != "regular") {
                        StatusPill(
                            text = stringResource(fuelTypeLabelRes(entry.fuelType)),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("entryFuelType:${entry.id}"),
                        )
                    }
                }
            }
            val entryTags = remember(entry.tags) { org.unishiasy.vehiclelog.data.parseEntryTags(entry.tags) }
            if (entryTags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().testTag("entryTags:${entry.id}"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    entryTags.take(3).forEach { tag ->
                        StatusPill(
                            text = "#$tag",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryFormScreen(
    vehicle: VehicleEntity,
    draft: EntryDraft,
    state: LedgerUiState,
    ledger: LedgerViewModel,
    allVehicles: List<VehicleEntity> = emptyList(),
    onSwitchVehicle: ((VehicleEntity) -> Unit)? = null,
) {
    val screenTitleRes = when {
        draft.editing -> R.string.ledger_edit
        draft.category == EntryCategory.Fuel -> R.string.home_log_fuel
        draft.category == EntryCategory.Insurance -> R.string.ledger_register_insurance
        draft.category == EntryCategory.Income -> R.string.home_log_income
        else -> R.string.home_log_expense
    }
    var confirmExit by rememberSaveable(draft.id) { mutableStateOf(false) }
    var showVehicleSwitcher by rememberSaveable(draft.id) { mutableStateOf(false) }
    val canSwitchVehicle = !draft.editing && !state.saving && allVehicles.size > 1 && onSwitchVehicle != null

    if (showVehicleSwitcher && canSwitchVehicle) {
        org.unishiasy.vehiclelog.ui.components.VehicleSwitcherSheet(
            vehicles = allVehicles,
            selectedVehicleId = vehicle.id,
            onSelectVehicle = { selectedId ->
                allVehicles.firstOrNull { it.id == selectedId }?.let { onSwitchVehicle.invoke(it) }
                showVehicleSwitcher = false
            },
            onManageVehicles = { showVehicleSwitcher = false },
            onDismiss = { showVehicleSwitcher = false },
        )
    }
    val requestExit = {
        if (!state.saving) {
            if (state.draftChanged) confirmExit = true else ledger.back()
        }
    }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    BackHandler(enabled = !imeVisible, onBack = requestExit)
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(stringResource(R.string.ledger_discard_draft_title)) },
            confirmButton = {
                TextButton(onClick = ledger::back, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.ledger_discard_draft_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.ledger_keep_draft))
                }
            },
        )
    }

    val screenIconRes = when (draft.category) {
        EntryCategory.Fuel -> R.drawable.ic_fuel
        EntryCategory.Insurance -> R.drawable.ic_insurance
        EntryCategory.Income -> R.drawable.ic_income
        else -> R.drawable.ic_wallet
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            LedgerTopBar(
                title = stringResource(screenTitleRes),
                subtitleVehicle = vehicle,
                subtitleModifier = if (canSwitchVehicle) Modifier.testTag("entryVehicleSwitcher") else Modifier,
                onSubtitleClick = if (canSwitchVehicle) ({ showVehicleSwitcher = true }) else null,
                subtitleClickDescription = if (canSwitchVehicle) stringResource(R.string.ledger_switch_vehicle_cd) else null,
                leadingBrandIcon = {
                    Surface(
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("entryHeaderIcon"),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(screenIconRes),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
                actions = {
                    HeaderCloseButton(
                        onClose = requestExit,
                        modifier = Modifier.testTag("ledgerCloseEntry"),
                        enabled = !state.saving,
                        label = stringResource(if (draft.editing) R.string.app_close else R.string.ledger_close_new_entry),
                    )
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            StickyFormFooter(
                actionLabel = stringResource(R.string.ledger_save),
                onAction = ledger::save,
                modifier = Modifier.navigationBarsPadding(),
                isActionBusy = state.saving,
                actionTestTag = "ledgerSave",
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = if (imeVisible) 8.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                onClick = { if (canSwitchVehicle) showVehicleSwitcher = true },
                enabled = canSwitchVehicle,
                shape = VehicleLogShapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("entryActiveVehicleBanner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_car),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${stringResource(R.string.entry_active_vehicle_label)}: ${vehicle.displayLabel}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (canSwitchVehicle) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.entry_switch_vehicle_short),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_expand_more),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            EntryForm(draft, state, ledger)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryForm(
    draft: EntryDraft,
    state: LedgerUiState,
    ledger: LedgerViewModel,
) {
    val enabled = !state.saving
    val focusManager = LocalFocusManager.current
    val language = LocalAppLanguage.current
    val amountVisualTransformation = remember(language) { TomanVisualTransformation(language) }
    var showDatePicker by rememberSaveable(draft.id) { mutableStateOf(false) }
    var showTimePicker by rememberSaveable(draft.id) { mutableStateOf(false) }
    val isFuel = draft.category == EntryCategory.Fuel
    val isPolicy = draft.category == EntryCategory.Insurance

    val hasOptionalData = draft.editing &&
        (draft.notes.isNotBlank() || !draft.receiptPhotoUri.isNullOrBlank() || draft.tags.isNotEmpty())
    val hasDetailsError = state.fieldErrors.containsKey(EntryField.Notes)
    var detailsExpanded by rememberSaveable(draft.id) { mutableStateOf(hasOptionalData || hasDetailsError) }
    LaunchedEffect(hasDetailsError) {
        if (hasDetailsError) detailsExpanded = true
    }

    val hasPolicyExtrasData = draft.policyNumber.isNotBlank() ||
        draft.policyDiscountPercent.isNotBlank() ||
        draft.policyCoverage.isNotBlank()
    val hasPolicyExtrasError = state.fieldErrors.containsKey(EntryField.PolicyNumber) ||
        state.fieldErrors.containsKey(EntryField.PolicyDiscount) ||
        state.fieldErrors.containsKey(EntryField.PolicyCoverage)
    var policyExtrasExpanded by rememberSaveable(draft.id) {
        mutableStateOf(hasPolicyExtrasData || hasPolicyExtrasError)
    }
    LaunchedEffect(hasPolicyExtrasError) {
        if (hasPolicyExtrasError) policyExtrasExpanded = true
    }

    val todayLocalDate = ledger.todayDate()

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialDateText = draft.date,
            todayDate = todayLocalDate,
            onSelectDate = { selected ->
                ledger.changeField(EntryField.Date, selected)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
            showTodayShortcut = true,
        )
    }
    if (!isPolicy && showTimePicker) {
        val initialTime = remember(draft.time) {
            runCatching { LocalTime.parse(draft.time.trim().normalizeInputDigits()) }.getOrNull()
                ?: ledger.currentTime()
        }
        val timeLanguage = LocalAppLanguage.current
        EntryTimePickerDialog(
            initialTime = initialTime,
            hasTime = draft.time.isNotBlank(),
            onSelectTime = { selected ->
                ledger.changeField(EntryField.Time, formatEntryTime(selected, timeLanguage).orEmpty())
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }

    EntryMileageFields(draft, state, ledger)

    val isIncome = draft.category == EntryCategory.Income
    val matchingTemplates = state.templates.filter { template ->
        if (isIncome) template.category == "income" else template.category != "income"
    }
    if (!draft.editing && !isPolicy && !isFuel && matchingTemplates.isNotEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth().testTag("ledgerTemplateStrip"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.ledger_templates_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val templateHaptics = rememberFarmoonHaptics()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                matchingTemplates.forEach { template ->
                    val (bg, tint) = categoryBadgeColors(template.category)
                    Surface(
                        onClick = {
                            templateHaptics.tick()
                            ledger.applyTemplate(template)
                        },
                        enabled = enabled,
                        shape = VehicleLogShapes.medium,
                        color = bg,
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("ledgerTemplate:${template.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(categoryIconRes(template.category)),
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = { ledger.deleteTemplate(template.id) },
                                enabled = enabled,
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("ledgerTemplateDelete:${template.id}"),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.ledger_template_delete_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (!isPolicy && !isFuel && !isIncome) {
        CategoryField(
            draft.category, enabled, allowFuel = draft.editing, onSelect = ledger::changeCategory,
            error = state.fieldErrors[EntryField.Category],
        )
        if (draft.category == EntryCategory.Repair || draft.category == EntryCategory.Parts) {
            PartNameSection(
                draft = draft,
                category = draft.category,
                state = state,
                ledger = ledger,
            )
        }
        if (draft.category == EntryCategory.Other) {
            EntryTextField(
                value = draft.customTitle,
                field = EntryField.CustomTitle,
                label = R.string.ledger_custom_title_label,
                state = state,
                ledger = ledger,
                keyboard = KeyboardType.Text,
                placeholder = R.string.ledger_placeholder_custom_title,
                imeAction = ImeAction.Next,
            )
        }
    }

    if (isFuel) {
        // Fuel Type Chips (Regular, Super, CNG, Diesel)
        val fuelTypeHaptics = rememberFarmoonHaptics()
        Column(
            modifier = Modifier.fillMaxWidth().testTag("ledgerFuelTypeSection"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.fuel_type_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (typeKey in org.unishiasy.vehiclelog.data.FUEL_TYPE_KEYS) {
                    FilterChip(
                        selected = draft.fuelType == typeKey,
                        onClick = {
                            fuelTypeHaptics.tick()
                            ledger.selectFuelType(typeKey)
                        },
                        enabled = enabled,
                        label = { Text(stringResource(fuelTypeLabelRes(typeKey))) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fuelType:$typeKey"),
                    )
                }
            }
        }

        FuelPriceFields(draft, state, ledger, amountVisualTransformation)

        // Full Tank toggle
        val fullTankLabel = stringResource(R.string.ledger_full_tank)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = VehicleLogShapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fullTankLabel,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.ledger_full_tank_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val fullTankHaptics = rememberFarmoonHaptics()
                Switch(
                    checked = draft.isFullTank,
                    onCheckedChange = { checked ->
                        fullTankHaptics.toggle(checked)
                        ledger.changeFullTank(checked)
                    },
                    modifier = Modifier.testTag("ledgerFullTankSwitch").semantics { contentDescription = fullTankLabel },
                    enabled = enabled,
                )
            }
        }

        // Missed Previous Fill-up toggle
        val missedLabel = stringResource(R.string.ledger_missed_previous_title)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = VehicleLogShapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = missedLabel,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.ledger_missed_previous_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val missedHaptics = rememberFarmoonHaptics()
                Switch(
                    checked = draft.missedPreviousFillUp,
                    onCheckedChange = { checked ->
                        missedHaptics.toggle(checked)
                        ledger.changeMissedPreviousFillUp(checked)
                    },
                    modifier = Modifier.testTag("ledgerMissedPreviousSwitch").semantics { contentDescription = missedLabel },
                    enabled = enabled,
                )
            }
        }

        EntryTextField(
            draft.stationName, EntryField.StationName, R.string.ledger_optional_station_name, state, ledger,
            keyboard = KeyboardType.Text,
            placeholder = R.string.ledger_placeholder_station,
            imeAction = ImeAction.Next,
        )
        StationSuggestionsRow(
            suggestions = state.recentFuelStations,
            currentValue = draft.stationName,
            enabled = enabled,
            onSelect = { ledger.changeField(EntryField.StationName, it) },
        )
        if (draft.editing) {
            CategoryField(draft.category, enabled, allowFuel = true, onSelect = ledger::changeCategory, error = null)
        }
    } else {
        val amountLabel = when {
            isPolicy -> R.string.ledger_policy_cost
            draft.category == null -> R.string.ledger_amount
            allowsUnpricedEntry(draft.category.key) -> R.string.ledger_optional_amount
            else -> R.string.ledger_required_amount
        }
        EntryTextField(
            draft.amount, EntryField.Amount, amountLabel, state, ledger,
            keyboard = KeyboardType.Decimal,
            placeholder = R.string.ledger_placeholder_amount,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { ledger.save() }),
            visualTransformation = amountVisualTransformation,
        )
        if (isIncome) {
            IncomeDetailsSection(
                draft = draft,
                state = state,
                ledger = ledger,
                amountVisualTransformation = amountVisualTransformation,
            )
        }
        if (isPolicy) {
            EntryTextField(
                draft.policyInsurer, EntryField.PolicyInsurer, R.string.ledger_policy_optional_insurer, state, ledger,
                placeholder = R.string.ledger_placeholder_insurer,
                imeAction = ImeAction.Next,
            )
            PolicyTypeChoices(draft, state, ledger)
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = VehicleLogShapes.medium,
                border = BorderStroke(
                    1.dp,
                    if (hasPolicyExtrasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                ),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val extrasStateDesc = stringResource(
                        if (policyExtrasExpanded) R.string.state_expanded else R.string.state_collapsed
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics(mergeDescendants = true) {
                                stateDescription = extrasStateDesc
                            }
                            .clickable(
                                role = Role.Button,
                                onClick = { policyExtrasExpanded = !policyExtrasExpanded },
                            )
                            .testTag("ledgerPolicyExtrasToggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.ledger_policy_extras_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val extrasChevronRotation by animateFloatAsState(
                            targetValue = if (policyExtrasExpanded) 180f else 0f,
                            animationSpec = tween(durationMillis = 200, easing = FarmoonEaseOut),
                            label = "policyExtrasChevronRotation",
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_expand_more),
                            contentDescription = null,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = extrasChevronRotation }
                                .clearAndSetSemantics { },
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }

                    AnimatedVisibility(visible = policyExtrasExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            EntryTextField(
                                draft.policyNumber, EntryField.PolicyNumber, R.string.ledger_policy_optional_number, state, ledger,
                                keyboard = KeyboardType.Text,
                                placeholder = R.string.ledger_placeholder_policy_number,
                                imeAction = ImeAction.Next,
                            )
                            EntryTextField(
                                draft.policyDiscountPercent, EntryField.PolicyDiscount, R.string.ledger_policy_optional_discount, state, ledger,
                                keyboard = KeyboardType.Number,
                                placeholder = R.string.ledger_placeholder_policy_discount,
                                imeAction = ImeAction.Next,
                            )
                            EntryTextField(
                                draft.policyCoverage, EntryField.PolicyCoverage, R.string.ledger_policy_optional_coverage, state, ledger,
                                keyboard = KeyboardType.Decimal,
                                placeholder = R.string.ledger_placeholder_policy_coverage,
                                imeAction = ImeAction.Next,
                                visualTransformation = amountVisualTransformation,
                            )
                        }
                    }
                }
            }
        }
        if (draft.category == EntryCategory.Wash) {
            EntryTextField(
                draft.stationName, EntryField.StationName, R.string.ledger_optional_carwash_name, state, ledger,
                keyboard = KeyboardType.Text,
                placeholder = R.string.ledger_placeholder_carwash,
                imeAction = ImeAction.Next,
            )
            StationSuggestionsRow(
                suggestions = state.recentWashStations,
                currentValue = draft.stationName,
                enabled = enabled,
                onSelect = { ledger.changeField(EntryField.StationName, it) },
            )
        }
    }

    val calendarSystem = LocalCalendarSystem.current
    // Gregorian Date warning if present
    draft.originalGregorianDate?.let { original ->
        Text(
            stringResource(
                R.string.ledger_original_date,
                "\u2068${AppCalendar.formatDate(original, calendarSystem, language).orEmpty()}\u2069",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val dateError = state.fieldErrors[EntryField.Date]
    val dateSection = remember { BringIntoViewRequester() }
    val firstError = state.fieldErrors.keys.minByOrNull { it.ordinal }
    LaunchedEffect(firstError) {
        if (firstError == EntryField.Date || (!isPolicy && firstError == EntryField.Time)) {
            dateSection.bringIntoView()
        }
    }
    val quickDateHaptics = rememberFarmoonHaptics()
    if (!isPolicy) {
        val timeError = state.fieldErrors[EntryField.Time]
        Column(Modifier.bringIntoViewRequester(dateSection), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).testTag("entryDateTimeFields"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EntryPickerField(
                    label = R.string.ledger_date,
                    value = if (draft.date.isBlank()) stringResource(R.string.date_picker_open)
                    else "\u2066${draft.date.withLocaleDigits(language)}\u2069",
                    icon = R.drawable.ic_calendar,
                    isError = dateError != null,
                    enabled = enabled,
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("ledgerDatePickerOpen"),
                    onClick = {
                        focusManager.clearFocus()
                        showDatePicker = true
                    },
                )
                EntryPickerField(
                    label = R.string.ledger_time,
                    value = if (draft.time.isBlank()) stringResource(R.string.ledger_time_optional)
                    else "\u2066${draft.time.withLocaleDigits(language)}\u2069",
                    icon = R.drawable.ic_clock,
                    isError = timeError != null,
                    enabled = enabled,
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("ledgerTimePickerOpen"),
                    onClick = {
                        focusManager.clearFocus()
                        showTimePicker = true
                    },
                )
            }
            if (dateError != null) StatusText(dateError, error = true)
            if (timeError != null) StatusText(timeError, error = true)
        }
    } else {
        Column(Modifier.bringIntoViewRequester(dateSection), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EntryPickerField(
                label = R.string.ledger_policy_issue_date,
                value = if (draft.date.isBlank()) stringResource(R.string.date_picker_open)
                else "\u2066${draft.date.withLocaleDigits(language)}\u2069",
                icon = R.drawable.ic_calendar,
                isError = dateError != null,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().testTag("ledgerDatePickerOpen"),
                onClick = {
                    focusManager.clearFocus()
                    showDatePicker = true
                },
            )
            if (dateError != null) StatusText(dateError, error = true)
        }
        PolicyExpiryFields(draft, state, ledger)
    }

    if (!draft.editing && draft.category?.supportsServiceReminder == true) {
        ServiceReminderSection(
            draft = draft,
            category = draft.category,
            state = state,
            ledger = ledger,
        )
    }

    // Optional details disclosure
    if (!draft.editing && !isPolicy && !isFuel) {
        val templateToggleHaptics = rememberFarmoonHaptics()
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = VehicleLogShapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = enabled) {
                            templateToggleHaptics.toggle(!draft.saveAsTemplate)
                            ledger.changeSaveAsTemplate(!draft.saveAsTemplate)
                        }
                        .testTag("ledgerSaveAsTemplate"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.ledger_save_as_template_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.ledger_save_as_template_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = draft.saveAsTemplate,
                        onCheckedChange = { checked ->
                            templateToggleHaptics.toggle(checked)
                            ledger.changeSaveAsTemplate(checked)
                        },
                        enabled = enabled,
                    )
                }
                AnimatedVisibility(visible = draft.saveAsTemplate) {
                    OutlinedTextField(
                        value = draft.templateName,
                        onValueChange = ledger::changeTemplateName,
                        enabled = enabled,
                        singleLine = true,
                        label = { Text(stringResource(R.string.ledger_template_name_label)) },
                        placeholder = { Text(stringResource(R.string.ledger_template_name_placeholder)) },
                        shape = VehicleLogShapes.medium,
                        modifier = Modifier.fillMaxWidth().testTag("ledgerTemplateName"),
                    )
                }
            }
        }
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val disclosureStateDesc = stringResource(
                if (detailsExpanded) R.string.state_expanded else R.string.state_collapsed
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) {
                        stateDescription = disclosureStateDesc
                    }
                    .clickable(
                        role = Role.Button,
                        onClick = { detailsExpanded = !detailsExpanded },
                    )
                    .testTag("ledgerDetailsToggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ledger_notes_tags_receipt),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val notesChevronRotation by animateFloatAsState(
                    targetValue = if (detailsExpanded) 180f else 0f,
                    animationSpec = tween(durationMillis = 200, easing = FarmoonEaseOut),
                    label = "notesChevronRotation",
                )
                Icon(
                    painter = painterResource(R.drawable.ic_expand_more),
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = notesChevronRotation }
                        .clearAndSetSemantics { },
                    tint = MaterialTheme.colorScheme.outline,
                )
            }

            AnimatedVisibility(visible = detailsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EntryTextField(
                        draft.notes, EntryField.Notes, R.string.ledger_notes, state, ledger,
                        singleLine = false,
                        placeholder = R.string.ledger_placeholder_notes,
                        imeAction = ImeAction.Done,
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val presetTags = remember(language) {
                        when (language) {
                            AppLanguage.PERSIAN -> listOf("سفر", "سرویس دوره‌ای", "گارانتی", "اضطراری")
                            AppLanguage.ENGLISH -> listOf("Trip", "Routine service", "Warranty", "Emergency")
                        }
                    }
                    var customTagInput by rememberSaveable(draft.id) { mutableStateOf("") }
                    Text(
                        text = stringResource(R.string.ledger_tags_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val allShownTags = remember(presetTags, draft.tags) {
                        (presetTags + draft.tags.filter { custom ->
                            presetTags.none { it.equals(custom, ignoreCase = true) }
                        })
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().testTag("ledgerTagsGroup"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        allShownTags.forEach { tag ->
                            val isSelected = draft.tags.any { it.equals(tag, ignoreCase = true) }
                            LedgerFilterChip(
                                selected = isSelected,
                                onClick = {
                                    quickDateHaptics.tick()
                                    ledger.toggleDraftTag(tag)
                                },
                                enabled = enabled,
                                shape = VehicleLogShapes.medium,
                                label = { Text("#$tag") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("ledgerTag:$tag"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = customTagInput,
                            onValueChange = { customTagInput = it },
                            enabled = enabled,
                            singleLine = true,
                            placeholder = { Text(stringResource(R.string.ledger_tag_custom_placeholder)) },
                            shape = VehicleLogShapes.medium,
                            modifier = Modifier.weight(1f).testTag("ledgerTagInput"),
                        )
                        OutlinedButton(
                            onClick = {
                                ledger.addCustomDraftTag(customTagInput)
                                customTagInput = ""
                            },
                            enabled = enabled && customTagInput.isNotBlank(),
                            shape = VehicleLogShapes.medium,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ledgerTagAdd"),
                        ) {
                            Text(stringResource(R.string.ledger_tag_add))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val photoContext = LocalContext.current
                    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                        if (uri != null) {
                            ledger.importDraftReceiptPhoto {
                                org.unishiasy.vehiclelog.data.VehiclePhotoStorage.importPhoto(
                                    context = photoContext,
                                    sourceUri = uri,
                                    maxDimension = 1440,
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.ledger_receipt_photo_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val receiptBitmap = org.unishiasy.vehiclelog.ui.vehicle.rememberVehiclePhoto(
                        draft.receiptPhotoUri,
                        maxDimension = 512,
                    )
                    if (receiptBitmap != null) {
                        Image(
                            bitmap = receiptBitmap,
                            contentDescription = stringResource(R.string.detail_receipt_photo_label),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(VehicleLogShapes.medium)
                                .testTag("ledgerReceiptPhotoPreview"),
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                receiptPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = enabled,
                            shape = VehicleLogShapes.medium,
                            modifier = Modifier
                                .then(if (draft.receiptPhotoUri == null) Modifier.fillMaxWidth() else Modifier)
                                .heightIn(min = 48.dp)
                                .testTag("ledgerReceiptPhotoPick"),
                        ) {
                            Text(
                                stringResource(
                                    if (draft.receiptPhotoUri.isNullOrBlank()) R.string.ledger_receipt_photo_add
                                    else R.string.ledger_receipt_photo_replace,
                                ),
                            )
                        }
                        if (!draft.receiptPhotoUri.isNullOrBlank()) {
                            TextButton(
                                onClick = { ledger.setDraftReceiptPhoto(null) },
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("ledgerReceiptPhotoRemove"),
                            ) {
                                Text(
                                    stringResource(R.string.ledger_receipt_photo_remove),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.ledger_receipt_photo_local_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("ledgerReceiptPhotoLocalNote"),
                    )
                }
            }
        }
    }

    if (state.fieldErrors.isNotEmpty() && state.result != EntrySaveResult.MileageConflict) {
        StatusText(R.string.ledger_check_fields, error = true)
    }
    ResultMessage(state.result)
    if (state.result == EntrySaveResult.MileageConflict) {
        if (draft.originalMileage != null) Text(stringResource(R.string.ledger_conflict_remove_explanation))
        OutlinedButton(
            ledger::saveWithoutMileage,
            Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ledgerSaveWithoutMileage"),
            enabled = enabled,
            shape = VehicleLogShapes.medium,
        ) {
            Text(stringResource(R.string.ledger_save_without_mileage))
        }
    }

    Spacer(Modifier.height(8.dp))

    // Destructive Link in Edit Mode
    if (draft.editing) {
        TextButton(
            onClick = { ledger.requestDelete(draft.id.toString()) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("ledgerDeleteEntry"),
            enabled = enabled && !state.deleting,
        ) {
            Text(
                stringResource(R.string.ledger_delete_action),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryField(
    category: EntryCategory?,
    enabled: Boolean,
    allowFuel: Boolean,
    onSelect: (EntryCategory) -> Unit,
    @StringRes error: Int?,
) {
    val requester = remember { BringIntoViewRequester() }
    val haptics = rememberFarmoonHaptics()
    LaunchedEffect(error) {
        if (error != null) requester.bringIntoView()
    }
    val options = remember(allowFuel) {
        EntryCategory.entries.filter {
            it != EntryCategory.Insurance && it != EntryCategory.Income && (allowFuel || it != EntryCategory.Fuel)
        }
    }
    Column(
        Modifier.fillMaxWidth().bringIntoViewRequester(requester),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.ledger_category), style = MaterialTheme.typography.labelMedium)

        val tileContent: @Composable (EntryCategory, Modifier) -> Unit = { option, tileModifier ->
            val isSelected = category == option
            val (badgeBg, iconTint) = categoryBadgeColors(option.key)
            val borderColor = when {
                error != null && !isSelected -> MaterialTheme.colorScheme.error
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Surface(
                selected = isSelected,
                onClick = {
                    haptics.tick()
                    onSelect(option)
                },
                enabled = enabled,
                shape = VehicleLogShapes.medium,
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else badgeBg,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                modifier = tileModifier
                    .sizeIn(minWidth = 88.dp, minHeight = 64.dp)
                    .testTag("ledgerCategory:${option.key}"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    Icon(
                        painter = painterResource(categoryIconRes(option.key)),
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(option.label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }
        }

        if (LocalDensity.current.fontScale >= 1.35f) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledgerCategory"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (option in options) {
                    tileContent(option, Modifier)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledgerCategory"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { option ->
                            tileContent(option, Modifier.weight(1f))
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (error != null) StatusText(error, error = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryPickerField(
    @StringRes label: Int,
    value: String,
    @DrawableRes icon: Int,
    isError: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(1.dp, if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(label),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StationSuggestionsRow(
    suggestions: List<String>,
    currentValue: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    if (suggestions.isEmpty()) return
    FlowRow(
        modifier = Modifier.fillMaxWidth().testTag("ledgerStationSuggestions"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        suggestions.forEach { station ->
            LedgerFilterChip(
                selected = currentValue.trim() == station,
                enabled = enabled,
                onClick = { onSelect(station) },
                label = { Text(station, maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("stationSuggestion:$station"),
            )
        }
    }
}

@Composable
private fun FuelPriceFields(
    draft: EntryDraft,
    state: LedgerUiState,
    ledger: LedgerViewModel,
    amountTransformation: VisualTransformation,
) {
    // 1. Volume first (with live tank-capacity check)
    val tankCapacityMl = state.vehicle?.tankCapacityMl
    val parsedVolumeMl = parseFuelVolumeMl(draft.volume)
    val tankLanguage = LocalAppLanguage.current
    val tankOverflowMessage = if (tankCapacityMl != null && parsedVolumeMl != null && parsedVolumeMl > tankCapacityMl) {
        stringResource(R.string.ledger_volume_exceeds_tank_detail, formatFuelVolumeInput(tankCapacityMl, tankLanguage))
    } else {
        null
    }
    EntryTextField(
        draft.volume, EntryField.Volume, R.string.ledger_volume, state, ledger,
        keyboard = KeyboardType.Decimal,
        placeholder = R.string.ledger_placeholder_volume,
        liveErrorMessage = tankOverflowMessage,
        imeAction = if (draft.fuelPrice == FuelPrice.Custom) ImeAction.Next else ImeAction.Done,
        keyboardActions = KeyboardActions(onDone = { ledger.save() }),
    )
    // 2. Fuel Unit Price chips + custom rate
    val priceGroup = remember { BringIntoViewRequester() }
    val firstError = state.fieldErrors.keys.minByOrNull { it.ordinal }
    val revealPriceGroup = firstError == EntryField.UnitPrice && draft.fuelPrice != FuelPrice.Custom
    LaunchedEffect(revealPriceGroup) {
        if (revealPriceGroup) priceGroup.bringIntoView()
    }
    val language = LocalAppLanguage.current
    val savedRate = draft.savedFuelRate(language)
    val rateLabel = if (draft.editing && savedRate != null) R.string.ledger_fuel_unit_cost_edit
    else R.string.ledger_fuel_unit_cost
    Text(stringResource(rateLabel), style = MaterialTheme.typography.titleSmall)
    Column(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(priceGroup).testTag("fuelPriceChoices"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (rowPrices in FuelPrice.entries.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (price in rowPrices) {
                    val rials = price.rialsPerLiter
                    val label = if (rials == null) stringResource(R.string.ledger_fuel_custom_price)
                    else stringResource(R.string.dashboard_toman, Money.formatTomanInput(rials, language))
                    LedgerFilterChip(
                        selected = draft.fuelPrice == price,
                        onClick = { ledger.selectFuelPrice(price) },
                        enabled = !state.saving,
                        label = { Text(label, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                            .testTag(if (rials == null) "fuelPrice:custom" else "fuelPrice:${rials / 10}"),
                    )
                }
            }
        }
    }
    AnimatedVisibility(
        visible = draft.fuelPrice == FuelPrice.Custom,
        enter = expandVertically(tween(200, easing = FarmoonEaseOut)) + fadeIn(tween(180, easing = FarmoonEaseOut)),
        exit = shrinkVertically(tween(160, easing = FarmoonEaseOut)) + fadeOut(tween(120)),
    ) {
        EntryTextField(
            draft.customFuelPrice, EntryField.UnitPrice, R.string.ledger_fuel_custom_unit_cost, state, ledger,
            keyboard = KeyboardType.Decimal,
            placeholder = R.string.ledger_placeholder_fuel_rate,
            imeAction = ImeAction.Next,
            visualTransformation = amountTransformation,
        )
    }
    if (draft.fuelPrice != FuelPrice.Custom) {
        if (draft.fuelPrice == null) {
            (draft.derivedFuelRate(language)?.let { stringResource(R.string.ledger_fuel_derived_rate, it) }
                ?: savedRate?.let { stringResource(R.string.ledger_fuel_saved_rate, it) })?.let {
                Text(
                    it,
                    modifier = Modifier.testTag("fuelDerivedRate"),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        state.fieldErrors[EntryField.UnitPrice]?.let {
            Text(stringResource(it), color = MaterialTheme.colorScheme.error)
        }
    }
    // 3. Live calculation preview card (liter x rate, plus override indicator if user entered a different amount)
    val total = draft.displayFuelTotalRials
    val rateBasedTotal = draft.fuelAmountRials()
    val manualAmountRials = (Money.parseToman(draft.amount) as? TomanParseResult.Amount)?.rials
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        shape = VehicleLogShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val language = LocalAppLanguage.current
            Text(
                stringResource(
                    R.string.ledger_fuel_calculated_total,
                    total?.takeIf { it > 0L }?.let {
                        stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
                    } ?: "—",
                ),
                modifier = Modifier.testTag("fuelCalculatedTotal"),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
            if (manualAmountRials != null && rateBasedTotal != null &&
                draft.autoFilledFuelField != EntryField.Amount &&
                manualAmountRials != rateBasedTotal
            ) {
                Text(
                    text = stringResource(
                        R.string.ledger_fuel_override_preview,
                        stringResource(R.string.dashboard_toman, Money.formatTomanInput(manualAmountRials, language)),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stringResource(R.string.ledger_fuel_auto_calculated_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    // 4. Final amount (auto-calculated from volume x rate, or editable for tips / extra fees / reverse calculation)
    EntryTextField(
        draft.amount, EntryField.Amount, R.string.ledger_fuel_optional_amount_label, state, ledger,
        keyboard = KeyboardType.Decimal,
        placeholder = R.string.ledger_placeholder_fuel_amount,
        imeAction = ImeAction.Next,
        visualTransformation = amountTransformation,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PolicyTypeChoices(draft: EntryDraft, state: LedgerUiState, ledger: LedgerViewModel) {
    val policySection = remember { BringIntoViewRequester() }
    val revealType = state.fieldErrors.keys.minByOrNull { it.ordinal } == EntryField.PolicyType
    LaunchedEffect(revealType) {
        if (revealType) policySection.bringIntoView()
    }
    Column(Modifier.bringIntoViewRequester(policySection), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (draft.editing) R.string.ledger_policy_type else R.string.ledger_policy_type_new),
            style = MaterialTheme.typography.titleSmall,
        )
        FlowRow(Modifier.testTag("policyTypeChoices"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((type, label) in listOf("third_party" to R.string.ledger_policy_third_party, "body" to R.string.ledger_policy_body)) {
                LedgerFilterChip(
                    selected = draft.policyType == type,
                    onClick = { ledger.changeField(EntryField.PolicyType, type) },
                    label = { Text(stringResource(label)) },
                    enabled = !state.saving,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        state.fieldErrors[EntryField.PolicyType]?.let { StatusText(it, error = true) }
    }
}

@Composable
private fun PolicyExpiryFields(
    draft: EntryDraft,
    state: LedgerUiState,
    ledger: LedgerViewModel,
) {
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val enabled = !state.saving
    val displayedExpiry = draft.policyExpiry
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("policyExpiryPreview"),
        shape = VehicleLogShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.ledger_policy_auto_expiry_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (displayedExpiry.isBlank()) "—" else "\u2066${displayedExpiry.withLocaleDigits(language)}\u2069",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    state.fieldErrors[EntryField.PolicyExpiry]?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    val reminderLabel = stringResource(R.string.ledger_policy_reminder)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(reminderLabel, Modifier.weight(1f))
        Switch(
            checked = draft.policyReminder,
            onCheckedChange = ledger::changePolicyReminder,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = reminderLabel },
        )
    }
}

@Composable
private fun EntryMileageFields(draft: EntryDraft, state: LedgerUiState, ledger: LedgerViewModel) {
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val latest = state.latestMileage?.toLocaleGroupedDigits(language)
        Text(
            if (latest == null) stringResource(R.string.ledger_mileage_reference_empty)
            else stringResource(R.string.ledger_mileage_reference, "\u2066$latest\u2069"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!draft.editing && state.latestMileage != null) {
            val modeHaptics = rememberFarmoonHaptics()
            Row(
                modifier = Modifier.fillMaxWidth().testTag("ledgerMileageModeRow"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !draft.mileageTripMode,
                    onClick = {
                        modeHaptics.tick()
                        ledger.changeMileageTripMode(false)
                    },
                    enabled = !state.saving,
                    label = { Text(stringResource(R.string.ledger_mileage_mode_odometer), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("mileageMode:odometer"),
                )
                FilterChip(
                    selected = draft.mileageTripMode,
                    onClick = {
                        modeHaptics.tick()
                        ledger.changeMileageTripMode(true)
                    },
                    enabled = !state.saving,
                    label = { Text(stringResource(R.string.ledger_mileage_mode_trip), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("mileageMode:trip"),
                )
            }
        }

        val parsedKm = draft.parsedValidKilometers(state.latestMileage)
        val occurredOnGregorian = if (draft.date.isBlank()) {
            draft.originalGregorianDate
        } else {
            AppCalendar.parseDateInput(draft.date, calendarSystem)
        }
        val liveConflict = if (!draft.omitMileage && parsedKm != null && occurredOnGregorian != null) {
            findOdometerConflict(
                readings = state.allReadings,
                occurredOnGregorian = occurredOnGregorian,
                kilometers = parsedKm,
                excludedEntryId = draft.id.toString().takeIf { draft.editing },
            )
        } else {
            null
        }
        val liveConflictMessage = when (liveConflict) {
            is OdometerConflictDetail.LowerThanEarlier -> stringResource(
                R.string.ledger_mileage_lower_than_earlier,
                "\u2066${AppFormatters.formatDigits(liveConflict.earlierKm, language)}\u2069",
                AppCalendar.formatDate(liveConflict.earlierDateGregorian, calendarSystem, language)
                    ?: liveConflict.earlierDateGregorian.withLocaleDigits(language),
            )
            is OdometerConflictDetail.HigherThanLater -> stringResource(
                R.string.ledger_mileage_higher_than_later,
                "\u2066${AppFormatters.formatDigits(liveConflict.laterKm, language)}\u2069",
                AppCalendar.formatDate(liveConflict.laterDateGregorian, calendarSystem, language)
                    ?: liveConflict.laterDateGregorian.withLocaleDigits(language),
            )
            null -> null
        }

        EntryTextField(
            draft.mileage,
            EntryField.Mileage,
            if (draft.mileageTripMode && !draft.editing && state.latestMileage != null) {
                R.string.ledger_trip_delta_label
            } else {
                R.string.ledger_vehicle_kilometers
            },
            state,
            ledger,
            keyboard = KeyboardType.Number,
            enabled = !state.saving && !draft.omitMileage,
            placeholder = if (draft.mileageTripMode && !draft.editing && state.latestMileage != null) {
                R.string.ledger_trip_delta_placeholder
            } else {
                R.string.ledger_placeholder_mileage
            },
            hint = if (draft.originalMileage != null && !draft.omitMileage) R.string.ledger_keep_mileage else null,
            liveErrorMessage = liveConflictMessage,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { ledger.save() }),
        )
        if (draft.mileageTripMode && !draft.editing && state.latestMileage != null && parsedKm != null && liveConflictMessage == null) {
            Text(
                text = stringResource(
                    R.string.ledger_trip_delta_preview,
                    parsedKm.toLocaleGroupedDigits(language),
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("ledgerTripDeltaPreview"),
            )
        }

        if (draft.originalMileage != null || draft.omitMileage) {
            if (draft.omitMileage) Text(stringResource(R.string.ledger_omit_mileage_hint))
            OutlinedButton(
                onClick = ledger::toggleMileageRemoval,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !state.saving,
                shape = VehicleLogShapes.small,
            ) {
                Text(stringResource(if (draft.omitMileage) R.string.ledger_restore_mileage else R.string.ledger_remove_mileage))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PartNameSection(
    draft: EntryDraft,
    category: EntryCategory,
    state: LedgerUiState,
    ledger: LedgerViewModel,
) {
    val enabled = !state.saving
    val labelRes = if (category == EntryCategory.Repair) {
        R.string.ledger_part_name_repair
    } else {
        R.string.ledger_part_name_parts
    }
    val placeholderRes = if (category == EntryCategory.Repair) {
        R.string.ledger_placeholder_part_repair
    } else {
        R.string.ledger_placeholder_part_parts
    }
    Column(
        modifier = Modifier.fillMaxWidth().testTag("ledgerPartSection"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EntryTextField(
            value = draft.partName,
            field = EntryField.PartName,
            label = labelRes,
            state = state,
            ledger = ledger,
            keyboard = KeyboardType.Text,
            placeholder = placeholderRes,
            imeAction = ImeAction.Next,
        )
        Text(
            text = stringResource(R.string.ledger_part_presets_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val language = LocalAppLanguage.current
            for (part in commonCarPartsFor(language)) {
                val isSelected = draft.partName.trim() == part
                LedgerFilterChip(
                    selected = isSelected,
                    onClick = {
                        ledger.changeField(EntryField.PartName, if (isSelected) "" else part)
                    },
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = 44.dp).testTag("partPreset:$part"),
                    label = { Text(part) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceReminderSection(
    draft: EntryDraft,
    category: EntryCategory,
    state: LedgerUiState,
    ledger: LedgerViewModel,
) {
    val enabled = !state.saving
    val serviceError = state.fieldErrors[EntryField.ServiceReminder]
    val firstError = state.fieldErrors.keys.minByOrNull { it.ordinal }
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(firstError == EntryField.ServiceReminder) {
        if (firstError == EntryField.ServiceReminder) bringIntoView.bringIntoView()
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView),
        shape = VehicleLogShapes.medium,
        border = BorderStroke(
            1.dp,
            if (serviceError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        ),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(
                        value = draft.createServiceReminder,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = ledger::changeServiceReminder,
                    )
                    .testTag("entryCreateServiceReminderToggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.entry_service_reminder_toggle_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.entry_service_reminder_toggle_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = draft.createServiceReminder,
                    onCheckedChange = null,
                    enabled = enabled,
                )
            }

            AnimatedVisibility(visible = draft.createServiceReminder) {
                val effectiveThreshold = draft.effectiveServiceReminderThreshold()
                val reminderPart = draft.serviceReminderPartName.trim()
                    .ifEmpty { draft.partName.trim() }
                    .ifEmpty { if (category == EntryCategory.Other) draft.customTitle.trim() else "" }
                val language = LocalAppLanguage.current
                val calendarSystem = LocalCalendarSystem.current
                val titleText = category.defaultServiceReminderTitle(reminderPart, language)
                var showCustomReminderDatePicker by rememberSaveable(draft.id) { mutableStateOf(false) }

                if (showCustomReminderDatePicker) {
                    JalaliDatePickerDialog(
                        initialDateText = draft.serviceReminderCustomDate.ifBlank { draft.date },
                        todayDate = ledger.todayDate(),
                        onSelectDate = { selected ->
                            ledger.changeServiceReminderCustomDate(selected)
                            showCustomReminderDatePicker = false
                        },
                        onDismiss = { showCustomReminderDatePicker = false },
                        showTodayShortcut = true,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (category == EntryCategory.Repair || category == EntryCategory.Parts) {
                        EntryTextField(
                            value = draft.serviceReminderPartName,
                            field = EntryField.ServiceReminderPart,
                            label = R.string.entry_service_reminder_part_label,
                            state = state,
                            ledger = ledger,
                            keyboard = KeyboardType.Text,
                            placeholder = R.string.entry_service_reminder_part_placeholder,
                            imeAction = ImeAction.Next,
                        )
                    }
                    Text(
                        text = stringResource(R.string.entry_service_reminder_criterion_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LedgerFilterChip(
                            selected = effectiveThreshold == ReminderThreshold.Mileage,
                            onClick = { ledger.changeServiceReminderThreshold(ReminderThreshold.Mileage) },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("serviceReminderType:mileage"),
                            label = { Text(stringResource(R.string.entry_service_reminder_type_mileage)) },
                        )
                        LedgerFilterChip(
                            selected = effectiveThreshold == ReminderThreshold.Date,
                            onClick = { ledger.changeServiceReminderThreshold(ReminderThreshold.Date) },
                            enabled = enabled,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("serviceReminderType:date"),
                            label = { Text(stringResource(R.string.entry_service_reminder_type_date)) },
                        )
                    }

                    Text(
                        text = stringResource(R.string.entry_service_reminder_interval_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (effectiveThreshold == ReminderThreshold.Mileage) {
                            for (km in serviceReminderKmIntervals) {
                                LedgerFilterChip(
                                    selected = !draft.serviceReminderUseCustomKm && draft.serviceReminderIntervalKm == km,
                                    onClick = { ledger.changeServiceReminderIntervalKm(km) },
                                    enabled = enabled,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("serviceReminderIntervalKm:$km"),
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.entry_service_reminder_km_option,
                                                "\u2066${km.toLocaleGroupedDigits(language)}\u2069",
                                            ),
                                        )
                                    },
                                )
                            }
                            LedgerFilterChip(
                                selected = draft.serviceReminderUseCustomKm,
                                onClick = ledger::selectCustomServiceReminderKm,
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("serviceReminderIntervalKm:custom"),
                                label = { Text(stringResource(R.string.entry_service_reminder_custom_option)) },
                            )
                        } else {
                            for (months in serviceReminderMonthIntervals) {
                                LedgerFilterChip(
                                    selected = !draft.serviceReminderUseCustomDate && draft.serviceReminderIntervalMonths == months,
                                    onClick = { ledger.changeServiceReminderIntervalMonths(months) },
                                    enabled = enabled,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("serviceReminderIntervalMonths:$months"),
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.entry_service_reminder_months_option,
                                                "\u2066${AppFormatters.formatDigits(months, language)}\u2069",
                                            ),
                                        )
                                    },
                                )
                            }
                            LedgerFilterChip(
                                selected = draft.serviceReminderUseCustomDate,
                                onClick = {
                                    ledger.selectCustomServiceReminderDate()
                                    showCustomReminderDatePicker = true
                                },
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("serviceReminderIntervalMonths:custom"),
                                label = { Text(stringResource(R.string.entry_service_reminder_custom_date_option)) },
                            )
                        }
                    }

                    if (effectiveThreshold == ReminderThreshold.Mileage && draft.serviceReminderUseCustomKm) {
                        OutlinedTextField(
                            value = draft.serviceReminderCustomKm,
                            onValueChange = ledger::changeServiceReminderCustomKm,
                            modifier = Modifier.fillMaxWidth().testTag("serviceReminderCustomKmInput"),
                            label = { Text(stringResource(R.string.entry_service_reminder_custom_km_label)) },
                            placeholder = {
                                Text(
                                    stringResource(R.string.entry_service_reminder_custom_km_placeholder),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                            },
                            enabled = enabled,
                            singleLine = true,
                            isError = serviceError == R.string.entry_service_reminder_custom_km_invalid,
                            shape = VehicleLogShapes.medium,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            visualTransformation = numericVisualTransformation(language),
                        )
                    }

                    if (effectiveThreshold == ReminderThreshold.Date && draft.serviceReminderUseCustomDate) {
                        EntryPickerField(
                            label = R.string.entry_service_reminder_custom_date_label,
                            value = if (draft.serviceReminderCustomDate.isBlank()) {
                                stringResource(R.string.date_picker_open)
                            } else {
                                "\u2066${draft.serviceReminderCustomDate.withLocaleDigits(language)}\u2069"
                            },
                            icon = R.drawable.ic_calendar,
                            isError = serviceError == R.string.entry_service_reminder_custom_date_invalid,
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth().testTag("serviceReminderCustomDatePickerOpen"),
                            onClick = { showCustomReminderDatePicker = true },
                        )
                    }

                    if (effectiveThreshold == ReminderThreshold.Mileage) {
                        val baseKm = draft.parsedValidKilometers(state.latestMileage) ?: state.latestMileage
                        val intervalKm = draft.effectiveServiceReminderIntervalKm()
                        if (baseKm != null && intervalKm != null) {
                            val targetKm = saturatingAddKilometers(baseKm, intervalKm)
                            Text(
                                text = stringResource(
                                    R.string.entry_service_reminder_preview_km,
                                    titleText,
                                    "\u2066${targetKm.toLocaleGroupedDigits(language)}\u2069",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        val dueGregorian = if (draft.serviceReminderUseCustomDate) {
                            AppCalendar.parseDateInput(draft.serviceReminderCustomDate, calendarSystem)
                        } else {
                            val baseGregorian = if (draft.date.isBlank()) {
                                draft.originalGregorianDate
                            } else {
                                AppCalendar.parseDateInput(draft.date, calendarSystem)
                            }
                            baseGregorian?.let {
                                computeNextServiceDate(it, draft.serviceReminderIntervalMonths, calendarSystem)
                            }
                        }
                        val dueDisplay = dueGregorian?.let {
                            AppCalendar.formatDate(it, calendarSystem, language)
                                ?: "\u2066${it.withLocaleDigits(language)}\u2069"
                        }
                        if (dueDisplay != null) {
                            Text(
                                text = stringResource(R.string.entry_service_reminder_preview_date, titleText, dueDisplay),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (draft.serviceReminderThreshold == null && draft.parsedValidKilometers(state.latestMileage) == null) {
                            Text(
                                text = stringResource(R.string.entry_service_reminder_date_fallback_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (serviceError != null) {
                        StatusText(serviceError, error = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryTextField(
    value: String,
    field: EntryField,
    @StringRes label: Int,
    state: LedgerUiState,
    ledger: LedgerViewModel,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    enabled: Boolean = !state.saving,
    @StringRes placeholder: Int? = null,
    @StringRes hint: Int? = null,
    liveErrorMessage: String? = null,
    imeAction: ImeAction = ImeAction.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = if (keyboard == KeyboardType.Text) {
        VisualTransformation.None
    } else {
        numericVisualTransformation(LocalAppLanguage.current)
    },
) {
    val errorRes = state.fieldErrors[field]
    val resolvedError = liveErrorMessage ?: errorRes?.let { stringResource(it) }
    val supportingMessage = resolvedError ?: hint?.let { stringResource(it) }
    val bringIntoView = remember { BringIntoViewRequester() }
    val firstInvalidField = state.fieldErrors.keys.minByOrNull { it.ordinal }
    LaunchedEffect(firstInvalidField == field) {
        if (firstInvalidField == field) bringIntoView.bringIntoView()
    }
    OutlinedTextField(
        value = value,
        onValueChange = { ledger.changeField(field, it) },
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .testTag("ledger${field.name}")
            .semantics { if (resolvedError != null) error(resolvedError) },
        label = { Text(stringResource(label)) },
        placeholder = placeholder?.let {
            {
                Text(
                    stringResource(it),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }
        },
        enabled = enabled,
        isError = resolvedError != null,
        shape = VehicleLogShapes.medium,
        supportingText = supportingMessage?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            textDirection = if (keyboard == KeyboardType.Text) TextDirection.ContentOrRtl else TextDirection.Ltr,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction),
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
    )
}

@Composable
private fun ResultMessage(result: EntrySaveResult?, isDelete: Boolean = false) {
    val message = when (result) {
        EntrySaveResult.Saved -> if (isDelete) R.string.ledger_deleted else R.string.ledger_saved
        EntrySaveResult.NotFound -> R.string.ledger_not_found
        EntrySaveResult.MileageConflict -> R.string.ledger_mileage_conflict_action
        EntrySaveResult.ConstraintViolation -> R.string.ledger_constraint
        EntrySaveResult.StorageFailure -> R.string.ledger_storage_failure
        EntrySaveResult.InvalidCategory -> R.string.ledger_category_invalid
        EntrySaveResult.ReadingRequiresVehicleConfirmation -> R.string.ledger_vehicle_conflict
        else -> return
    }
    StatusText(message, error = result != EntrySaveResult.Saved)
}

@Composable
private fun StatusText(@StringRes message: Int, error: Boolean) {
    Text(
        stringResource(message),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun DeleteConfirmationDialog(
    deleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = {
            DismissibleHeading(
                title = stringResource(R.string.delete_confirm_sheet_title),
                onClose = onDismiss,
                closeModifier = Modifier.testTag("ledgerCancelDelete"),
                closeEnabled = !deleting,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Text(
                stringResource(R.string.ledger_delete_confirm),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !deleting,
                modifier = Modifier.testTag("ledgerConfirmDelete").heightIn(min = 48.dp),
                shape = VehicleLogShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(if (deleting) R.string.ledger_deleting else R.string.delete_confirm_sheet_action))
            }
        },
    )
}

internal fun fuelTypeLabelRes(fuelTypeKey: String): Int = when (fuelTypeKey) {
    "super" -> R.string.fuel_type_super
    "cng" -> R.string.fuel_type_cng
    "diesel" -> R.string.fuel_type_diesel
    else -> R.string.fuel_type_regular
}

internal fun incomeSourceLabelRes(sourceKey: String): Int = when (sourceKey) {
    "snapp" -> R.string.income_source_snapp
    "tapsi" -> R.string.income_source_tapsi
    "maxim" -> R.string.income_source_maxim
    "taxi" -> R.string.income_source_taxi
    "delivery" -> R.string.income_source_delivery
    "charter" -> R.string.income_source_charter
    else -> R.string.income_source_other
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncomeDetailsSection(
    draft: EntryDraft,
    state: LedgerUiState,
    ledger: LedgerViewModel,
    amountVisualTransformation: VisualTransformation,
) {
    val enabled = !state.saving
    val language = LocalAppLanguage.current
    val semanticColors = LocalVehicleLogSemanticColors.current
    val haptics = rememberFarmoonHaptics()
    val fontScale = LocalDensity.current.fontScale

    Column(
        modifier = Modifier.fillMaxWidth().testTag("incomeDetailsSection"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Income source chips
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.income_source_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (sourceKey in org.unishiasy.vehiclelog.data.INCOME_SOURCE_KEYS) {
                    FilterChip(
                        selected = draft.incomeSource == sourceKey,
                        onClick = {
                            haptics.tick()
                            ledger.selectIncomeSource(sourceKey)
                        },
                        enabled = enabled,
                        label = { Text(stringResource(incomeSourceLabelRes(sourceKey))) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("incomeSource:$sourceKey"),
                    )
                }
            }
        }

        // 2. Optional commission quick-deduct & custom amount
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.income_commission_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            var customCommissionOpen by rememberSaveable(draft.id) {
                mutableStateOf(draft.incomeCommissionAmount.isNotBlank() && draft.incomeCommissionPercent == null)
            }
            val noCommissionSelected = !customCommissionOpen && draft.incomeCommissionPercent == null && draft.incomeCommissionAmount.isBlank()
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = noCommissionSelected,
                    onClick = {
                        haptics.tick()
                        customCommissionOpen = false
                        ledger.selectIncomeCommissionPercent(0)
                    },
                    enabled = enabled,
                    label = { Text(stringResource(R.string.income_commission_none)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("incomeCommissionPct:0"),
                )
                for (pct in listOf(15, 20)) {
                    FilterChip(
                        selected = draft.incomeCommissionPercent == pct,
                        onClick = {
                            haptics.tick()
                            customCommissionOpen = false
                            ledger.selectIncomeCommissionPercent(pct)
                        },
                        enabled = enabled,
                        label = {
                            Text(
                                stringResource(
                                    R.string.income_commission_pct,
                                    AppFormatters.formatDigits(pct, language),
                                ),
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("incomeCommissionPct:$pct"),
                    )
                }
                FilterChip(
                    selected = customCommissionOpen || (draft.incomeCommissionPercent == null && draft.incomeCommissionAmount.isNotBlank()),
                    onClick = {
                        haptics.tick()
                        customCommissionOpen = true
                    },
                    enabled = enabled,
                    label = { Text(stringResource(R.string.income_commission_custom_chip)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("incomeCommissionPct:custom"),
                )
            }
            if (!noCommissionSelected) {
                EntryTextField(
                    value = draft.incomeCommissionAmount,
                    field = EntryField.IncomeCommission,
                    label = R.string.income_commission_custom_label,
                    state = state,
                    ledger = ledger,
                    keyboard = KeyboardType.Decimal,
                    placeholder = R.string.ledger_placeholder_amount,
                    imeAction = ImeAction.Next,
                    visualTransformation = amountVisualTransformation,
                )
            }
            val (netPreviewRials, commPreviewRials) = draft.effectiveIncomeNetAndCommissionRials()
            if (netPreviewRials != null && commPreviewRials != null && commPreviewRials > 0L) {
                val netFormatted = Money.formatTomanInput(netPreviewRials, language)
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("incomeNetPreview"),
                    shape = VehicleLogShapes.medium,
                    color = semanticColors.successSurface,
                ) {
                    Text(
                        text = stringResource(R.string.income_net_preview, netFormatted),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            textDirection = if (language == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr,
                        ),
                        color = semanticColors.onSuccess,
                    )
                }
            }
        }

        // 3. Optional shift hours & trip count (responsive row / stack)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackVertically = maxWidth < 360.dp || fontScale >= 1.35f
            if (stackVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EntryTextField(
                        value = draft.incomeWorkHours,
                        field = EntryField.IncomeWorkHours,
                        label = R.string.income_work_hours_label,
                        state = state,
                        ledger = ledger,
                        keyboard = KeyboardType.Decimal,
                        placeholder = R.string.income_work_hours_placeholder,
                        imeAction = ImeAction.Next,
                    )
                    EntryTextField(
                        value = draft.incomeTripCount,
                        field = EntryField.IncomeTripCount,
                        label = R.string.income_trip_count_label,
                        state = state,
                        ledger = ledger,
                        keyboard = KeyboardType.Number,
                        placeholder = R.string.income_trip_count_placeholder,
                        imeAction = ImeAction.Next,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        EntryTextField(
                            value = draft.incomeWorkHours,
                            field = EntryField.IncomeWorkHours,
                            label = R.string.income_work_hours_label,
                            state = state,
                            ledger = ledger,
                            keyboard = KeyboardType.Decimal,
                            placeholder = R.string.income_work_hours_placeholder,
                            imeAction = ImeAction.Next,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        EntryTextField(
                            value = draft.incomeTripCount,
                            field = EntryField.IncomeTripCount,
                            label = R.string.income_trip_count_label,
                            state = state,
                            ledger = ledger,
                            keyboard = KeyboardType.Number,
                            placeholder = R.string.income_trip_count_placeholder,
                            imeAction = ImeAction.Next,
                        )
                    }
                }
            }
        }
    }
}
