package org.unishiasy.vehiclelog.ui.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import org.unishiasy.vehiclelog.ui.components.FarmoonEaseOut
import org.unishiasy.vehiclelog.ui.components.rememberFarmoonHaptics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import org.unishiasy.vehiclelog.BuildConfig
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.ReminderThresholds
import org.unishiasy.vehiclelog.data.backup.BackupOutcome
import org.unishiasy.vehiclelog.data.export.ShareExportHelper
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.numericVisualTransformation
import androidx.compose.material3.Icon
import org.unishiasy.vehiclelog.ui.theme.resolveColorScheme
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackupSettingsScreen(
    state: BackupSettingsState,
    viewModel: BackupSettingsViewModel,
    cloudSettings: CloudSettingsViewModel? = null,
    appearancePreferences: AppearancePreferences? = null,
    notificationOptions: @Composable () -> Unit = {},
    backupPreferences: BackupPreferences? = null,
    reminderPreferences: ReminderPreferences? = null,
) {
    val context = LocalContext.current
    val semanticColors = LocalVehicleLogSemanticColors.current
    val prefs = appearancePreferences ?: remember { AppearancePreferences(context) }
    val currentThemeMode by prefs.themeMode.collectAsState()
    val currentThemePalette by prefs.themePalette.collectAsState()
    val currentLanguage by prefs.appLanguage.collectAsState()
    val currentCalendar by prefs.calendarSystem.collectAsState()
    val backupMeta = backupPreferences ?: remember { BackupPreferences(context) }
    val lastExportEpochMillis by backupMeta.lastExportEpochMillis.collectAsState()
    val reminderPrefs = reminderPreferences ?: remember { ReminderPreferences(context) }
    val reminderThresholds by reminderPrefs.thresholds.collectAsState()

    var cloudOpen by rememberSaveable { mutableStateOf(false) }
    var privacyOpen by rememberSaveable { mutableStateOf(false) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var reportProblemOpen by rememberSaveable { mutableStateOf(false) }
    var reportProblemFeedbackRes by remember { mutableStateOf<Int?>(null) }
    if (cloudOpen && cloudSettings != null) {
        CloudSettingsScreen(cloudSettings) { cloudOpen = false }
        return
    }
    if (privacyOpen) {
        PrivacyScreen(onBack = { privacyOpen = false })
        return
    }
    if (aboutOpen) {
        AboutScreen(
            currentLanguage = currentLanguage,
            onOpenPrivacy = { privacyOpen = true },
            onOpenReportProblem = { reportProblemOpen = true },
            onBack = { aboutOpen = false },
        )
        if (reportProblemOpen) {
            ReportProblemDialog(
                onDismiss = { reportProblemOpen = false },
                onFeedback = { reportProblemFeedbackRes = it },
            )
        }
        return
    }
    if (reportProblemOpen) {
        ReportProblemDialog(
            onDismiss = { reportProblemOpen = false },
            onFeedback = { reportProblemFeedbackRes = it },
        )
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        viewModel.selected(BackupAction.Export, it)
    }
    val exportRescue = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gzip")) {
        viewModel.selected(BackupAction.RescueExport, it)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        viewModel.selected(BackupAction.Restore, it)
    }
    val idle = state.action == null
    BackHandler(onBack = viewModel::back)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.backup_settings),
                onBack = viewModel::back,
                backEnabled = idle,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp)
                .testTag("backupSettings"),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {


            // Section 3: Data & Manual Backup (داده‌ها و پشتیبان‌گیری دستی)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsSectionHeader(
                    titleRes = R.string.settings_data,
                    iconRes = R.drawable.ic_export,
                    badgeColor = semanticColors.successSurface,
                    iconColor = semanticColors.onSuccess,
                )

                // Plaintext warning card
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = semanticColors.warningSurface),
                    border = BorderStroke(1.dp, semanticColors.warningEdge),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(start = 0.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxSize()
                                    .background(semanticColors.warningEdge)
                            )
                        }
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(semanticColors.warningEdge.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_warning),
                                    contentDescription = null,
                                    tint = semanticColors.onWarning,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.backup_section),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = semanticColors.onWarning,
                                )
                                Text(
                                    text = stringResource(R.string.backup_export_explanation),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Export Card
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(semanticColors.wash),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_export),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.backup_export),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        val freshness = backupMeta.freshness()
                        val lastExportText = when (freshness) {
                            BackupFreshness.NeverExported -> stringResource(R.string.backup_last_never)
                            BackupFreshness.ClockInconsistent -> stringResource(R.string.backup_last_clock_inconsistent)
                            BackupFreshness.Fresh, BackupFreshness.Stale -> {
                                val ms = lastExportEpochMillis
                                if (ms == null) {
                                    stringResource(R.string.backup_last_never)
                                } else {
                                    val tehranDate = Instant.ofEpochMilli(ms)
                                        .atZone(ZoneId.of("Asia/Tehran"))
                                        .toLocalDate()
                                        .toString()
                                    val formattedDate = AppCalendar.formatDate(tehranDate, currentCalendar, currentLanguage)
                                        ?: tehranDate.withLocaleDigits(currentLanguage)
                                    stringResource(R.string.backup_last_date, formattedDate)
                                }
                            }
                        }
                        Text(
                            text = lastExportText,
                            modifier = Modifier.testTag("backupLastExportDate"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.backup_last_export_meaning),
                            modifier = Modifier.testTag("backupLastExportDisclaimer"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val currentCadence by backupMeta.reminderCadence.collectAsState()
                        Text(
                            text = stringResource(R.string.backup_cadence_label),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val cadences = listOf(
                            BackupReminderCadence.OFF to R.string.backup_cadence_off,
                            BackupReminderCadence.WEEKLY to R.string.backup_cadence_weekly,
                            BackupReminderCadence.BIWEEKLY to R.string.backup_cadence_biweekly,
                            BackupReminderCadence.MONTHLY to R.string.backup_cadence_monthly,
                        )
                        SettingsSegmentedControl(
                            options = cadences,
                            selected = currentCadence,
                            onSelect = { backupMeta.setReminderCadence(it) },
                            tagFor = { "backupCadence:${it.name}" },
                        )
                        Text(
                            text = stringResource(R.string.backup_photo_exclusion_disclosure),
                            modifier = Modifier.testTag("backupExportPhotoDisclosure"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                launchPicker(viewModel, BackupAction.Export) {
                                    export.launch(viewModel.suggestedExportFilename())
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("backupExport"),
                            shape = VehicleLogShapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            enabled = idle,
                        ) {
                            Text(
                                text = stringResource(R.string.backup_export),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                        val shareBackupChooserTitle = stringResource(R.string.backup_share_chooser)
                        OutlinedButton(
                            onClick = {
                                viewModel.shareBackup(context, rescue = false) { file, mimeType ->
                                    ShareExportHelper.launchShareChooser(context, file, mimeType, shareBackupChooserTitle)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("backupShare"),
                            shape = VehicleLogShapes.medium,
                            enabled = idle,
                        ) {
                            Text(
                                text = stringResource(R.string.backup_share),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        Text(
                            text = stringResource(R.string.backup_share_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.capacityWarning?.nearLimit == true || state.outcome == BackupOutcome.TooLarge) {
                            Text(
                                text = stringResource(R.string.backup_capacity_warning),
                                modifier = Modifier.testTag("backupCapacityWarning"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            OutlinedButton(
                                onClick = {
                                    launchPicker(viewModel, BackupAction.RescueExport) {
                                        exportRescue.launch(viewModel.suggestedExportFilename(rescue = true))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("backupRescueExport"),
                                shape = VehicleLogShapes.medium,
                                enabled = idle,
                            ) {
                                Text(
                                    text = stringResource(R.string.backup_rescue_export),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.shareBackup(context, rescue = true) { file, mimeType ->
                                        ShareExportHelper.launchShareChooser(context, file, mimeType, shareBackupChooserTitle)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("backupRescueShare"),
                                shape = VehicleLogShapes.medium,
                                enabled = idle,
                            ) {
                                Text(
                                    text = stringResource(R.string.backup_rescue_share),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                }

                // Restore Card
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(semanticColors.wash),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_restore),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.backup_restore),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = stringResource(R.string.backup_restore_explanation),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.backup_photo_exclusion_disclosure),
                            modifier = Modifier.testTag("backupRestorePhotoDisclosure"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                viewModel.startRestore { restore.launch(arrayOf("*/*")) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("backupRestore"),
                            shape = VehicleLogShapes.medium,
                            enabled = idle,
                        ) {
                            Text(
                                text = stringResource(R.string.backup_restore),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }

                // Wipe All Local Data Card
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.backup_wipe_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.backup_wipe_explanation),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = viewModel::requestWipeConfirmation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("backupWipeAll"),
                            shape = VehicleLogShapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            enabled = idle,
                        ) {
                            Text(
                                text = stringResource(R.string.backup_wipe_action),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }

                if (state.pendingWipeConfirmation) {
                    AlertDialog(
                        onDismissRequest = viewModel::cancelWipeConfirmation,
                        title = { Text(stringResource(R.string.backup_wipe_confirm_title)) },
                        text = { Text(stringResource(R.string.backup_wipe_confirm_body)) },
                        dismissButton = {
                            TextButton(
                                onClick = viewModel::cancelWipeConfirmation,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("backupWipeCancel"),
                            ) {
                                Text(stringResource(R.string.date_picker_close))
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = viewModel::confirmWipeAllLocalData,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("backupWipeConfirm"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                            ) {
                                Text(stringResource(R.string.backup_wipe_confirm_action))
                            }
                        },
                    )
                }

                // Cloud Button if available
                if (cloudSettings != null) {
                    OutlinedButton(
                        onClick = { cloudOpen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settingsCloud"),
                        shape = VehicleLogShapes.medium,
                        enabled = idle,
                    ) {
                        Text(stringResource(R.string.cloud_title))
                    }
                }

                // Result feedback card
                val message = when {
                    state.working && state.action == BackupAction.Wipe -> R.string.backup_wiping
                    state.working && (
                        state.action == BackupAction.Export ||
                            state.action == BackupAction.RescueExport ||
                            state.action == BackupAction.ShareExport ||
                            state.action == BackupAction.ShareRescueExport
                        ) -> R.string.backup_exporting
                    state.working -> R.string.backup_restoring
                    state.shareError -> R.string.backup_share_unavailable
                    state.outcome != null -> outcomeMessage(state.outcome)
                    else -> null
                }
                if (message != null) {
                    val isSuccess = state.outcome == BackupOutcome.Exported ||
                        state.outcome == BackupOutcome.Restored ||
                        state.outcome == BackupOutcome.Wiped
                    val isWarning = state.outcome == BackupOutcome.RestoredWithNotificationWarning ||
                        state.outcome == BackupOutcome.WipedWithNotificationWarning
                    val isError = state.shareError ||
                        (state.outcome != null && !isSuccess && !isWarning && state.outcome != BackupOutcome.Canceled)

                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = VehicleLogShapes.medium,
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = when {
                                isSuccess -> semanticColors.successSurface
                                isWarning -> semanticColors.warningSurface
                                isError -> semanticColors.dangerSurface
                                else -> semanticColors.wash
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isSuccess -> semanticColors.successEdge
                                isWarning -> semanticColors.warningEdge
                                isError -> semanticColors.dangerEdge
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                    ) {
                        Text(
                            text = stringResource(message),
                            modifier = Modifier
                                .padding(16.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .testTag("backupResult"),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = when {
                                isSuccess -> semanticColors.onSuccess
                                isWarning -> semanticColors.onWarning
                                isError -> semanticColors.onDanger
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }

            // Section 2: Notifications (اعلان‌ها)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionHeader(
                    titleRes = R.string.settings_notifications,
                    iconRes = R.drawable.ic_bell,
                    badgeColor = semanticColors.warningSurface,
                    iconColor = semanticColors.onWarning,
                )
                notificationOptions()
                Text(
                    text = stringResource(R.string.settings_notification_lockscreen_disclosure),
                    modifier = Modifier.testTag("settingsNotificationPrivacyNote"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Section 2.5: Reminders & Early-Warning Thresholds
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionHeader(
                    titleRes = R.string.settings_reminders_section,
                    iconRes = R.drawable.ic_clock,
                    badgeColor = semanticColors.wash,
                    iconColor = MaterialTheme.colorScheme.primary,
                )
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    val focusManager = LocalFocusManager.current
                    var daysInput by rememberSaveable {
                        mutableStateOf(AppFormatters.formatDigits(reminderThresholds.earlyWarningDays, currentLanguage))
                    }
                    var kmInput by rememberSaveable {
                        mutableStateOf(AppFormatters.formatDigits(reminderThresholds.earlyWarningKm, currentLanguage))
                    }
                    var daysErrorRes by rememberSaveable { mutableStateOf<Int?>(null) }
                    var kmErrorRes by rememberSaveable { mutableStateOf<Int?>(null) }

                    LaunchedEffect(reminderThresholds.earlyWarningDays, currentLanguage) {
                        if (daysErrorRes == null &&
                            parseEarlyWarningDaysInput(daysInput) != reminderThresholds.earlyWarningDays
                        ) {
                            daysInput = AppFormatters.formatDigits(reminderThresholds.earlyWarningDays, currentLanguage)
                        }
                    }
                    LaunchedEffect(reminderThresholds.earlyWarningKm, currentLanguage) {
                        if (kmErrorRes == null &&
                            parseEarlyWarningKmInput(kmInput) != reminderThresholds.earlyWarningKm
                        ) {
                            kmInput = AppFormatters.formatDigits(reminderThresholds.earlyWarningKm, currentLanguage)
                        }
                    }

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_early_warning_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = daysInput,
                            onValueChange = { raw ->
                                daysInput = raw
                                val parsed = parseEarlyWarningDaysInput(raw)
                                if (parsed != null) {
                                    daysErrorRes = null
                                    reminderPrefs.setEarlyWarningDays(parsed)
                                } else {
                                    daysErrorRes = R.string.settings_early_warning_days_invalid
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settingsEarlyWarningDays"),
                            label = { Text(stringResource(R.string.settings_early_warning_days_label)) },
                            singleLine = true,
                            shape = VehicleLogShapes.medium,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                            visualTransformation = numericVisualTransformation(currentLanguage),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next,
                            ),
                            isError = daysErrorRes != null,
                            supportingText = {
                                Text(stringResource(daysErrorRes ?: R.string.settings_early_warning_days_hint))
                            },
                        )
                        OutlinedTextField(
                            value = kmInput,
                            onValueChange = { raw ->
                                kmInput = raw
                                val parsed = parseEarlyWarningKmInput(raw)
                                if (parsed != null) {
                                    kmErrorRes = null
                                    reminderPrefs.setEarlyWarningKm(parsed)
                                } else {
                                    kmErrorRes = R.string.settings_early_warning_km_invalid
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settingsEarlyWarningKm"),
                            label = { Text(stringResource(R.string.settings_early_warning_km_label)) },
                            singleLine = true,
                            shape = VehicleLogShapes.medium,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                            visualTransformation = numericVisualTransformation(currentLanguage),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            isError = kmErrorRes != null,
                            supportingText = {
                                Text(stringResource(kmErrorRes ?: R.string.settings_early_warning_km_hint))
                            },
                        )
                        TextButton(
                            onClick = {
                                reminderPrefs.setEarlyWarningDays(ReminderThresholds.DEFAULT_EARLY_WARNING_DAYS)
                                reminderPrefs.setEarlyWarningKm(ReminderThresholds.DEFAULT_EARLY_WARNING_KM)
                                daysInput = AppFormatters.formatDigits(ReminderThresholds.DEFAULT_EARLY_WARNING_DAYS, currentLanguage)
                                kmInput = AppFormatters.formatDigits(ReminderThresholds.DEFAULT_EARLY_WARNING_KM, currentLanguage)
                                daysErrorRes = null
                                kmErrorRes = null
                                focusManager.clearFocus()
                            },
                            enabled = reminderThresholds != ReminderThresholds() ||
                                daysErrorRes != null ||
                                kmErrorRes != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settingsEarlyWarningReset"),
                        ) {
                            Text(stringResource(R.string.settings_early_warning_reset))
                        }
                    }
                }
            }

            // Section 1: Appearance (ظاهر)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionHeader(
                    titleRes = R.string.settings_appearance,
                    iconRes = R.drawable.ic_settings,
                    badgeColor = semanticColors.wash,
                    iconColor = MaterialTheme.colorScheme.primary,
                )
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
                            text = stringResource(R.string.settings_appearance_mode),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val options = listOf(
                            ThemeMode.SYSTEM to R.string.settings_appearance_system,
                            ThemeMode.LIGHT to R.string.settings_appearance_light,
                            ThemeMode.DARK to R.string.settings_appearance_dark,
                        )
                        SettingsSegmentedControl(
                            options = options,
                            selected = currentThemeMode,
                            onSelect = { prefs.setThemeMode(it) },
                            tagFor = { "themeMode:${it.name}" },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = stringResource(R.string.settings_appearance_palette),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val palettes = remember {
                            buildList {
                                add(ThemePalette.GRAPHITE_MINT to R.string.settings_palette_graphite_mint)
                                add(ThemePalette.NAVY_SLATE to R.string.settings_palette_navy_slate)
                                add(ThemePalette.AMBER_ASPHALT to R.string.settings_palette_amber_asphalt)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    add(ThemePalette.DYNAMIC to R.string.settings_palette_dynamic)
                                }
                            }
                        }
                        val paletteSwatchItem: @Composable (ThemePalette, Int, Modifier) -> Unit = { palette, labelRes, itemModifier ->
                            val selected = currentThemePalette == palette
                            val previewScheme = resolveColorScheme(palette, darkTheme = false, context = context)
                            val label = stringResource(labelRes)
                            Column(
                                modifier = itemModifier
                                    .clip(VehicleLogShapes.medium)
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { prefs.setThemePalette(palette) },
                                    )
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("themePalette:${palette.name}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape,
                                        )
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .background(previewScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = null,
                                            tint = previewScheme.onPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    maxLines = 2,
                                )
                            }
                        }
                        if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.35f) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectableGroup(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for ((palette, labelRes) in palettes) {
                                    paletteSwatchItem(palette, labelRes, Modifier)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectableGroup(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for ((palette, labelRes) in palettes) {
                                    paletteSwatchItem(palette, labelRes, Modifier.weight(1f))
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = stringResource(R.string.settings_appearance_language),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val languages = listOf(
                            AppLanguage.PERSIAN to R.string.settings_language_persian,
                            AppLanguage.ENGLISH to R.string.settings_language_english,
                        )
                        SettingsSegmentedControl(
                            options = languages,
                            selected = currentLanguage,
                            onSelect = { language ->
                                if (currentLanguage != language) {
                                    prefs.setAppLanguage(language)
                                    context.findActivity()?.recreate()
                                }
                            },
                            tagFor = { "appLanguage:${it.name}" },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = stringResource(R.string.settings_appearance_calendar),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val calendars = listOf(
                            CalendarSystem.JALALI to R.string.settings_calendar_jalali,
                            CalendarSystem.GREGORIAN to R.string.settings_calendar_gregorian,
                        )
                        SettingsSegmentedControl(
                            options = calendars,
                            selected = currentCalendar,
                            onSelect = { prefs.setCalendarSystem(it) },
                            tagFor = { "calendarSystem:${it.name}" },
                        )
                    }
                }
            }

            // Section 4: About, Privacy & Version Info
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_about_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settingsAboutCard"),
                    shape = VehicleLogShapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_version_label,
                                "\u2066${BuildConfig.VERSION_NAME.withLocaleDigits(currentLanguage)}\u2069",
                                AppFormatters.formatDigits(BuildConfig.VERSION_CODE, currentLanguage),
                            ),
                            modifier = Modifier.testTag("settingsVersionText"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.settings_offline_privacy),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.backup_local_erase_disclosure),
                            modifier = Modifier.testTag("backupLocalEraseDisclosure"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        OutlinedButton(
                            onClick = { privacyOpen = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsOpenPrivacy"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.about_privacy_button))
                        }
                        OutlinedButton(
                            onClick = { reportProblemOpen = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsOpenReportProblem"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.about_report_problem_button))
                        }
                        OutlinedButton(
                            onClick = { aboutOpen = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsOpenAbout"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.about_screen_title))
                        }
                        reportProblemFeedbackRes?.let { res ->
                            Text(
                                text = stringResource(res),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("settingsReportFeedback"),
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        var contactFeedbackRes by remember { mutableStateOf<Int?>(null) }
                        val supportSubject = stringResource(R.string.settings_support_email_subject, BuildConfig.VERSION_NAME)
                        val supportBody = stringResource(
                            R.string.settings_support_email_body,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE.toString(),
                            Build.VERSION.SDK_INT.toString(),
                            Build.MANUFACTURER,
                            Build.MODEL,
                        )
                        OutlinedButton(
                            onClick = {
                                val mailUri = Uri.parse("mailto:$SUPPORT_EMAIL")
                                    .buildUpon()
                                    .appendQueryParameter("subject", supportSubject)
                                    .appendQueryParameter("body", supportBody)
                                    .build()
                                val mailIntent = Intent(Intent.ACTION_SENDTO, mailUri)
                                try {
                                    context.startActivity(mailIntent)
                                    contactFeedbackRes = null
                                } catch (_: ActivityNotFoundException) {
                                    copyToClipboard(context, "support_email", SUPPORT_EMAIL)
                                    contactFeedbackRes = R.string.settings_support_email_no_app
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsSupportEmail"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.settings_support_email_button))
                        }
                        TextButton(
                            onClick = {
                                copyToClipboard(context, "support_email", SUPPORT_EMAIL)
                                contactFeedbackRes = R.string.settings_support_email_copied
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsCopySupportEmail"),
                        ) {
                            Text(stringResource(R.string.settings_support_email_copy))
                        }
                        OutlinedButton(
                            onClick = {
                                val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_GITHUB_URL))
                                try {
                                    context.startActivity(viewIntent)
                                    contactFeedbackRes = null
                                } catch (_: ActivityNotFoundException) {
                                    copyToClipboard(context, "github_url", DEVELOPER_GITHUB_URL)
                                    contactFeedbackRes = R.string.settings_github_no_app
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settingsDeveloperGithub"),
                            shape = VehicleLogShapes.medium,
                        ) {
                            Text(stringResource(R.string.settings_github_button))
                        }
                        contactFeedbackRes?.let { res ->
                            Text(
                                text = stringResource(res),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("settingsContactFeedback"),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun launchPicker(viewModel: BackupSettingsViewModel, action: BackupAction, launch: () -> Unit) {
    if (!viewModel.startPicker(action)) return
    try {
        launch()
    } catch (_: ActivityNotFoundException) {
        viewModel.pickerUnavailable(action)
    } catch (_: SecurityException) {
        viewModel.pickerUnavailable(action)
    }
}

@StringRes
private fun outcomeMessage(outcome: BackupOutcome): Int = when (outcome) {
    BackupOutcome.Exported -> R.string.backup_exported
    BackupOutcome.Restored -> R.string.backup_restored
    BackupOutcome.RestoredWithNotificationWarning -> R.string.backup_restored_notification_warning
    BackupOutcome.Wiped -> R.string.backup_wiped
    BackupOutcome.WipedWithNotificationWarning -> R.string.backup_wiped_notification_warning
    BackupOutcome.Canceled -> R.string.backup_canceled
    BackupOutcome.LedgerPopulated -> R.string.backup_populated
    BackupOutcome.TooLarge -> R.string.backup_too_large
    BackupOutcome.UnsupportedFormat -> R.string.backup_unsupported
    BackupOutcome.InvalidData -> R.string.backup_invalid
    BackupOutcome.FileUnavailable -> R.string.backup_file_unavailable
    BackupOutcome.StorageFailure -> R.string.backup_storage_failure
}

internal const val SUPPORT_EMAIL = "amir.plv1382@gmail.com"
internal const val DEVELOPER_GITHUB_URL = "https://github.com/amisenplv"

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun SettingsSectionHeader(
    @StringRes titleRes: Int,
    @DrawableRes iconRes: Int,
    badgeColor: Color,
    iconColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = stringResource(titleRes),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun <T> SettingsSegmentedControl(
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
    tagFor: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberFarmoonHaptics()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useTwoColumnGrid = options.size >= 4 && (maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.35f)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = if (useTwoColumnGrid) RoundedCornerShape(18.dp) else RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            if (useTwoColumnGrid) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    options.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            rowItems.forEach { (value, labelRes) ->
                                SettingsSegmentItem(
                                    label = stringResource(labelRes),
                                    isSelected = value == selected,
                                    onClick = {
                                        haptics.tick()
                                        onSelect(value)
                                    },
                                    tag = tagFor(value),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    options.forEach { (value, labelRes) ->
                        SettingsSegmentItem(
                            label = stringResource(labelRes),
                            isSelected = value == selected,
                            onClick = {
                                haptics.tick()
                                onSelect(value)
                            },
                            tag = tagFor(value),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSegmentItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 160, easing = FarmoonEaseOut),
        label = "settingsSegmentBg",
    )
    val fg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 160, easing = FarmoonEaseOut),
        label = "settingsSegmentFg",
    )
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
