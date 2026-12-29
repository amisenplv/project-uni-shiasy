package org.unishiasy.vehiclelog.ui.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.math.BigDecimal
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.local.HistoryEntry
import org.unishiasy.vehiclelog.domain.AppCalendar
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.Money
import org.unishiasy.vehiclelog.domain.toLocaleGroupedDigits
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.settings.AppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.LocalCalendarSystem
import org.unishiasy.vehiclelog.ui.components.StatusPill
import org.unishiasy.vehiclelog.ui.theme.LocalVehicleLogSemanticColors
import org.unishiasy.vehiclelog.ui.theme.SheetShape
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EntryDetailSheet(
    entry: HistoryEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val semanticColors = LocalVehicleLogSemanticColors.current
    val fontScale = LocalDensity.current.fontScale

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
    val iconRes = org.unishiasy.vehiclelog.ui.components.categoryIconRes(entry.category)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("entryDetailSheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(semanticColors.wash),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = semanticColors.action,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = formatEntryDisplayTitle(entry.category, entry.notes, stringResource(categoryLabelRes)),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (entry.isFullTank) {
                        StatusPill(
                            text = stringResource(R.string.ledger_full_tank),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("entryDetailFullTank"),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("entryDetailClose"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.date_picker_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            HorizontalDivider(color = semanticColors.rule)

            val language = LocalAppLanguage.current
            val calendarSystem = LocalCalendarSystem.current
            DetailFieldRow(
                label = stringResource(R.string.detail_amount_label),
                value = if (entry.amountRials != null) {
                    stringResource(R.string.dashboard_toman, Money.formatTomanInput(entry.amountRials, language))
                } else {
                    stringResource(R.string.ledger_unpriced)
                },
                emphasize = entry.amountRials != null,
            )

            val dateStr = AppCalendar.formatDate(entry.occurredOn, calendarSystem, language)
                ?: entry.occurredOn.withLocaleDigits(language)
            DetailFieldRow(
                label = stringResource(if (entry.policyType != null) R.string.ledger_policy_issue_date else R.string.detail_date_label),
                value = dateStr,
            )

            entry.policyInsurer?.takeIf { it.isNotBlank() }?.let { name ->
                DetailFieldRow(stringResource(R.string.ledger_policy_insurer), name)
            }
            entry.policyNumber?.takeIf { it.isNotBlank() }?.let { number ->
                DetailFieldRow(stringResource(R.string.ledger_policy_number), "\u2066${number.withLocaleDigits(language)}\u2069")
            }
            entry.policyDiscountPercent?.let { discount ->
                DetailFieldRow(
                    stringResource(R.string.ledger_policy_discount),
                    stringResource(R.string.ledger_policy_discount_value, AppFormatters.formatDigits(discount, language)),
                )
            }
            entry.policyCoverageRials?.let { coverage ->
                DetailFieldRow(
                    stringResource(R.string.ledger_policy_coverage),
                    stringResource(R.string.dashboard_toman, Money.formatTomanInput(coverage, language)),
                )
            }
            entry.policyType?.let { type ->
                val typeLabel = if (type == "body") R.string.ledger_policy_body else R.string.ledger_policy_third_party
                DetailFieldRow(stringResource(R.string.ledger_policy_options), stringResource(typeLabel))
                entry.policyExpiresOn?.let { expiry ->
                    DetailFieldRow(
                        stringResource(R.string.ledger_policy_expiry),
                        AppCalendar.formatDate(expiry, calendarSystem, language) ?: expiry.withLocaleDigits(language),
                    )
                }
            }
            formatEntryTime(entry.occurredAtMinute)?.let { time ->
                DetailFieldRow(stringResource(R.string.ledger_time), "\u2066${time.withLocaleDigits(language)}\u2069")
            }
            if (entry.category == "fuel") {
                if (!entry.fuelType.isNullOrBlank() && entry.fuelType != "regular") {
                    DetailFieldRow(
                        label = stringResource(R.string.fuel_type_label),
                        value = stringResource(fuelTypeLabelRes(entry.fuelType)),
                    )
                }
                if (entry.missedPreviousFillUp) {
                    DetailFieldRow(
                        label = stringResource(R.string.ledger_missed_previous_title),
                        value = stringResource(R.string.detail_missed_previous_note),
                    )
                }
            }
            entry.fuelVolumeMl?.let { volumeMl ->
                val plain = BigDecimal.valueOf(volumeMl, 3).stripTrailingZeros().toPlainString()
                val liters = if (language == AppLanguage.PERSIAN) {
                    AppFormatters.formatDigits(plain.replace('.', '٫'), language)
                } else {
                    plain
                }
                DetailFieldRow(
                    label = stringResource(R.string.ledger_volume),
                    value = stringResource(R.string.ledger_liters, "\u2066$liters\u2069"),
                )
            }

            Money.formatFuelUnitCost(entry.amountRials, entry.fuelVolumeMl, language)?.let { cost ->
                DetailFieldRow(
                    label = stringResource(R.string.ledger_fuel_unit_cost),
                    value = stringResource(R.string.dashboard_toman, cost),
                )
            }

            entry.stationName?.takeIf { it.isNotBlank() }?.let { station ->
                DetailFieldRow(
                    label = stringResource(
                        if (entry.category == "wash") R.string.ledger_carwash_name else R.string.ledger_station_name,
                    ),
                    value = station,
                    valueModifier = Modifier.testTag("entryDetailStationName"),
                )
            }

            entry.linkedOdometerKm?.let { km ->
                DetailFieldRow(
                    label = stringResource(R.string.detail_mileage_label),
                    value = stringResource(R.string.ledger_kilometers, "\u2066${km.toLocaleGroupedDigits(language)}\u2069"),
                )
            }

            if (entry.category == "income") {
                entry.incomeSource?.takeIf { it.isNotBlank() }?.let { src ->
                    DetailFieldRow(
                        label = stringResource(R.string.detail_income_source_label),
                        value = stringResource(incomeSourceLabelRes(src)),
                    )
                }
                if (entry.commissionRials != null && entry.commissionRials > 0L && entry.amountRials != null) {
                    DetailFieldRow(
                        label = stringResource(R.string.detail_income_gross_label),
                        value = stringResource(
                            R.string.dashboard_toman,
                            Money.formatTomanInput(entry.amountRials + entry.commissionRials, language),
                        ),
                    )
                    DetailFieldRow(
                        label = stringResource(R.string.detail_income_commission_label),
                        value = stringResource(
                            R.string.dashboard_toman,
                            Money.formatTomanInput(entry.commissionRials, language),
                        ),
                    )
                }
                entry.workMinutes?.takeIf { it > 0 }?.let { mins ->
                    val hoursText = BigDecimal.valueOf(mins.toLong())
                        .divide(BigDecimal.valueOf(60L), 1, java.math.RoundingMode.HALF_UP)
                        .stripTrailingZeros()
                        .toPlainString()
                        .let { if (language == AppLanguage.PERSIAN) AppFormatters.formatDigits(it.replace('.', '٫'), language) else it }
                    DetailFieldRow(
                        label = stringResource(R.string.detail_income_hours_label),
                        value = stringResource(R.string.income_hours_short, hoursText),
                    )
                }
                entry.tripCount?.takeIf { it > 0 }?.let { trips ->
                    DetailFieldRow(
                        label = stringResource(R.string.detail_income_trips_label),
                        value = stringResource(R.string.income_trips_short, AppFormatters.formatDigits(trips, language)),
                    )
                }
            }

            extractEntryTitleAndNotes(entry.category, entry.notes).second.takeIf { it.isNotBlank() }?.let { notes ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.detail_notes_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.ContentOrRtl),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            val detailTags = remember(entry.tags) { org.unishiasy.vehiclelog.data.parseEntryTags(entry.tags) }
            if (detailTags.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().testTag("entryDetailTags"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail_tags_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        detailTags.forEach { tag ->
                            StatusPill(
                                text = "#$tag",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            entry.receiptPhotoUri?.takeIf { it.isNotBlank() }?.let { photoUri ->
                var showFullScreen by remember(photoUri) { mutableStateOf(false) }
                val previewBitmap = org.unishiasy.vehiclelog.ui.vehicle.rememberVehiclePhoto(photoUri, maxDimension = 720)
                if (previewBitmap != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.detail_receipt_photo_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = stringResource(R.string.detail_receipt_photo_tap_expand),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(VehicleLogShapes.medium)
                                .clickable(role = Role.Button) { showFullScreen = true }
                                .testTag("entryDetailReceiptPhoto"),
                        )
                        Text(
                            text = stringResource(R.string.detail_receipt_photo_tap_expand),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (showFullScreen) {
                        val fullBitmap = org.unishiasy.vehiclelog.ui.vehicle.rememberVehiclePhoto(photoUri, maxDimension = 1440)
                            ?: previewBitmap
                        Dialog(
                            onDismissRequest = { showFullScreen = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.92f))
                                    .clickable { showFullScreen = false }
                                    .testTag("receiptPhotoFullscreenDialog"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    bitmap = fullBitmap,
                                    contentDescription = stringResource(R.string.detail_receipt_photo_label),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(16.dp),
                                )
                                IconButton(
                                    onClick = { showFullScreen = false },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(16.dp)
                                        .size(48.dp)
                                        .testTag("receiptPhotoFullscreenClose"),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_close),
                                        contentDescription = stringResource(R.string.date_picker_close),
                                        tint = MaterialTheme.colorScheme.surface,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = semanticColors.rule, modifier = Modifier.padding(top = 4.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackActions = fontScale >= 1.35f || maxWidth < 360.dp
                val editButton: @Composable (Modifier) -> Unit = { btnMod ->
                    Button(
                        onClick = onEdit,
                        modifier = btnMod.heightIn(min = 48.dp).testTag("entryDetailEdit"),
                        shape = VehicleLogShapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.ledger_edit),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
                val deleteButton: @Composable (Modifier) -> Unit = { btnMod ->
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = btnMod.heightIn(min = 48.dp).testTag("entryDetailDelete"),
                        shape = VehicleLogShapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = stringResource(R.string.ledger_delete_action),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (stackActions) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        editButton(Modifier.fillMaxWidth())
                        deleteButton(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        editButton(Modifier.weight(1f))
                        deleteButton(Modifier.weight(1f))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DetailFieldRow(
    label: String,
    value: String,
    emphasize: Boolean = false,
    modifier: Modifier = Modifier,
    valueModifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = valueModifier,
            style = if (emphasize) {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
            },
            color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
