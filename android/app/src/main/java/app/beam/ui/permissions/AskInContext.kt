package app.beam.ui.permissions

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import app.beam.R

/**
 * Home, once a device is [paired]: asks to show notifications, so offers made while Beam is
 * closed can ask there and transfers show their progress. "Not now" is remembered, so it
 * doesn't come back.
 */
@Composable
fun NotifyCard(paired: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var dismissed by remember { mutableStateOf(NotNow.said(context, NOTIFICATIONS)) }
    val ask = rememberPermissionAsk(BeamPermissions.notifications())
    if (!paired || dismissed) return
    PermissionCard(
        PermissionCopy(R.string.notify_title, R.string.notify_reason),
        ask.status,
        onAllow = ask::act,
        modifier = modifier,
        onNotNow = {
            NotNow.say(context, NOTIFICATIONS)
            dismissed = true
        }
    )
}

/**
 * Before opening the phone's hotspot: where Beam stands with the nearby Wi-Fi permission
 * (precise location before Android 13). If [PermissionAsk.granted], open it; otherwise show
 * [NearbyWifiCard]. [onAllowed] runs when the person allows it from Android's request.
 */
@Composable
fun rememberNearbyWifiAsk(onAllowed: () -> Unit = {}): PermissionAsk =
    rememberPermissionAsk(BeamPermissions.nearbyWifi()) { allowed -> if (allowed) onAllowed() }

/** Says why the hotspot needs [ask]'s permission, with a way to allow it and "Not now". */
@Composable
fun NearbyWifiCard(ask: PermissionAsk, onNotNow: () -> Unit, modifier: Modifier = Modifier) {
    PermissionCard(nearbyWifiCopy(), ask.status, ask::act, modifier, onNotNow)
}

/** Android 13+ has a nearby Wi-Fi permission; older versions tie hotspots to location. */
internal fun nearbyWifiCopy(sdk: Int = Build.VERSION.SDK_INT) = PermissionCopy(
    R.string.nearby_wifi_title,
    if (sdk >= Build.VERSION_CODES.TIRAMISU) {
        R.string.nearby_wifi_reason
    } else {
        R.string.nearby_wifi_reason_location
    }
)

private const val NOTIFICATIONS = "notifications"

/** What the person said "Not now" to, kept across launches. */
private object NotNow {
    private const val FILE = "beam.not_now"

    fun said(context: Context, what: String): Boolean = prefs(context).getBoolean(what, false)

    fun say(context: Context, what: String) = prefs(context).edit { putBoolean(what, true) }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
