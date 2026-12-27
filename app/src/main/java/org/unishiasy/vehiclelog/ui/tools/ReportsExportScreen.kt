package org.unishiasy.vehiclelog.ui.tools

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.graphicsLayer
import org.unishiasy.vehiclelog.ui.components.FarmoonEaseOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.export.CustomReportRange
import org.unishiasy.vehiclelog.data.export.ReportExportType
import org.unishiasy.vehiclelog.data.export.ShareExportHelper
import org.unishiasy.vehiclelog.data.export.VehicleReportBuilder
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.components.CircularIconBadge
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.components.NoticeBanner
import org.unishiasy.vehiclelog.ui.components.NoticeTone
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@Composable
internal fun ReportsExportScreen(
    viewModel: ReportsExportViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.export_share_chooser)

    val sellerPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ReportExportType.SELLER_MAINTENANCE_PDF.mimeType),
    ) { uri ->
        viewModel.onSafDocumentSelected(ReportExportType.SELLER_MAINTENANCE_PDF, uri)
    }

    val annualPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ReportExportType.ANNUAL_JALALI_SUMMARY_PDF.mimeType),
    ) { uri ->
        viewModel.onSafDocumentSelected(ReportExportType.ANNUAL_JALALI_SUMMARY_PDF, uri)
    }

    val customPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ReportExportType.CUSTOM_FILTERED_PDF.mimeType),
    ) { uri ->
        viewModel.onSafDocumentSelected(ReportExportType.CUSTOM_FILTERED_PDF, uri)
    }

    val fullCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ReportExportType.FULL_LEDGER_CSV.mimeType),
    ) { uri ->
        viewModel.onSafDocumentSelected(ReportExportType.FULL_LEDGER_CSV, uri)
    }

    ReportsExportScreen(
        state = state,
        onSelectAnnualYear = viewModel::selectAnnualYear,
        onRequestSellerPdf = {
            tryLaunchSafPicker(
                viewModel = viewModel,
                type = ReportExportType.SELLER_MAINTENANCE_PDF,
                launcher = sellerPdfLauncher,
            )
        },
        onRequestAnnualPdf = {
            tryLaunchSafPicker(
                viewModel = viewModel,
                type = ReportExportType.ANNUAL_JALALI_SUMMARY_PDF,
                launcher = annualPdfLauncher,
            )
        },
        onRequestFullCsv = {
            tryLaunchSafPicker(
                viewModel = viewModel,
                type = ReportExportType.FULL_LEDGER_CSV,
                launcher = fullCsvLauncher,
            )
        },
        onShareSellerPdf = {
            viewModel.shareReport(context, ReportExportType.SELLER_MAINTENANCE_PDF) { file, mimeType ->
                ShareExportHelper.launchShareChooser(context, file, mimeType, shareChooserTitle)
            }
        },
        onShareAnnualPdf = {
            viewModel.shareReport(context, ReportExportType.ANNUAL_JALALI_SUMMARY_PDF) { file, mimeType ->
                ShareExportHelper.launchShareChooser(context, file, mimeType, shareChooserTitle)
            }
        },
        onShareFullCsv = {
            viewModel.shareReport(context, ReportExportType.FULL_LEDGER_CSV) { file, mimeType ->
                ShareExportHelper.launchShareChooser(context, file, mimeType, shareChooserTitle)
            }
        },
        onSelectCustomRange = viewModel::selectCustomRange,
        onToggleCustomCategory = viewModel::toggleCustomCategory,
        onRequestCustomPdf = {
            tryLaunchSafPicker(
                viewModel = viewModel,
                type = ReportExportType.CUSTOM_FILTERED_PDF,
                launcher = customPdfLauncher,
            )
        },
        onShareCustomPdf = {
            viewModel.shareReport(context, ReportExportType.CUSTOM_FILTERED_PDF) { file, mimeType ->
                ShareExportHelper.launchShareChooser(context, file, mimeType, shareChooserTitle)
            }
        },
        onDismissStatus = viewModel::dismissStatus,
        onBack = onBack,
        modifier = modifier,
    )
}

