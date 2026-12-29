package org.unishiasy.vehiclelog.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.math.BigInteger
import java.time.Clock
import java.util.UUID
import kotlin.math.roundToLong
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.TRIP_PURPOSE_KEYS
import org.unishiasy.vehiclelog.data.local.TripEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.components.CircularIconBadge
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.StatusPill
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TripLogScreen(
    vehicle: VehicleEntity,
    trips: List<TripEntity>,
    averageConsumptionL100Km: Double?,
    latestUnitPriceRialsPerLiter: Long?,
    onSaveTrip: suspend (TripEntity) -> Boolean,
    onDeleteTrip: suspend (String) -> Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val semanticColors = LocalVehicleLogSemanticColors.current
    val haptics = rememberFarmoonHaptics()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val savedMsg = stringResource(R.string.trip_log_saved)
    val deletedMsg = stringResource(R.string.trip_log_deleted)

    var selectedPurpose by rememberSaveable(vehicle.id) { mutableStateOf("ALL") }
    var editingTripId by rememberSaveable(vehicle.id) { mutableStateOf<String?>(null) }
    var showEditor by rememberSaveable(vehicle.id) { mutableStateOf(false) }
    var pendingDeleteTripId by rememberSaveable(vehicle.id) { mutableStateOf<String?>(null) }
    val editingTrip = remember(trips, editingTripId) {
        editingTripId?.let { id -> trips.firstOrNull { it.id == id } }
    }

    val filteredTrips = remember(trips, selectedPurpose) {
        if (selectedPurpose == "ALL") trips else trips.filter { it.purpose == selectedPurpose }
    }
    val totalDistanceKm = remember(filteredTrips) { filteredTrips.sumOf { it.distanceKm } }
    val totalEstimatedCostRials = remember(filteredTrips) {
        filteredTrips.fold(BigInteger.ZERO) { acc, t ->
            val cost = t.estimatedFuelCostRials?.takeIf { it > 0L } ?: 0L
            acc + BigInteger.valueOf(cost)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("tripLogScreen"),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.trip_log_title),
                subtitleVehicle = vehicle,
                onBack = onBack,
                backModifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("tripLogBackButton"),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptics.tick()
                    editingTripId = null
                    showEditor = true
                },
                modifier = Modifier.testTag("tripLogAddFab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(painter = painterResource(R.drawable.ic_plus), contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.trip_log_add))
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (trips.isNotEmpty()) {
                item(key = "trip_summary") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("tripLogSummaryCard"),
                        shape = VehicleLogShapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.trip_log_summary_trips,
                                        AppFormatters.formatDigits(filteredTrips.size, language),
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.trip_log_summary_distance,
                                        totalDistanceKm.toLocaleGroupedDigits(language),
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            if (totalEstimatedCostRials > BigInteger.ZERO) {
                                val costText = stringResource(
                                    R.string.dashboard_toman,
                                    Money.formatTomanTotal(totalEstimatedCostRials, language),
                                )
                                Text(
                                    text = "${stringResource(R.string.trip_log_estimated_cost_label)}: $costText",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDirection = if (language == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr,
                                    ),
                                )
                            }
                        }
                    }
                }

                item(key = "trip_filters") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().testTag("tripLogFilterRow"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val options = listOf("ALL" to R.string.trip_log_purpose_all) +
                            TRIP_PURPOSE_KEYS.map { it to tripPurposeLabelRes(it) }
                        for ((key, labelRes) in options) {
                            FilterChip(
                                selected = selectedPurpose == key,
                                onClick = {
                                    haptics.tick()
                                    selectedPurpose = key
                                },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("tripLogFilter:$key"),
                            )
                        }
                    }
                }
            }

            if (filteredTrips.isEmpty()) {
                item(key = "trip_empty") {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth().testTag("tripLogEmptyCard"),
                        shape = VehicleLogShapes.large,
                        border = BorderStroke(1.dp, semanticColors.rule),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularIconBadge(
                                painter = painterResource(R.drawable.ic_car),
                                backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                iconColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp),
                            )
                            Text(
                                text = stringResource(R.string.trip_log_empty_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                text = stringResource(R.string.trip_log_empty_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    editingTripId = null
                                    showEditor = true
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(stringResource(R.string.trip_log_add))
                            }
                        }
                    }
                }
            } else {
                items(filteredTrips, key = { it.id }) { trip ->
                    OutlinedCard(
                        onClick = {
                            editingTripId = trip.id
                            showEditor = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("tripLogItem:${trip.id}"),
                        shape = VehicleLogShapes.medium,
                        border = BorderStroke(1.dp, semanticColors.rule),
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
                                val routeArrow = if (language == AppLanguage.PERSIAN) "←" else "→"
                                Text(
                                    text = "${trip.origin} $routeArrow ${trip.destination}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        textDirection = if (language == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr,
                                    ),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.width(8.dp))
                                StatusPill(
                                    text = stringResource(tripPurposeLabelRes(trip.purpose)),
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val distText = stringResource(
                                    R.string.trip_log_summary_distance,
                                    trip.distanceKm.toLocaleGroupedDigits(language),
                                )
                                val costSuffix = trip.estimatedFuelCostRials?.takeIf { it > 0L }?.let { rials ->
                                    " · ${stringResource(R.string.dashboard_toman, Money.formatTomanInput(rials, language))}"
                                }.orEmpty()
                                Text(
                                    text = "$distText$costSuffix",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        textDirection = if (language == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = AppCalendar.formatDate(trip.occurredOn, calendarSystem, language)
                                        ?: trip.occurredOn.withLocaleDigits(language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            trip.notes?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        key(editingTrip?.id ?: "new") {
            TripEditorSheet(
                vehicleId = vehicle.id,
                existing = editingTrip,
                averageConsumptionL100Km = averageConsumptionL100Km,
                latestUnitPriceRialsPerLiter = latestUnitPriceRialsPerLiter,
                onSave = { trip ->
                    showEditor = false
                    editingTripId = null
                    scope.launch {
                        if (onSaveTrip(trip)) {
                            snackbarHostState.showSnackbar(savedMsg, duration = SnackbarDuration.Short)
                        }
                    }
                },
                onDelete = { id ->
                    pendingDeleteTripId = id
                },
                onDismiss = {
                    showEditor = false
                    editingTripId = null
                },
            )
        }
    }

    pendingDeleteTripId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTripId = null },
            title = { Text(stringResource(R.string.trip_log_delete)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteTripId = null
                        showEditor = false
                        editingTripId = null
                        scope.launch {
                            if (onDeleteTrip(targetId)) {
                                snackbarHostState.showSnackbar(deletedMsg, duration = SnackbarDuration.Short)
                            }
                        }
                    },
                    modifier = Modifier.testTag("tripDeleteConfirmButton"),
                ) {
                    Text(stringResource(R.string.trip_log_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTripId = null }) {
                    Text(stringResource(R.string.app_close))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TripEditorSheet(
    vehicleId: String,
    existing: TripEntity?,
    averageConsumptionL100Km: Double?,
    latestUnitPriceRialsPerLiter: Long?,
    onSave: (TripEntity) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val stateKey = existing?.id ?: "new"
    var origin by rememberSaveable(stateKey) { mutableStateOf(existing?.origin.orEmpty()) }
    var destination by rememberSaveable(stateKey) { mutableStateOf(existing?.destination.orEmpty()) }
    var distance by rememberSaveable(stateKey) { mutableStateOf(existing?.distanceKm?.toString().orEmpty()) }
    var purpose by rememberSaveable(stateKey) { mutableStateOf(existing?.purpose ?: "work") }
    var notes by rememberSaveable(stateKey) { mutableStateOf(existing?.notes.orEmpty()) }
    var hasError by rememberSaveable(stateKey) { mutableStateOf(false) }

    val parsedDistanceKm = distance.trim().normalizeInputDigits().toLongOrNull()?.takeIf { it > 0L }
    val estimatedCostRials = remember(parsedDistanceKm, averageConsumptionL100Km, latestUnitPriceRialsPerLiter) {
        if (parsedDistanceKm != null &&
            averageConsumptionL100Km != null && averageConsumptionL100Km > 0.0 &&
            latestUnitPriceRialsPerLiter != null && latestUnitPriceRialsPerLiter > 0L
        ) {
            val liters = (parsedDistanceKm.toDouble() * averageConsumptionL100Km) / 100.0
            (liters * latestUnitPriceRialsPerLiter.toDouble()).roundToLong().takeIf { it > 0L }
        } else {
            existing?.estimatedFuelCostRials
        }
    }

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
                .testTag("tripEditorSheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(if (existing == null) R.string.trip_log_add else R.string.trip_log_edit),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it; hasError = false },
                    label = { Text(stringResource(R.string.trip_log_origin_label)) },
                    placeholder = { Text(stringResource(R.string.trip_log_origin_placeholder)) },
                    singleLine = true,
                    isError = hasError && origin.isBlank(),
                    shape = VehicleLogShapes.medium,
                    modifier = Modifier.weight(1f).testTag("tripOriginInput"),
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it; hasError = false },
                    label = { Text(stringResource(R.string.trip_log_destination_label)) },
                    placeholder = { Text(stringResource(R.string.trip_log_destination_placeholder)) },
                    singleLine = true,
                    isError = hasError && destination.isBlank(),
                    shape = VehicleLogShapes.medium,
                    modifier = Modifier.weight(1f).testTag("tripDestinationInput"),
                )
            }
            OutlinedTextField(
                value = distance,
                onValueChange = { distance = it.normalizeInputDigits().filter { c -> c in '0'..'9' }.take(6); hasError = false },
                label = { Text(stringResource(R.string.trip_log_distance_label)) },
                singleLine = true,
                isError = hasError && parsedDistanceKm == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = VehicleLogShapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("tripDistanceLogInput"),
            )
            if (estimatedCostRials != null && estimatedCostRials > 0L) {
                val costStr = stringResource(R.string.dashboard_toman, Money.formatTomanInput(estimatedCostRials, language))
                Text(
                    text = "${stringResource(R.string.trip_log_estimated_cost_label)}: $costStr",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDirection = if (language == AppLanguage.PERSIAN) TextDirection.Rtl else TextDirection.Ltr,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (key in TRIP_PURPOSE_KEYS) {
                    FilterChip(
                        selected = purpose == key,
                        onClick = { purpose = key },
                        label = { Text(stringResource(tripPurposeLabelRes(key))) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("tripPurpose:$key"),
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.ledger_notes)) },
                singleLine = true,
                shape = VehicleLogShapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("tripNotesInput"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing != null) {
                    OutlinedButton(
                        onClick = { onDelete(existing.id) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tripDeleteButton"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.trip_log_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                Button(
                    onClick = {
                        val dist = parsedDistanceKm
                        val cleanOrigin = origin.trim()
                        val cleanDest = destination.trim()
                        if (dist == null || cleanOrigin.isEmpty() || cleanDest.isEmpty()) {
                            hasError = true
                            return@Button
                        }
                        val todayStr = existing?.occurredOn ?: JalaliDates.captureDefaultDate(Clock.systemUTC()).toString()
                        onSave(
                            TripEntity(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                vehicleId = vehicleId,
                                occurredOn = todayStr,
                                origin = cleanOrigin,
                                destination = cleanDest,
                                distanceKm = dist,
                                purpose = purpose,
                                estimatedFuelCostRials = estimatedCostRials,
                                notes = notes.trim().takeIf { it.isNotEmpty() },
                                createdAtEpochMillis = existing?.createdAtEpochMillis ?: System.currentTimeMillis(),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tripSaveButton"),
                    shape = VehicleLogShapes.medium,
                ) {
                    Text(stringResource(R.string.ledger_save))
                }
            }
        }
    }
}

private fun tripPurposeLabelRes(key: String): Int = when (key) {
    "personal" -> R.string.trip_log_purpose_personal
    "intercity" -> R.string.trip_log_purpose_intercity
    else -> R.string.trip_log_purpose_work
}
