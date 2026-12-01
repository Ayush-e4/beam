package app.beam.transfers

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import app.beam.core.history.HistoryEntry
import app.beam.core.history.TransferHistory
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val TAG = "BeamTransfers"

/** The history, read again after each change; null while it can't be read. */
fun TransferHistory.entries(): Flow<List<HistoryEntry>?> = changes.map {
    try {
        all()
    } catch (e: IOException) {
        Log.e(TAG, "transfer history unreadable", e)
        null
    }
}.flowOn(Dispatchers.IO)

/** Forgets the history in [scope], off the main thread. */
fun TransferHistory.clearIn(scope: CoroutineScope) {
    scope.launch(Dispatchers.IO) {
        try {
            clear()
        } catch (e: IOException) {
            Log.e(TAG, "could not clear the transfer history", e)
        }
    }
}

/** Opens the Downloads app, where received files are saved. */
fun openDownloads(context: Context) {
    val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "no Downloads app", e)
    }
}
