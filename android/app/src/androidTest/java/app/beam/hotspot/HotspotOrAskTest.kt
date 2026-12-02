package app.beam.hotspot

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.core.network.HotspotState
import app.beam.ui.permissions.PermissionAsk
import app.beam.ui.permissions.PermissionStatus
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The hotspot opens only with the nearby Wi-Fi permission, and asks for it otherwise. */
@RunWith(AndroidJUnit4::class)
class HotspotOrAskTest {
    @get:Rule
    val compose = createComposeRule()

    private var opened = 0
    private var requested = 0

    private fun show(status: PermissionStatus) = compose.setContent {
        var asking by remember { mutableStateOf(false) }
        BeamTheme {
            HotspotOrAsk(
                HotspotState.Off(null),
                PermissionAsk(status, onRequest = { requested++ }, onOpenSettings = {}),
                asking,
                onAsking = { asking = it },
                onOpen = { opened++ },
                onClose = {}
            )
        }
    }

    @Test
    fun withThePermissionItOpensStraightAway() {
        show(PermissionStatus.GRANTED)
        compose.onNodeWithText("Use this phone's hotspot").performClick()
        assertEquals(1, opened)
        compose.onNodeWithText("ALLOW NEARBY WI-FI DEVICES").assertDoesNotExist()
    }

    @Test
    fun withoutItItAsksFirst() {
        show(PermissionStatus.NOT_ASKED)
        compose.onNodeWithText("Use this phone's hotspot").performClick()
        assertEquals(0, opened)
        compose.onNodeWithText("Allow").performClick()
        assertEquals(1, requested)
    }

    @Test
    fun notNowGoesBackToTheHotspotCard() {
        show(PermissionStatus.NOT_ASKED)
        compose.onNodeWithText("Use this phone's hotspot").performClick()
        compose.onNodeWithText("Not now").performClick()
        compose.onNodeWithText("Use this phone's hotspot").assertExists()
        assertEquals(0, opened)
    }
}
