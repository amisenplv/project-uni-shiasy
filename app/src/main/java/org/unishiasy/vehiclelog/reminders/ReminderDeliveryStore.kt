package org.unishiasy.vehiclelog.reminders

import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID

internal class ReminderDeliveryStore(private val directory: File) {
    fun wasDelivered(id: UUID): Boolean = readMarker(id) != null

    fun wasDelivered(id: UUID, occurrenceKey: String): Boolean {
        require(occurrenceKey.isNotEmpty()) { "occurrenceKey must not be empty" }
        return readMarker(id) == occurrenceKey
    }

    fun markDelivered(id: UUID, occurrenceKey: String = LEGACY_MARKER) {
        require(occurrenceKey.isNotEmpty()) { "occurrenceKey must not be empty" }
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Could not create reminder delivery directory")
        }
        val file = marker(id)
        val stream = file.startWrite()
        try {
            stream.write(occurrenceKey.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (failure: IOException) {
            file.failWrite(stream)
            throw failure
        }
        if (!wasDelivered(id, occurrenceKey)) throw IOException("Could not persist reminder delivery marker")
    }

    fun clear(id: UUID) {
        val file = File(directory, id.toString())
        if (file.exists() && !file.delete()) {
            throw IOException("Could not clear reminder delivery marker")
        }
        val backup = File(directory, "$id.bak")
        if (backup.exists()) backup.delete()
        clearSnooze(id)
    }

    fun snoozedUntil(id: UUID): String? {
        val file = snoozeMarker(id)
        val bytes = try {
            file.openRead().use { it.readBytes() }
        } catch (failure: FileNotFoundException) {
            if (file.baseFile.exists()) throw failure
            return null
        }
        return bytes.takeIf { it.isNotEmpty() }?.toString(Charsets.UTF_8)
    }

    fun snoozeUntil(id: UUID, isoDate: String) {
        require(isoDate.isNotEmpty()) { "isoDate must not be empty" }
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Could not create reminder delivery directory")
        }
        val file = snoozeMarker(id)
        val stream = file.startWrite()
        try {
            stream.write(isoDate.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (failure: IOException) {
            file.failWrite(stream)
            throw failure
        }
    }

    fun clearSnooze(id: UUID) {
        val file = File(directory, "$id.snooze")
        if (file.exists()) file.delete()
        val backup = File(directory, "$id.snooze.bak")
        if (backup.exists()) backup.delete()
    }

    fun reset() {
        if (!directory.deleteRecursively() && directory.exists()) {
            throw IOException("Could not reset reminder delivery markers")
        }
    }

    private fun readMarker(id: UUID): String? {
        val file = marker(id)
        val bytes = try {
            file.openRead().use { it.readBytes() }
        } catch (failure: FileNotFoundException) {
            if (file.baseFile.exists()) throw failure
            return null
        }
        return bytes.takeIf { it.isNotEmpty() }?.toString(Charsets.UTF_8)
    }

    private fun marker(id: UUID) = AtomicFile(File(directory, id.toString()))

    private fun snoozeMarker(id: UUID) = AtomicFile(File(directory, "$id.snooze"))

    companion object {
        private const val LEGACY_MARKER = "1"
    }
}
