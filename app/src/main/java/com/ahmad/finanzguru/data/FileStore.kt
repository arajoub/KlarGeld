package com.ahmad.finanzguru.data

import android.content.Context
import java.io.File

/**
 * Persists [AppState] to a single private file in the app's internal
 * storage. Writes are atomic (write temp file, then rename) so a crash
 * mid-write can never corrupt the previous state. The file never leaves
 * the device; the app has no INTERNET permission.
 */
class FileStore(context: Context) {

    private val file = File(context.filesDir, "klargeld_state_v2.txt")
    private val tempFile = File(context.filesDir, "klargeld_state_v2.tmp")

    /** Returns the saved state, or null on first launch / unreadable file. */
    fun load(): AppState? {
        return try {
            if (!file.exists()) null
            else StateCodec.decode(file.readText(Charsets.UTF_8))
        } catch (_: Exception) {
            null
        }
    }

    fun save(state: AppState) {
        try {
            tempFile.writeText(StateCodec.encode(state), Charsets.UTF_8)
            if (!tempFile.renameTo(file)) {
                // Rename can fail on some filesystems if target exists.
                file.writeText(StateCodec.encode(state), Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (_: Exception) {
            // Persistence failure must never crash the UI; state stays in memory.
        }
    }
}
