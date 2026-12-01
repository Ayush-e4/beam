package app.beam.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DevicesSectionTest {
    @get:Rule
    val compose = createComposeRule()

    private val sent = mutableListOf<String>()

    private fun show(rows: List<DeviceRow>) = compose.setContent {
        BeamTheme { DevicesSection(rows, onSend = { sent += it }) }
    }

    @Test
    fun saysWhereEachDeviceIsAndSendsOnlyToReachableOnes() {
        show(
            listOf(
                DeviceRow("pixel", "Pixel 9", phone = true, DeviceReach.NEARBY),
                DeviceRow("mac", "Chrome on MacBook", phone = false, DeviceReach.LINKED),
                DeviceRow("tab", "Galaxy Tab", phone = true, DeviceReach.AWAY),
                DeviceRow("old", "Old phone", phone = true, DeviceReach.OUTDATED)
            )
        )
        compose.onNodeWithText("Phone · nearby").assertExists()
        compose.onNodeWithText("Browser · linked").assertExists()
        compose.onNodeWithText("Phone · open Beam on it, on this Wi-Fi").assertExists()
        compose.onNodeWithText("Phone · nearby, needs a Beam update").assertExists()
        assertEquals(2, compose.onAllNodesWithText("Send files").fetchSemanticsNodes().size)

        compose.onNodeWithContentDescription("Send files to Pixel 9").performClick()
        compose.onNodeWithContentDescription("Send files to Chrome on MacBook").performClick()
        assertEquals(listOf("pixel", "mac"), sent)
    }

    @Test
    fun showsNothingWithoutDevices() {
        show(emptyList())
        compose.onNodeWithText("YOUR DEVICES").assertDoesNotExist()
    }
}
