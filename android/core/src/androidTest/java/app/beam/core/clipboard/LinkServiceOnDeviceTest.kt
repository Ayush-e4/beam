package app.beam.core.clipboard

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The link service on a real phone when links end and begin again quickly, as when a browser
 * reconnects: each start Android is asked for must reach the foreground, or Android crashes
 * the app about ten seconds later. The screen must be on and unlocked.
 */
@RunWith(AndroidJUnit4::class)
class LinkServiceOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val links = ClipLinks.get(context)

    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    @After
    fun unlink() {
        links.disconnectAll()
        runBlocking { withTimeout(TIMEOUT_MS) { links.linked.first { it.isEmpty() } } }
    }

    @Test
    fun linkingAgainAsTheLastLinkEndsKeepsTheServiceUp() = runBlocking {
        repeat(ROUNDS) {
            links.add("Test browser", FakeLink())
            withTimeout(TIMEOUT_MS) { links.linked.first { it.isNotEmpty() } }
            links.disconnectAll()
            withTimeout(TIMEOUT_MS) { links.linked.first { it.isEmpty() } }
        }
        links.add("Test browser", FakeLink())
        delay(FOREGROUND_DEADLINE_MS) // a start that never reached the foreground crashes here
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue(
            "the last link's notification shows",
            manager.activeNotifications.any { it.id == NOTIFICATION_ID }
        )
    }

    private companion object {
        const val ROUNDS = 30
        const val TIMEOUT_MS = 10_000L
        const val FOREGROUND_DEADLINE_MS = 12_000L
        const val NOTIFICATION_ID = 3
    }
}
