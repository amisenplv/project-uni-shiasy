package org.unishiasy.vehiclelog.ui.vehicle

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.R

@Composable
internal fun VehiclePhoto(photoUri: String?) {
    rememberVehiclePhoto(photoUri, maxDimension = 768)?.let { photo ->
        Image(photo, stringResource(R.string.vehicle_photo), Modifier.fillMaxWidth().height(128.dp))
    }
}

@Composable
internal fun rememberVehiclePhoto(photoUri: String?, maxDimension: Int): ImageBitmap? {
    if (photoUri == null) return null
    val resolver = LocalContext.current.contentResolver
    return key(photoUri, resolver, maxDimension) {
        produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                val uri = Uri.parse(photoUri)
                try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
                    if (largestSide <= 0) return@withContext null

                    val options = BitmapFactory.Options().apply { inSampleSize = 1 }
                    while (largestSide / options.inSampleSize > maxDimension) options.inSampleSize *= 2
                    resolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
                    }
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
        }.value
    }
}
