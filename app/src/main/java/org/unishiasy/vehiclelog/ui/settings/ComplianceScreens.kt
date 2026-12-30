package org.unishiasy.vehiclelog.ui.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.unishiasy.vehiclelog.BuildConfig
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.domain.AppFormatters
import org.unishiasy.vehiclelog.domain.withLocaleDigits
import org.unishiasy.vehiclelog.ui.components.LedgerTopBar
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

internal const val PRIVACY_POLICY_URL = "https://github.com/amisenplv/project-uni-shiasy/blob/main/PRIVACY_POLICY.md"
internal const val STORE_RATING_URL = "https://cafebazaar.ir/app/ir.farmoon.vehiclelog"

internal fun buildProblemReportText(context: Context, userDescription: String): String =
    context.getString(
        R.string.report_problem_template,
        BuildConfig.VERSION_NAME,
        BuildConfig.VERSION_CODE.toString(),
        Build.VERSION.RELEASE.orEmpty().ifBlank { "Android" },
        Build.VERSION.SDK_INT.toString(),
        Build.MANUFACTURER.orEmpty(),
        Build.MODEL.orEmpty(),
        userDescription.trim(),
    )

internal fun buildProblemReportShareIntent(context: Context, userDescription: String): Intent {
    val reportText = buildProblemReportText(context, userDescription)
    return Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.report_problem_chooser_title))
        putExtra(Intent.EXTRA_TEXT, reportText)
    }
}

@Composable
internal fun PrivacyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var feedbackRes by remember { mutableStateOf<Int?>(null) }
    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("privacyScreen"),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.privacy_screen_title),
                onBack = onBack,
                backModifier = Modifier.testTag("privacyBackButton"),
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.privacy_screen_intro),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )

            PrivacyPointCard(
                titleRes = R.string.privacy_point_offline_title,
                bodyRes = R.string.privacy_point_offline_body,
                tag = "privacyPointOffline",
            )
            PrivacyPointCard(
                titleRes = R.string.privacy_point_no_account_title,
                bodyRes = R.string.privacy_point_no_account_body,
                tag = "privacyPointNoAccount",
            )
            PrivacyPointCard(
                titleRes = R.string.privacy_point_local_only_title,
                bodyRes = R.string.privacy_point_local_only_body,
                tag = "privacyPointLocalOnly",
            )
            PrivacyPointCard(
                titleRes = R.string.privacy_point_backups_title,
                bodyRes = R.string.privacy_point_backups_body,
                tag = "privacyPointBackups",
            )
            PrivacyPointCard(
                titleRes = R.string.privacy_point_photos_title,
                bodyRes = R.string.privacy_point_photos_body,
                tag = "privacyPointPhotos",
            )

            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
                    try {
                        context.startActivity(intent)
                        feedbackRes = null
                    } catch (_: ActivityNotFoundException) {
                        copyTextToClipboard(context, "privacy_policy_url", PRIVACY_POLICY_URL)
                        feedbackRes = R.string.privacy_policy_url_copied
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("privacyPolicyUrlButton"),
                shape = VehicleLogShapes.medium,
            ) {
                Text(stringResource(R.string.privacy_policy_url_button))
            }

            feedbackRes?.let { res ->
                Text(
                    text = stringResource(res),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("privacyFeedback"),
                )
            }
        }
    }
}

@Composable
private fun PrivacyPointCard(
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
    tag: String,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().testTag(tag),
        shape = VehicleLogShapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun AboutScreen(
    currentLanguage: AppLanguage,
    onOpenPrivacy: () -> Unit,
    onOpenReportProblem: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var feedbackRes by remember { mutableStateOf<Int?>(null) }
    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("aboutScreen"),
        topBar = {
            LedgerTopBar(
                title = stringResource(R.string.about_screen_title),
                onBack = onBack,
                backModifier = Modifier.testTag("aboutBackButton"),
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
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
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.about_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_version_label,
                            "\u2066${BuildConfig.VERSION_NAME.withLocaleDigits(currentLanguage)}\u2069",
                            AppFormatters.formatDigits(BuildConfig.VERSION_CODE, currentLanguage),
                        ),
                        modifier = Modifier.testTag("aboutVersionText"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = VehicleLogShapes.large,
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenPrivacy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("aboutPrivacyButton"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.about_privacy_button))
                    }
                    OutlinedButton(
                        onClick = onOpenReportProblem,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("aboutReportProblemButton"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.about_report_problem_button))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(STORE_RATING_URL))
                            try {
                                context.startActivity(intent)
                                feedbackRes = null
                            } catch (_: ActivityNotFoundException) {
                                copyTextToClipboard(context, "store_rating_url", STORE_RATING_URL)
                                feedbackRes = R.string.about_store_rating_copied
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("aboutStoreRatingButton"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.about_store_rating_button))
                    }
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
                            try {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, mailUri))
                                feedbackRes = null
                            } catch (_: ActivityNotFoundException) {
                                copyTextToClipboard(context, "support_email", SUPPORT_EMAIL)
                                feedbackRes = R.string.settings_support_email_no_app
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("aboutSupportEmailButton"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.settings_support_email_button))
                    }
                    TextButton(
                        onClick = {
                            copyTextToClipboard(context, "support_email", SUPPORT_EMAIL)
                            feedbackRes = R.string.settings_support_email_copied
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("aboutCopySupportEmailButton"),
                    ) {
                        Text(stringResource(R.string.settings_support_email_copy))
                    }
                    feedbackRes?.let { res ->
                        Text(
                            text = stringResource(res),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("aboutFeedback"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReportProblemDialog(
    onDismiss: () -> Unit,
    onFeedback: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    var description by rememberSaveable { mutableStateOf("") }
    val chooserTitle = stringResource(R.string.report_problem_chooser_title)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("reportProblemDialog"),
        title = {
            Text(
                text = stringResource(R.string.report_problem_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.report_problem_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000) },
                    label = { Text(stringResource(R.string.report_problem_input_label)) },
                    placeholder = { Text(stringResource(R.string.report_problem_input_placeholder)) },
                    minLines = 3,
                    maxLines = 6,
                    shape = VehicleLogShapes.medium,
                    modifier = Modifier.fillMaxWidth().testTag("reportProblemInput"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shareIntent = buildProblemReportShareIntent(context, description)
                    val chooser = Intent.createChooser(shareIntent, chooserTitle)
                    try {
                        context.startActivity(chooser)
                    } catch (_: ActivityNotFoundException) {
                        copyTextToClipboard(
                            context,
                            "problem_report",
                            buildProblemReportText(context, description),
                        )
                        onFeedback(R.string.report_problem_no_app)
                    }
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("reportProblemShareButton"),
                shape = VehicleLogShapes.medium,
            ) {
                Text(stringResource(R.string.report_problem_share_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("reportProblemCancelButton"),
            ) {
                Text(stringResource(R.string.app_close))
            }
        },
    )
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
