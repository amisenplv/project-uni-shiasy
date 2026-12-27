package org.unishiasy.vehiclelog.ui.tools

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.PersianDigits
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.components.FarmoonEaseOut
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.TomanVisualTransformation
import org.unishiasy.vehiclelog.ui.components.numericVisualTransformation
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.theme.HeroCardShape
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.SectionCardShape
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

private val tripFuelRatePresets = listOf(1_500L, 3_000L, 10_000L)

enum class TripCalculatorMode {
    TRIP_COST,
    REACHABLE_DISTANCE,
    FUEL_CONSUMPTION,
    REQUIRED_FUEL,
}

enum class ReachableDistanceSource {
    BUDGET,
    LITERS,
}

/**
 * State holding inputs and computed results for the 4-mode trip and fuel calculator.
 *
 * Computed properties derive directly from the input strings so `.copy()`
 * recomputes results reliably without stale cached values.
 */
data class TripCalculatorState(
    val distanceKm: String = "",
    val ratePerLiterToman: String = "",
    val consumptionL100Km: String = "",
    val mode: TripCalculatorMode = TripCalculatorMode.TRIP_COST,
    val distanceSource: ReachableDistanceSource = ReachableDistanceSource.BUDGET,
    val budgetToman: String = "",
    val fuelUsedLiters: String = "",
    val isRoundTrip: Boolean = false,
) {
    private val distanceMultiplier: Double
        get() = if (isRoundTrip && (mode == TripCalculatorMode.TRIP_COST || mode == TripCalculatorMode.REQUIRED_FUEL)) 2.0 else 1.0

    /**
     * Computed total fuel required in Liters based on distance and consumption.
     * Null if distance or consumption is missing, non-positive, or unparseable.
     */
    val totalFuelLiters: Double?
        get() = calculateFuel(distanceKm, consumptionL100Km)
            ?.times(distanceMultiplier)
            ?.takeIf { it.isFinite() && it < MAX_DISPLAYABLE_VALUE }

    /**
     * Computed total estimated fuel cost in Toman.
     * Null if fuel is null or rate is missing, non-positive, or unparseable.
     */
    val totalCostToman: Long?
        get() = calculateCost(totalFuelLiters, ratePerLiterToman)

    val tripCostPerKmToman: Double?
        get() {
            val dist = parsePositiveInput(distanceKm) ?: return null
            val cost = totalCostToman ?: return null
            val effectiveDist = dist * distanceMultiplier
            return (cost.toDouble() / effectiveDist).takeIf { it.isFinite() && it >= 0.0 && it < MAX_DISPLAYABLE_VALUE }
        }

    val reachableDistanceKm: Double?
        get() = when (distanceSource) {
            ReachableDistanceSource.BUDGET -> calculateReachableDistanceFromBudget(
                budgetToman = budgetToman,
                ratePerLiterToman = ratePerLiterToman,
                consumptionL100Km = consumptionL100Km,
            )
            ReachableDistanceSource.LITERS -> calculateReachableDistanceFromLiters(
                fuelLiters = fuelUsedLiters,
                consumptionL100Km = consumptionL100Km,
            )
        }

    val affordableFuelLitersFromBudget: Double?
        get() {
            val budget = parsePositiveInput(budgetToman) ?: return null
            val rate = parsePositiveInput(ratePerLiterToman) ?: return null
            return (budget / rate).takeIf { it.isFinite() && it > 0.0 && it < MAX_DISPLAYABLE_VALUE }
        }

    val calculatedConsumptionL100Km: Double?
        get() = calculateConsumptionL100Km(distanceKm, fuelUsedLiters)

    val costPerKmToman: Double?
        get() = calculateCostPerKmToman(distanceKm, fuelUsedLiters, ratePerLiterToman)

    val isDistanceInvalid: Boolean
        get() = distanceKm.isNotBlank() && parsePositiveInput(distanceKm) == null

    val isConsumptionInvalid: Boolean
        get() = consumptionL100Km.isNotBlank() && parsePositiveInput(consumptionL100Km) == null

    val isRateInvalid: Boolean
        get() = ratePerLiterToman.isNotBlank() && parsePositiveInput(ratePerLiterToman) == null

    val isBudgetInvalid: Boolean
        get() = budgetToman.isNotBlank() && parsePositiveInput(budgetToman) == null

    val isFuelUsedInvalid: Boolean
        get() = fuelUsedLiters.isNotBlank() && parsePositiveInput(fuelUsedLiters) == null

    /**
     * Legacy 5-parameter constructor without defaults on params 4 and 5 to avoid overload ambiguity
     * with 3-argument positional calls to the primary constructor.
     */
    constructor(
        distanceKm: String,
        ratePerLiterToman: String,
        consumptionL100Km: String,
        @Suppress("UNUSED_PARAMETER") totalFuelLiters: Double?,
        @Suppress("UNUSED_PARAMETER") totalCostToman: Long?,
    ) : this(
        distanceKm = distanceKm,
        ratePerLiterToman = ratePerLiterToman,
        consumptionL100Km = consumptionL100Km,
    )

    companion object {
        private const val MAX_DISPLAYABLE_VALUE = 1_000_000_000_000_000.0

        fun calculateFuel(distanceKm: String, consumptionL100Km: String): Double? {
            val dist = parsePositiveInput(distanceKm) ?: return null
            val cons = parsePositiveInput(consumptionL100Km) ?: return null
            return ((dist / 100.0) * cons).takeIf { it.isFinite() && it > 0.0 && it < MAX_DISPLAYABLE_VALUE }
        }

        fun calculateCost(totalFuelLiters: Double?, ratePerLiterToman: String): Long? {
            if (totalFuelLiters == null || !totalFuelLiters.isFinite() || totalFuelLiters <= 0.0) return null
            val rate = parsePositiveInput(ratePerLiterToman) ?: return null
            val cost = kotlin.math.round(totalFuelLiters * rate)
            return cost.takeIf { it.isFinite() && it < Long.MAX_VALUE.toDouble() }?.toLong()
        }

        fun calculateReachableDistanceFromBudget(
            budgetToman: String,
            ratePerLiterToman: String,
            consumptionL100Km: String,
        ): Double? {
            val budget = parsePositiveInput(budgetToman) ?: return null
            val rate = parsePositiveInput(ratePerLiterToman) ?: return null
            val cons = parsePositiveInput(consumptionL100Km) ?: return null
            val liters = budget / rate
            if (!liters.isFinite() || liters <= 0.0) return null
            return ((liters / cons) * 100.0).takeIf { it.isFinite() && it > 0.0 && it < MAX_DISPLAYABLE_VALUE }
        }

        fun calculateReachableDistanceFromLiters(
            fuelLiters: String,
            consumptionL100Km: String,
        ): Double? {
            val fuel = parsePositiveInput(fuelLiters) ?: return null
            val cons = parsePositiveInput(consumptionL100Km) ?: return null
            return ((fuel / cons) * 100.0).takeIf { it.isFinite() && it > 0.0 && it < MAX_DISPLAYABLE_VALUE }
        }

        fun calculateConsumptionL100Km(
            distanceKm: String,
            fuelUsedLiters: String,
        ): Double? {
            val dist = parsePositiveInput(distanceKm) ?: return null
            val fuel = parsePositiveInput(fuelUsedLiters) ?: return null
            return ((fuel / dist) * 100.0).takeIf { it.isFinite() && it > 0.0 && it < MAX_DISPLAYABLE_VALUE }
        }

        fun calculateCostPerKmToman(
            distanceKm: String,
            fuelUsedLiters: String,
            ratePerLiterToman: String,
        ): Double? {
            val dist = parsePositiveInput(distanceKm) ?: return null
            val fuel = parsePositiveInput(fuelUsedLiters) ?: return null
            val rate = parsePositiveInput(ratePerLiterToman) ?: return null
            return ((fuel * rate) / dist).takeIf { it.isFinite() && it >= 0.0 && it < MAX_DISPLAYABLE_VALUE }
        }

        fun parseInput(input: String): Double? {
            val cleaned = PersianDigits.normalize(input)
                .replace("٬", "")
                .replace(",", "")
                .replace("٫", ".")
                .replace("/", ".")
                .trim()
            return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
        }

        private fun parsePositiveInput(input: String): Double? =
            parseInput(input)?.takeIf { it > 0.0 }
    }
}

