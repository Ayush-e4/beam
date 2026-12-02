package app.beam.share

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.ui.DeviceReach
import app.beam.ui.DeviceRow
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChooseDeviceSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val chosen = mutableListOf<String>()
    private var cancelled = false
    private var openedBeam = false

    private fun show(
        rows: List<DeviceRow>,
        sending: Boolean = false,
        started: SheetStartup = SheetStartup.READY
    ) = compose.setContent {
        BeamTheme {
            ChooseDeviceSheet(
                files = 3,
                rows = rows,
                sending = sending,
                onChoose = { chosen += it },
                onOpenBeam = { openedBeam = true },
                onCancel = { cancelled = true },
                started = started
            )
        }
    }

    private val pixel = DeviceRow("pixel", "Pixel 9", phone = true, DeviceReach.NEARBY)
    private val tab = DeviceRow("tab", "Galaxy Tab", phone = true, DeviceReach.AWAY)

    @Test
    fun onlyAReachableDeviceCanBeChosen() {
        show(listOf(pixel, tab))
        compose.onNodeWithText("Send 3 files to…").assertExists()
        compose.onNodeWithText("Galaxy Tab").performClick()
        compose.onNodeWithText("Pixel 9").performClick()
        assertEquals(listOf("pixel"), chosen)
        assertTrue(!cancelled)
    }

    @Test
    fun saysWhenNothingIsReachableOrPaired() {
        show(listOf(tab))
        compose.onNodeWithText("None of your devices is reachable yet", substring = true)
            .assertExists()
    }

    @Test
    fun withoutDevicesItOffersToOpenBeam() {
        show(emptyList())
        compose.onNodeWithText("Open Beam").performClick()
        assertTrue(openedBeam)
    }

    @Test
    fun whileSendingNothingCanBeChosenOrCancelled() {
        show(listOf(pixel), sending = true)
        compose.onNodeWithText("Opening the files…").assertExists()
        compose.onNodeWithText("Pixel 9").assertDoesNotExist()
        compose.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun cancelCloses() {
        show(listOf(pixel))
        compose.onNodeWithText("Cancel").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun whileBeamStartsItDoesNotSayNothingIsPaired() {
        show(emptyList(), started = SheetStartup.STARTING)
        compose.onNodeWithText("Getting your devices…").assertExists()
        compose.onNodeWithText("You haven't paired", substring = true).assertDoesNotExist()
    }

    @Test
    fun ifBeamCouldNotStartItSaysSoAndOpensBeam() {
        show(emptyList(), started = SheetStartup.FAILED)
        compose.onNodeWithText("Beam couldn't start", substring = true).assertExists()
        compose.onNodeWithText("Open Beam").performClick()
        assertTrue(openedBeam)
    }
}
