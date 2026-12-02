package app.beam.settings

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.beam.R
import app.beam.core.app.PhoneNames
import app.beam.core.files.Inbox
import app.beam.core.versionInfo
import app.beam.transfers.openDownloads
import java.io.File
import java.io.IOException

/**
 * [SettingsScreen] for this phone. A new name is kept and applies at once: Beam's engine takes
 * it from [PhoneNames], and pairing introduces the phone by it.
 */
@Composable
fun SettingsRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val names = remember { PhoneNames.get(context) }
    val name by names.name.collectAsStateWithLifecycle()
    val chosen by names.chosen.collectAsStateWithLifecycle()
    val inbox = remember { inboxPath(context) } ?: stringResource(R.string.settings_inbox_unknown)
    val app = remember { appVersion(context) } ?: stringResource(R.string.settings_unknown)
    val engine = remember { versionInfo() }
    SettingsScreen(
        info = SettingsInfo(name, names.system, chosen != null, inbox, app, engine),
        onRename = names::choose,
        onOpenDownloads = { openDownloads(context) },
        onBack = onBack
    )
}

/** The inbox as people find it in the Files app ("Download/Beam"), or null if unknown. */
private fun inboxPath(context: Context): String? = try {
    shortPath(Inbox.folder(context))
} catch (e: IOException) {
    Log.w(TAG, "shared storage isn't available", e)
    null
}

/** [folder] and the folder it is in, such as "Download/Beam". */
internal fun shortPath(folder: File): String =
    listOfNotNull(folder.parentFile?.name?.takeIf { it.isNotEmpty() }, folder.name)
        .joinToString("/")

private fun appVersion(context: Context): String? = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
} catch (e: PackageManager.NameNotFoundException) {
    Log.w(TAG, "this app isn't installed?", e)
    null
}

private const val TAG = "BeamSettings"