private fun tryLaunchSafPicker(
    viewModel: ReportsExportViewModel,
    type: ReportExportType,
    launcher: ActivityResultLauncher<String>,
) {
    val filename = viewModel.prepareExport(type) ?: return
    try {
        launcher.launch(filename)
    } catch (_: ActivityNotFoundException) {
        viewModel.onPickerUnavailable(type)
    } catch (_: SecurityException) {
        viewModel.onPickerUnavailable(type)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReportsExportScreen(
    state: ReportsExportUiState,
    onSelectAnnualYear: (Int) -> Unit,
    onRequestSellerPdf: () -> Unit,
    onRequestAnnualPdf: () -> Unit,
    onRequestFullCsv: () -> Unit,
    onDismissStatus: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onShareSellerPdf: (() -> Unit)? = null,
    onShareAnnualPdf: (() -> Unit)? = null,
    onShareFullCsv: (() -> Unit)? = null,
    onSelectCustomRange: (CustomReportRange) -> Unit = {},
    onToggleCustomCategory: (String) -> Unit = {},
    onRequestCustomPdf: (() -> Unit)? = null,
    onShareCustomPdf: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    var yearMenuExpanded by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = true) {
        if (!state.isExporting) onBack()
    }

        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                LedgerTopBar(
                    title = stringResource(R.string.export_screen_title),
                    subtitleVehicle = state.vehicle,
                    onBack = onBack,
                    backEnabled = !state.isExporting,
                    backModifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("exportBackButton"),
                )
            },
            containerColor = colors.background,
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .consumeWindowInsets(paddingValues),
            ) {
                ExportStatusArea(
                    state = state,
                    onDismissStatus = onDismissStatus,
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .testTag("reportsExportScreen"),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Vehicle summary & offline disclosure
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = VehicleLogShapes.large,
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.vehicle != null && !state.isLoading) {
                                Text(
                                    text = stringResource(
                                        R.string.export_vehicle_counts,
                                        state.entryCount.toLong().toLocaleGroupedDigits(LocalAppLanguage.current),
                                        state.serviceEntryCount.toLong().toLocaleGroupedDigits(LocalAppLanguage.current),
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.onSurface,
                                )
                            }
                            Text(
                                text = stringResource(R.string.export_offline_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }

                    if (state.isLoading) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NoticeBanner(
                                title = stringResource(R.string.export_loading_vehicle),
                                tone = NoticeTone.Info,
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    } else if (state.loadFailed || state.vehicle == null) {
                        NoticeBanner(
                            title = stringResource(R.string.export_vehicle_unavailable),
                            tone = NoticeTone.Danger,
                        )
                    } else if (state.isEmptyLedger) {
                        NoticeBanner(
                            title = stringResource(R.string.export_empty_ledger_notice),
                            tone = NoticeTone.Info,
                        )
                    }

                    // Card 1 (Primary): Seller's & Maintenance History PDF
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = VehicleLogShapes.large,
                        colors = CardDefaults.outlinedCardColors(containerColor = colors.surfaceContainer),
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExportCardHeader(
                                title = stringResource(R.string.export_seller_pdf_title),
                                iconRes = R.drawable.ic_file,
                                iconContainerColor = colors.primaryContainer,
                                iconTint = colors.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.export_seller_pdf_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            Button(
                                onClick = onRequestSellerPdf,
                                enabled = state.canTriggerExport,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("exportSellerPdfButton"),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(
                                    text = stringResource(R.string.export_seller_pdf_action),
                                    softWrap = true,
                                )
                            }
                            if (onShareSellerPdf != null) {
                                OutlinedButton(
                                    onClick = onShareSellerPdf,
                                    enabled = state.canTriggerExport,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("exportSellerPdfShareButton"),
                                    shape = VehicleLogShapes.medium,
                                ) {
                                    Text(
                                        text = stringResource(R.string.export_share_action),
                                        softWrap = true,
                                    )
                                }
                            }
                        }
                    }

                    // Card 2: Annual Jalali Summary PDF with Year Selector
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = VehicleLogShapes.large,
                        colors = CardDefaults.outlinedCardColors(containerColor = colors.surfaceContainer),
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExportCardHeader(
                                title = stringResource(R.string.export_annual_pdf_title),
                                iconRes = R.drawable.ic_chart,
                                iconContainerColor = colors.surfaceContainerHigh,
                                iconTint = colors.primary,
                            )
                            Text(
                                text = stringResource(R.string.export_annual_pdf_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )

                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { yearMenuExpanded = true },
                                    enabled = !state.isExporting && state.availableYears.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("exportAnnualYearSelector"),
                                    shape = VehicleLogShapes.medium,
                                    border = BorderStroke(1.dp, colors.outline),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_calendar),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = colors.primary,
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.export_annual_year_label,
                                                    AppFormatters.formatDigits(state.selectedAnnualYear, LocalAppLanguage.current),
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        val chevronRotation by animateFloatAsState(
                                            targetValue = if (yearMenuExpanded) 180f else 0f,
                                            animationSpec = tween(durationMillis = 180, easing = FarmoonEaseOut),
                                            label = "exportYearChevronRotation",
                                        )
                                        Icon(
                                            painter = painterResource(R.drawable.ic_expand_more),
                                            contentDescription = null,
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .graphicsLayer { rotationZ = chevronRotation }
                                                .testTag("exportAnnualYearChevron"),
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = yearMenuExpanded,
                                    onDismissRequest = { yearMenuExpanded = false },
                                ) {
                                    for (year in state.availableYears) {
                                        val isCurrent = year == state.selectedAnnualYear
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = stringResource(
                                                        R.string.export_annual_year_option,
                                                        AppFormatters.formatDigits(year, LocalAppLanguage.current),
                                                    ),
                                                    modifier = Modifier.semantics { selected = isCurrent },
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                )
                                            },
                                            onClick = {
                                                yearMenuExpanded = false
                                                onSelectAnnualYear(year)
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("exportAnnualYearOption:$year"),
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = onRequestAnnualPdf,
                                enabled = state.canTriggerExport,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("exportAnnualPdfButton"),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.export_annual_pdf_action,
                                        AppFormatters.formatDigits(state.selectedAnnualYear, LocalAppLanguage.current),
                                    ),
                                    softWrap = true,
                                )
                            }
                            if (onShareAnnualPdf != null) {
                                OutlinedButton(
                                    onClick = onShareAnnualPdf,
                                    enabled = state.canTriggerExport,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("exportAnnualPdfShareButton"),
                                    shape = VehicleLogShapes.medium,
                                ) {
                                    Text(
                                        text = stringResource(R.string.export_share_action),
                                        softWrap = true,
                                    )
                                }
                            }
                        }
                    }

                    // Card 3: Custom Filtered PDF
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exportCustomPdfCard"),
                        shape = VehicleLogShapes.large,
                        colors = CardDefaults.outlinedCardColors(containerColor = colors.surfaceContainer),
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        val language = LocalAppLanguage.current
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExportCardHeader(
                                title = stringResource(R.string.export_custom_pdf_title),
                                iconRes = R.drawable.ic_file,
                                iconContainerColor = colors.surfaceContainerHigh,
                                iconTint = colors.primary,
                            )
                            Text(
                                text = stringResource(R.string.export_custom_pdf_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.export_custom_range_label),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onSurface,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (range in CustomReportRange.entries) {
                                    val labelRes = when (range) {
                                        CustomReportRange.THIS_MONTH -> R.string.export_custom_range_this_month
                                        CustomReportRange.LAST_3_MONTHS -> R.string.export_custom_range_last_3_months
                                        CustomReportRange.THIS_YEAR -> R.string.export_custom_range_this_year
                                        CustomReportRange.ALL_TIME -> R.string.export_custom_range_all_time
                                    }
                                    FilterChip(
                                        selected = state.customRange == range,
                                        onClick = { onSelectCustomRange(range) },
                                        enabled = !state.isExporting,
                                        label = { Text(stringResource(labelRes)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("exportCustomRange:${range.name}"),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.export_custom_categories_label),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onSurface,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (categoryKey in VehicleReportBuilder.customReportCategoryKeys) {
                                    FilterChip(
                                        selected = categoryKey in state.customCategories,
                                        onClick = { onToggleCustomCategory(categoryKey) },
                                        enabled = !state.isExporting,
                                        label = { Text(VehicleReportBuilder.categoryLabel(categoryKey, language)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("exportCustomCategory:$categoryKey"),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { onRequestCustomPdf?.invoke() },
                                enabled = state.canTriggerCustomExport && onRequestCustomPdf != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("exportCustomPdfButton"),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(
                                    text = stringResource(R.string.export_custom_pdf_action),
                                    softWrap = true,
                                )
                            }
                            if (onShareCustomPdf != null) {
                                OutlinedButton(
                                    onClick = onShareCustomPdf,
                                    enabled = state.canTriggerCustomExport,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("exportCustomPdfShareButton"),
                                    shape = VehicleLogShapes.medium,
                                ) {
                                    Text(
                                        text = stringResource(R.string.export_share_action),
                                        softWrap = true,
                                    )
                                }
                            }
                        }
                    }

                    // Card 4: Full Ledger CSV
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = VehicleLogShapes.large,
                        colors = CardDefaults.outlinedCardColors(containerColor = colors.surfaceContainerLow),
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExportCardHeader(
                                title = stringResource(R.string.export_full_csv_title),
                                iconRes = R.drawable.ic_export,
                                iconContainerColor = colors.surfaceContainerHigh,
                                iconTint = colors.primary,
                            )
                            Text(
                                text = stringResource(R.string.export_full_csv_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onRequestFullCsv,
                                enabled = state.canTriggerExport,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("exportFullCsvButton"),
                                shape = VehicleLogShapes.medium,
                            ) {
                                Text(
                                    text = stringResource(R.string.export_full_csv_action),
                                    softWrap = true,
                                )
                            }
                            if (onShareFullCsv != null) {
                                OutlinedButton(
                                    onClick = onShareFullCsv,
                                    enabled = state.canTriggerExport,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("exportFullCsvShareButton"),
                                    shape = VehicleLogShapes.medium,
                                ) {
                                    Text(
                                        text = stringResource(R.string.export_share_action),
                                        softWrap = true,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun ExportStatusArea(
    state: ReportsExportUiState,
    onDismissStatus: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (state.isExporting) {
        OutlinedCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("exportStatusBanner")
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = VehicleLogShapes.medium,
            colors = CardDefaults.outlinedCardColors(containerColor = colors.secondaryContainer),
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                )
                Text(
                    text = stringResource(R.string.export_status_in_progress),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSecondaryContainer,
                )
            }
        }
    } else if (state.statusBanner != null) {
        val banner = state.statusBanner
        val tone = when (banner.tone) {
            ExportStatusTone.Info -> NoticeTone.Info
            ExportStatusTone.Success -> NoticeTone.Success
            ExportStatusTone.Error -> NoticeTone.Danger
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NoticeBanner(
                title = stringResource(banner.messageRes),
                tone = tone,
                modifier = Modifier.testTag("exportStatusBanner"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onDismissStatus,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.export_status_dismiss))
                }
            }
        }
    }
}

@Composable
private fun ExportCardHeader(
    title: String,
    iconRes: Int,
    iconContainerColor: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularIconBadge(
            painter = painterResource(iconRes),
            backgroundColor = iconContainerColor,
            iconColor = iconTint,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
    }
}
