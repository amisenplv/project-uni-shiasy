package org.unishiasy.vehiclelog.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.math.BigInteger
import java.util.Locale
import kotlinx.coroutines.delay
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.FuelConsumptionCalculator
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.JalaliMonth
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.toPersianGroupedDigits
import org.unishiasy.vehiclelog.domain.withPersianDigits
import org.unishiasy.vehiclelog.ui.components.CircularIconBadge
import org.unishiasy.vehiclelog.ui.components.LedgerFabContentClearance
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.LedgerSettingsAction
import org.unishiasy.vehiclelog.ui.components.NoticeBanner
import org.unishiasy.vehiclelog.ui.components.NoticeTone
import org.unishiasy.vehiclelog.ui.components.VehicleSwitcherSheet
import org.unishiasy.vehiclelog.ui.ledger.formatEntryDate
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
    showStaleBackupBanner: Boolean = false,
    onDismissStaleBackup: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable (Boolean) -> Unit = {},
) {
    val month by viewModel.currentMonth.collectAsStateWithLifecycle(JalaliDates.monthOf(viewModel.todayDate()))
    val monthlyReport by viewModel.monthlyReport.collectAsStateWithLifecycle()
    val vehicles = state.vehicles.orEmpty()
    val selectedVehicle = state.selectedVehicle
    val semanticColors = LocalVehicleLogSemanticColors.current
    var showVehicleSwitcher by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(showVehicleSavedBanner) {
        if (showVehicleSavedBanner) {
            delay(3_500)
            onDismissVehicleSaved()
        }
    }

    LaunchedEffect(state.odometerFeedbackRes) {
        if (state.odometerFeedbackRes != null) {
            delay(3_500)
            viewModel.dismissOdometerFeedback()
        }
    }

    state.odometerDraft?.let { draft ->
        OdometerSheet(
            draft = draft,
            standaloneReadings = state.standaloneReadings,
            currentMileage = state.selectedVehicleMileage,
            todayDate = viewModel.todayDate(),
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

    val scrollState = rememberScrollState()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.app_name),
            ) {
                if (onOpenSettings != null) LedgerSettingsAction(onOpenSettings)
                if (selectedVehicle != null && onOpenReminders != null) {
                    IconButton(
                        onClick = { onOpenReminders(selectedVehicle) },
                        modifier = Modifier.testTag("homeRemindersAction"),
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_bell),
                            contentDescription = stringResource(R.string.home_view_reminders),
                        )
                    }
                }
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            if (selectedVehicle != null) floatingActionButton(scrollState.isScrollInProgress)
        },
        floatingActionButtonPosition = FabPosition.End,
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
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
                    bottom = paddingValues.calculateBottomPadding() + 16.dp +
                        if (selectedVehicle != null) LedgerFabContentClearance else 0.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {

            if (selectedVehicle != null) {
                val mileage = state.selectedVehicleMileage
                HomeVehicleCard(
                    vehicle = selectedVehicle,
                    mileage = if (mileage == null) {
                        stringResource(R.string.ledger_mileage_reference_empty)
                    } else {
                        stringResource(R.string.ledger_kilometers, "\u2066${mileage.toPersianGroupedDigits()}\u2069")
                    },
                    onSwitch = { showVehicleSwitcher = true },
                    onEdit = { onEditVehicle(selectedVehicle) },
                    onRecordMileage = viewModel::openOdometerSheet,
                )

                val dueReminder = dueReminders?.firstOrNull()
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

                val report = monthlyReport?.takeIf { it.first == selectedVehicle.id }?.second
                val displayedMonth = month
                val currentMonthTotal = displayedMonth?.let { current ->
                    report?.months?.firstOrNull { it.month == current }?.totals?.totalRials
                }
                val costValue = when {
                    displayedMonth == null -> stringResource(R.string.dashboard_current_unsupported)
                    report == null -> stringResource(R.string.dashboard_loading)
                    else -> stringResource(
                        R.string.dashboard_toman,
                        Money.formatTomanTotal(currentMonthTotal ?: BigInteger.ZERO),
                    )
                }
                HomeMonthlyCostCard(
                    value = costValue,
                    month = displayedMonth?.let { JalaliDates.formatMonth(it) },
                    onOpenReport = { onOpenDashboard(selectedVehicle, displayedMonth) },
                )

                val historyEntries = state.allHistory.orEmpty()
                val avgConsumption = remember(historyEntries, selectedVehicle.id) {
                    FuelConsumptionCalculator.calculateAverageL100Km(
                        entries = historyEntries,
                        targetVehicleId = selectedVehicle.id,
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("homeConsumptionCard"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.padding(end = 8.dp),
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
                                stringResource(R.string.home_average_consumption),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Column {
                            Text(
                                when {
                                    avgConsumption == null -> stringResource(R.string.home_consumption_insufficient)
                                    avgConsumption < 0.05 -> stringResource(R.string.home_consumption_below_display_precision)
                                    else -> "${String.format(Locale.US, "%.1f", avgConsumption).replace('.', '٫').withPersianDigits()} ${stringResource(R.string.trip_unit_liter)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (avgConsumption != null) {
                                Text(
                                    stringResource(R.string.home_consumption_unit),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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

                    val recent = state.recentHistory
                    if (recent == null || recent.isEmpty()) {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Text(
                                stringResource(R.string.ledger_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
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

            if (showVehicleSavedBanner) {
                NoticeBanner(
                    title = stringResource(R.string.vehicle_saved),
                    tone = NoticeTone.Success,
                    modifier = Modifier.testTag("homeVehicleSavedBanner"),
                )
            }

            state.odometerFeedbackRes?.let { feedbackRes ->
                NoticeBanner(
                    title = stringResource(feedbackRes),
                    tone = NoticeTone.Success,
                    modifier = Modifier.testTag("homeOdometerSavedBanner"),
                )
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentEntryRow(entry: HistoryEntry, onClick: () -> Unit) {
    val categoryLabelRes = when (entry.category) {
        "fuel" -> R.string.ledger_fuel
        "oil_change" -> R.string.ledger_oil_change
        "repair" -> R.string.ledger_repair
        "insurance" -> R.string.ledger_insurance
        "wash" -> R.string.ledger_wash
        "parts" -> R.string.ledger_parts
        else -> R.string.ledger_other
    }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("homeRecent:${entry.id}"),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(categoryLabelRes),
                    modifier = Modifier.padding(end = 12.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    entry.amountRials?.let { stringResource(R.string.dashboard_toman, Money.formatTomanInput(it)) }
                        ?: stringResource(R.string.ledger_unpriced),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                formatEntryDate(entry.occurredOn, entry.occurredAtMinute),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeVehicleCard(
    vehicle: VehicleEntity,
    mileage: String,
    onSwitch: () -> Unit,
    onEdit: () -> Unit,
    onRecordMileage: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("homeSelectedVehicleCard"),
        shape = RoundedCornerShape(20.dp),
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
                Column(Modifier.weight(1f)) {
                    Text(
                        text = vehicle.displayLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            textDirection = TextDirection.ContentOrRtl,
                        ),
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth().testTag("homeSelectedVehicleName"),
                    )
                    Text(
                        mileage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("homeMileageValue"),
                    )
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
                TextButton(onRecordMileage, Modifier.heightIn(min = 48.dp).testTag("homeUpdateMileage")) {
                    Text(stringResource(R.string.home_log_mileage))
                }
                IconButton(onEdit, Modifier.size(48.dp).testTag("homeEditVehicle:${vehicle.id}")) {
                    Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.vehicle_edit))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMonthlyCostCard(value: String, month: String?, onOpenReport: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("homeMonthlyCostCard"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.home_monthly_expense),
                    modifier = Modifier.padding(end = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (month != null) Text(month, style = MaterialTheme.typography.bodySmall)
            }
            Text(
                value,
                modifier = Modifier.padding(top = 4.dp).testTag("homeMonthTotal"),
                style = MaterialTheme.typography.displayMedium,
            )
            TextButton(
                onClick = onOpenReport,
                modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp).testTag("homeOpenDashboard"),
            ) {
                Text(stringResource(R.string.home_notebook_report), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Icon(
                    painterResource(R.drawable.ic_chevron_end),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}
