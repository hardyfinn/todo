package com.hardyfinn.todotxt

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

/**
 * Keeps one file, picked once with the system file picker (for example in Google Drive), equal to the list.
 * Drive's own app does the uploading, so todo.txt still needs no internet permission.
 * One way only: the list is never read back from the file.
 */
class DriveCopy(private val context: Context, private val prefs: SharedPreferences, private val text: () -> String) {
    private val main = Handler(Looper.getMainLooper())
    private val writer = Executors.newSingleThreadExecutor()
    private val writeSoon = Runnable { flush() }
    private var edits = 0

    var isOn by mutableStateOf(prefs.contains(KEY_URI))
        private set
    var status by mutableStateOf(prefs.getString(KEY_STATUS, "").orEmpty())
        private set

    /** Call after every change. Waits for a short pause, so a burst of changes is one write. */
    fun changed() {
        if (!isOn) return
        edits++
        prefs.edit().putBoolean(KEY_WAITING, true).apply()
        main.removeCallbacks(writeSoon)
        main.postDelayed(writeSoon, PAUSE_MS)
    }

    /** Writes now if a change is waiting; also retries one that failed earlier. */
    fun flush() {
        main.removeCallbacks(writeSoon)
        val uri = prefs.getString(KEY_URI, null) ?: return
        if (!prefs.getBoolean(KEY_WAITING, false)) return
        val written = edits
        val bytes = text().toByteArray()
        writer.execute {
            val ok = runCatching {
                // "wt" empties the file first, so a shorter list leaves nothing behind.
                val out = context.contentResolver.openOutputStream(Uri.parse(uri), "wt") ?: error("no stream")
                out.use { it.write(bytes) }
            }.isSuccess
            main.post { finished(uri, ok, written) }
        }
    }

    private fun finished(uri: String, ok: Boolean, written: Int) {
        if (prefs.getString(KEY_URI, null) != uri) return   // turned off or moved while writing
        status = if (ok) "Last copied " + LocalDateTime.now().format(STAMP)
        else "Last copy failed. It will try again; if this stays, choose the file again."
        prefs.edit().putString(KEY_STATUS, status).apply()
        // Still waiting if it failed, or if the list changed again during the write.
        if (ok && written == edits) prefs.edit().putBoolean(KEY_WAITING, false).apply()
    }

    fun turnOn(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val kept = runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }.isSuccess
        if (!kept) {
            status = "That place doesn't allow lasting access. Choose another, such as Google Drive."
            return
        }
        prefs.edit().putString(KEY_URI, uri.toString()).putBoolean(KEY_WAITING, true).apply()
        isOn = true
        status = "Copying…"
        flush()
    }

    /** Stops copying. The file already saved stays where it is. */
    fun turnOff() {
        main.removeCallbacks(writeSoon)
        prefs.edit().remove(KEY_URI).remove(KEY_WAITING).remove(KEY_STATUS).apply()
        isOn = false
        status = ""
    }

    private companion object {
        const val PAUSE_MS = 2000L
        const val KEY_URI = "copyUri"
        const val KEY_WAITING = "copyWaiting"
        const val KEY_STATUS = "copyStatus"
        val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm")
    }
}
