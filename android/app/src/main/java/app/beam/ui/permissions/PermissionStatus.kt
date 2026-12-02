package app.beam.ui.permissions

import android.Manifest
import android.os.Build

/** Where Beam stands with an Android permission, as the screens explain it. */
enum class PermissionStatus {
    /** Allowed, or not needed on this version of Android. */
    GRANTED,

    /** Never asked: Android shows its request. */
    NOT_ASKED,

    /** Refused, but Android still shows its request. */
    DENIED,

    /** Refused for good: Android won't ask again, so only Beam's settings can allow it. */
    BLOCKED
}

/**
 * The status of a permission that is [granted] or not, that Beam [askedBefore] (Android can't
 * tell "never asked" from "refused for good" on its own), and for which Android would
 * [showRationale].
 */
fun permissionStatus(
    granted: Boolean,
    askedBefore: Boolean,
    showRationale: Boolean
): PermissionStatus = when {
    granted -> PermissionStatus.GRANTED
    !askedBefore -> PermissionStatus.NOT_ASKED
    showRationale -> PermissionStatus.DENIED
    else -> PermissionStatus.BLOCKED
}

/** The permissions behind each thing Beam asks for, on Android [sdk]; empty when not needed. */
object BeamPermissions {
    /** Offers and transfer progress while Beam is closed (Android 13+). */
    fun notifications(sdk: Int = Build.VERSION.SDK_INT): List<String> =
        if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            listOf(POST_NOTIFICATIONS)
        } else {
            emptyList()
        }

    /**
     * The phone's own hotspot: nearby Wi-Fi devices on Android 13+; before that, Android only
     * opens a hotspot for apps with precise location (Android 12 asks for both, see the
     * manifest).
     */
    fun nearbyWifi(sdk: Int = Build.VERSION.SDK_INT): List<String> =
        if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            listOf(NEARBY_WIFI_DEVICES)
        } else {
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }

    /** Finding and hearing from devices on this Wi-Fi (Android 17+). */
    fun localNetwork(sdk: Int = Build.VERSION.SDK_INT): List<String> =
        if (sdk >= ANDROID_17) listOf(LOCAL_NETWORK) else emptyList()

    /** Scanning pairing codes. */
    val camera: List<String> = listOf(Manifest.permission.CAMERA)

    // By name: lint can't see that [sdk] guards these newer constants.
    private const val POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"
    private const val NEARBY_WIFI_DEVICES = "android.permission.NEARBY_WIFI_DEVICES"
    private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val ANDROID_17 = 37
}
