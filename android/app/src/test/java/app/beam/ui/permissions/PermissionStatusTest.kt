package app.beam.ui.permissions

import android.Manifest
import app.beam.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStatusTest {
    @Test
    fun allowedIsGrantedWhateverElse() {
        assertEquals(
            PermissionStatus.GRANTED,
            permissionStatus(granted = true, askedBefore = true, showRationale = false)
        )
    }

    @Test
    fun neverAskedLetsAndroidAsk() {
        assertEquals(
            PermissionStatus.NOT_ASKED,
            permissionStatus(granted = false, askedBefore = false, showRationale = false)
        )
    }

    @Test
    fun refusedOnceCanBeAskedAgain() {
        assertEquals(
            PermissionStatus.DENIED,
            permissionStatus(granted = false, askedBefore = true, showRationale = true)
        )
    }

    @Test
    fun refusedForGoodLeavesOnlySettings() {
        assertEquals(
            PermissionStatus.BLOCKED,
            permissionStatus(granted = false, askedBefore = true, showRationale = false)
        )
    }

    @Test
    fun notificationsAreAskedForFromAndroid13() {
        assertTrue(BeamPermissions.notifications(sdk = 32).isEmpty())
        assertEquals(
            listOf(Manifest.permission.POST_NOTIFICATIONS),
            BeamPermissions.notifications(sdk = 33)
        )
    }

    @Test
    fun theHotspotNeedsNearbyWifiOrBeforeAndroid13Location() {
        assertEquals(
            listOf(Manifest.permission.NEARBY_WIFI_DEVICES),
            BeamPermissions.nearbyWifi(sdk = 33)
        )
        assertEquals(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            BeamPermissions.nearbyWifi(sdk = 31)
        )
    }

    @Test
    fun theHotspotExplainsLocationOnlyWhereAndroidNeedsIt() {
        assertEquals(R.string.nearby_wifi_reason, nearbyWifiCopy(sdk = 33).reason)
        assertEquals(R.string.nearby_wifi_reason_location, nearbyWifiCopy(sdk = 32).reason)
    }

    @Test
    fun theLocalNetworkIsAskedForFromAndroid17() {
        assertTrue(BeamPermissions.localNetwork(sdk = 36).isEmpty())
        assertEquals(
            listOf("android.permission.ACCESS_LOCAL_NETWORK"),
            BeamPermissions.localNetwork(sdk = 37)
        )
    }
}
