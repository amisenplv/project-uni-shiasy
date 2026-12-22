package org.unishiasy.vehiclelog.ui.vehicle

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
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.unishiasy.vehiclelog.R
import org.unishiasy.vehiclelog.data.VehiclePhotoStorage

@Composable
internal fun VehiclePhoto(photoUri: String?) {
    rememberVehiclePhoto(photoUri, maxDimension = 768)?.let { photo ->
        Image(photo, stringResource(R.string.vehicle_photo), Modifier.fillMaxWidth().height(128.dp))
    }
}

@Composable
internal fun rememberVehiclePhoto(photoUri: String?, maxDimension: Int): ImageBitmap? {
    if (photoUri == null) return null
    val context = LocalContext.current
    return key(photoUri, context, maxDimension) {
        produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                val managedFile = VehiclePhotoStorage.resolvePhotoFile(context, photoUri)
                val openStream = if (managedFile != null) {
                    { if (managedFile.isFile) FileInputStream(managedFile) else null }
                } else {
                    val uri = Uri.parse(photoUri)
                    val resolver = context.contentResolver
                    { resolver.openInputStream(uri) }
                }
                VehiclePhotoStorage.decodeScaledUprightBitmap(openStream, maxDimension)?.asImageBitmap()
            }
        }.value
    }
}
