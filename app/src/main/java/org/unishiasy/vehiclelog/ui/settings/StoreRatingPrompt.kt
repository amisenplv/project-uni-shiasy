package org.unishiasy.vehiclelog.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.ui.theme.VehicleLogShapes

internal enum class DetectedStore {
    BAZAAR,
    MYKET,
    UNKNOWN,
}

internal const val BAZAAR_PACKAGE = "com.farsitel.bazaar"
internal const val MYKET_PACKAGE = "ir.mservices.market"
internal const val FARMOON_APP_ID = "ir.farmoon.vehiclelog"
internal const val BAZAAR_WEB_URL = "https://cafebazaar.ir/app/$FARMOON_APP_ID"
internal const val MYKET_WEB_URL = "https://myket.ir/app/$FARMOON_APP_ID"

internal fun detectInstallerStore(installerPackage: String?): DetectedStore = when (installerPackage) {
    BAZAAR_PACKAGE -> DetectedStore.BAZAAR
    MYKET_PACKAGE -> DetectedStore.MYKET
    else -> DetectedStore.UNKNOWN
}

@Suppress("DEPRECATION")
internal fun detectInstallerStore(context: Context): DetectedStore {
    val installer = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            context.packageManager.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()
    return detectInstallerStore(installer)
}

internal fun openStoreRating(context: Context, store: DetectedStore): Boolean {
    val (deepLink, webFallback) = when (store) {
        DetectedStore.MYKET -> "myket://comment?id=$FARMOON_APP_ID" to MYKET_WEB_URL
        DetectedStore.BAZAAR, DetectedStore.UNKNOWN -> "bazaar://details?id=$FARMOON_APP_ID" to BAZAAR_WEB_URL
    }
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)))
        true
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webFallback)))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}

internal class StoreRatingPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("farmoon_store_rating", Context.MODE_PRIVATE)

    fun hasShownPrompt(): Boolean = prefs.getBoolean(KEY_PROMPT_SHOWN, false)

    fun shouldShowPrompt(totalEntriesCount: Int): Boolean =
        !hasShownPrompt() && totalEntriesCount >= MIN_ENTRIES_FOR_PROMPT

    fun markPromptShown() {
        prefs.edit { putBoolean(KEY_PROMPT_SHOWN, true) }
    }

    companion object {
        private const val KEY_PROMPT_SHOWN = "rating_prompt_shown"
        internal const val MIN_ENTRIES_FOR_PROMPT = 3
    }
}

@Composable
internal fun StoreRatingDialog(
    detectedStore: DetectedStore,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("storeRatingDialog"),
        title = {
            Text(
                text = stringResource(R.string.store_rating_prompt_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.store_rating_prompt_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (detectedStore == DetectedStore.UNKNOWN) {
                    Button(
                        onClick = {
                            openStoreRating(context, DetectedStore.BAZAAR)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("storeRatingBazaarButton"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.store_rating_bazaar_action))
                    }
                    OutlinedButton(
                        onClick = {
                            openStoreRating(context, DetectedStore.MYKET)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("storeRatingMyketButton"),
                        shape = VehicleLogShapes.medium,
                    ) {
                        Text(stringResource(R.string.store_rating_myket_action))
                    }
                }
            }
        },
        confirmButton = {
            if (detectedStore != DetectedStore.UNKNOWN) {
                Button(
                    onClick = {
                        openStoreRating(context, detectedStore)
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("storeRatingConfirmButton"),
                    shape = VehicleLogShapes.medium,
                ) {
                    Text(
                        stringResource(
                            if (detectedStore == DetectedStore.MYKET) R.string.store_rating_myket_action
                            else R.string.store_rating_bazaar_action,
                        ),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("storeRatingDismissButton"),
            ) {
                Text(stringResource(R.string.store_rating_prompt_later))
            }
        },
    )
}
