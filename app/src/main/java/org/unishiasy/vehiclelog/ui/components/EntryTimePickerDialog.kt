package org.unishiasy.vehiclelog.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalTime
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.theme.LocalAppLanguage
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun EntryTimePickerDialog(
    initialTime: LocalTime,
    hasTime: Boolean,
    onSelectTime: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val hours = rememberLazyListState(initialTime.hour)
    val minutes = rememberLazyListState(initialTime.minute)
    val density = LocalDensity.current
    val rowHeight = if (density.fontScale >= 1.3f) 64.dp else 48.dp
    val rowPixels = with(density) { rowHeight.roundToPx() }
    val settled = !hours.isScrollInProgress && !minutes.isScrollInProgress
    val language = LocalAppLanguage.current
    val format = { value: Int -> value.toString().padStart(2, '0').withLocaleDigits(language) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().testTag("entryTimePickerDialog"),
                shape = VehicleLogShapes.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DismissibleHeading(
                        title = stringResource(R.string.time_picker_title),
                        onClose = onDismiss,
                        closeModifier = Modifier.testTag("timePickerDismiss"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PickerWheel(
                                R.string.time_picker_hour, "timePickerHour", 0..23, hours, rowHeight, rowPixels,
                                Modifier.weight(1f), format,
                            )
                            PickerWheel(
                                R.string.time_picker_minute, "timePickerMinute", 0..59, minutes, rowHeight, rowPixels,
                                Modifier.weight(1f), format,
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasTime) {
                            TextButton(
                                onClick = { onSelectTime(null) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("timePickerClear"),
                            ) { Text(stringResource(R.string.time_picker_clear)) }
                        }
                        Button(
                            onClick = {
                                val hour = hours.centerIndex(rowPixels, 24)
                                val minute = minutes.centerIndex(rowPixels, 60)
                                onSelectTime(hour * 60 + minute)
                            },
                            enabled = settled,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("timePickerConfirm"),
                        ) { Text(stringResource(R.string.time_picker_title)) }
                    }
                }
            }
        }
    }
}
