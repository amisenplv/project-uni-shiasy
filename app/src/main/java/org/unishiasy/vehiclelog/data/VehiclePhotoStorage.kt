package org.unishiasy.vehiclelog.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object VehiclePhotoStorage {
    const val SCHEME_PREFIX = "app-photo://"
    private const val PHOTOS_DIR = "vehicle-photos"
    private const val DEFAULT_MAX_DIMENSION = 1024
    private const val JPEG_QUALITY = 85

    private val managedFilenamePattern =
        Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.jpg$")

    fun isManagedPhotoUri(uri: String?): Boolean {
        if (uri == null || !uri.startsWith(SCHEME_PREFIX)) return false
        val filename = uri.removePrefix(SCHEME_PREFIX)
        return managedFilenamePattern.matches(filename)
    }

    fun isValidPhotoUri(uri: String?): Boolean =
        uri != null && (uri.startsWith("content://") || isManagedPhotoUri(uri))

    fun photosDirectory(context: Context): File = File(context.filesDir, PHOTOS_DIR)

    fun resolvePhotoFile(context: Context, photoUri: String): File? {
        if (!isManagedPhotoUri(photoUri)) return null
        val filename = photoUri.removePrefix(SCHEME_PREFIX)
        val dir = photosDirectory(context)
        val candidate = File(dir, filename)
        return try {
            val canonicalDir = dir.canonicalFile
            val canonicalFile = candidate.canonicalFile
            if (canonicalFile.parentFile == canonicalDir) canonicalFile else null
        } catch (_: IOException) {
            null
        }
    }

    fun deleteManagedPhoto(context: Context, photoUri: String?) {
        if (photoUri == null || !isManagedPhotoUri(photoUri)) return
        resolvePhotoFile(context, photoUri)?.let { file ->
            runCatching { if (file.exists()) file.delete() }
        }
    }

    fun deleteAllManagedPhotos(context: Context) {
        val dir = photosDirectory(context)
        if (!dir.exists()) return
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile) runCatching { file.delete() }
            }
        }
    }

    suspend fun importPhoto(
        context: Context,
        sourceUri: Uri,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
    ): String? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bitmap = decodeScaledUprightBitmap(
            openStream = { resolver.openInputStream(sourceUri) },
            maxDimension = maxDimension,
        ) ?: return@withContext null

        val dir = photosDirectory(context)
        if (!dir.exists() && !dir.mkdirs()) {
            bitmap.recycle()
            return@withContext null
        }

        val filename = "${UUID.randomUUID().toString().lowercase()}.jpg"
        val targetFile = File(dir, filename)
        val tempFile = File(dir, "$filename.tmp")
        try {
            val written = FileOutputStream(tempFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (!written) {
                tempFile.delete()
                return@withContext null
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            "$SCHEME_PREFIX$filename"
        } catch (_: IOException) {
            tempFile.delete()
            targetFile.delete()
            null
        } finally {
            bitmap.recycle()
        }
    }

    fun decodeScaledUprightBitmap(
        openStream: () -> InputStream?,
        maxDimension: Int,
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
            val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
            if (largestSide <= 0) return null

            val options = BitmapFactory.Options().apply { inSampleSize = 1 }
            while (largestSide / options.inSampleSize > maxDimension) {
                options.inSampleSize *= 2
            }

            val exifMatrix = runCatching {
                openStream()?.use { readExifMatrix(it) }
            }.getOrNull()

            val decoded = openStream()?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null

            applyExifMatrix(decoded, exifMatrix)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    internal fun readExifMatrix(inputStream: InputStream): Matrix? {
        val orientation = ExifInterface(inputStream).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
        return orientationMatrix(orientation)
    }

    internal fun orientationMatrix(orientation: Int): Matrix? = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { postRotate(90f) }
        ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { postRotate(180f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { postRotate(270f) }
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { postScale(1f, -1f) }
        ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply {
            postRotate(90f)
            postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply {
            postRotate(270f)
            postScale(-1f, 1f)
        }
        else -> null
    }

    internal fun applyExifMatrix(bitmap: Bitmap, matrix: Matrix?): Bitmap {
        if (matrix == null || matrix.isIdentity) return bitmap
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) {
            bitmap.recycle()
        }
        return transformed
    }
}