/**
 * Stateful Trip & Fuel Calculator Screen.
 */
@Composable
fun TripCalculatorScreen(
    modifier: Modifier = Modifier,
    initialConsumption: Double? = null,
    onBack: (() -> Unit)? = null,
    initialRatePerLiterToman: Long? = null,
    onSaveToTripLog: ((distanceKm: Long, estimatedCostRials: Long) -> Unit)? = null,
) {
    var mode by rememberSaveable { mutableStateOf(TripCalculatorMode.TRIP_COST) }
    var distanceSource by rememberSaveable { mutableStateOf(ReachableDistanceSource.BUDGET) }
    var distance by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable {
        mutableStateOf(
            if (initialRatePerLiterToman != null && initialRatePerLiterToman > 0L) {
                initialRatePerLiterToman.toString()
            } else {
                ""
            }
        )
    }
    var consumption by rememberSaveable {
        mutableStateOf(formatInitialConsumptionInput(initialConsumption))
    }
    var budget by rememberSaveable { mutableStateOf("") }
    var fuelUsed by rememberSaveable { mutableStateOf("") }
    var isRoundTrip by rememberSaveable { mutableStateOf(false) }
    var isConsumptionPrefilled by rememberSaveable {
        mutableStateOf(formatInitialConsumptionInput(initialConsumption).isNotEmpty())
    }
    var isRatePrefilled by rememberSaveable {
        mutableStateOf(initialRatePerLiterToman != null && initialRatePerLiterToman > 0L)
    }

    val state = remember(distance, rate, consumption, mode, distanceSource, budget, fuelUsed, isRoundTrip) {
        TripCalculatorState(
            distanceKm = distance,
            ratePerLiterToman = rate,
            consumptionL100Km = consumption,
            mode = mode,
            distanceSource = distanceSource,
            budgetToman = budget,
            fuelUsedLiters = fuelUsed,
            isRoundTrip = isRoundTrip,
        )
    }

    TripCalculatorScreen(
        state = state,
        onDistanceChange = { distance = it },
        onRateChange = {
            rate = it
            isRatePrefilled = false
        },
        onConsumptionChange = {
            consumption = it
            isConsumptionPrefilled = false
        },
        modifier = modifier,
        onReset = {
            distance = ""
            rate = ""
            consumption = ""
            budget = ""
            fuelUsed = ""
            isRoundTrip = false
            isConsumptionPrefilled = false
            isRatePrefilled = false
        },
        onBack = onBack,
        onModeChange = { mode = it },
        onDistanceSourceChange = { distanceSource = it },
        onBudgetChange = { budget = it },
        onFuelUsedChange = { fuelUsed = it },
        onRoundTripChange = { isRoundTrip = it },
        isConsumptionPrefilled = isConsumptionPrefilled,
        isRatePrefilled = isRatePrefilled,
        onSaveToTripLog = onSaveToTripLog,
    )
}

