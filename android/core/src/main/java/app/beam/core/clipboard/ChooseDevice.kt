package app.beam.core.clipboard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log

/**
 * Hands shared files to the app's device chooser, which asks where they go. The chooser is
 * Beam's own, not exported, so only Beam can open it; it is found by [ACTION] because the
 * core doesn't know the app's classes.
 */
object ChooseDevice {
    const val ACTION = "app.beam.action.CHOOSE_DEVICE"
    private const val EXTRA_FILES = "app.beam.extra.FILES"
    private const val TAG = "BeamShare"

    /**
     * Opens the chooser for [uris], passing on the right to read them, and returns whether it
     * opened. Only while the chooser stays open may Beam read them.
     */
    internal fun open(activity: Activity, uris: List<Uri>): Boolean {
        if (uris.isEmpty()) return false
        val intent = Intent(ACTION)
            .setPackage(activity.packageName)
            .putParcelableArrayListExtra(EXTRA_FILES, ArrayList(uris))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Read grants travel with the data and clip data, never with extras.
        intent.clipData = ClipData.newRawUri(null, uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        return try {
            activity.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "no device chooser in this build", e)
            false
        }
    }

    /** The files the chooser was opened for. */
    fun files(intent: Intent): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(EXTRA_FILES, Uri::class.java)
        } else {
            @Suppress("DEPRECATION") // the typed overload is Android 13+
            intent.getParcelableArrayListExtra(EXTRA_FILES)
        }.orEmpty()
}
