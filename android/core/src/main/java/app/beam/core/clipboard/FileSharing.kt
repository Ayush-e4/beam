package app.beam.core.clipboard

import android.content.Context
import android.net.Uri
import android.util.Log
import android.widget.Toast
import app.beam.core.R
import app.beam.core.app.Beam
import app.beam.core.app.BeamParts
import app.beam.core.app.Destination
import app.beam.core.app.send as sendTo
import app.beam.core.transfers.SourceKind
import app.beam.core.trust.DeviceKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How sending shared files went, to tell the person. */
internal sealed interface FilesShared {
    /** Started to each browser in [to]; their progress shows like any transfer's. */
    data class Sending(val files: Int, val to: List<String>) : FilesShared

    data object NothingToSend : FilesShared

    data object NoBrowserLinked : FilesShared

    /** The chosen device [name] couldn't be reached any more. */
    data class Away(val name: String) : FilesShared

    data object Failed : FilesShared
}

/** Sends files to a device, or to the linked browsers, then says how it went in a toast. */
object FileSharing {
    private const val TAG = "BeamShare"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Sends [uris], then calls [whenTaken] on the main thread: until then the share window
     * stays, as only while it does may Beam read what was shared.
     */
    internal fun sendAndTell(context: Context, uris: List<Uri>, whenTaken: () -> Unit) =
        tell(context, whenTaken) { parts -> send(parts, uris) }

    /**
     * Sends [uris] to [to], as it was when listed, then calls [whenTaken] on the main thread
     * and says how it went in a toast.
     */
    fun sendAndTell(context: Context, uris: List<Uri>, to: Destination, whenTaken: () -> Unit) =
        tell(context, whenTaken) { parts ->
            when {
                uris.isEmpty() -> FilesShared.NothingToSend
                parts.sendTo(to, SourceKind.CONTENT, uris.map(Uri::toString)) ->
                    FilesShared.Sending(uris.size, listOf(to.name))
                else -> FilesShared.Away(to.name)
            }
        }

    private fun tell(
        context: Context,
        whenTaken: () -> Unit,
        sending: suspend (BeamParts) -> FilesShared
    ) {
        val app = context.applicationContext
        scope.launch {
            val outcome = try {
                sending(Beam.get(app).parts())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "could not send the shared files", e)
                FilesShared.Failed
            }
            withContext(Dispatchers.Main) {
                whenTaken()
                Toast.makeText(app, message(app, outcome), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private suspend fun send(parts: BeamParts, uris: List<Uri>): FilesShared {
        if (uris.isEmpty()) return FilesShared.NothingToSend
        val browsers = withContext(Dispatchers.IO) {
            parts.clipLinks.linked.value.filter { device ->
                parts.trusted.find(device.publicKey)?.kind == DeviceKind.BROWSER
            }
        }
        if (browsers.isEmpty()) return FilesShared.NoBrowserLinked
        val sources = uris.map(Uri::toString)
        val sentTo = browsers.filter { parts.sendToLinked(it, SourceKind.CONTENT, sources) != null }
        return if (sentTo.isEmpty()) {
            FilesShared.NoBrowserLinked // each was gone before its send started
        } else {
            FilesShared.Sending(uris.size, sentTo.map { it.name })
        }
    }

    internal fun message(context: Context, outcome: FilesShared): String {
        val res = context.resources
        return when (outcome) {
            is FilesShared.Sending -> {
                val to = outcome.to.singleOrNull()
                    ?: res.getQuantityString(
                        R.plurals.beam_devices,
                        outcome.to.size,
                        outcome.to.size
                    )
                res.getQuantityString(
                    R.plurals.beam_files_sending,
                    outcome.files,
                    outcome.files,
                    to
                )
            }
            FilesShared.NothingToSend -> res.getString(R.string.beam_files_nothing)
            FilesShared.NoBrowserLinked -> res.getString(R.string.beam_files_nobody)
            is FilesShared.Away -> res.getString(R.string.beam_files_away, outcome.name)
            FilesShared.Failed -> res.getString(R.string.beam_files_failed)
        }
    }
}
