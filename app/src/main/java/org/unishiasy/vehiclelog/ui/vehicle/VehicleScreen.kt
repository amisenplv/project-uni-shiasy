package org.unishiasy.vehiclelog.ui.vehicle

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import org.unishiasy.vehiclelog.data.VehiclePhotoStorage
import androidx.annotation.StringRes
import org.unishiasy.vehiclelog.ui.components.numericVisualTransformation
import org.unishiasy.vehiclelog.ui.settings.CalendarSystem
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Clock
import org.unishiasy.vehiclelog.data.VehicleInput
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.normalizeInputDigits
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.VehicleInputError
import org.unishiasy.vehiclelog.data.VehicleSaveResult
import org.unishiasy.vehiclelog.data.catalog.VehicleCatalog
import org.unishiasy.vehiclelog.data.catalog.VehicleCatalogEntry
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.withPersianDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.components.HeaderCloseButton
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.LedgerSettingsAction
import org.unishiasy.vehiclelog.ui.components.StickyFormFooter
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@Composable
internal fun VehicleScreen(
    viewModel: VehicleViewModel,
    openLedger: ((VehicleEntity) -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val draft = state.draft
    BackHandler(enabled = draft != null || state.managingList) {
        if (draft != null) viewModel.cancel() else viewModel.closeManagement()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (draft != null) {
                LedgerTopBar(
                    title = stringResource(if (draft.id == null) R.string.vehicle_add else R.string.vehicle_edit),
                    actions = {
                        HeaderCloseButton(
                            onClose = viewModel::cancel,
                            modifier = Modifier.testTag("vehicleCancel"),
                            enabled = !state.saving && !state.deleting && !state.importingPhoto,
                        )
                    },
                )
            } else {
                LedgerTopBar(
                    title = stringResource(if (state.managingList) R.string.vehicle_list_title else R.string.app_name),
                    onBack = if (state.managingList) viewModel::closeManagement else null,
                    backModifier = Modifier.testTag("vehicleManageBack"),
                ) {
                    if (onOpenSettings != null) {
                        TextButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("openSettings"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.backup_settings))
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (draft != null) {
                StickyFormFooter(
                    actionLabel = stringResource(R.string.vehicle_save),
                    onAction = viewModel::save,
                    modifier = Modifier.navigationBarsPadding(),
                    isActionBusy = state.saving || state.deleting || state.importingPhoto,
                    actionTestTag = "vehicleSave",
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        key(draft != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .consumeWindowInsets(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (draft == null) {
                    VehicleList(state, viewModel, openLedger, onOpenSettings)
                } else {
                    VehicleForm(draft, state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun VehicleList(
    state: VehicleUiState,
    viewModel: VehicleViewModel,
    openLedger: ((VehicleEntity) -> Unit)?,
    onOpenSettings: (() -> Unit)?,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    when (state.saveResult) {
        is VehicleSaveResult.Created, is VehicleSaveResult.Updated -> Text(
            stringResource(R.string.vehicle_saved),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        is VehicleSaveResult.Deleted -> Text(
            stringResource(R.string.vehicle_deleted),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("vehicleDeletedFeedback"),
        )
        else -> Unit
    }
    val vehicles = state.vehicles
    when {
        state.listFailed -> {
            ErrorText(R.string.vehicle_list_failed)
            OutlinedButton(onClick = viewModel::retryList, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.vehicle_retry))
            }
        }
        vehicles == null -> Text(stringResource(R.string.vehicle_loading))
        vehicles.isEmpty() -> {
            // First Launch Empty Experience (Matches previews/empty.png)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = VehicleLogShapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(semanticColors.wash),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_car),
                            contentDescription = null,
                            tint = semanticColors.action,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.home_empty_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.vehicle_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.home_empty_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = viewModel::addVehicle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("vehicleAddButton"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_plus),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.vehicle_add),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Text(
                        text = stringResource(R.string.welcome_local_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("welcomePrivacyNote"),
                    )
                }
            }

            // Restore from File Card
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = VehicleLogShapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        stringResource(R.string.home_empty_backup_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.home_empty_backup_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (onOpenSettings != null) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("homeRestoreBackup"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_restore),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.backup_restore),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
        else -> {
            if (!state.managingList) SectionHeading(R.string.vehicle_list_title)
            for (vehicle in vehicles) {
                val photoBitmap = rememberVehiclePhoto(vehicle.photoUri, maxDimension = 768)
                OutlinedCard(
                    onClick = { viewModel.editVehicle(vehicle) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicleCard:${vehicle.id}"),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        if (photoBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(124.dp)
                                    .background(semanticColors.wash),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    bitmap = photoBitmap,
                                    contentDescription = stringResource(R.string.vehicle_photo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (photoBitmap == null) {
                                    org.unishiasy.vehiclelog.ui.components.CircularIconBadge(
                                        painter = painterResource(R.drawable.ic_car),
                                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                        iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(44.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = vehicle.displayLabel,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            textDirection = TextDirection.ContentOrRtl,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val calendar = when (vehicle.productionYearCalendar) {
                                        "solar_hijri" -> R.string.vehicle_solar_hijri
                                        "gregorian" -> R.string.vehicle_gregorian
                                        else -> null
                                    }
                                    val metaParts = buildList {
                                        if (vehicle.productionYear != null && calendar != null) {
                                            add(
                                                stringResource(
                                                    R.string.vehicle_year_summary,
                                                    vehicle.productionYear.toLocaleYear(LocalAppLanguage.current),
                                                    stringResource(calendar),
                                                ),
                                            )
                                        }
                                        vehicle.tankCapacityMl?.let { capacity ->
                                            val language = LocalAppLanguage.current
                                            val plain = java.math.BigDecimal.valueOf(capacity, 3)
                                                .stripTrailingZeros().toPlainString()
                                            val liters = if (language == AppLanguage.PERSIAN) {
                                                AppFormatters.formatDigits(plain.replace('.', '٫'), language)
                                            } else {
                                                plain
                                            }
                                            add(stringResource(R.string.vehicle_tank_capacity_summary, liters))
                                        }
                                        add(
                                            stringResource(
                                                if (vehicle.isBiFuel) R.string.vehicle_fuel_bifuel_badge
                                                else R.string.vehicle_fuel_gasoline_badge,
                                            ),
                                        )
                                    }
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (openLedger != null) {
                                    TextButton(
                                        onClick = { openLedger(vehicle) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ledger_open, "\u2068${vehicle.displayLabel}\u2069"),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                TextButton(
                                    onClick = { viewModel.editVehicle(vehicle) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("vehicleCardEdit:${vehicle.id}"),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_edit),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.home_edit_vehicle_short),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Button(
                onClick = viewModel::addVehicle,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("vehicleAddButton"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.vehicle_add))
            }
        }
    }
}

@Composable
private fun VehicleForm(draft: VehicleDraft, state: VehicleUiState, viewModel: VehicleViewModel) {
    val input = draft.input
    val year = input.productionYear.orEmpty()
    val invalid = (state.saveResult as? VehicleSaveResult.InvalidInput)?.reason
    val nameError = invalid == VehicleInputError.BlankDisplayLabel
    val yearError = when {
        invalid == VehicleInputError.MalformedProductionYear -> R.string.vehicle_year_invalid
        invalid == VehicleInputError.YearAndCalendarMustBePaired && year.isBlank() ->
            R.string.vehicle_year_required
        else -> null
    }
    val calendarError = invalid == VehicleInputError.UnsupportedYearCalendar ||
        (invalid == VehicleInputError.YearAndCalendarMustBePaired && year.isNotBlank())
    val enabled = !state.saving && !state.deleting && !state.importingPhoto
    val focusManager = LocalFocusManager.current
    val nameField = remember { BringIntoViewRequester() }
    LaunchedEffect(nameError) {
        if (nameError) nameField.bringIntoView()
    }
    OutlinedTextField(
        value = input.displayLabel,
        onValueChange = { label -> viewModel.changeInput { it.copy(displayLabel = label) } },
        label = { Text(stringResource(R.string.vehicle_name)) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.ContentOrRtl),
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(nameField).testTag("vehicleName"),
        shape = VehicleLogShapes.medium,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { viewModel.save() }),
        isError = nameError,
        supportingText = if (nameError) ({ ErrorText(R.string.vehicle_name_required) }) else null,
    )
    SectionHeading(R.string.vehicle_optional_details)
    val catalog = state.catalog
    if (catalog != null) {
        var pickerOpen by rememberSaveable { mutableStateOf(false) }
        OutlinedButton(
            onClick = { pickerOpen = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = VehicleLogShapes.medium,
        ) {
            Text(stringResource(R.string.vehicle_catalog_select))
        }
        if (pickerOpen && enabled) {
            VehicleCatalogPicker(catalog, onClose = { pickerOpen = false }) { entry ->
                viewModel.selectCatalogEntry(entry)
                pickerOpen = false
            }
        }
    }
    var yearPickerOpen by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = year,
        onValueChange = { newYear ->
            viewModel.changeInput {
                it.copy(
                    productionYear = newYear,
                    productionYearCalendar = it.productionYearCalendar.takeIf { newYear.isNotBlank() },
                )
            }
        },
        label = { Text(stringResource(R.string.vehicle_year)) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
        modifier = Modifier.fillMaxWidth().testTag("vehicleYear"),
        shape = VehicleLogShapes.medium,
        enabled = enabled,
        singleLine = true,
        visualTransformation = numericVisualTransformation(LocalAppLanguage.current),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        trailingIcon = {
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    yearPickerOpen = true
                },
                enabled = enabled,
                modifier = Modifier.size(48.dp).testTag("vehicleModelPickerOpen"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = stringResource(R.string.vehicle_choose_model),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
        isError = yearError != null,
        supportingText = if (yearError != null) ({ ErrorText(yearError) }) else null,
    )
    if (yearPickerOpen) {
        val language = LocalAppLanguage.current
        VehicleModelPicker(input, onDismiss = { yearPickerOpen = false }) { selectedYear, calendar ->
            viewModel.changeInput {
                it.copy(productionYear = selectedYear.toLocaleYear(language), productionYearCalendar = calendar)
            }
            yearPickerOpen = false
        }
    }
    if (year.isNotBlank()) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.vehicle_year_calendar), style = MaterialTheme.typography.titleMedium)
            CalendarOption(
                R.string.vehicle_solar_hijri,
                selected = input.productionYearCalendar == "solar_hijri",
                enabled = enabled,
                onClick = { viewModel.changeInput { it.copy(productionYearCalendar = "solar_hijri") } },
            )
            CalendarOption(
                R.string.vehicle_gregorian,
                selected = input.productionYearCalendar == "gregorian",
                enabled = enabled,
                onClick = { viewModel.changeInput { it.copy(productionYearCalendar = "gregorian") } },
            )
            if (calendarError) ErrorText(R.string.vehicle_calendar_required)
        }
    }
    VehiclePhoto(input.photoUri)
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.importDraftPhoto { VehiclePhotoStorage.importPhoto(context, uri) }
        }
    }
    OutlinedButton(
        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(stringResource(if (input.photoUri == null) R.string.vehicle_photo_select else R.string.vehicle_photo_replace))
    }
    if (input.photoUri != null) {
        TextButton(
            onClick = { viewModel.setDraftPhoto(null) },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.vehicle_photo_remove)) }
    }
    if (state.photoError) ErrorText(R.string.vehicle_photo_error)
    val capacityError = invalid == VehicleInputError.InvalidTankCapacity
    OutlinedTextField(
        value = input.tankCapacityLiters,
        onValueChange = { liters -> viewModel.changeInput { it.copy(tankCapacityLiters = liters) } },
        label = { Text(stringResource(R.string.vehicle_tank_capacity)) },
        modifier = Modifier.fillMaxWidth().testTag("vehicleTankCapacity"),
        shape = VehicleLogShapes.medium,
        enabled = enabled,
        singleLine = true,
        visualTransformation = numericVisualTransformation(LocalAppLanguage.current),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = capacityError,
        supportingText = if (capacityError) ({ ErrorText(R.string.vehicle_tank_capacity_invalid) }) else null,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.vehicle_bi_fuel_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.vehicle_bi_fuel_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            androidx.compose.material3.Switch(
                checked = input.isBiFuel,
                onCheckedChange = { checked -> viewModel.changeInput { it.copy(isBiFuel = checked) } },
                enabled = enabled,
                modifier = Modifier.testTag("vehicleBiFuelSwitch"),
            )
        }
    }
    if (draft.id == null) {
        OutlinedTextField(
            value = input.initialOdometerKm,
            onValueChange = { km -> viewModel.changeInput { it.copy(initialOdometerKm = km) } },
            label = { Text(stringResource(R.string.vehicle_initial_odometer)) },
            supportingText = {
                Text(
                    text = stringResource(R.string.vehicle_initial_odometer_hint),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("vehicleInitialOdometer"),
            shape = VehicleLogShapes.medium,
            enabled = enabled,
            singleLine = true,
            visualTransformation = numericVisualTransformation(LocalAppLanguage.current),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
    when (state.saveResult) {
        VehicleSaveResult.NotFound -> ErrorText(R.string.vehicle_not_found)
        VehicleSaveResult.StorageFailure -> ErrorText(R.string.vehicle_save_failed)
        else -> Unit
    }
    if (draft.id != null) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = viewModel::requestDeleteDraftVehicle,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("vehicleDeleteButton"),
            shape = VehicleLogShapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text(stringResource(if (state.deleting) R.string.vehicle_deleting else R.string.vehicle_delete))
        }
        Spacer(Modifier.height(24.dp))
    }
    if (state.pendingDeleteConfirmation && draft.id != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDeleteDraftVehicle,
            title = { Text(stringResource(R.string.vehicle_delete_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.vehicle_delete_confirm_body,
                        input.displayLabel.ifBlank { "—" },
                    ),
                )
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::cancelDeleteDraftVehicle,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("vehicleDeleteCancel"),
                ) {
                    Text(stringResource(R.string.date_picker_close))
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmDeleteDraftVehicle,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("vehicleDeleteConfirm"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.vehicle_delete_confirm_action))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VehicleCatalogPicker(
    catalog: VehicleCatalog,
    onClose: () -> Unit,
    onSelect: (VehicleCatalogEntry) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedManufacturer by rememberSaveable { mutableStateOf<String?>(null) }
    val manufacturers = catalog.manufacturers
    val results = remember(catalog, query, selectedManufacturer) {
        catalog.search(query, selectedManufacturer)
    }
    val language = LocalAppLanguage.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vehicle_catalog_select),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.vehicle_catalog_close))
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.vehicle_catalog_search)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.vehicle_catalog_clear_search),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth().testTag("vehicleCatalogQuery"),
                shape = VehicleLogShapes.medium,
                singleLine = true,
            )

            if (manufacturers.size > 1) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().testTag("vehicleCatalogBrands"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item(key = "__all__") {
                        FilterChip(
                            selected = selectedManufacturer == null,
                            onClick = { selectedManufacturer = null },
                            label = { Text(stringResource(R.string.vehicle_catalog_all_brands)) },
                        )
                    }
                    items(manufacturers, key = { it }) { brand ->
                        FilterChip(
                            selected = selectedManufacturer == brand,
                            onClick = {
                                selectedManufacturer = if (selectedManufacturer == brand) null else brand
                            },
                            label = { Text(brand) },
                        )
                    }
                }
            }

            if (results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.vehicle_catalog_no_matches),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = stringResource(
                        R.string.vehicle_catalog_results_count,
                        AppFormatters.formatDigits(results.size.toString(), language),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(results, key = { it.key }) { entry ->
                        Surface(
                            onClick = { onSelect(entry) },
                            shape = VehicleLogShapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = entry.shortDisplayLabel,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (!entry.model.contains(entry.manufacturer)) {
                                        Text(
                                            text = entry.manufacturer,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                entry.tankCapacityLiters?.let { liters ->
                                    val plain = java.math.BigDecimal.valueOf(liters)
                                        .stripTrailingZeros().toPlainString()
                                    val formatted = if (language == AppLanguage.PERSIAN) {
                                        AppFormatters.formatDigits(plain.replace('.', '٫'), language)
                                    } else {
                                        plain
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_fuel),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.vehicle_tank_capacity_summary, formatted),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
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

private const val lastVehicleModelYear = 9999

@Composable
private fun VehicleModelPicker(
    input: VehicleInput,
    onDismiss: () -> Unit,
    onSelect: (Int, String) -> Unit,
) {
    val defaultCalendarSystem = LocalCalendarSystem.current
    var calendar by rememberSaveable {
        mutableStateOf(
            input.productionYearCalendar
                ?: if (defaultCalendarSystem == CalendarSystem.GREGORIAN) "gregorian" else "solar_hijri",
        )
    }
    val today = remember { JalaliDates.captureDefaultDate(Clock.systemUTC()) }
    val currentYear = if (calendar == "solar_hijri") {
        JalaliDates.monthOf(today)?.year ?: JalaliDates.firstSupportedYear
    } else {
        today.year
    }
    // Only the stored calendar can supply the initial year. Other calendars start near today.
    val startYear = input.productionYear?.normalizeInputDigits()?.toIntOrNull()
        ?.takeIf { calendar == input.productionYearCalendar && it in 1..lastVehicleModelYear }
        ?: currentYear

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("vehicleModelPicker"),
        title = { Text(stringResource(R.string.vehicle_choose_model)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.selectableGroup()) {
                    CalendarOption(
                        R.string.vehicle_solar_hijri, selected = calendar == "solar_hijri", enabled = true,
                        onClick = { calendar = "solar_hijri" },
                    )
                    CalendarOption(
                        R.string.vehicle_gregorian, selected = calendar == "gregorian", enabled = true,
                        onClick = { calendar = "gregorian" },
                    )
                }
                key(calendar) {
                    LazyColumn(
                        modifier = Modifier.height(224.dp).testTag("vehicleModelYears"),
                        state = rememberLazyListState(lastVehicleModelYear - startYear),
                    ) {
                        items(lastVehicleModelYear, key = { lastVehicleModelYear - it }) { index ->
                            val year = lastVehicleModelYear - index
                            TextButton(
                                onClick = { onSelect(year, calendar) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .testTag("vehicleModelYear:$year"),
                            ) { Text(year.toLocaleYear(LocalAppLanguage.current)) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.date_picker_close)) }
        },
    )
}

@Composable
private fun CalendarOption(
    @StringRes labelRes: Int,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Text(stringResource(labelRes), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SectionHeading(@StringRes textRes: Int) {
    Text(
        stringResource(textRes),
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
private fun ErrorText(@StringRes textRes: Int) {
    Text(
        stringResource(textRes),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

fun Int?.toLocaleYear(language: AppLanguage): String =
    this?.let { AppFormatters.formatDigits(it, language) }.orEmpty()

fun Int?.toPersianYear(): String = this?.toString().orEmpty().withPersianDigits()
