package org.unishiasy.vehiclelog.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.PersianDigits
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.components.LedgerFilterChip
import org.unishiasy.vehiclelog.ui.components.numericVisualTransformation
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage

private val tripFuelRatePresets = listOf(1_500L, 5_000L, 10_000L)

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
) {
    /**
     * Computed total fuel required in Liters based on distance and consumption.
     * Null if distance or consumption is missing, non-positive, or unparseable.
     */
    val totalFuelLiters: Double?
        get() = calculateFuel(distanceKm, consumptionL100Km)

    /**
     * Computed total estimated fuel cost in Toman.
     * Null if fuel is null or rate is missing, non-positive, or unparseable.
     */
    val totalCostToman: Long?
        get() = calculateCost(totalFuelLiters, ratePerLiterToman)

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

    val state = remember(distance, rate, consumption, mode, distanceSource, budget, fuelUsed) {
        TripCalculatorState(
            distanceKm = distance,
            ratePerLiterToman = rate,
            consumptionL100Km = consumption,
            mode = mode,
            distanceSource = distanceSource,
            budgetToman = budget,
            fuelUsedLiters = fuelUsed,
        )
    }

    TripCalculatorScreen(
        state = state,
        onDistanceChange = { distance = it },
        onRateChange = { rate = it },
        onConsumptionChange = { consumption = it },
        modifier = modifier,
        onReset = {
            distance = ""
            rate = ""
            consumption = ""
            budget = ""
            fuelUsed = ""
        },
        onBack = onBack,
        onModeChange = { mode = it },
        onDistanceSourceChange = { distanceSource = it },
        onBudgetChange = { budget = it },
        onFuelUsedChange = { fuelUsed = it },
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
) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }

    Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .imePadding()
                .testTag("tripCalculatorScreen")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("tripBackButton"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.date_picker_close),
                            tint = colors.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = stringResource(R.string.trip_calculator_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
            }

            // Calculation Mode Selector
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.trip_mode_section_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val modes = listOf(
                        TripCalculatorMode.TRIP_COST to R.string.trip_mode_trip_cost,
                        TripCalculatorMode.REACHABLE_DISTANCE to R.string.trip_mode_reachable_distance,
                        TripCalculatorMode.FUEL_CONSUMPTION to R.string.trip_mode_fuel_consumption,
                        TripCalculatorMode.REQUIRED_FUEL to R.string.trip_mode_required_fuel,
                    )
                    for ((itemMode, labelRes) in modes) {
                        LedgerFilterChip(
                            selected = state.mode == itemMode,
                            onClick = { onModeChange(itemMode) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("tripMode:${itemMode.name}"),
                        )
                    }
                }
            }

            // Results Summary Card (single focal point)
            TripResultCard(state = state)

            // Input Fields Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = colors.surface,
                ),
                border = BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (state.mode == TripCalculatorMode.REACHABLE_DISTANCE) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.trip_distance_source_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LedgerFilterChip(
                                    selected = state.distanceSource == ReachableDistanceSource.BUDGET,
                                    onClick = { onDistanceSourceChange(ReachableDistanceSource.BUDGET) },
                                    label = { Text(stringResource(R.string.trip_distance_source_budget)) },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("tripDistanceSource:BUDGET"),
                                )
                                LedgerFilterChip(
                                    selected = state.distanceSource == ReachableDistanceSource.LITERS,
                                    onClick = { onDistanceSourceChange(ReachableDistanceSource.LITERS) },
                                    label = { Text(stringResource(R.string.trip_distance_source_liters)) },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("tripDistanceSource:LITERS"),
                                )
                            }
                        }
                    }

                    if (state.mode != TripCalculatorMode.REACHABLE_DISTANCE) {
                        OutlinedTextField(
                            value = state.distanceKm,
                            onValueChange = onDistanceChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("tripDistanceInput"),
                            label = { Text(stringResource(R.string.trip_distance_label)) },
                            placeholder = { Text(stringResource(R.string.trip_distance_hint)) },
                            trailingIcon = {
                                Text(
                                    text = stringResource(R.string.trip_unit_km),
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 12.dp),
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
                            shape = RoundedCornerShape(12.dp),
                        )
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
                            visualTransformation = numericTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = outlinedFieldColors(),
                            shape = RoundedCornerShape(12.dp),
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
                            shape = RoundedCornerShape(12.dp),
                        )
                    }

                    if (state.mode != TripCalculatorMode.FUEL_CONSUMPTION) {
                        OutlinedTextField(
                            value = state.consumptionL100Km,
                            onValueChange = onConsumptionChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("tripConsumptionInput"),
                            label = { Text(stringResource(R.string.trip_consumption_label)) },
                            placeholder = { Text(stringResource(R.string.trip_consumption_hint)) },
                            trailingIcon = {
                                Text(
                                    text = stringResource(R.string.trip_unit_liter),
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                            },
                            isError = state.isConsumptionInvalid,
                            supportingText = if (state.isConsumptionInvalid) {
                                { Text(stringResource(R.string.trip_consumption_invalid)) }
                            } else null,
                            singleLine = true,
                            visualTransformation = numericTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = outlinedFieldColors(),
                            shape = RoundedCornerShape(12.dp),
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
                            supportingText = if (state.isRateInvalid) {
                                { Text(stringResource(R.string.trip_rate_invalid)) }
                            } else null,
                            singleLine = true,
                            visualTransformation = numericTransformation,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = outlinedFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.trip_rate_presets_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            val currentRate = TripCalculatorState.parseInput(state.ratePerLiterToman)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (rate in tripFuelRatePresets) {
                                    LedgerFilterChip(
                                        selected = currentRate == rate.toDouble(),
                                        onClick = { onRateChange(rate.toString()) },
                                        label = { Text(rate.toLocaleGroupedDigits(language)) },
                                        modifier = Modifier
                                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("ratePreset:$rate"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reset Button
            OutlinedButton(
                onClick = {
                    if (onReset != null) {
                        onReset()
                    } else {
                        onDistanceChange("")
                        onRateChange("")
                        onConsumptionChange("")
                        onBudgetChange("")
                        onFuelUsedChange("")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tripResetButton"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.onSurfaceVariant,
                ),
            ) {
                Text(
                    text = stringResource(R.string.trip_reset),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
}

@Composable
private fun TripResultCard(
    state: TripCalculatorState,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surface,
        ),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.mode) {
                TripCalculatorMode.TRIP_COST -> TripCostResults(state)
                TripCalculatorMode.REACHABLE_DISTANCE -> ReachableDistanceResults(state)
                TripCalculatorMode.FUEL_CONSUMPTION -> FuelConsumptionResults(state)
                TripCalculatorMode.REQUIRED_FUEL -> RequiredFuelResults(state)
            }
        }
    }
}

@Composable
private fun TripCostResults(state: TripCalculatorState) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }
    val totalFuelLiters = state.totalFuelLiters
    val totalCostToman = state.totalCostToman

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.trip_total_cost_label),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))

        val (costText, costColor, costStyle) = when {
            totalCostToman != null -> Triple(
                "${totalCostToman.toLocaleGroupedDigits(LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_toman)}",
                colors.onSurface,
                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            )
            state.isRateInvalid -> Triple(
                stringResource(R.string.trip_rate_invalid),
                colors.error,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            totalFuelLiters != null && state.ratePerLiterToman.isBlank() -> Triple(
                stringResource(R.string.trip_cost_rate_required),
                colors.onSurfaceVariant,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            )
            else -> Triple(
                stringResource(R.string.trip_cost_prompt),
                colors.onSurfaceVariant,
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

    HorizontalDivider(color = colors.outlineVariant, thickness = 1.dp)

    RequiredFuelRow(
        state = state,
        totalFuelLiters = totalFuelLiters,
    )
}

@Composable
private fun ReachableDistanceResults(state: TripCalculatorState) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }
    val distanceKm = state.reachableDistanceKm
    val isBudgetSource = state.distanceSource == ReachableDistanceSource.BUDGET

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.trip_reachable_distance_label),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))

        val (distanceText, distanceColor, distanceStyle) = when {
            distanceKm != null -> Triple(
                "${formatGroupedDecimal(distanceKm, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_km)}",
                colors.onSurface,
                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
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
                colors.onSurfaceVariant,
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
        HorizontalDivider(color = colors.outlineVariant, thickness = 1.dp)
        val language = LocalAppLanguage.current
        Text(
            text = stringResource(R.string.trip_reachable_liters_summary, formatGroupedDecimal(affordableLiters, language)),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuelConsumptionResults(state: TripCalculatorState) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }
    val calculatedConsumption = state.calculatedConsumptionL100Km
    val costPerKm = state.costPerKmToman

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.trip_calculated_consumption_label),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))

        val (consText, consColor, consStyle) = when {
            calculatedConsumption != null -> Triple(
                "${formatGroupedDecimal(calculatedConsumption, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_l_per_100km)}",
                colors.onSurface,
                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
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
                colors.onSurfaceVariant,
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

    HorizontalDivider(color = colors.outlineVariant, thickness = 1.dp)

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.trip_cost_per_km_label),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp),
        )

        val (costPerKmText, costPerKmColor, costPerKmStyle) = when {
            costPerKm != null -> Triple(
                "${formatGroupedDecimal(costPerKm, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_toman_per_km)}",
                colors.onSurface,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            state.isRateInvalid -> Triple(
                stringResource(R.string.trip_rate_invalid),
                colors.error,
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            )
            else -> Triple(
                stringResource(R.string.trip_cost_per_km_prompt),
                colors.onSurfaceVariant,
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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

@Composable
private fun RequiredFuelResults(state: TripCalculatorState) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }
    val totalFuelLiters = state.totalFuelLiters

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.trip_total_fuel_label),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))

        val (fuelText, fuelColor, fuelStyle) = fuelDisplayTriple(
            state = state,
            totalFuelLiters = totalFuelLiters,
            primary = true,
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
) {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.trip_total_fuel_label),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp),
        )

        val (fuelText, fuelColor, fuelStyle) = fuelDisplayTriple(
            state = state,
            totalFuelLiters = totalFuelLiters,
            primary = false,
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
): Triple<String, androidx.compose.ui.graphics.Color, androidx.compose.ui.text.TextStyle> {
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val numericTransformation = remember(language) { numericVisualTransformation(language) }
    return when {
        totalFuelLiters != null -> Triple(
            "${formatGroupedDecimal(totalFuelLiters, LocalAppLanguage.current)} ${stringResource(R.string.trip_unit_liter)}",
            colors.onSurface,
            if (primary) {
                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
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
            colors.onSurfaceVariant,
            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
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