/**
 * Stateless Trip & Fuel Calculator Screen Composable.
 *
 * Uses semantic MaterialTheme.colorScheme tokens to support both dark and light modes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripCalculatorScreen(
    state: TripCalculatorState,
    onDistanceChange: (String) -> Unit,
    onRateChange: (String) -> Unit,
    onConsumptionChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onModeChange: (TripCalculatorMode) -> Unit = {},
    onDistanceSourceChange: (ReachableDistanceSource) -> Unit = {},
    onBudgetChange: (String) -> Unit = {},
    onFuelUsedChange: (String) -> Unit = {},
    onRoundTripChange: (Boolean) -> Unit = {},
    isConsumptionPrefilled: Boolean = false,
    isRatePrefilled: Boolean = false,
    onSaveToTripLog: ((distanceKm: Long, estimatedCostRials: Long) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val haptics = rememberFarmoonHaptics()
    val numericTransformation = remember(language) { numericVisualTransformation(language) }
    val tomanTransformation = remember(language) { TomanVisualTransformation(language) }
    val hasAnyInput = state.distanceKm.isNotBlank() ||
        state.ratePerLiterToman.isNotBlank() ||
        state.consumptionL100Km.isNotBlank() ||
        state.budgetToman.isNotBlank() ||
        state.fuelUsedLiters.isNotBlank() ||
        state.isRoundTrip

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("tripCalculatorScreen"),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.trip_calculator_title),
                onBack = onBack,
                backLabel = stringResource(R.string.dashboard_back),
                backModifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("tripBackButton"),
            ) {
                TextButton(
                    onClick = {
                        haptics.tick()
                        if (onReset != null) {
                            onReset()
                        } else {
                            onDistanceChange("")
                            onRateChange("")
                            onConsumptionChange("")
                            onBudgetChange("")
                            onFuelUsedChange("")
                            onRoundTripChange(false)
                        }
                    },
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("tripResetButton"),
                ) {
                    Text(
                        text = stringResource(R.string.trip_reset_short),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (hasAnyInput) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
        },
        containerColor = colors.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 2x2 Equal-Width Icon Mode Selector
            TripModeGridSelector(
                selectedMode = state.mode,
                onSelectMode = { mode ->
                    haptics.tick()
                    onModeChange(mode)
                },
            )

            // Hero Results Summary Card (primary focal point)
            TripResultCard(state = state)

            if (onSaveToTripLog != null && state.mode == TripCalculatorMode.TRIP_COST) {
                val costToman = state.totalCostToman
                val distRaw = TripCalculatorState.parseInput(state.distanceKm)
                val effectiveKm = distRaw?.let { if (state.isRoundTrip) it * 2.0 else it }?.let { kotlin.math.round(it).toLong() }?.takeIf { it > 0L }
                if (costToman != null && costToman > 0.0 && effectiveKm != null) {
                    var savedToLog by remember(costToman, effectiveKm) { mutableStateOf(false) }
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            haptics.tick()
                            val costRials = kotlin.math.round(costToman * 10.0).toLong()
                            onSaveToTripLog(effectiveKm, costRials)
                            savedToLog = true
                        },
                        enabled = !savedToLog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("tripCalcSaveToLog"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(
                            text = stringResource(
                                if (savedToLog) R.string.trip_log_saved else R.string.trip_calc_save_to_log,
                            ),
                        )
                    }
                }
            }

            // Input Fields Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = SectionCardShape,
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Round-trip Capsule Toggle (One-way | Round-trip x2) for Trip Cost & Required Fuel
                    if (state.mode == TripCalculatorMode.TRIP_COST || state.mode == TripCalculatorMode.REQUIRED_FUEL) {
                        TripCapsuleToggle(
                            firstLabel = stringResource(R.string.trip_one_way),
                            secondLabel = stringResource(R.string.trip_round_trip),
                            secondSelected = state.isRoundTrip,
                            onSelectFirst = {
                                haptics.tick()
                                onRoundTripChange(false)
                            },
                            onSelectSecond = {
                                haptics.tick()
                                onRoundTripChange(true)
                            },
                            firstTag = "tripOneWayOption",
                            secondTag = "tripRoundTripOption",
                            containerTag = "tripRoundTripToggle",
                        )
                    }

                    // Reachable Distance Source Capsule Toggle (Budget | Liters)
                    if (state.mode == TripCalculatorMode.REACHABLE_DISTANCE) {
                        TripCapsuleToggle(
                            firstLabel = stringResource(R.string.trip_distance_source_budget),
                            secondLabel = stringResource(R.string.trip_distance_source_liters),
                            secondSelected = state.distanceSource == ReachableDistanceSource.LITERS,
                            onSelectFirst = {
                                haptics.tick()
                                onDistanceSourceChange(ReachableDistanceSource.BUDGET)
                            },
                            onSelectSecond = {
                                haptics.tick()
                                onDistanceSourceChange(ReachableDistanceSource.LITERS)
                            },
                            firstTag = "tripDistanceSource:BUDGET",
                            secondTag = "tripDistanceSource:LITERS",
                            containerTag = "tripDistanceSourceToggle",
                        )
                    }

                    // Responsive Side-by-Side for Distance + Consumption when both are visible
                    val showDistance = state.mode != TripCalculatorMode.REACHABLE_DISTANCE
                    val showConsumption = state.mode != TripCalculatorMode.FUEL_CONSUMPTION
                    if (showDistance && showConsumption) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val sideBySide = maxWidth >= 340.dp && LocalDensity.current.fontScale < 1.35f
                            if (sideBySide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    TripDistanceField(
                                        state = state,
                                        onDistanceChange = onDistanceChange,
                                        numericTransformation = numericTransformation,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TripConsumptionField(
                                        state = state,
                                        onConsumptionChange = onConsumptionChange,
                                        numericTransformation = numericTransformation,
                                        isPrefilled = isConsumptionPrefilled,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    TripDistanceField(
                                        state = state,
                                        onDistanceChange = onDistanceChange,
                                        numericTransformation = numericTransformation,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TripConsumptionField(
                                        state = state,
                                        onConsumptionChange = onConsumptionChange,
                                        numericTransformation = numericTransformation,
                                        isPrefilled = isConsumptionPrefilled,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    } else {
                        if (showDistance) {
                            TripDistanceField(
                                state = state,
                                onDistanceChange = onDistanceChange,
                                numericTransformation = numericTransformation,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (state.mode == TripCalculatorMode.REACHABLE_DISTANCE &&
                        state.distanceSource == ReachableDistanceSource.BUDGET
                    ) {
                        OutlinedTextField(
                            value = state.budgetToman,
                            onValueChange = onBudgetChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("tripBudgetInput"),
                            label = { Text(stringResource(R.string.trip_budget_label)) },
                            placeholder = { Text(stringResource(R.string.trip_budget_hint)) },
                            trailingIcon = {
                                Text(
                                    text = stringResource(R.string.trip_unit_toman),
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                            },
                            isError = state.isBudgetInvalid,
                            supportingText = if (state.isBudgetInvalid) {
                                { Text(stringResource(R.string.trip_budget_invalid)) }
                            } else null,
                            singleLine = true,
                            visualTransformation = tomanTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = outlinedFieldColors(),
                            shape = VehicleLogShapes.medium,
                        )
                    }

                    if ((state.mode == TripCalculatorMode.REACHABLE_DISTANCE &&
                            state.distanceSource == ReachableDistanceSource.LITERS) ||
                        state.mode == TripCalculatorMode.FUEL_CONSUMPTION
                    ) {
                        OutlinedTextField(
                            value = state.fuelUsedLiters,
                            onValueChange = onFuelUsedChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("tripFuelUsedInput"),
                            label = { Text(stringResource(R.string.trip_fuel_used_label)) },
                            placeholder = { Text(stringResource(R.string.trip_fuel_used_hint)) },
                            trailingIcon = {
                                Text(
                                    text = stringResource(R.string.trip_unit_liter),
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                            },
                            isError = state.isFuelUsedInvalid,
                            supportingText = if (state.isFuelUsedInvalid) {
                                { Text(stringResource(R.string.trip_fuel_used_invalid)) }
                            } else null,
                            singleLine = true,
                            visualTransformation = numericTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = outlinedFieldColors(),
                            shape = VehicleLogShapes.medium,
                        )
                    }

                    if (!showDistance && showConsumption) {
                        TripConsumptionField(
                            state = state,
                            onConsumptionChange = onConsumptionChange,
                            numericTransformation = numericTransformation,
                            isPrefilled = isConsumptionPrefilled,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    val showRateInput = state.mode == TripCalculatorMode.TRIP_COST ||
                        (state.mode == TripCalculatorMode.REACHABLE_DISTANCE &&
                            state.distanceSource == ReachableDistanceSource.BUDGET) ||
                        state.mode == TripCalculatorMode.FUEL_CONSUMPTION
                    if (showRateInput) {
                        OutlinedTextField(
                            value = state.ratePerLiterToman,
                            onValueChange = onRateChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("tripRateInput"),
                            label = { Text(stringResource(R.string.trip_rate_label)) },
                            placeholder = { Text(stringResource(R.string.trip_rate_hint)) },
                            trailingIcon = {
                                Text(
                                    text = stringResource(R.string.trip_unit_toman),
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                            },
                            isError = state.isRateInvalid,
                            supportingText = when {
                                state.isRateInvalid -> {
                                    { Text(stringResource(R.string.trip_rate_invalid)) }
                                }
                                isRatePrefilled && state.ratePerLiterToman.isNotBlank() -> {
                                    {
                                        Text(
                                            text = stringResource(R.string.trip_rate_prefill_source),
                                            color = colors.primary,
                                            modifier = Modifier.testTag("tripRatePrefillHint"),
                                        )
                                    }
                                }
                                else -> null
                            },
                            singleLine = true,
                            visualTransformation = tomanTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = outlinedFieldColors(),
                            shape = VehicleLogShapes.medium,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.trip_rate_presets_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            val currentRate = TripCalculatorState.parseInput(state.ratePerLiterToman)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (rate in tripFuelRatePresets) {
                                    val isSelected = currentRate == rate.toDouble()
                                    Surface(
                                        onClick = {
                                            haptics.tick()
                                            onRateChange(rate.toString())
                                        },
                                        selected = isSelected,
                                        shape = VehicleLogShapes.medium,
                                        color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) colors.primary else colors.outlineVariant,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("ratePreset:$rate"),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = rate.toLocaleGroupedDigits(language),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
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
}

@Composable
private fun TripModeGridSelector(
    selectedMode: TripCalculatorMode,
    onSelectMode: (TripCalculatorMode) -> Unit,
) {
    val modes = listOf(
        Triple(TripCalculatorMode.TRIP_COST, R.string.trip_mode_trip_cost, R.drawable.ic_wallet),
        Triple(TripCalculatorMode.REACHABLE_DISTANCE, R.string.trip_mode_reachable_distance, R.drawable.ic_car),
        Triple(TripCalculatorMode.FUEL_CONSUMPTION, R.string.trip_mode_fuel_consumption, R.drawable.ic_chart),
        Triple(TripCalculatorMode.REQUIRED_FUEL, R.string.trip_mode_required_fuel, R.drawable.ic_fuel),
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        modes.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { (itemMode, labelRes, iconRes) ->
                    val isSelected = selectedMode == itemMode
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                        label = "tripModeBg",
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                        label = "tripModeFg",
                    )
                    Surface(
                        selected = isSelected,
                        onClick = { onSelectMode(itemMode) },
                        shape = VehicleLogShapes.medium,
                        color = bgColor,
                        contentColor = fgColor,
                        border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .semantics { role = Role.Tab }
                            .testTag("tripMode:${itemMode.name}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = fgColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripCapsuleToggle(
    firstLabel: String,
    secondLabel: String,
    secondSelected: Boolean,
    onSelectFirst: () -> Unit,
    onSelectSecond: () -> Unit,
    firstTag: String,
    secondTag: String,
    containerTag: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(containerTag),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                Triple(firstLabel, !secondSelected, onSelectFirst to firstTag),
                Triple(secondLabel, secondSelected, onSelectSecond to secondTag),
            ).forEach { (label, isSelected, actionAndTag) ->
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                    label = "tripCapsuleBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                    label = "tripCapsuleFg",
                )
                Surface(
                    selected = isSelected,
                    onClick = actionAndTag.first,
                    shape = RoundedCornerShape(24.dp),
                    color = bg,
                    contentColor = fg,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .semantics { role = Role.Tab }
                        .testTag(actionAndTag.second),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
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

@Composable
private fun TripDistanceField(
    state: TripCalculatorState,
    onDistanceChange: (String) -> Unit,
    numericTransformation: androidx.compose.ui.text.input.VisualTransformation,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = state.distanceKm,
        onValueChange = onDistanceChange,
        modifier = modifier
            .heightIn(min = 56.dp)
            .testTag("tripDistanceInput"),
        label = { Text(stringResource(R.string.trip_distance_label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text(stringResource(R.string.trip_distance_hint)) },
        trailingIcon = {
            Text(
                text = stringResource(R.string.trip_unit_km),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(end = 10.dp),
            )
        },
        isError = state.isDistanceInvalid,
        supportingText = if (state.isDistanceInvalid) {
            { Text(stringResource(R.string.trip_distance_invalid)) }
        } else null,
        singleLine = true,
        visualTransformation = numericTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = outlinedFieldColors(),
        shape = VehicleLogShapes.medium,
    )
}

@Composable
private fun TripConsumptionField(
    state: TripCalculatorState,
    onConsumptionChange: (String) -> Unit,
    numericTransformation: androidx.compose.ui.text.input.VisualTransformation,
    isPrefilled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = state.consumptionL100Km,
        onValueChange = onConsumptionChange,
        modifier = modifier
            .heightIn(min = 56.dp)
            .testTag("tripConsumptionInput"),
        label = { Text(stringResource(R.string.trip_consumption_label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text(stringResource(R.string.trip_consumption_hint)) },
        trailingIcon = {
            Text(
                text = stringResource(R.string.trip_unit_l_per_100km_short),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(end = 10.dp),
            )
        },
        isError = state.isConsumptionInvalid,
        supportingText = when {
            state.isConsumptionInvalid -> {
                { Text(stringResource(R.string.trip_consumption_invalid)) }
            }
            isPrefilled && state.consumptionL100Km.isNotBlank() -> {
                {
                    Text(
                        text = stringResource(R.string.trip_consumption_prefill_source),
                        color = colors.primary,
                        modifier = Modifier.testTag("tripConsumptionPrefillHint"),
                    )
                }
            }
            else -> null
        },
        singleLine = true,
        visualTransformation = numericTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = outlinedFieldColors(),
        shape = VehicleLogShapes.medium,
    )
}

@Composable
private fun TripResultCard(
    state: TripCalculatorState,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = colors.onPrimaryContainer

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = HeroCardShape,
        color = colors.primaryContainer,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.mode) {
                TripCalculatorMode.TRIP_COST -> TripCostResults(state, contentColor)
                TripCalculatorMode.REACHABLE_DISTANCE -> ReachableDistanceResults(state, contentColor)
                TripCalculatorMode.FUEL_CONSUMPTION -> FuelConsumptionResults(state, contentColor)
                TripCalculatorMode.REQUIRED_FUEL -> RequiredFuelResults(state, contentColor)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripCostResults(state: TripCalculatorState, contentColor: Color) {
    val colors = MaterialTheme.colorScheme
    val totalFuelLiters = state.totalFuelLiters
    val totalCostToman = state.totalCostToman
    val tripCostPerKm = state.tripCostPerKmToman

    Column(modifier = Modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.trip_total_cost_label),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.8f),
            )
            if (state.isRoundTrip) {
                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = stringResource(R.string.trip_round_trip_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        val (costText, costColor, costStyle) = when {
            totalCostToman != null -> Triple(
                "${totalCostToman.toLocaleGroupedDigits(LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_toman)}",
                contentColor,
                MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            )
            state.isRateInvalid -> Triple(
                stringResource(R.string.trip_rate_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            totalFuelLiters != null && state.ratePerLiterToman.isBlank() -> Triple(
                stringResource(R.string.trip_cost_rate_required),
                contentColor.copy(alpha = 0.78f),
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            )
            else -> Triple(
                stringResource(R.string.trip_cost_prompt),
                contentColor.copy(alpha = 0.75f),
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            )
        }

        Text(
            text = costText,
            style = costStyle,
            color = costColor,
            modifier = Modifier.testTag("tripTotalCost"),
        )
    }

    Surface(
        shape = VehicleLogShapes.medium,
        color = contentColor.copy(alpha = 0.08f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RequiredFuelRow(
                state = state,
                totalFuelLiters = totalFuelLiters,
                contentColor = contentColor,
            )
            if (tripCostPerKm != null) {
                HorizontalDivider(color = contentColor.copy(alpha = 0.14f))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.trip_cost_per_km_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.8f),
                    )
                    Text(
                        text = "${formatGroupedDecimal(tripCostPerKm, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_toman_per_km)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = contentColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReachableDistanceResults(state: TripCalculatorState, contentColor: Color) {
    val colors = MaterialTheme.colorScheme
    val distanceKm = state.reachableDistanceKm
    val isBudgetSource = state.distanceSource == ReachableDistanceSource.BUDGET

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.trip_reachable_distance_label),
            style = MaterialTheme.typography.labelMedium,
            color = contentColor.copy(alpha = 0.8f),
        )
        Spacer(Modifier.height(6.dp))

        val (distanceText, distanceColor, distanceStyle) = when {
            distanceKm != null -> Triple(
                "${formatGroupedDecimal(distanceKm, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_km)}",
                contentColor,
                MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            )
            isBudgetSource && state.isBudgetInvalid -> Triple(
                stringResource(R.string.trip_budget_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            !isBudgetSource && state.isFuelUsedInvalid -> Triple(
                stringResource(R.string.trip_fuel_used_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            isBudgetSource && state.isRateInvalid -> Triple(
                stringResource(R.string.trip_rate_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            state.isConsumptionInvalid -> Triple(
                stringResource(R.string.trip_consumption_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            else -> Triple(
                stringResource(
                    if (isBudgetSource) {
                        R.string.trip_reachable_budget_prompt
                    } else {
                        R.string.trip_reachable_liters_prompt
                    }
                ),
                contentColor.copy(alpha = 0.75f),
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            )
        }

        Text(
            text = distanceText,
            style = distanceStyle,
            color = distanceColor,
            modifier = Modifier.testTag("tripReachableDistance"),
        )
    }

    val affordableLiters = state.affordableFuelLitersFromBudget
    if (isBudgetSource && affordableLiters != null) {
        Surface(
            shape = VehicleLogShapes.medium,
            color = contentColor.copy(alpha = 0.08f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val language = LocalAppLanguage.current
            Text(
                text = stringResource(R.string.trip_reachable_liters_summary, formatGroupedDecimal(affordableLiters, language)),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuelConsumptionResults(state: TripCalculatorState, contentColor: Color) {
    val colors = MaterialTheme.colorScheme
    val calculatedConsumption = state.calculatedConsumptionL100Km
    val costPerKm = state.costPerKmToman

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.trip_calculated_consumption_label),
            style = MaterialTheme.typography.labelMedium,
            color = contentColor.copy(alpha = 0.8f),
        )
        Spacer(Modifier.height(6.dp))

        val (consText, consColor, consStyle) = when {
            calculatedConsumption != null -> Triple(
                "${formatGroupedDecimal(calculatedConsumption, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_l_per_100km)}",
                contentColor,
                MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            )
            state.isDistanceInvalid -> Triple(
                stringResource(R.string.trip_distance_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            state.isFuelUsedInvalid -> Triple(
                stringResource(R.string.trip_fuel_used_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            else -> Triple(
                stringResource(R.string.trip_consumption_prompt),
                contentColor.copy(alpha = 0.75f),
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            )
        }

        Text(
            text = consText,
            style = consStyle,
            color = consColor,
            modifier = Modifier.testTag("tripCalculatedConsumption"),
        )
    }

    Surface(
        shape = VehicleLogShapes.medium,
        color = contentColor.copy(alpha = 0.08f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.trip_cost_per_km_label),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.8f),
                modifier = Modifier.padding(end = 8.dp),
            )

            val (costPerKmText, costPerKmColor, costPerKmStyle) = when {
                costPerKm != null -> Triple(
                    "${formatGroupedDecimal(costPerKm, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_toman_per_km)}",
                    contentColor,
                    MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                state.isRateInvalid -> Triple(
                    stringResource(R.string.trip_rate_invalid),
                    colors.error,
                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                )
                else -> Triple(
                    stringResource(R.string.trip_cost_per_km_prompt),
                    contentColor.copy(alpha = 0.75f),
                    MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                )
            }

            Text(
                text = costPerKmText,
                style = costPerKmStyle,
                color = costPerKmColor,
                modifier = Modifier.testTag("tripCostPerKm"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RequiredFuelResults(state: TripCalculatorState, contentColor: Color) {
    val totalFuelLiters = state.totalFuelLiters

    Column(modifier = Modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.trip_total_fuel_label),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.8f),
            )
            if (state.isRoundTrip) {
                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = stringResource(R.string.trip_round_trip_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        val (fuelText, fuelColor, fuelStyle) = fuelDisplayTriple(
            state = state,
            totalFuelLiters = totalFuelLiters,
            primary = true,
            contentColor = contentColor,
        )

        Text(
            text = fuelText,
            style = fuelStyle,
            color = fuelColor,
            modifier = Modifier.testTag("tripTotalFuel"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RequiredFuelRow(
    state: TripCalculatorState,
    totalFuelLiters: Double?,
    contentColor: Color,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.trip_total_fuel_label),
            style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.8f),
            modifier = Modifier.padding(end = 8.dp),
        )

        val (fuelText, fuelColor, fuelStyle) = fuelDisplayTriple(
            state = state,
            totalFuelLiters = totalFuelLiters,
            primary = false,
            contentColor = contentColor,
        )

        Text(
            text = fuelText,
            style = fuelStyle,
            color = fuelColor,
            modifier = Modifier.testTag("tripTotalFuel"),
        )
    }
}

@Composable
private fun fuelDisplayTriple(
    state: TripCalculatorState,
    totalFuelLiters: Double?,
    primary: Boolean,
    contentColor: Color,
): Triple<String, Color, androidx.compose.ui.text.TextStyle> {
    val colors = MaterialTheme.colorScheme
    return when {
        totalFuelLiters != null -> Triple(
            "${formatGroupedDecimal(totalFuelLiters, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_liter)}",
            contentColor,
            if (primary) {
                MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            },
        )
        state.isDistanceInvalid -> Triple(
            stringResource(R.string.trip_distance_invalid),
            colors.error,
            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        )
        state.isConsumptionInvalid -> Triple(
            stringResource(R.string.trip_consumption_invalid),
            colors.error,
            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        )
        else -> Triple(
            stringResource(R.string.trip_fuel_prompt),
            contentColor.copy(alpha = 0.75f),
            MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        )
    }
}

internal fun formatInitialConsumptionInput(initialConsumption: Double?): String {
    if (initialConsumption == null || !initialConsumption.isFinite() || initialConsumption < 0.05) {
        return ""
    }
    val formatted = String.format(Locale.ROOT, "%.1f", initialConsumption)
    return if ((formatted.toDoubleOrNull() ?: 0.0) > 0.0) formatted else ""
}

private fun formatGroupedDecimal(value: Double, language: AppLanguage = AppLanguage.PERSIAN): String {
    if (!value.isFinite()) return ""
    val scaledOne = BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP)
    val scaled = if (scaledOne.compareTo(BigDecimal.ZERO) == 0 && value > 0.0) {
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)
    } else {
        scaledOne
    }
    val plain = scaled.stripTrailingZeros().toPlainString()
    val dotIndex = plain.indexOf('.')
    val intPart = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
    val fracPart = if (dotIndex >= 0) plain.substring(dotIndex + 1) else ""
    val groupSep = if (language == AppLanguage.PERSIAN) "٬" else ","
    val decimalSep = if (language == AppLanguage.PERSIAN) "٫" else "."
    val groupedInt = intPart.reversed().chunked(3).joinToString(groupSep).reversed().withLocaleDigits(language)
    return if (fracPart.isEmpty()) {
        groupedInt
    } else {
        "$groupedInt$decimalSep${fracPart.withLocaleDigits(language)}"
    }
}

@Composable
private fun outlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.primary,
)
