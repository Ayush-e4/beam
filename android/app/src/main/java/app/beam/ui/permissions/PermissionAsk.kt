package app.beam.ui.permissions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Asking for one thing Beam needs ([status]): [act] shows Android's request, or, once Android
 * won't ask again, opens Beam's settings where the person can allow it.
 */
@Stable
class PermissionAsk(
    val status: PermissionStatus,
    private val onRequest: () -> Unit,
    private val onOpenSettings: () -> Unit
) {
    val granted: Boolean get() = status == PermissionStatus.GRANTED

    /** Asks Android, or opens Beam's settings when that is the only way left. */
    fun act() = if (status == PermissionStatus.BLOCKED) onOpenSettings() else onRequest()

    /** Shows Android's request, even if it may come back refused at once. */
    fun request() = onRequest()
}

/**
 * Where Beam stands with [permissions] (all needed; empty means nothing to ask), checked again
 * whenever the screen comes back, such as from settings. [onResult] hears each answer to
 * Android's request: true when everything was allowed.
 */
@Composable
fun rememberPermissionAsk(
    permissions: List<String>,
    onResult: (Boolean) -> Unit = {}
): PermissionAsk {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val answered by rememberUpdatedState(onResult)
    var checks by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { checks++ }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        checks++
        answered(results.isNotEmpty() && results.values.all { it })
    }
    val status = remember(permissions, checks) {
        permissionStatus(
            granted = permissions.all { context.has(it) },
            askedBefore = permissions.any { AskedPermissions.asked(context, it) },
            showRationale = permissions.any {
                activity?.shouldShowRequestPermissionRationale(it) == true
            }
        )
    }
    return PermissionAsk(
        status,
        onRequest = {
            permissions.forEach { AskedPermissions.remember(context, it) }
            launcher.launch(permissions.toTypedArray())
        },
        onOpenSettings = { context.startActivity(appSettings(context.packageName)) }
    )
}

private fun Context.has(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** Beam's page in Android's settings, where people allow what Android no longer asks for. */
fun appSettings(packageName: String): Intent = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", packageName, null)
).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Which permissions Beam has asked for, kept across launches. */
private object AskedPermissions {
    private const val FILE = "beam.permissions"

    fun asked(context: Context, permission: String): Boolean =
        prefs(context).getBoolean(permission, false)

    fun remember(context: Context, permission: String) =
        prefs(context).edit { putBoolean(permission, true) }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
