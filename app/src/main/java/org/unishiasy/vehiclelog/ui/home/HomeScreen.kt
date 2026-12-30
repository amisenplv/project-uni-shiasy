package org.unishiasy.vehiclelog.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import org.unishiasy.vehiclelog.ui.components.FarmoonEaseOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.math.BigInteger
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.VehicleMonthlyReport
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.CalendarMonth
import org.unishiasy.vehiclelog.domain.HomeFuelSummary
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.MonthCostBreakdown
import org.unishiasy.vehiclelog.domain.MonthlyCostComparison
import org.unishiasy.vehiclelog.domain.TomanParseResult
import org.unishiasy.vehiclelog.domain.VehicleStatisticsCalculator
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.settings.BudgetPreferences
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.ui.components.CircularIconBadge
import org.unishiasy.vehiclelog.ui.components.EmptyStateCard
import org.unishiasy.vehiclelog.ui.components.FarmoonSnackbarHost
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import org.unishiasy.vehiclelog.ui.components.SkeletonBlock
import org.unishiasy.vehiclelog.ui.components.SkeletonCard
import org.unishiasy.vehiclelog.ui.components.categoryBadgeColors
import org.unishiasy.vehiclelog.ui.components.categoryIconRes
import org.unishiasy.vehiclelog.ui.theme.HeroCardShape
import org.unishiasy.vehiclelog.ui.theme.SheetShape
import org.unishiasy.vehiclelog.ui.theme.SectionCardShape
import org.unishiasy.vehiclelog.ui.components.LedgerFabContentClearance
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.FarmoonWordmark
import org.unishiasy.vehiclelog.ui.components.LedgerSettingsAction
import org.unishiasy.vehiclelog.ui.components.NoticeBanner
import org.unishiasy.vehiclelog.ui.components.NoticeTone
import org.unishiasy.vehiclelog.ui.components.TrendsSparkline
import org.unishiasy.vehiclelog.ui.components.VehicleSwitcherSheet
import org.unishiasy.vehiclelog.ui.components.TomanVisualTransformation
import org.unishiasy.vehiclelog.ui.ledger.formatEntryDate
import org.unishiasy.vehiclelog.ui.ledger.formatEntryDisplayTitle
import org.unishiasy.vehiclelog.ui.ledger.OdometerSheet
import org.unishiasy.vehiclelog.ui.vehicle.rememberVehiclePhoto
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    state: HomeUiState,
    onOpenHistory: (VehicleEntity) -> Unit,
    onOpenDashboard: (VehicleEntity, JalaliMonth?) -> Unit,
    onAddVehicle: () -> Unit,
    onEditVehicle: (VehicleEntity) -> Unit,
    onOpenReminders: ((VehicleEntity) -> Unit)? = null,
    dueReminders: List<ReminderEntity>? = null,
    remindersFailed: Boolean = false,
    onRetryReminders: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    onManageVehicles: (() -> Unit)? = null,
    onOpenEntry: ((VehicleEntity, String) -> Unit)? = null,
    showVehicleSavedBanner: Boolean = false,
    onDismissVehicleSaved: () -> Unit = {},
    showEntrySavedBanner: Boolean = false,
    onDismissEntrySaved: () -> Unit = {},
    onQuickAddEntry: (() -> Unit)? = null,
    showStaleBackupBanner: Boolean = false,
    onDismissStaleBackup: () -> Unit = {},
    budgetPreferences: BudgetPreferences? = null,
    extraBottomClearance: androidx.compose.ui.unit.Dp = 0.dp,
    onScrollInProgressChange: (Boolean) -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable (Boolean) -> Unit = {},
    onOpenCharts: (() -> Unit)? = null,
) {
    val today by viewModel.currentDate.collectAsStateWithLifecycle(initialValue = viewModel.todayDate())
    LaunchedEffect(viewModel, today) {
        viewModel.refreshToday()
    }
    val context = LocalContext.current
    val budgetStore = budgetPreferences ?: remember(context) { BudgetPreferences(context) }
    val budgetsByVehicle by budgetStore.budgetsByVehicle.collectAsStateWithLifecycle()
    val incomeGoalsByVehicle by budgetStore.incomeGoalsByVehicle.collectAsStateWithLifecycle()
    val haptics = rememberFarmoonHaptics()
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val month = remember(today, calendarSystem) { AppCalendar.monthOf(today, calendarSystem)?.toJalaliMonth() }
    val monthlyReport by viewModel.monthlyReport.collectAsStateWithLifecycle()
    val monthlyReportState by viewModel.monthlyReportState.collectAsStateWithLifecycle()
    val vehicles = state.vehicles.orEmpty()
    val selectedVehicle = state.selectedVehicle
    var selectedMonthOffset by rememberSaveable(selectedVehicle?.id, calendarSystem) { mutableIntStateOf(0) }
    var showBudgetDialog by rememberSaveable(selectedVehicle?.id) { mutableStateOf(false) }
    var showIncomeGoalDialog by rememberSaveable(selectedVehicle?.id) { mutableStateOf(false) }
    val selectedVehicleBudgetRials = selectedVehicle?.id?.let { budgetsByVehicle[it] }
    val selectedVehicleIncomeGoalRials = selectedVehicle?.id?.let { incomeGoalsByVehicle[it] }
    val semanticColors = LocalVehicleLogSemanticColors.current
    var showVehicleSwitcher by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    var activeSnackbarTag by remember { mutableStateOf<String?>(null) }
    val vehicleSavedMessage = stringResource(R.string.vehicle_saved)
    val entrySavedMessage = stringResource(R.string.ledger_saved)
    val firstFuelSavedMessage = stringResource(R.string.first_fuel_saved_hint)
    val odometerFeedbackMessage = state.odometerFeedbackRes?.let { stringResource(it) }

    LaunchedEffect(showVehicleSavedBanner) {
        if (showVehicleSavedBanner) {
            activeSnackbarTag = "homeVehicleSavedBanner"
            try {
                snackbarHostState.showSnackbar(
                    message = vehicleSavedMessage,
                    duration = SnackbarDuration.Short,
                )
            } finally {
                if (activeSnackbarTag == "homeVehicleSavedBanner") activeSnackbarTag = null
                onDismissVehicleSaved()
            }
        }
    }

    LaunchedEffect(state.odometerFeedbackRes) {
        val message = odometerFeedbackMessage
        if (state.odometerFeedbackRes != null && message != null) {
            activeSnackbarTag = "homeOdometerSavedBanner"
            try {
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short,
                )
            } finally {
                if (activeSnackbarTag == "homeOdometerSavedBanner") activeSnackbarTag = null
                viewModel.dismissOdometerFeedback()
            }
        }
    }

    LaunchedEffect(showEntrySavedBanner) {
        if (showEntrySavedBanner) {
            activeSnackbarTag = "homeEntrySavedBanner"
            val isFirstFuel = state.allHistory?.size == 1 && state.allHistory.firstOrNull()?.category == "fuel"
            try {
                snackbarHostState.showSnackbar(
                    message = if (isFirstFuel) firstFuelSavedMessage else entrySavedMessage,
                    duration = if (isFirstFuel) SnackbarDuration.Long else SnackbarDuration.Short,
                )
            } finally {
                if (activeSnackbarTag == "homeEntrySavedBanner") activeSnackbarTag = null
                onDismissEntrySaved()
            }
        }
    }

    state.odometerDraft?.let { draft ->
        OdometerSheet(
            draft = draft,
            standaloneReadings = state.standaloneReadings,
            allReadings = state.allReadings,
            currentMileage = state.selectedVehicleMileage,
            todayDate = today,
            onKilometersChange = viewModel::changeOdometerKilometers,
            onDateChange = viewModel::changeOdometerDate,
            onSave = viewModel::saveStandaloneOdometer,
            onEditReading = viewModel::editStandaloneReading,
            onRequestDeleteReading = viewModel::requestDeleteStandaloneReading,
            onConfirmDeleteReading = viewModel::confirmDeleteStandaloneReading,
            onCancelDeleteReading = viewModel::cancelDeleteStandaloneReading,
            onDismiss = viewModel::closeOdometerSheet,
        )
    }

    if (showVehicleSwitcher && selectedVehicle != null) {
        VehicleSwitcherSheet(
            vehicles = vehicles,
            selectedVehicleId = selectedVehicle.id,
            onSelectVehicle = viewModel::selectVehicle,
            onManageVehicles = onManageVehicles ?: onAddVehicle,
            onDismiss = { showVehicleSwitcher = false },
        )
    }

    if (showBudgetDialog && selectedVehicle != null) {
        MonthlyBudgetDialog(
            currentBudgetRials = selectedVehicleBudgetRials,
            onSave = { rials ->
                budgetStore.setBudgetRials(selectedVehicle.id, rials)
                showBudgetDialog = false
            },
            onClear = {
                budgetStore.clearBudget(selectedVehicle.id)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false },
        )
    }

    if (showIncomeGoalDialog && selectedVehicle != null) {
        MonthlyIncomeGoalDialog(
            currentGoalRials = selectedVehicleIncomeGoalRials,
            onSave = { rials ->
                budgetStore.setIncomeGoalRials(selectedVehicle.id, rials)
                showIncomeGoalDialog = false
            },
            onClear = {
                budgetStore.clearIncomeGoal(selectedVehicle.id)
                showIncomeGoalDialog = false
            },
            onDismiss = { showIncomeGoalDialog = false },
        )
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(scrollState.isScrollInProgress) {
        onScrollInProgressChange(scrollState.isScrollInProgress)
    }
    val dueCount = dueReminders?.size ?: state.dueRemindersCount
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            val isRtl = LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
            val actionButtons: @Composable () -> Unit = {
                if (onOpenSettings != null) LedgerSettingsAction(onOpenSettings)
                if (selectedVehicle != null && onOpenReminders != null) {
                    val bellDescription = when {
                        dueCount > 0 -> stringResource(
                            R.string.home_view_reminders_due_count,
                            AppFormatters.formatDigits(dueCount, language),
                        )
                        state.approachingRemindersCount > 0 -> stringResource(
                            R.string.home_view_reminders_approaching_count,
                            AppFormatters.formatDigits(state.approachingRemindersCount, language),
                        )
                        else -> stringResource(R.string.home_view_reminders)
                    }
                    IconButton(
                        onClick = { onOpenReminders(selectedVehicle) },
                        modifier = Modifier.size(48.dp).testTag("homeRemindersAction"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (dueCount > 0) {
                                    Badge(
                                        modifier = Modifier
                                            .semantics(mergeDescendants = true) {}
                                            .testTag("homeRemindersBadge"),
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ) {
                                        Text(
                                            text = AppFormatters.formatDigits(dueCount, language),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.ic_bell),
                                contentDescription = bellDescription,
                            )
                        }
                    }
                }
            }
            LedgerTopBar(
                title = stringResource(R.string.app_name),
                titleContent = {
                    if (isRtl) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            actionButtons()
                        }
                    } else {
                        FarmoonWordmark(
                            modifier = Modifier.testTag("homeBrandBadge"),
                        )
                    }
                },
            ) {
                if (isRtl) {
                    Box(modifier = Modifier.padding(end = 12.dp)) {
                        FarmoonWordmark(
                            modifier = Modifier.testTag("homeBrandBadge"),
                        )
                    }
                } else {
                    actionButtons()
                }
            }
        },
        bottomBar = {
            if (!showVehicleSwitcher) bottomBar()
        },
        floatingActionButton = {
            if (selectedVehicle != null) floatingActionButton(scrollState.isScrollInProgress)
        },
        floatingActionButtonPosition = FabPosition.End,
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        Box(modifier = Modifier.fillMaxSize()) {
        // Let content scroll behind the floating dock while keeping the final row clear of its controls.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = paddingValues.calculateEndPadding(layoutDirection),
                )
                .consumeWindowInsets(paddingValues)
                .imePadding()
                .testTag("homeScreen")
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    top = 16.dp,
                    end = 16.dp,
                    bottom = paddingValues.calculateBottomPadding() + extraBottomClearance + 16.dp +
                        if (selectedVehicle != null) LedgerFabContentClearance else 0.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {

            if (state.listFailed) {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth().testTag("homeVehicleListError"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.vehicle_list_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        OutlinedButton(
                            onClick = viewModel::retry,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("homeRetryVehicles"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.vehicle_retry))
                        }
                    }
                }
            }

            if (selectedVehicle != null) {
                val mileageText = when (val mileageState = state.mileageState) {
                    HomeSectionState.Loading -> stringResource(R.string.ledger_loading_recent)
                    is HomeSectionState.Unavailable -> stringResource(R.string.ledger_storage_failure)
                    is HomeSectionState.Loaded -> if (mileageState.data == null) {
                        stringResource(R.string.ledger_mileage_reference_empty)
                    } else {
                        stringResource(R.string.ledger_kilometers, "\u2066${mileageState.data.toLocaleGroupedDigits(language)}\u2069")
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (vehicles.size >= 2) {
                        HomeVehicleCarousel(
                            vehicles = vehicles,
                            selectedVehicleId = selectedVehicle.id,
                            onSelectVehicle = { vehicleId ->
                                haptics.tick()
                                viewModel.selectVehicle(vehicleId)
                            },
                            onAddVehicle = onAddVehicle,
                        )
                    }
                    HomeVehicleCard(
                        vehicle = selectedVehicle,
                        mileage = mileageText,
                        mileageLoading = state.mileageState is HomeSectionState.Loading,
                        mileageFailed = state.mileageState is HomeSectionState.Unavailable,
                        onRetryMileage = viewModel::retryMileage,
                        onSwitch = { showVehicleSwitcher = true },
                        onEdit = { onEditVehicle(selectedVehicle) },
                        onRecordMileage = viewModel::openOdometerSheet,
                    )
                }

                if (state.readingsState is HomeSectionState.Unavailable) {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth().testTag("homeReadingsError"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ledger_storage_failure),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            OutlinedButton(
                                onClick = viewModel::retryReadings,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("homeRetryReadings"),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(stringResource(R.string.vehicle_retry))
                            }
                        }
                    }
                }

                if (remindersFailed) {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth().testTag("homeRemindersError"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.reminders_load_failed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            if (onRetryReminders != null) {
                                OutlinedButton(
                                    onClick = onRetryReminders,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("homeRetryReminders"),
                                    shape = VehicleLogShapes.medium,
                                ) {
                                    Text(stringResource(R.string.vehicle_retry))
                                }
                            }
                        }
                    }
                }

                val dueReminder = dueReminders?.firstOrNull()
                val showDueBanner = dueReminder != null && onOpenReminders != null
                val showApproachingBanner = dueCount == 0 && dueReminder == null &&
                    state.approachingRemindersCount > 0 && onOpenReminders != null
                AnimatedVisibility(
                    visible = showDueBanner,
                    enter = fadeIn(tween(200, easing = FarmoonEaseOut)) + expandVertically(tween(220, easing = FarmoonEaseOut)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(180, easing = FarmoonEaseOut)),
                ) {
                    if (dueReminder != null && onOpenReminders != null) {
                        Surface(
                            onClick = { onOpenReminders(selectedVehicle) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("homeDue:${dueReminder.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = semanticColors.warningSurface,
                            border = BorderStroke(1.dp, semanticColors.warningEdge),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_bell),
                                    contentDescription = null,
                                    tint = semanticColors.onWarning,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(dueReminder.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        stringResource(R.string.reminder_status_due),
                                        color = semanticColors.onWarning,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.testTag("homeReminderStatusPill"),
                                    )
                                }
                                Icon(
                                    painterResource(R.drawable.ic_chevron_end),
                                    contentDescription = null,
                                    tint = semanticColors.onWarning,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showApproachingBanner,
                    enter = fadeIn(tween(200, easing = FarmoonEaseOut)) + expandVertically(tween(220, easing = FarmoonEaseOut)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(180, easing = FarmoonEaseOut)),
                ) {
                    if (onOpenReminders != null) {
                        Surface(
                            onClick = { onOpenReminders(selectedVehicle) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("homeApproachingReminders"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, semanticColors.warningEdge),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_bell),
                                    contentDescription = null,
                                    tint = semanticColors.onWarning,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(
                                            R.string.home_reminders_approaching_banner,
                                            AppFormatters.formatDigits(state.approachingRemindersCount, language),
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.home_reminders_approaching_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    painterResource(R.drawable.ic_chevron_end),
                                    contentDescription = null,
                                    tint = semanticColors.onWarning,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                val reportState = monthlyReportState
                val report = monthlyReport?.takeIf { it.first == selectedVehicle.id }?.second
                val displayedMonth = remember(month, selectedMonthOffset, calendarSystem) {
                    when {
                        month == null -> null
                        selectedMonthOffset == 0 -> month
                        else -> shiftCalendarMonth(month, selectedMonthOffset, calendarSystem) ?: month
                    }
                }
                val canGoPrevMonth = remember(month, selectedMonthOffset, calendarSystem) {
                    month != null && shiftCalendarMonth(month, selectedMonthOffset - 1, calendarSystem) != null
                }
                val canGoNextMonth = selectedMonthOffset < 0
                val currentMonthReport = displayedMonth?.let { current ->
                    report?.months?.firstOrNull { it.month == current }
                }
                val currentMonthTotals = currentMonthReport?.totals
                val currentMonthTotal = currentMonthTotals?.totalRials
                val currentMonthIncomeTotal = currentMonthReport?.incomeTotalRials ?: BigInteger.ZERO
                val reportFailed = state.monthlyReportStatus is HomeSectionState.Unavailable ||
                    reportState is HomeSectionState.Unavailable
                val costValue = when {
                    displayedMonth == null -> stringResource(R.string.dashboard_current_unsupported)
                    reportFailed -> stringResource(R.string.dashboard_failed)
                    report == null -> stringResource(R.string.dashboard_loading)
                    else -> stringResource(
                        R.string.dashboard_toman,
                        Money.formatTomanTotal(currentMonthTotal ?: BigInteger.ZERO, language),
                    )
                }
                val entrySummary = if (displayedMonth != null && !reportFailed && report != null) {
                    val entryCount = currentMonthTotals?.entryCount ?: 0
                    val unpricedCount = currentMonthTotals?.unpricedEntryCount ?: 0
                    val pricedCount = (entryCount - unpricedCount).coerceAtLeast(0)
                    when {
                        entryCount == 0 -> stringResource(R.string.home_monthly_empty_note)
                        pricedCount == 0 -> stringResource(
                            R.string.home_monthly_unpriced_only_note,
                            AppFormatters.formatDigits(unpricedCount, language),
                        )
                        unpricedCount > 0 -> stringResource(
                            R.string.home_monthly_mixed_note,
                            AppFormatters.formatDigits(pricedCount, language),
                            AppFormatters.formatDigits(unpricedCount, language),
                        )
                        else -> stringResource(
                            R.string.home_monthly_priced_only_note,
                            AppFormatters.formatDigits(pricedCount, language),
                        )
                    }
                } else null
                val historyState = state.historyState
                val historyEntries = (historyState as? HomeSectionState.Loaded)?.data.orEmpty()
                val fallbackStats = remember(
                    state.fuelSummary,
                    historyState,
                    historyEntries,
                    state.standaloneReadings,
                    selectedVehicle.id,
                    today,
                    calendarSystem,
                    language,
                ) {
                    if (state.fuelSummary == null && historyState is HomeSectionState.Loaded) {
                        VehicleStatisticsCalculator.calculate(
                            entries = historyEntries,
                            readings = state.standaloneReadings,
                            today = today,
                            targetVehicleId = selectedVehicle.id,
                            calendarSystem = calendarSystem,
                            appLanguage = language,
                        )
                    } else {
                        null
                    }
                }
                val fuelSummary = state.fuelSummary ?: fallbackStats?.homeFuelSummary
                val latestFuelPriceRelativeDate = state.latestFuelPriceRelativeDate
                    ?: fallbackStats?.homeFuelSummary?.latestUnitPriceOccurredOn?.let {
                        AppCalendar.formatRelativeDate(it, today, calendarSystem, language)
                    }
                val monthlyComparison = state.monthlyComparison ?: fallbackStats?.monthlyComparison
                val sparklineState = state.sparklineState ?: fallbackStats?.homeFuelSummary?.let { summary ->
                    HomeSparklineState(
                        points = summary.sparklinePoints,
                        average = summary.averageConsumptionL100Km,
                        deltaPercent = summary.latestTrendChangePercent ?: summary.deltaPercentFromAverage,
                        baseline = summary.averageConsumptionL100Km,
                    )
                }

                val effectiveComparison = remember(
                    selectedMonthOffset,
                    monthlyComparison,
                    displayedMonth,
                    report,
                    calendarSystem,
                ) {
                    if (selectedMonthOffset == 0) {
                        monthlyComparison
                    } else if (displayedMonth != null && report != null) {
                        buildComparisonForMonth(report, displayedMonth, calendarSystem)
                    } else {
                        null
                    }
                }

                HomeMonthlyCostCard(
                    value = costValue,
                    month = displayedMonth?.let {
                        AppCalendar.formatMonth(CalendarMonth(it.year, it.month), calendarSystem, language)
                    },
                    isCurrentMonth = selectedMonthOffset == 0,
                    entrySummary = entrySummary,
                    isLoading = displayedMonth != null && !reportFailed && report == null,
                    isError = reportFailed,
                    historyState = historyState,
                    comparison = effectiveComparison,
                    displayedMonth = displayedMonth,
                    currentMonthTotalRials = currentMonthTotal ?: BigInteger.ZERO,
                    currentMonthIncomeRials = currentMonthIncomeTotal,
                    canGoPrevMonth = canGoPrevMonth,
                    canGoNextMonth = canGoNextMonth,
                    onPrevMonth = {
                        haptics.tick()
                        selectedMonthOffset -= 1
                    },
                    onNextMonth = {
                        if (selectedMonthOffset < 0) {
                            haptics.tick()
                            selectedMonthOffset += 1
                        }
                    },
                    onRetry = viewModel::retryMonthlyReport,
                    onOpenReport = { onOpenDashboard(selectedVehicle, displayedMonth) },
                )

                if (displayedMonth != null && !reportFailed && report != null) {
                    HomeMonthlyTargetsCard(
                        currentMonthTotalRials = currentMonthTotal ?: BigInteger.ZERO,
                        currentMonthIncomeRials = currentMonthIncomeTotal,
                        budgetRials = selectedVehicleBudgetRials,
                        incomeGoalRials = selectedVehicleIncomeGoalRials,
                        onEditBudget = { showBudgetDialog = true },
                        onEditIncomeGoal = { showIncomeGoalDialog = true },
                    )
                }

                // Responsive 2-column Bento grid for Fuel KPIs & Trends Sparkline
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val useTwoColumnBento = maxWidth >= 360.dp && LocalDensity.current.fontScale < 1.35f
                    if (useTwoColumnBento) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HomeFuelSummaryCard(
                                historyState = historyState,
                                fuelSummary = fuelSummary,
                                latestPriceRelativeDate = latestFuelPriceRelativeDate,
                                compactBento = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            HomeTrendsSparklineCard(
                                historyState = historyState,
                                sparklineState = sparklineState,
                                onClick = { onOpenCharts?.invoke() ?: onOpenDashboard(selectedVehicle, displayedMonth) },
                                compactBento = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HomeFuelSummaryCard(
                                historyState = historyState,
                                fuelSummary = fuelSummary,
                                latestPriceRelativeDate = latestFuelPriceRelativeDate,
                                compactBento = false,
                            )
                            HomeTrendsSparklineCard(
                                historyState = historyState,
                                sparklineState = sparklineState,
                                onClick = { onOpenCharts?.invoke() ?: onOpenDashboard(selectedVehicle, displayedMonth) },
                                compactBento = false,
                            )
                        }
                    }
                }

                // Recent Entries Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.ledger_recent),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        TextButton(
                            onClick = { onOpenHistory(selectedVehicle) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("homeOpenHistory"),
                        ) {
                            Text(
                                text = stringResource(R.string.home_all_expenses),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    when (historyState) {
                        HomeSectionState.Loading -> {
                            val loadingDesc = stringResource(R.string.ledger_loading_recent)
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("homeHistoryLoading")
                                    .semantics {
                                        contentDescription = loadingDesc
                                        liveRegion = LiveRegionMode.Polite
                                    },
                                shape = SectionCardShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    repeat(3) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            SkeletonBlock(
                                                modifier = Modifier.size(32.dp),
                                                height = 32.dp,
                                                shape = CircleShape,
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.55f), height = 14.dp)
                                                SkeletonBlock(modifier = Modifier.fillMaxWidth(0.35f), height = 12.dp)
                                            }
                                            SkeletonBlock(modifier = Modifier.width(72.dp), height = 14.dp)
                                        }
                                    }
                                }
                            }
                        }
                        is HomeSectionState.Unavailable -> {
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth().testTag("homeHistoryError"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.ledger_storage_failure),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    OutlinedButton(
                                        onClick = viewModel::retryHistory,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("homeRetryHistory"),
                                        shape = VehicleLogShapes.medium,
                                    ) {
                                        Text(stringResource(R.string.vehicle_retry))
                                    }
                                }
                            }
                        }
                        is HomeSectionState.Loaded -> {
                            val recent = (state.recentHistory ?: historyState.data).take(5)
                            if (recent.isEmpty()) {
                                EmptyStateCard(
                                    iconRes = R.drawable.ic_receipt,
                                    message = stringResource(R.string.ledger_empty),
                                    actionLabel = onQuickAddEntry?.let { stringResource(R.string.empty_cta_log_first_entry) },
                                    actionTestTag = "homeEmptyAddEntry",
                                    onAction = onQuickAddEntry,
                                    modifier = Modifier.testTag("homeHistoryEmpty"),
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                        recent.forEachIndexed { index, entry ->
                                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            RecentEntryRow(
                                                entry = entry,
                                                onClick = {
                                                    if (onOpenEntry != null) onOpenEntry(selectedVehicle, entry.id)
                                                    else onOpenHistory(selectedVehicle)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (!state.listFailed) {
                if (state.vehicles == null) {
                    val vehicleLoadingDesc = stringResource(R.string.vehicle_loading)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = vehicleLoadingDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        SkeletonCard(lineCount = 2)
                        SkeletonCard(lineCount = 3)
                    }
                } else {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = SectionCardShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Text(
                            text = stringResource(R.string.vehicle_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            if (showStaleBackupBanner && onOpenSettings != null) {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("homeStaleBackupBanner"),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = semanticColors.warningSurface),
                    border = BorderStroke(1.dp, semanticColors.warningEdge),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.backup_stale_banner_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = semanticColors.onWarning,
                        )
                        Text(
                            text = stringResource(R.string.backup_stale_banner_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("homeStaleBackupAction"),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(stringResource(R.string.backup_stale_action))
                            }
                            TextButton(
                                onClick = onDismissStaleBackup,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("homeStaleBackupDismiss"),
                            ) {
                                Text(stringResource(R.string.backup_stale_dismiss))
                            }
                        }
                    }
                }
            }
        }
        FarmoonSnackbarHost(
            hostState = snackbarHostState,
            snackbarTestTag = activeSnackbarTag,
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
private fun HomeFuelSummaryCard(
    historyState: HomeSectionState<List<HistoryEntry>>,
    fuelSummary: HomeFuelSummary?,
    latestPriceRelativeDate: String?,
    compactBento: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    Surface(
        modifier = modifier.fillMaxWidth().testTag("homeConsumptionCard"),
        shape = SectionCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.ic_fuel),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.home_fuel_section_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.semantics { heading() },
                )
            }

            when (historyState) {
                HomeSectionState.Loading -> {
                    val loadingDesc = stringResource(R.string.ledger_loading_recent)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription = loadingDesc
                                liveRegion = LiveRegionMode.Polite
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.6f), height = 18.dp)
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.85f), height = 14.dp)
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.5f), height = 14.dp)
                    }
                }
                is HomeSectionState.Unavailable -> Text(
                    stringResource(R.string.ledger_storage_failure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                is HomeSectionState.Loaded -> {
                    val avgConsumption = fuelSummary?.averageConsumptionL100Km
                    val latestConsumption = fuelSummary?.latestConsumptionL100Km
                    val deltaFromAvg = fuelSummary?.deltaFromAverageL100Km
                    val unitPrice = fuelSummary?.latestUnitPriceRialsPerLiter?.takeIf { it > 0L }

                    val overallBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                        Column(
                            modifier = blockModifier,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_average_consumption),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val language = LocalAppLanguage.current
                            val isInsufficient = avgConsumption == null
                            Text(
                                text = when {
                                    isInsufficient -> stringResource(R.string.home_consumption_insufficient)
                                    avgConsumption < 0.05 -> stringResource(R.string.home_consumption_below_display_precision)
                                    else -> "${formatConsumptionL100Km(avgConsumption, language)} ${stringResource(R.string.trip_unit_liter)}"
                                },
                                style = if (isInsufficient) {
                                    MaterialTheme.typography.bodySmall
                                } else {
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                },
                                color = if (isInsufficient) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            if (avgConsumption != null) {
                                Text(
                                    text = stringResource(R.string.home_consumption_unit),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    val latestBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                        Column(
                            modifier = blockModifier.testTag("homeFuelLatestConsumption"),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_fuel_latest_consumption),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val language = LocalAppLanguage.current
                            Text(
                                text = when {
                                    latestConsumption == null -> stringResource(R.string.home_fuel_not_recorded)
                                    latestConsumption < 0.05 -> stringResource(R.string.home_consumption_below_display_precision)
                                    else -> stringResource(
                                        R.string.stats_consumption_l100_value,
                                        "\u2066${formatConsumptionL100Km(latestConsumption, language)}\u2069",
                                    )
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (latestConsumption != null && deltaFromAvg != null && deltaFromAvg.isFinite()) {
                                val isBetter = deltaFromAvg <= -0.05
                                val isWorse = deltaFromAvg >= 0.05
                                val pillBg = when {
                                    isBetter -> semanticColors.successSurface
                                    isWorse -> semanticColors.warningSurface
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                                val pillFg = when {
                                    isBetter -> semanticColors.onSuccess
                                    isWorse -> semanticColors.onWarning
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                val deltaText = if (!isBetter && !isWorse) {
                                    stringResource(R.string.home_fuel_delta_equal)
                                } else {
                                    stringResource(
                                        R.string.home_fuel_delta_from_avg,
                                        formatDeltaFromAverage(deltaFromAvg, LocalAppLanguage.current),
                                    )
                                }
                                Surface(
                                    shape = VehicleLogShapes.small,
                                    color = pillBg,
                                ) {
                                    Text(
                                        text = deltaText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pillFg,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (compactBento) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            overallBlock(Modifier.fillMaxWidth())
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            latestBlock(Modifier.fillMaxWidth())
                        }
                    } else {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stackVertically = maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.35f
                            if (stackVertically) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    overallBlock(Modifier.fillMaxWidth())
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    latestBlock(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    overallBlock(Modifier.weight(1f))
                                    latestBlock(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (compactBento) {
                        Column(
                            modifier = Modifier.fillMaxWidth().testTag("homeFuelLatestPrice"),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_fuel_latest_price),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (unitPrice != null) {
                                Text(
                                    text = stringResource(
                                        R.string.ledger_rate_per_liter,
                                        "\u2066${Money.formatTomanInput(unitPrice, LocalAppLanguage.current)}\u2069",
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (!latestPriceRelativeDate.isNullOrBlank()) {
                                    Text(
                                        text = latestPriceRelativeDate,
                                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.ContentOrRtl),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.home_fuel_not_recorded),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().testTag("homeFuelLatestPrice"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.home_fuel_latest_price),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            if (unitPrice != null) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.ledger_rate_per_liter,
                                            "\u2066${Money.formatTomanInput(unitPrice, LocalAppLanguage.current)}\u2069",
                                        ),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (!latestPriceRelativeDate.isNullOrBlank()) {
                                        Text(
                                            text = latestPriceRelativeDate,
                                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.ContentOrRtl),
                                            color = semanticColors.information,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.home_fuel_not_recorded),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeCostComparisonFooter(
    historyState: HomeSectionState<List<HistoryEntry>>,
    comparison: MonthlyCostComparison?,
    displayedMonth: JalaliMonth?,
    isCurrentMonth: Boolean,
    contentColor: Color,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FarmoonEaseOut),
        label = "homeComparisonChevronRotation",
    )
    val stateDesc = stringResource(if (expanded) R.string.state_expanded else R.string.state_collapsed)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("homeCostComparisonCard"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(color = contentColor.copy(alpha = 0.16f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(VehicleLogShapes.small)
                .semantics(mergeDescendants = true) {
                    stateDescription = stateDesc
                }
                .clickable(
                    role = Role.Button,
                    onClick = { expanded = !expanded },
                )
                .testTag("homeCostComparisonToggle"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_cost_comparison_title),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                modifier = Modifier.semantics { heading() },
            )
            Icon(
                painter = painterResource(R.drawable.ic_expand_more),
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronRotation),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(200, easing = FarmoonEaseOut)) + fadeIn(tween(180, easing = FarmoonEaseOut)),
            exit = shrinkVertically(tween(180, easing = FarmoonEaseOut)) + fadeOut(tween(140)),
        ) {
            when (historyState) {
                HomeSectionState.Loading -> {
                    val loadingDesc = stringResource(R.string.ledger_loading_recent)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription = loadingDesc
                                liveRegion = LiveRegionMode.Polite
                            },
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.75f), height = 12.dp)
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.6f), height = 12.dp)
                    }
                }
                is HomeSectionState.Unavailable -> Text(
                    stringResource(R.string.ledger_storage_failure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                is HomeSectionState.Loaded -> {
                    val currentMonth = comparison?.currentMonth
                    val previousMonth = comparison?.previousMonth
                    if (displayedMonth == null || currentMonth == null || previousMonth == null) {
                        Text(
                            stringResource(R.string.dashboard_current_unsupported),
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.8f),
                        )
                    } else {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val multiMillionThresholdRials = BigInteger.valueOf(100_000_000L) // 10,000,000 Toman
                            val hasLargeAmount = currentMonth.totalRials >= multiMillionThresholdRials ||
                                previousMonth.totalRials >= multiMillionThresholdRials
                            val stackVertically = maxWidth < 340.dp || LocalDensity.current.fontScale >= 1.35f || hasLargeAmount
                            val currentColLabel = if (isCurrentMonth) stringResource(R.string.home_cost_this_month) else ""
                            if (stackVertically) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MonthCostComparisonColumn(
                                        label = currentColLabel,
                                        breakdown = currentMonth,
                                        contentColor = contentColor,
                                        modifier = Modifier.fillMaxWidth().testTag("homeComparisonCurrentCol"),
                                    )
                                    HorizontalDivider(color = contentColor.copy(alpha = 0.16f))
                                    MonthCostComparisonColumn(
                                        label = stringResource(R.string.home_cost_previous_month),
                                        breakdown = previousMonth,
                                        contentColor = contentColor,
                                        modifier = Modifier.fillMaxWidth().testTag("homeComparisonPreviousCol"),
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MonthCostComparisonColumn(
                                        label = currentColLabel,
                                        breakdown = currentMonth,
                                        contentColor = contentColor,
                                        modifier = Modifier.weight(1f).testTag("homeComparisonCurrentCol"),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .fillMaxHeight()
                                            .background(contentColor.copy(alpha = 0.16f)),
                                    )
                                    MonthCostComparisonColumn(
                                        label = stringResource(R.string.home_cost_previous_month),
                                        breakdown = previousMonth,
                                        contentColor = contentColor,
                                        modifier = Modifier.weight(1f).testTag("homeComparisonPreviousCol"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthCostComparisonColumn(
    label: String,
    breakdown: MonthCostBreakdown,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val monthLabel = AppCalendar.formatMonth(
        org.unishiasy.vehiclelog.domain.CalendarMonth(breakdown.month.year, breakdown.month.month),
        calendarSystem,
        language,
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = if (label.isBlank()) monthLabel else "$label ($monthLabel)",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
        )
        ComparisonAmountRow(
            label = stringResource(R.string.home_cost_fuel_label),
            amountRials = breakdown.fuelRials,
            contentColor = contentColor,
        )
        ComparisonAmountRow(
            label = stringResource(R.string.home_cost_other_label),
            amountRials = breakdown.otherRials,
            contentColor = contentColor,
        )
        HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
        ComparisonAmountRow(
            label = stringResource(R.string.home_cost_total_label),
            amountRials = breakdown.totalRials,
            contentColor = contentColor,
            emphasize = true,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComparisonAmountRow(
    label: String,
    amountRials: BigInteger,
    contentColor: Color,
    emphasize: Boolean = false,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = if (emphasize) {
                MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = if (emphasize) contentColor else contentColor.copy(alpha = 0.82f),
            modifier = Modifier.padding(end = 6.dp),
        )
        Text(
            text = stringResource(R.string.dashboard_toman, "\u2066${Money.formatTomanTotal(amountRials, LocalAppLanguage.current)}\u2069"),
            style = if (emphasize) {
                MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = contentColor,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeTrendsSparklineCard(
    historyState: HomeSectionState<List<HistoryEntry>>,
    sparklineState: HomeSparklineState?,
    onClick: () -> Unit,
    compactBento: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("homeTrendsSparklineCard"),
        shape = SectionCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chart),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_trends_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.semantics { heading() },
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_trends_open_charts),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_end),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            when (historyState) {
                HomeSectionState.Loading -> {
                    val loadingDesc = stringResource(R.string.ledger_loading_recent)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription = loadingDesc
                                liveRegion = LiveRegionMode.Polite
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.7f), height = 14.dp)
                        SkeletonBlock(modifier = Modifier.fillMaxWidth(), height = 52.dp, shape = VehicleLogShapes.medium)
                    }
                }
                is HomeSectionState.Unavailable -> Text(
                    stringResource(R.string.ledger_storage_failure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                is HomeSectionState.Loaded -> {
                    val points = sparklineState?.points.orEmpty()
                    if (points.isEmpty()) {
                        Text(
                            text = stringResource(R.string.home_trends_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val baseline = sparklineState?.baseline
                        val deltaPct = sparklineState?.deltaPercent?.takeIf { it.isFinite() }
                        val summaryBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                            Column(
                                modifier = blockModifier,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (deltaPct != null) {
                                    val isBetter = deltaPct <= -0.05
                                    val isWorse = deltaPct >= 0.05
                                    val fg = when {
                                        isBetter -> semanticColors.onSuccess
                                        isWorse -> semanticColors.onWarning
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val language = LocalAppLanguage.current
                                    Text(
                                        text = stringResource(
                                            R.string.home_trends_change_vs_prev,
                                            formatSignedPercent(deltaPct, language),
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = fg,
                                    )
                                }
                                if (baseline != null && baseline.isFinite()) {
                                    Text(
                                        text = stringResource(
                                            R.string.home_trends_baseline_avg,
                                            "\u2066${formatConsumptionL100Km(baseline, LocalAppLanguage.current)}\u2069",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (compactBento) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                summaryBlock(Modifier.fillMaxWidth())
                                TrendsSparkline(
                                    points = points,
                                    average = baseline,
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                )
                            }
                        } else {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val stackVertically = maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.35f
                                if (stackVertically) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        summaryBlock(Modifier.fillMaxWidth())
                                        TrendsSparkline(
                                            points = points,
                                            average = baseline,
                                            modifier = Modifier.fillMaxWidth().height(52.dp),
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        summaryBlock(Modifier.weight(1f))
                                        TrendsSparkline(
                                            points = points,
                                            average = baseline,
                                            modifier = Modifier.weight(1f).height(56.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatConsumptionL100Km(value: Double, language: AppLanguage): String {
    if (!value.isFinite()) return "—"
    return AppFormatters.formatDecimal(value, 1, language)
}

private fun formatDeltaFromAverage(deltaL100Km: Double, language: AppLanguage): String {
    if (!deltaL100Km.isFinite()) return "—"
    val minus = if (language == AppLanguage.PERSIAN) "−" else "-"
    val sign = if (deltaL100Km < 0.0) minus else "+"
    return "\u2066$sign${formatConsumptionL100Km(abs(deltaL100Km), language)}\u2069"
}

private fun formatSignedPercent(percent: Double, language: AppLanguage): String {
    val pctSymbol = if (language == AppLanguage.PERSIAN) "٪" else "%"
    if (!percent.isFinite()) return "\u2066${AppFormatters.formatDigits(0, language)}$pctSymbol\u2069"
    val absPct = abs(percent)
    val roundedInt = absPct.roundToLong()
    val body = if (absPct >= 10.0 && abs(absPct - roundedInt) < 0.05) {
        AppFormatters.formatDigits(roundedInt, language)
    } else {
        val oneDec = String.format(Locale.US, "%.1f", absPct)
        val trimmed = if (oneDec.endsWith(".0")) oneDec.dropLast(2) else oneDec
        when (language) {
            AppLanguage.PERSIAN -> trimmed.replace('.', '٫').let { AppFormatters.formatDigits(it, language) }
            AppLanguage.ENGLISH -> trimmed
        }
    }
    val minus = if (language == AppLanguage.PERSIAN) "−" else "-"
    val sign = when {
        percent <= -0.05 -> minus
        percent >= 0.05 -> "+"
        else -> ""
    }
    return "\u2066$sign$body$pctSymbol\u2069"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentEntryRow(entry: HistoryEntry, onClick: () -> Unit) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    val isIncome = entry.category == "income"
    val categoryLabelRes = when (entry.category) {
        "fuel" -> R.string.ledger_fuel
        "oil_change" -> R.string.ledger_oil_change
        "repair" -> R.string.ledger_repair
        "insurance" -> R.string.ledger_insurance
        "wash" -> R.string.ledger_wash
        "parts" -> R.string.ledger_parts
        "income" -> R.string.ledger_income
        else -> R.string.ledger_other
    }
    val (badgeBg, badgeTint) = categoryBadgeColors(entry.category)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("homeRecent:${entry.id}"),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularIconBadge(
                painter = painterResource(categoryIconRes(entry.category)),
                backgroundColor = badgeBg,
                iconColor = badgeTint,
                modifier = Modifier.size(32.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        formatEntryDisplayTitle(entry.category, entry.notes, stringResource(categoryLabelRes)),
                        modifier = Modifier.padding(end = 12.dp),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val amountText = entry.amountRials?.let {
                        val base = stringResource(R.string.dashboard_toman, Money.formatTomanInput(it, language))
                        if (isIncome) "+$base" else base
                    } ?: stringResource(R.string.ledger_unpriced)
                    Text(
                        amountText,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isIncome) semanticColors.onSuccess else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    formatEntryDate(
                        entry.occurredOn,
                        entry.occurredAtMinute,
                        LocalCalendarSystem.current,
                        LocalAppLanguage.current,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HomeVehicleCard(
    vehicle: VehicleEntity,
    mileage: String,
    mileageLoading: Boolean,
    mileageFailed: Boolean,
    onRetryMileage: () -> Unit,
    onSwitch: () -> Unit,
    onEdit: () -> Unit,
    onRecordMileage: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("homeSelectedVehicleCard"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.vehicle_select_title), onClick = onSwitch)
                    .testTag("homeOpenVehicleSwitcher")
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val photo = rememberVehiclePhoto(vehicle.photoUri, maxDimension = 128)
                if (photo == null) {
                    CircularIconBadge(
                        painter = painterResource(R.drawable.ic_car),
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        iconColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp).testTag("homeVehicleFallback"),
                    )
                } else {
                    Image(
                        bitmap = photo,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(36.dp).clip(CircleShape).testTag("homeVehiclePhoto"),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                ) {
                    val isRtl = LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
                    Text(
                        text = vehicle.displayLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            textDirection = TextDirection.Content,
                        ),
                        textAlign = if (isRtl) TextAlign.Right else TextAlign.Left,
                        modifier = Modifier.fillMaxWidth().testTag("homeSelectedVehicleName"),
                    )
                    if (mileageLoading) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .testTag("homeMileageValue")
                                .semantics {
                                    contentDescription = mileage
                                    liveRegion = LiveRegionMode.Polite
                                },
                        ) {
                            SkeletonBlock(modifier = Modifier.width(120.dp), height = 14.dp)
                        }
                    } else {
                        Text(
                            mileage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (mileageFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("homeMileageValue"),
                        )
                    }
                }
                Icon(
                    painterResource(R.drawable.ic_expand_more),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).testTag("homeVehicleSwitchIndicator"),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onRecordMileage, Modifier.heightIn(min = 48.dp).testTag("homeUpdateMileage")) {
                        Text(stringResource(R.string.home_log_mileage))
                    }
                    if (mileageFailed) {
                        TextButton(onRetryMileage, Modifier.heightIn(min = 48.dp).testTag("homeRetryMileage")) {
                            Text(stringResource(R.string.vehicle_retry))
                        }
                    }
                }
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("homeEditVehicle:${vehicle.id}"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = stringResource(R.string.vehicle_edit),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.home_edit_vehicle_short))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMonthlyCostCard(
    value: String,
    month: String?,
    isCurrentMonth: Boolean = true,
    entrySummary: String?,
    isLoading: Boolean,
    isError: Boolean,
    historyState: HomeSectionState<List<HistoryEntry>>,
    comparison: MonthlyCostComparison?,
    displayedMonth: JalaliMonth?,
    currentMonthTotalRials: BigInteger = BigInteger.ZERO,
    currentMonthIncomeRials: BigInteger = BigInteger.ZERO,
    canGoPrevMonth: Boolean = false,
    canGoNextMonth: Boolean = false,
    onPrevMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onRetry: () -> Unit,
    onOpenReport: () -> Unit,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    val hasCurrentMonthSpend = currentMonthTotalRials > BigInteger.ZERO ||
        (comparison?.currentMonth?.totalRials?.let { it > BigInteger.ZERO } == true)
    val heroDeltaPct = comparison?.deltaPercent?.takeIf { it.isFinite() && hasCurrentMonthSpend }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("homeMonthlyCostCard"),
        shape = HeroCardShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 8.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isCurrentMonth || month == null) {
                        stringResource(R.string.home_monthly_expense)
                    } else {
                        stringResource(R.string.home_monthly_expense_selected, month)
                    },
                    modifier = Modifier.padding(end = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (month != null) {
                        IconButton(
                            onClick = onPrevMonth,
                            enabled = canGoPrevMonth,
                            modifier = Modifier.size(48.dp).testTag("homeMonthPrev"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_end),
                                contentDescription = stringResource(R.string.home_month_prev),
                                tint = contentColor.copy(alpha = if (canGoPrevMonth) 0.9f else 0.3f),
                                modifier = Modifier.size(18.dp).rotate(180f),
                            )
                        }
                        Text(
                            text = month,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.testTag("homeDisplayedMonthLabel"),
                        )
                        IconButton(
                            onClick = onNextMonth,
                            enabled = canGoNextMonth,
                            modifier = Modifier.size(48.dp).testTag("homeMonthNext"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_end),
                                contentDescription = stringResource(R.string.home_month_next),
                                tint = contentColor.copy(alpha = if (canGoNextMonth) 0.9f else 0.3f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 4.dp)
                            .testTag("homeMonthTotal")
                            .semantics {
                                contentDescription = value
                                liveRegion = LiveRegionMode.Polite
                            },
                    ) {
                        SkeletonBlock(modifier = Modifier.width(180.dp), height = 28.dp)
                    }
                } else {
                    Text(
                        value,
                        modifier = Modifier.testTag("homeMonthTotal"),
                        style = if (isError) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.displayMedium,
                    )
                }
                if (!isError && historyState is HomeSectionState.Loaded && heroDeltaPct != null) {
                    val isLower = heroDeltaPct <= -0.05
                    val isHigher = heroDeltaPct >= 0.05
                    val pillBg = when {
                        isLower -> semanticColors.successSurface
                        isHigher -> semanticColors.warningSurface
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val pillFg = when {
                        isLower -> semanticColors.onSuccess
                        isHigher -> semanticColors.onWarning
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = VehicleLogShapes.small,
                        color = pillBg,
                        modifier = Modifier.testTag("homeMonthlyDeltaBadge"),
                    ) {
                        Text(
                            text = formatSignedPercent(heroDeltaPct, LocalAppLanguage.current),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = pillFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (entrySummary != null) {
                Text(
                    entrySummary,
                    modifier = Modifier.padding(top = 2.dp).testTag("homeMonthEntrySummary"),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (!isLoading && !isError && currentMonthIncomeRials > BigInteger.ZERO) {
                val lang = LocalAppLanguage.current
                val netRials = currentMonthIncomeRials.subtract(currentMonthTotalRials)
                val incomeText = stringResource(R.string.dashboard_toman, Money.formatTomanTotal(currentMonthIncomeRials, lang))
                val netAbs = stringResource(R.string.dashboard_toman, Money.formatTomanTotal(netRials.abs(), lang))
                val netSigned = if (netRials >= BigInteger.ZERO) "+$netAbs" else "−$netAbs"
                val dir = if (lang == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr
                Surface(
                    shape = VehicleLogShapes.medium,
                    color = contentColor.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("homeMonthlyIncomeNet"),
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_monthly_income_label, incomeText),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDirection = dir,
                            ),
                            color = semanticColors.onSuccess,
                        )
                        Text(
                            text = stringResource(R.string.home_monthly_net_profit_label, netSigned),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textDirection = dir,
                            ),
                            color = if (netRials >= BigInteger.ZERO) semanticColors.onSuccess else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            HomeCostComparisonFooter(
                historyState = historyState,
                comparison = comparison,
                displayedMonth = displayedMonth,
                isCurrentMonth = isCurrentMonth,
                contentColor = contentColor,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = onOpenReport,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("homeOpenDashboard"),
                ) {
                    Text(stringResource(R.string.home_notebook_report), color = contentColor)
                    Icon(
                        painterResource(R.drawable.ic_chevron_end),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = contentColor,
                    )
                }
                if (isError) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("homeRetryReport"),
                    ) {
                        Text(stringResource(R.string.vehicle_retry), color = contentColor)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMonthlyTargetsCard(
    currentMonthTotalRials: BigInteger,
    currentMonthIncomeRials: BigInteger,
    budgetRials: Long?,
    incomeGoalRials: Long?,
    onEditBudget: () -> Unit,
    onEditIncomeGoal: () -> Unit,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val lang = LocalAppLanguage.current
    val dir = if (lang == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr
    val contentColor = MaterialTheme.colorScheme.onSurface
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag("homeMonthlyTargetsCard"),
        shape = VehicleLogShapes.large,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.home_targets_card_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            if (budgetRials != null && budgetRials > 0L) {
                HomeMonthlyBudgetProgress(
                    spentRials = currentMonthTotalRials,
                    budgetRials = budgetRials,
                    contentColor = contentColor,
                    onClick = onEditBudget,
                )
            } else {
                Surface(
                    onClick = onEditBudget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("homeBudgetEditAction"),
                    shape = VehicleLogShapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, semanticColors.rule),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_plus),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_budget_invite_title),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = contentColor,
                            )
                            Text(
                                text = stringResource(R.string.home_budget_invite_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (currentMonthIncomeRials > BigInteger.ZERO || (incomeGoalRials != null && incomeGoalRials > 0L)) {
                HorizontalDivider(color = semanticColors.rule)
                if (incomeGoalRials != null && incomeGoalRials > 0L) {
                    val goalBig = BigInteger.valueOf(incomeGoalRials)
                    val pct = ((currentMonthIncomeRials.toDouble() / goalBig.toDouble()) * 100.0).toInt().coerceAtLeast(0)
                    val progress = (currentMonthIncomeRials.toFloat() / goalBig.toFloat()).coerceIn(0f, 1f)
                    val remaining = goalBig.subtract(currentMonthIncomeRials)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(VehicleLogShapes.small)
                            .clickable(onClick = onEditIncomeGoal)
                            .padding(vertical = 2.dp)
                            .testTag("homeIncomeGoalProgress"),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_income_goal_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_income_goal_progress,
                                    AppFormatters.formatDigits(pct, lang),
                                    Money.formatTomanInput(incomeGoalRials, lang),
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    textDirection = dir,
                                ),
                                color = semanticColors.onSuccess,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = semanticColors.onSuccess,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                        Text(
                            text = if (remaining <= BigInteger.ZERO) {
                                stringResource(R.string.home_income_goal_reached)
                            } else {
                                stringResource(
                                    R.string.home_income_goal_remaining,
                                    Money.formatTomanTotal(remaining, lang),
                                )
                            },
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = dir),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(VehicleLogShapes.small)
                            .clickable(onClick = onEditIncomeGoal)
                            .testTag("homeIncomeGoalSetAction"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_plus),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_income_goal_set),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMonthlyBudgetProgress(
    spentRials: BigInteger,
    budgetRials: Long,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val semanticColors = LocalVehicleLogSemanticColors.current
    val capRials = BigInteger.valueOf(budgetRials)
    val exceeded = spentRials > capRials
    val ratio = if (exceeded) {
        1f
    } else {
        (spentRials.toDouble() / capRials.toDouble()).coerceIn(0.0, 1.0).toFloat()
    }
    val percentUsed = spentRials
        .multiply(BigInteger.valueOf(100L))
        .divide(capRials)
        .coerceAtMost(BigInteger.valueOf(999L))
        .toInt()
    val pctSymbol = if (language == AppLanguage.PERSIAN) "٪" else "%"
    val percentText = "${AppFormatters.formatDigits(percentUsed, language)}$pctSymbol"
    val capText = stringResource(R.string.dashboard_toman, Money.formatTomanTotal(capRials, language))
    val statusText = if (exceeded) {
        val overText = stringResource(
            R.string.dashboard_toman,
            Money.formatTomanTotal(spentRials.subtract(capRials), language),
        )
        stringResource(R.string.home_budget_exceeded, overText, capText)
    } else {
        val remainingText = stringResource(
            R.string.dashboard_toman,
            Money.formatTomanTotal(capRials.subtract(spentRials), language),
        )
        stringResource(R.string.home_budget_remaining, remainingText, capText)
    }
    val budgetTextDirection = if (language == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr
    val barColor = when {
        exceeded -> MaterialTheme.colorScheme.error
        percentUsed >= 85 -> semanticColors.onWarning
        else -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(VehicleLogShapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
            .testTag("homeMonthlyBudgetProgress"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    textDirection = budgetTextDirection,
                ),
                color = if (exceeded) MaterialTheme.colorScheme.error else contentColor,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_budget_used_percent, percentText),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        textDirection = budgetTextDirection,
                    ),
                    color = if (exceeded) MaterialTheme.colorScheme.error else contentColor.copy(alpha = 0.85f),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.home_budget_dialog_title),
                    tint = contentColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = contentColor.copy(alpha = 0.16f),
            drawStopIndicator = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MonthlyBudgetDialog(
    currentBudgetRials: Long?,
    onSave: (Long) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val haptics = rememberFarmoonHaptics()
    val visualTransformation = remember(language) { TomanVisualTransformation(language) }
    var text by rememberSaveable(currentBudgetRials) {
        mutableStateOf(
            currentBudgetRials?.takeIf { it > 0L }?.let { (it / 10L).toString() }.orEmpty(),
        )
    }
    var invalidError by remember { mutableStateOf(false) }
    val presetMillions = remember { listOf(3L, 5L, 10L, 20L) }
    val parsedCurrentToman = (Money.parseToman(text) as? TomanParseResult.Amount)?.rials?.div(10L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("homeBudgetDialog"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_budget_dialog_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("homeBudgetCancel"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.date_picker_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.home_budget_dialog_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = stringResource(R.string.home_budget_presets_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presetMillions.forEach { million ->
                    val presetToman = million * 1_000_000L
                    val isSelected = parsedCurrentToman == presetToman
                    Surface(
                        onClick = {
                            haptics.tick()
                            text = presetToman.toString()
                            invalidError = false
                        },
                        shape = VehicleLogShapes.medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("homeBudgetPreset:$million"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.home_budget_preset_million,
                                    AppFormatters.formatDigits(million.toInt(), language),
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    invalidError = false
                },
                label = { Text(stringResource(R.string.home_budget_input_label)) },
                placeholder = { Text(stringResource(R.string.home_budget_input_placeholder)) },
                singleLine = true,
                isError = invalidError,
                supportingText = if (invalidError) {
                    { Text(stringResource(R.string.home_budget_input_invalid)) }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = visualTransformation,
                shape = VehicleLogShapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("homeBudgetInput"),
            )

            Button(
                onClick = {
                    when (val parsed = Money.parseToman(text)) {
                        is TomanParseResult.Amount -> {
                            haptics.confirm()
                            onSave(parsed.rials)
                        }
                        else -> invalidError = true
                    }
                },
                shape = VehicleLogShapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("homeBudgetSave"),
            ) {
                Text(stringResource(R.string.home_budget_save_action))
            }

            if (currentBudgetRials != null && currentBudgetRials > 0L) {
                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        onClear()
                    },
                    shape = VehicleLogShapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("homeBudgetClear"),
                ) {
                    Text(stringResource(R.string.home_budget_clear))
                }
            }
        }
    }
}

@Composable
private fun HomeVehicleCarousel(
    vehicles: List<VehicleEntity>,
    selectedVehicleId: String,
    onSelectVehicle: (String) -> Unit,
    onAddVehicle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("homeVehicleCarousel"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        vehicles.forEach { car ->
            val isSelected = car.id == selectedVehicleId
            Surface(
                onClick = { onSelectVehicle(car.id) },
                shape = CircleShape,
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics {
                        selected = isSelected
                        role = Role.Tab
                    }
                    .testTag("homeVehiclePill:${car.id}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_car),
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = car.displayLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Surface(
            onClick = onAddVehicle,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("homeVehicleCarouselAdd"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "+ ${stringResource(R.string.home_vehicle_add_short)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun shiftCalendarMonth(
    base: JalaliMonth,
    offsetMonths: Int,
    calendar: CalendarSystem,
): JalaliMonth? {
    val totalMonths = base.year * 12 + (base.month - 1) + offsetMonths
    val targetYear = Math.floorDiv(totalMonths, 12)
    val targetMonth = Math.floorMod(totalMonths, 12) + 1
    val minYear = AppCalendar.firstSupportedYear(calendar)
    val maxYear = AppCalendar.lastSupportedYear(calendar)
    return if (targetYear in minYear..maxYear) JalaliMonth(targetYear, targetMonth) else null
}

private fun buildComparisonForMonth(
    report: VehicleMonthlyReport,
    targetMonth: JalaliMonth,
    calendar: CalendarSystem,
): MonthlyCostComparison {
    val prevMonth = shiftCalendarMonth(targetMonth, -1, calendar)
    fun breakdownFor(month: JalaliMonth): MonthCostBreakdown {
        val m = report.months.firstOrNull { it.month == month }
        val total = m?.totals?.totalRials ?: BigInteger.ZERO
        val fuel = m?.categories?.get("fuel")?.totalRials ?: BigInteger.ZERO
        val other = total.subtract(fuel).max(BigInteger.ZERO)
        return MonthCostBreakdown(
            month = month,
            fuelRials = fuel,
            otherRials = other,
            totalRials = total,
            entryCount = m?.totals?.entryCount ?: 0,
            unpricedEntryCount = m?.totals?.unpricedEntryCount ?: 0,
        )
    }
    val current = breakdownFor(targetMonth)
    val previous = prevMonth?.let(::breakdownFor)
    val deltaRials = previous?.let { current.totalRials.subtract(it.totalRials) }
    val deltaPercent = if (previous != null && previous.totalRials > BigInteger.ZERO) {
        (current.totalRials.subtract(previous.totalRials).toDouble() / previous.totalRials.toDouble()) * 100.0
    } else {
        null
    }
    return MonthlyCostComparison(
        currentMonth = current,
        previousMonth = previous,
        deltaRials = deltaRials,
        deltaPercent = deltaPercent,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MonthlyIncomeGoalDialog(
    currentGoalRials: Long?,
    onSave: (Long) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val haptics = rememberFarmoonHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var input by rememberSaveable {
        mutableStateOf(
            currentGoalRials?.takeIf { it > 0L }?.let { (it / 10L).toString() }.orEmpty(),
        )
    }
    var hasError by rememberSaveable { mutableStateOf(false) }
    val amountVisualTransformation = remember(language) {
        TomanVisualTransformation(language)
    }
    val presetsToman = listOf(20_000_000L, 40_000_000L, 60_000_000L, 80_000_000L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .testTag("homeIncomeGoalSheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.home_income_goal_sheet_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.home_income_goal_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (preset in presetsToman) {
                    val selected = input == preset.toString()
                    Surface(
                        onClick = {
                            haptics.tick()
                            input = preset.toString()
                            hasError = false
                        },
                        shape = VehicleLogShapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("incomeGoalPreset:$preset"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.dashboard_toman,
                                    Money.formatTomanInput(preset * 10L, language),
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    textDirection = if (language == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = input,
                onValueChange = { raw ->
                    input = raw.normalizeInputDigits().filter { it in '0'..'9' }.take(12)
                    hasError = false
                },
                label = { Text(stringResource(R.string.home_income_goal_amount_label)) },
                singleLine = true,
                isError = hasError,
                visualTransformation = amountVisualTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = VehicleLogShapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("homeIncomeGoalInput"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (currentGoalRials != null && currentGoalRials > 0L) {
                    OutlinedButton(
                        onClick = onClear,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("homeIncomeGoalClear"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.home_income_goal_clear))
                    }
                }
                Button(
                    onClick = {
                        when (val parsed = Money.parseToman(input)) {
                            is TomanParseResult.Amount -> onSave(parsed.rials)
                            else -> hasError = true
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("homeIncomeGoalSave"),
                    shape = VehicleLogShapes.medium,
                ) {
                    Text(stringResource(R.string.ledger_save))
                }
            }
        }
    }
}
