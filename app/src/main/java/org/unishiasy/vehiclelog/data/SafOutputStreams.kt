package org.unishiasy.vehiclelog.data

import android.content.ContentResolver
import android.net.Uri
import java.io.OutputStream

/**
 * Opens a SAF output stream requesting truncation (`"wt"`), falling back to `"w"` on providers
 * that reject the `"wt"` mode string.
 */
internal fun ContentResolver.openTruncatedOutputStream(uri: Uri): OutputStream? =
    openWithTruncateFallback { mode -> openOutputStream(uri, mode) }

internal inline fun openWithTruncateFallback(open: (String) -> OutputStream?): OutputStream? = try {
    open("wt")
} catch (_: IllegalArgumentException) {
    open("w")
} catch (_: UnsupportedOperationException) {
    open("w")
}
