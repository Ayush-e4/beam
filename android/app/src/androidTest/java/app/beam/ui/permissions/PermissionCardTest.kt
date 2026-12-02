package app.beam.ui.permissions

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.beam.R
import app.beam.ui.theme.BeamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PermissionCardTest {
    @get:Rule
    val compose = createComposeRule()

    private var allowed = 0
    private var notNow = 0

    private fun show(status: PermissionStatus) = compose.setContent {
        BeamTheme {
            PermissionCard(
                PermissionCopy(R.string.notify_title, R.string.notify_reason),
                status,
                onAllow = { allowed++ },
                onNotNow = { notNow++ }
            )
        }
    }

    @Test
    fun itSaysWhyAndAsks() {
        show(PermissionStatus.NOT_ASKED)
        compose.onNodeWithText("KNOW WHEN FILES ARRIVE").assertExists()
        compose.onNodeWithText("Allow").performClick()
        compose.onNodeWithText("Not now").performClick()
        assertEquals(1, allowed)
        assertEquals(1, notNow)
    }

    @Test
    fun onceAndroidWontAskItLeadsToSettings() {
        show(PermissionStatus.BLOCKED)
        compose.onNodeWithText("Android won't ask again", substring = true).assertExists()
        compose.onNodeWithText("Open settings").performClick()
        assertEquals(1, allowed)
    }

    @Test
    fun allowedShowsNothing() {
        show(PermissionStatus.GRANTED)
        compose.onNodeWithText("Allow").assertDoesNotExist()
    }
}
