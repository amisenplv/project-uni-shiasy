package org.unishiasy.vehiclelog.ui.reminders

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.unishiasy.vehiclelog.reminders.ReminderNotifications
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.components.LedgerFilterChip
import org.unishiasy.vehiclelog.data.ReminderProgress
import org.unishiasy.vehiclelog.data.ReminderState
import org.unishiasy.vehiclelog.data.ReminderUrgency
import org.unishiasy.vehiclelog.data.local.ReminderEntity
import org.unishiasy.vehiclelog.data.local.VehicleEntity
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.JalaliDates
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.ui.components.numericVisualTransformation
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.ui.components.DismissibleHeading
import org.unishiasy.vehiclelog.ui.components.HeaderCloseButton
import org.unishiasy.vehiclelog.ui.components.LedgerFabContentClearance
import org.unishiasy.vehiclelog.ui.components.LedgerFab
import org.unishiasy.vehiclelog.ui.components.EmptyStateCard
import org.unishiasy.vehiclelog.ui.components.FarmoonSnackbarHost
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.SkeletonCard
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import org.unishiasy.vehiclelog.ui.components.JalaliDatePickerDialog
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.SheetShape
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RemindersScreen(
    vehicle: VehicleEntity,
    state: RemindersUiState,
    viewModel: RemindersViewModel,
    notificationOptions: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit = {},
    newReminderRequestCount: Int = 0,
    onNewReminder: () -> Unit = {},
    reminderNotifications: ReminderNotifications? = null,
    onReconcileNotifications: () -> Unit = {},
    onLogExpense: ((ReminderEntity) -> Unit)? = null,
) {
    val context = LocalContext.current
    val notifScope = rememberCoroutineScope()
    val semanticColors = LocalVehicleLogSemanticColors.current
    var showNotifPermissionRationale by rememberSaveable { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        onReconcileNotifications()
    }
    val list = state.list.takeIf { state.observedVehicleId == vehicle.id }
    val dueReminders = list?.due.orEmpty()
    val dueIds = dueReminders.mapTo(hashSetOf()) { it.id }
    val upcomingReminders = list?.rows.orEmpty().filter { it.state == ReminderState.Active.key && it.id !in dueIds }
    val closedReminders = list?.rows.orEmpty().filter { it.state != ReminderState.Active.key }
    val completedReminder = state.lastCompletedForRecurring
    val completionKey = completedReminder?.let { "completion:${it.id}" }
    val listState = rememberLazyListState()
    val titleFocusRequester = remember { FocusRequester() }
    var pendingCancelId by rememberSaveable { mutableStateOf<String?>(null) }
    var handledCreateRequest by remember { mutableIntStateOf(newReminderRequestCount) }
    var showReminderSheet by rememberSaveable { mutableStateOf(false) }
    var showClosedReminders by rememberSaveable { mutableStateOf(false) }
    var showQuickPresets by rememberSaveable { mutableStateOf(false) }
    val showReminderFab = !showReminderSheet && !state.writing

    LaunchedEffect(newReminderRequestCount) {
        if (newReminderRequestCount != handledCreateRequest) {
            handledCreateRequest = newReminderRequestCount
            showReminderSheet = true
        }
    }

    LaunchedEffect(state.draft.editing) {
        if (state.draft.editing) showReminderSheet = true
    }

    LaunchedEffect(state.writing, state.message) {
        if (!state.writing && (state.message == ReminderMessage.Created || state.message == ReminderMessage.Updated)) {
            showReminderSheet = false
        }
        if (!state.writing && state.message == ReminderMessage.Created && reminderNotifications != null) {
            val needsPrompt = !reminderNotifications.hasShownContextualPrompt() &&
                (!reminderNotifications.optedIn() || !reminderNotifications.systemAllowsNotifications())
            if (needsPrompt) {
                showNotifPermissionRationale = true
            }
        }
    }

    if (showNotifPermissionRationale && reminderNotifications != null) {
        AlertDialog(
            onDismissRequest = {
                reminderNotifications.markContextualPromptShown()
                showNotifPermissionRationale = false
            },
            modifier = Modifier.testTag("reminderNotifRationaleDialog"),
            title = {
                Text(
                    text = stringResource(R.string.reminder_notif_rationale_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.reminder_notif_rationale_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        reminderNotifications.markContextualPromptShown()
                        showNotifPermissionRationale = false
                        notifScope.launch {
                            val saved = reminderNotifications.setOptedIn(true)
                            if (saved && Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (saved) {
                                onReconcileNotifications()
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("reminderNotifRationaleConfirm"),
                    shape = VehicleLogShapes.medium,
                ) {
                    Text(stringResource(R.string.reminder_notif_rationale_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        reminderNotifications.markContextualPromptShown()
                        showNotifPermissionRationale = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("reminderNotifRationaleDismiss"),
                ) {
                    Text(stringResource(R.string.reminder_notif_rationale_dismiss))
                }
            },
        )
    }

    var lastAutoScrolledCompletionKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(completionKey, dueReminders.isEmpty()) {
        if (completionKey == null) {
            lastAutoScrolledCompletionKey = null
        } else if (dueReminders.isEmpty() && lastAutoScrolledCompletionKey != completionKey) {
            lastAutoScrolledCompletionKey = completionKey
            listState.scrollToItem(0)
        }
    }

    val reminderContent: @Composable (ReminderEntity, Boolean, Modifier) -> Unit = { reminder, due, modifier ->
        ReminderCard(
            modifier = modifier,
            reminder = reminder,
            due = due,
            mileageMissing = list?.mileage == null,
            currentMileage = list?.mileage,
            progress = list?.progressById?.get(reminder.id),
            today = list?.today,
            state = state,
            viewModel = viewModel,
            onEdit = {
                viewModel.startEditing(reminder)
                showReminderSheet = true
            },
            onRequestCancel = { pendingCancelId = reminder.id },
        )
    }

    pendingCancelId?.let { cancelId ->
        val cancelTarget = list?.rows?.firstOrNull { it.id == cancelId }
        if (cancelTarget != null) {
            AlertDialog(
                onDismissRequest = { if (!state.writing) pendingCancelId = null },
                title = {
                    DismissibleHeading(
                        title = stringResource(R.string.reminder_cancel_confirm_title),
                        onClose = { pendingCancelId = null },
                        closeModifier = Modifier.testTag("reminderDismissCancel"),
                        closeEnabled = !state.writing,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                },
                text = {
                    Text(
                        stringResource(R.string.reminder_cancel_confirm_body, "\u2068${cancelTarget.title}\u2069"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.finish(UUID.fromString(cancelId), complete = false)
                            pendingCancelId = null
                        },
                        enabled = !state.writing,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("reminderConfirmCancel"),
                        shape = VehicleLogShapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Text(stringResource(R.string.reminder_cancel_confirm_action))
                    }
                },
            )
        }
    }

    if (showReminderSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                if (!state.writing) {
                    showReminderSheet = false
                    viewModel.cancelEditing()
                }
            },
            sheetState = sheetState,
            sheetGesturesEnabled = !state.writing,
            properties = ModalBottomSheetProperties(
                shouldDismissOnBackPress = !state.writing,
                shouldDismissOnClickOutside = !state.writing,
            ),
            shape = SheetShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.testTag("reminderFormSheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    HeaderCloseButton(
                        onClose = {
                            showReminderSheet = false
                            viewModel.cancelEditing()
                        },
                        modifier = Modifier.testTag("reminderSheetClose"),
                        enabled = !state.writing,
                    )
                }
                ReminderForm(
                    state = state,
                    viewModel = viewModel,
                    currentMileage = list?.mileage,
                    mileageKnownMissing = list != null && list.mileage == null,
                    titleFocusRequester = titleFocusRequester,
                )
                LaunchedEffect(Unit) {
                    titleFocusRequester.requestFocus()
                }
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val transientReminderMessage = if (state.actionId == null && !showReminderSheet) state.message else null
    val transientReminderText = transientReminderMessage?.let { message ->
        stringResource(
            when (message) {
                ReminderMessage.Created -> R.string.reminder_created
                ReminderMessage.Updated -> R.string.reminder_updated
                ReminderMessage.Completed -> R.string.reminder_completed
                ReminderMessage.Canceled -> R.string.reminder_canceled
                ReminderMessage.Failed -> R.string.reminder_write_failed
                ReminderMessage.NoActiveReminder -> R.string.reminder_no_longer_active
            },
        )
    }
    LaunchedEffect(transientReminderMessage, transientReminderText) {
        val text = transientReminderText
        if (transientReminderMessage != null && text != null) {
            try {
                snackbarHostState.showSnackbar(
                    message = text,
                    duration = SnackbarDuration.Short,
                )
            } finally {
                viewModel.clearMessage()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = {
            FarmoonSnackbarHost(
                hostState = snackbarHostState,
                snackbarTestTag = "reminderMessage",
                isError = transientReminderMessage == ReminderMessage.Failed,
            )
        },
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.reminders_title),
                subtitleVehicle = vehicle,
                onBack = viewModel::back,
                backEnabled = !state.writing,
                backModifier = Modifier.testTag("remindersBack"),
                actions = {
                    if (state.draft.editing) {
                        HeaderCloseButton(
                            onClose = viewModel::cancelEditing,
                            modifier = Modifier.testTag("reminderCancelEdit"),
                            enabled = !state.writing,
                        )
                    }
                },
            )
        },
        bottomBar = bottomBar,
        floatingActionButtonPosition = FabPosition.End,
        floatingActionButton = {
            if (showReminderFab) {
                LedgerFab(
                    labelRes = R.string.dock_new_reminder,
                    onClick = {
                        if (state.draft.editing) viewModel.cancelEditing()
                        onNewReminder()
                        showReminderSheet = true
                    },
                    modifier = Modifier.testTag("reminderFab"),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = paddingValues.calculateEndPadding(layoutDirection),
                )
                .consumeWindowInsets(paddingValues)
                .imePadding()
                .testTag("remindersScreen"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = paddingValues.calculateBottomPadding() + 32.dp +
                    if (showReminderFab) 112.dp else 0.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {


            if (dueReminders.isNotEmpty()) {
                item(key = "due-heading") {
                    Text(
                        text = stringResource(R.string.reminders_due_section),
                        modifier = Modifier.testTag("reminderDueSection").semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        color = semanticColors.onWarning,
                    )
                }
                items(dueReminders, key = { it.id }) { reminder ->
                    reminderContent(
                        reminder, true,
                        Modifier.animateItem(fadeInSpec = tween(120), placementSpec = tween(180), fadeOutSpec = tween(100)),
                    )
                }
            }

            if (completedReminder != null) {
                item(key = completionKey) {
                    RecurringNextBanner(
                        completedTitle = completedReminder.title,
                        onScheduleNext = {
                            viewModel.prepareRecurringNext(completedReminder)
                            showReminderSheet = true
                        },
                        onLogExpense = onLogExpense?.let { handler -> { handler(completedReminder) } },
                        onDismiss = viewModel::dismissRecurringPrompt,
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(150), placementSpec = tween(180), fadeOutSpec = tween(100),
                        ),
                    )
                }
            }

            if (upcomingReminders.isNotEmpty()) {
                item(key = "upcoming-heading") {
                    Text(
                        stringResource(R.string.reminders_upcoming_section),
                        modifier = Modifier.testTag("reminders_upcoming_section").semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                items(upcomingReminders, key = { it.id }) { reminder ->
                    reminderContent(reminder, false, Modifier.animateItem(placementSpec = tween(180)))
                }
            }

            // Reminders list status
            when {
                state.observedVehicleId == vehicle.id && state.loadFailed -> {
                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = VehicleLogShapes.large,
                            colors = CardDefaults.outlinedCardColors(containerColor = semanticColors.dangerSurface),
                            border = BorderStroke(1.dp, semanticColors.dangerEdge),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.reminders_load_failed),
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = semanticColors.onDanger,
                                )
                                OutlinedButton(
                                    onClick = viewModel::retry,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = VehicleLogShapes.medium,
                                ) {
                                    Text(stringResource(R.string.vehicle_retry))
                                }
                            }
                        }
                    }
                }
                list == null -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.reminders_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            SkeletonCard(lineCount = 2)
                            SkeletonCard(lineCount = 2)
                        }
                    }
                }
                list.rows.isEmpty() -> {
                    item {
                        EmptyStateCard(
                            iconRes = R.drawable.ic_bell,
                            message = stringResource(R.string.reminders_empty),
                            actionLabel = stringResource(R.string.empty_cta_add_first_reminder),
                            actionTestTag = "remindersEmptyAdd",
                            onAction = {
                                if (state.draft.editing) viewModel.cancelEditing()
                                onNewReminder()
                                showReminderSheet = true
                            },
                        )
                    }
                    item(key = "reminders_quick_presets") {
                        QuickReminderPresetsCard(
                            onSelectPreset = { title, months, intervalKm ->
                                viewModel.preparePreset(title, months, intervalKm)
                                onNewReminder()
                                showReminderSheet = true
                            },
                        )
                    }
                }
                else -> {
                    if (dueReminders.isEmpty() && upcomingReminders.isEmpty()) {
                        item(key = "reminders_no_active_empty") {
                            EmptyStateCard(
                                iconRes = R.drawable.ic_bell,
                                message = stringResource(R.string.reminders_empty),
                                actionLabel = stringResource(R.string.empty_cta_add_first_reminder),
                                actionTestTag = "remindersEmptyAdd",
                                onAction = {
                                    if (state.draft.editing) viewModel.cancelEditing()
                                    onNewReminder()
                                    showReminderSheet = true
                                },
                            )
                        }
                    }
                    if (closedReminders.isNotEmpty()) {
                        item(key = "closed-toggle") {
                            OutlinedButton(
                                onClick = { showClosedReminders = !showClosedReminders },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("remindersClosedToggle"),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.reminders_closed_section,
                                        AppFormatters.formatDigits(closedReminders.size, LocalAppLanguage.current),
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    painter = painterResource(
                                        if (showClosedReminders) R.drawable.ic_close else R.drawable.ic_expand_more,
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (showClosedReminders) {
                            items(closedReminders, key = { it.id }) { reminder ->
                                reminderContent(reminder, false, Modifier)
                            }
                        }
                    }
                }
            }

            if (list != null && list.rows.isNotEmpty()) {
                item(key = "presets-toggle") {
                    OutlinedButton(
                        onClick = { showQuickPresets = !showQuickPresets },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("remindersPresetsToggle"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_presets_title),
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(
                                if (showQuickPresets) R.drawable.ic_close else R.drawable.ic_expand_more,
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (showQuickPresets) {
                    item(key = "reminders_quick_presets_expanded") {
                        QuickReminderPresetsCard(
                            onSelectPreset = { title, months, intervalKm ->
                                viewModel.preparePreset(title, months, intervalKm)
                                onNewReminder()
                                showReminderSheet = true
                            },
                        )
                    }
                }
            }

            // Notification controls live exclusively in Settings (single source of truth).
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderForm(
    state: RemindersUiState,
    viewModel: RemindersViewModel,
    currentMileage: Long? = null,
    mileageKnownMissing: Boolean = false,
    titleFocusRequester: FocusRequester = remember { FocusRequester() },
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val draft = state.draft
    val titleError = state.showValidation && draft.title.isBlank()
    val showDate = draft.threshold == ReminderThreshold.Date || draft.threshold == ReminderThreshold.Both
    val showMileage = draft.threshold == ReminderThreshold.Mileage || draft.threshold == ReminderThreshold.Both
    val dateError = state.showValidation && showDate && AppCalendar.parseDateInput(draft.date, calendarSystem) == null
    val mileageError = state.showValidation && showMileage && parseReminderMileage(draft.mileage) == null
    val enabled = !state.writing
    val focusManager = LocalFocusManager.current
    val fontScale = LocalDensity.current.fontScale
    var showDatePicker by rememberSaveable(draft.id) { mutableStateOf(false) }
    val todayLocalDate = viewModel.todayDate()

    if (showDatePicker && showDate) {
        JalaliDatePickerDialog(
            initialDateText = draft.date,
            todayDate = todayLocalDate,
            onSelectDate = { selected ->
                viewModel.edit { it.copy(date = selected) }
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = VehicleLogShapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(if (draft.editing) R.string.reminders_edit else R.string.reminders_new),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = draft.title,
                onValueChange = { value -> viewModel.edit { it.copy(title = value) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(titleFocusRequester)
                    .testTag("reminderTitle"),
                label = { Text(stringResource(R.string.reminder_title_label)) },
                placeholder = {
                    Text(
                        stringResource(R.string.reminder_placeholder_title),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.ContentOrRtl),
                singleLine = true,
                shape = VehicleLogShapes.medium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                enabled = enabled,
                isError = titleError,
                supportingText = if (titleError) ({ Text(stringResource(R.string.reminder_title_required)) }) else null,
            )

            Text(
                text = stringResource(R.string.reminder_threshold_type),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackChips = fontScale >= 1.35f || maxWidth < 360.dp
                val thresholdOptions = listOf(
                    Triple(ReminderThreshold.Date, R.string.reminder_date_type, "reminderDateType"),
                    Triple(ReminderThreshold.Mileage, R.string.reminder_mileage_type, "reminderMileageType"),
                    Triple(ReminderThreshold.Both, R.string.reminder_both_type, "reminderBothType"),
                )
                if (stackChips) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((type, labelRes, tag) in thresholdOptions) {
                            val isSelected = draft.threshold == type
                            LedgerFilterChip(
                                selected = isSelected,
                                onClick = { viewModel.edit { it.copy(threshold = type) } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag(tag),
                                enabled = enabled,
                                shape = VehicleLogShapes.medium,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                label = {
                                    Text(
                                        text = stringResource(labelRes),
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for ((type, labelRes, tag) in thresholdOptions) {
                            val isSelected = draft.threshold == type
                            LedgerFilterChip(
                                selected = isSelected,
                                onClick = { viewModel.edit { it.copy(threshold = type) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(tag),
                                enabled = enabled,
                                shape = VehicleLogShapes.medium,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                label = {
                                    Text(
                                        text = stringResource(labelRes),
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            if (draft.threshold == ReminderThreshold.Both) {
                Text(
                    text = stringResource(R.string.reminder_both_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (showDate) {
                OutlinedTextField(
                    value = draft.date,
                    onValueChange = { value -> viewModel.edit { it.copy(date = value) } },
                    modifier = Modifier.fillMaxWidth().testTag("reminderDate"),
                    label = { Text(stringResource(R.string.reminder_date_label)) },
                    placeholder = {
                        Text(
                            stringResource(R.string.reminder_placeholder_date),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                    visualTransformation = numericVisualTransformation(language),
                    singleLine = true,
                    shape = VehicleLogShapes.medium,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    enabled = enabled,
                    isError = dateError,
                    trailingIcon = {
                        IconButton(
                            onClick = { showDatePicker = true },
                            enabled = enabled,
                            modifier = Modifier.size(48.dp).testTag("reminderDatePickerOpen"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_calendar),
                                contentDescription = stringResource(R.string.date_picker_open),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    supportingText = {
                        Text(
                            stringResource(
                                if (dateError) R.string.reminder_date_invalid else R.string.reminder_date_hint,
                            ),
                        )
                    },
                )

                val baseDateStr = todayLocalDate.toString()
                val presets = listOf(
                    Triple(1, R.string.date_chip_plus_1m, "reminderQuick1m"),
                    Triple(3, R.string.date_chip_plus_3m, "reminderQuick3m"),
                    Triple(6, R.string.date_chip_plus_6m, "reminderQuick6m"),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for ((months, labelRes, tag) in presets) {
                        val targetGregorian = AppCalendar.addMonths(baseDateStr, months, calendarSystem)
                        val targetFormatted = targetGregorian?.let {
                            AppCalendar.formatDateInput(it, calendarSystem, language)
                        }
                        if (targetFormatted != null) {
                            LedgerFilterChip(
                                selected = draft.date.trim() == targetFormatted,
                                onClick = { viewModel.edit { it.copy(date = targetFormatted, repeatMonths = months) } },
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
                                shape = VehicleLogShapes.medium,
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }
            }

            if (showMileage) {
                OutlinedTextField(
                    value = draft.mileage,
                    onValueChange = { value -> viewModel.edit { it.copy(mileage = value) } },
                    modifier = Modifier.fillMaxWidth().testTag("reminderMileage"),
                    label = { Text(stringResource(R.string.reminder_mileage_label)) },
                    placeholder = {
                        Text(
                            stringResource(R.string.reminder_placeholder_mileage),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                    visualTransformation = numericVisualTransformation(language),
                    singleLine = true,
                    shape = VehicleLogShapes.medium,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    enabled = enabled,
                    isError = mileageError,
                    supportingText = {
                        Text(
                            stringResource(
                                if (mileageError) R.string.reminder_mileage_invalid else R.string.reminder_mileage_hint,
                            ),
                        )
                    },
                )

                if (mileageKnownMissing) {
                    Text(
                        text = stringResource(R.string.reminder_missing_mileage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (currentMileage != null) {
                    Text(
                        text = stringResource(
                            R.string.ledger_mileage_reference,
                            "\u2066${AppFormatters.formatDigits(currentMileage, language)}\u2069",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Auto-Recurrence toggle & intervals
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = VehicleLogShapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(enabled = enabled) {
                                viewModel.edit { it.copy(repeatEnabled = !it.repeatEnabled) }
                            }
                            .testTag("reminderRepeatToggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.reminder_repeat_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.reminder_repeat_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = draft.repeatEnabled,
                            onCheckedChange = { checked ->
                                viewModel.edit { it.copy(repeatEnabled = checked) }
                            },
                            enabled = enabled,
                        )
                    }
                    AnimatedVisibility(visible = draft.repeatEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (showDate) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    for (months in listOf(3, 6, 12)) {
                                        LedgerFilterChip(
                                            selected = draft.repeatMonths == months,
                                            onClick = { viewModel.edit { it.copy(repeatMonths = months) } },
                                            enabled = enabled,
                                            modifier = Modifier.heightIn(min = 44.dp).testTag("reminderRepeatMonths:$months"),
                                            shape = VehicleLogShapes.medium,
                                            label = {
                                                Text(
                                                    stringResource(
                                                        R.string.reminder_repeat_every_months,
                                                        AppFormatters.formatDigits(months, language),
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                            if (showMileage) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    for (km in listOf(5_000L, 10_000L, 20_000L)) {
                                        LedgerFilterChip(
                                            selected = draft.repeatKm == km,
                                            onClick = { viewModel.edit { it.copy(repeatKm = km) } },
                                            enabled = enabled,
                                            modifier = Modifier.heightIn(min = 44.dp).testTag("reminderRepeatKm:$km"),
                                            shape = VehicleLogShapes.medium,
                                            label = {
                                                Text(
                                                    stringResource(
                                                        R.string.reminder_repeat_every_km,
                                                        AppFormatters.formatDigits(km, language),
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = viewModel::save,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("reminderSave"),
                enabled = enabled,
                shape = VehicleLogShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(
                        when {
                            state.writing -> R.string.reminder_saving
                            draft.editing -> R.string.reminder_save_edit
                            else -> R.string.reminder_save
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }

            if (state.actionId == null) {
                state.message?.let { ReminderFeedback(it) }
            }
        }
    }
}

@Composable
private fun RecurringNextBanner(
    completedTitle: String,
    onScheduleNext: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onLogExpense: (() -> Unit)? = null,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val fontScale = LocalDensity.current.fontScale
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("reminderRecurringBanner"),
        shape = VehicleLogShapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = semanticColors.successSurface),
        border = BorderStroke(1.dp, semanticColors.successEdge),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.reminder_recurring_prompt, "\u2068$completedTitle\u2069"),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = semanticColors.onSuccess,
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stack = fontScale >= 1.35f || maxWidth < 340.dp
                if (stack) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onScheduleNext,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reminderRecurringNext"),
                            shape = VehicleLogShapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Text(stringResource(R.string.reminder_recurring_next))
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reminderRecurringDismiss"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.reminder_recurring_dismiss))
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onScheduleNext,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("reminderRecurringNext"),
                            shape = VehicleLogShapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Text(stringResource(R.string.reminder_recurring_next))
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("reminderRecurringDismiss"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.reminder_recurring_dismiss))
                        }
                    }
                }
            }
            if (onLogExpense != null) {
                OutlinedButton(
                    onClick = onLogExpense,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reminderRecurringLogExpense"),
                    shape = VehicleLogShapes.medium,
                ) {
                    Text(stringResource(R.string.reminder_recurring_log_expense))
                }
            }
        }
    }
}

@Composable
private fun ReminderFeedback(message: ReminderMessage) {
    val label = when (message) {
        ReminderMessage.Created -> R.string.reminder_created
        ReminderMessage.Updated -> R.string.reminder_updated
        ReminderMessage.Completed -> R.string.reminder_completed
        ReminderMessage.Canceled -> R.string.reminder_canceled
        ReminderMessage.Failed -> R.string.reminder_write_failed
        ReminderMessage.NoActiveReminder -> R.string.reminder_no_longer_active
    }
    Text(
        text = stringResource(label),
        modifier = Modifier
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("reminderMessage"),
        color = if (message == ReminderMessage.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
    )
}

@Composable
internal fun ReminderThresholdText(reminder: ReminderEntity) {
    val language = LocalAppLanguage.current
    val calendarSystem = LocalCalendarSystem.current
    val date = reminder.dueOn
    val kilometers = reminder.dueKilometers
    val dateLabel = date?.let {
        stringResource(
            R.string.reminder_date_summary,
            AppCalendar.formatDate(it, calendarSystem, language).orEmpty(),
        )
    }
    val kmLabel = kilometers?.let {
        stringResource(R.string.reminder_mileage_summary, "\u2066${it.toLocaleGroupedDigits(language)}\u2069")
    }
    val label = listOfNotNull(dateLabel, kmLabel).joinToString(" · ")
    if (label.isEmpty()) return
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    due: Boolean,
    mileageMissing: Boolean,
    currentMileage: Long?,
    progress: ReminderProgress?,
    today: LocalDate?,
    state: RemindersUiState,
    viewModel: RemindersViewModel,
    onEdit: () -> Unit,
    onRequestCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val active = reminder.state == ReminderState.Active.key
    val isApproaching = active && !due && progress?.urgency == ReminderUrgency.APPROACHING
    val statusText = when {
        due -> R.string.reminder_status_due
        active -> R.string.reminder_status_pending
        reminder.state == ReminderState.Completed.key -> R.string.reminder_status_completed
        else -> R.string.reminder_status_canceled
    }

    val completed = reminder.state == ReminderState.Completed.key
    val statusSurface = when {
        due -> semanticColors.dueSurface
        isApproaching -> semanticColors.warningSurface
        active -> semanticColors.wash
        completed -> semanticColors.successSurface
        else -> semanticColors.wash
    }
    val statusInk = when {
        due -> semanticColors.onDue
        isApproaching -> semanticColors.onWarning
        active -> semanticColors.urgencyNormal
        completed -> semanticColors.onSuccess
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor = when {
        due -> semanticColors.dueSurface
        active -> MaterialTheme.colorScheme.surface
        else -> semanticColors.wash
    }
    val borderColor = when {
        due -> semanticColors.dueEdge
        isApproaching -> semanticColors.warningEdge
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reminder:${reminder.id}"),
        shape = VehicleLogShapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    reminder.title,
                    modifier = Modifier.padding(end = 12.dp),
                    style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.ContentOrRtl),
                    color = if (due) semanticColors.onDue else MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = VehicleLogShapes.small,
                    color = statusSurface,
                ) {
                    Text(
                        stringResource(statusText),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = statusInk,
                    )
                }
            }

            ReminderThresholdText(reminder)

            val remainingKm = if (active && !due && reminder.dueKilometers != null && currentMileage != null) {
                (reminder.dueKilometers - currentMileage).takeIf { it >= 0L }
            } else {
                null
            }
            val remainingDays = if (active && !due && reminder.dueOn != null && today != null) {
                remember(reminder.dueOn, today) {
                    JalaliDates.parseGregorian(reminder.dueOn)?.let { ChronoUnit.DAYS.between(today, it) }
                }?.takeIf { it > 0L }
            } else {
                null
            }

            if (active && (remainingKm != null || remainingDays != null || progress != null)) {
                val progressColor = when (progress?.urgency) {
                    ReminderUrgency.DUE -> semanticColors.urgencyDue
                    ReminderUrgency.APPROACHING -> semanticColors.urgencyApproaching
                    else -> semanticColors.urgencyNormal
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (remainingKm != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isApproaching) semanticColors.warningSurface else semanticColors.wash,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.reminders_remaining_km,
                                        remainingKm.toLocaleGroupedDigits(LocalAppLanguage.current),
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (isApproaching) semanticColors.onWarning else semanticColors.urgencyNormal,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .testTag("reminders_remaining_km"),
                                )
                            }
                        } else if (remainingDays != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isApproaching) semanticColors.warningSurface else semanticColors.wash,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.reminders_remaining_days,
                                        remainingDays.toLocaleGroupedDigits(LocalAppLanguage.current),
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (isApproaching) semanticColors.onWarning else semanticColors.urgencyNormal,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                        .testTag("reminders_remaining_days"),
                                )
                            }
                        } else if (progress != null) {
                            val urgencyLabel = stringResource(
                                when (progress.urgency) {
                                    ReminderUrgency.DUE -> R.string.reminders_urgency_due
                                    ReminderUrgency.APPROACHING -> R.string.reminders_urgency_approaching
                                    ReminderUrgency.NORMAL -> R.string.reminders_urgency_normal
                                },
                            )
                            Text(
                                text = urgencyLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = progressColor,
                            )
                        }

                        if (progress != null) {
                            val percentDigits = AppFormatters.formatDigits(progress.percent, LocalAppLanguage.current)
                            val urgencyLabel = stringResource(
                                when (progress.urgency) {
                                    ReminderUrgency.DUE -> R.string.reminders_urgency_due
                                    ReminderUrgency.APPROACHING -> R.string.reminders_urgency_approaching
                                    ReminderUrgency.NORMAL -> R.string.reminders_urgency_normal
                                },
                            )
                            val label = if (remainingKm != null || remainingDays != null) {
                                "$urgencyLabel · ${stringResource(R.string.reminders_progress_percent, percentDigits)}"
                            } else {
                                stringResource(R.string.reminders_progress_percent, percentDigits)
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = progressColor,
                            )
                        }
                    }

                    if (progress != null) {
                        val percentDigits = AppFormatters.formatDigits(progress.percent, LocalAppLanguage.current)
                        val progressA11y = stringResource(R.string.reminders_progress_a11y, reminder.title, percentDigits)
                        LinearProgressIndicator(
                            progress = { progress.fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .testTag("reminderProgressBar:${reminder.id}")
                                .semantics { contentDescription = progressA11y },
                            color = progressColor,
                            trackColor = semanticColors.wash,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }

            if (active && mileageMissing && reminder.dueKilometers != null) {
                Text(
                    text = stringResource(R.string.reminder_missing_mileage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.actionId?.toString() == reminder.id) {
                state.message?.let { ReminderFeedback(it) }
            }

            if (active) {
                val completeDescription = "${stringResource(R.string.reminder_complete_action)} ${reminder.title}"
                val editDescription = "${stringResource(R.string.reminder_edit_action)} ${reminder.title}"
                val cancelDescription = "${stringResource(R.string.reminder_cancel_action)} ${reminder.title}"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val completeHaptics = rememberFarmoonHaptics()
                    Button(
                        onClick = {
                            completeHaptics.confirm()
                            viewModel.finish(UUID.fromString(reminder.id), complete = true)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reminderComplete:${reminder.id}")
                            .semantics { contentDescription = completeDescription },
                        shape = VehicleLogShapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        enabled = !state.writing,
                    ) {
                        Text(
                            text = stringResource(R.string.reminder_complete_action),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reminderEdit:${reminder.id}")
                                .semantics { contentDescription = editDescription },
                            enabled = !state.writing,
                        ) {
                            Text(stringResource(R.string.reminder_edit_action))
                        }
                        TextButton(
                            onClick = onRequestCancel,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reminderCancel:${reminder.id}")
                                .semantics { contentDescription = cancelDescription },
                            enabled = !state.writing,
                        ) {
                            Text(
                                stringResource(R.string.reminder_cancel_action),
                                color = if (state.writing) MaterialTheme.colorScheme.onSurfaceVariant else semanticColors.onDanger,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class QuickReminderPreset(
    val key: String,
    @param:androidx.annotation.StringRes val titleRes: Int,
    @param:androidx.annotation.StringRes val descRes: Int,
    val months: Int?,
    val intervalKm: Long?,
)

@Composable
private fun QuickReminderPresetsCard(
    onSelectPreset: (title: String, months: Int?, intervalKm: Long?) -> Unit,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val haptics = rememberFarmoonHaptics()
    val presets = remember {
        listOf(
            QuickReminderPreset("oil", R.string.reminder_preset_oil_title, R.string.reminder_preset_oil_desc, 6, 5_000L),
            QuickReminderPreset("inspection", R.string.reminder_preset_inspection_title, R.string.reminder_preset_inspection_desc, 12, null),
            QuickReminderPreset("insurance", R.string.reminder_preset_insurance_title, R.string.reminder_preset_insurance_desc, 12, null),
            QuickReminderPreset("timing", R.string.reminder_preset_timing_title, R.string.reminder_preset_timing_desc, null, 50_000L),
            QuickReminderPreset("tires", R.string.reminder_preset_tires_title, R.string.reminder_preset_tires_desc, null, 10_000L),
            QuickReminderPreset("body_insurance", R.string.reminder_preset_body_insurance_title, R.string.reminder_preset_body_insurance_desc, 12, null),
        )
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("remindersQuickPresetsCard"),
        shape = VehicleLogShapes.large,
        border = BorderStroke(1.dp, semanticColors.rule),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.reminders_presets_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            presets.forEachIndexed { idx, preset ->
                if (idx > 0) androidx.compose.material3.HorizontalDivider(color = semanticColors.rule)
                val titleText = stringResource(preset.titleRes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(preset.descRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onSelectPreset(titleText, preset.months, preset.intervalKm)
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reminderPreset:${preset.key}"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.reminders_presets_setup))
                    }
                }
            }
        }
    }
}
