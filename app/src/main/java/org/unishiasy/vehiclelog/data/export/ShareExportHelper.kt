package org.unishiasy.vehiclelog.data.export

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes exported reports or backups into a dedicated cache subdirectory scoped by FileProvider
 * (`shared-exports/`), prunes stale temp files, and launches `Intent.ACTION_SEND`.
 *
 * Never adds INTERNET permission and never persists files outside cacheDir.
 */
internal object ShareExportHelper {
    private const val SHARED_EXPORTS_DIR = "shared-exports"
    private const val STALE_AGE_MILLIS = 60 * 60 * 1000L // 1 hour

    fun sharedExportsDir(context: Context): File = File(context.cacheDir, SHARED_EXPORTS_DIR)

    fun sanitizeFilename(raw: String, fallback: String = "farmoon-export"): String {
        val cleaned = raw.trim()
            .replace(Regex("[/\\\\:*?\"<>|\\x00-\\x1F]+"), "-")
            .trim('.', ' ', '-')
            .take(80)
        return cleaned.ifEmpty { fallback }
    }

    fun pruneStaleFiles(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val dir = sharedExportsDir(context)
        if (!dir.exists()) return
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && (nowMillis - file.lastModified() >= STALE_AGE_MILLIS)) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    fun deleteAllTempFiles(context: Context) {
        val dir = sharedExportsDir(context)
        if (!dir.exists()) return
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile) runCatching { file.delete() }
            }
        }
    }

    suspend fun createTempFile(context: Context, suggestedFilename: String): File? = withContext(Dispatchers.IO) {
        pruneStaleFiles(context)
        val dir = sharedExportsDir(context)
        if (!dir.exists() && !dir.mkdirs()) return@withContext null
        val safeName = sanitizeFilename(suggestedFilename)
        File(dir, safeName)
    }

    fun openTempOutputStream(file: File): OutputStream = FileOutputStream(file, false)

    fun buildShareIntent(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
    ): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun launchShareChooser(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
    ): Boolean = try {
        val chooser = buildShareIntent(context, file, mimeType, chooserTitle)
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}
