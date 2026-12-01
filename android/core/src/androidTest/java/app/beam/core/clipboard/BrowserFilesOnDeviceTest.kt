package app.beam.core.clipboard

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.beam.core.DeclineReason
import app.beam.core.DeviceIdentity
import app.beam.core.Engine
import app.beam.core.ProgressListener
import app.beam.core.SendResult
import app.beam.core.trust.TrustedDevices
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The phone's half of the real files test with the web app in Chromium on a Mac over Wi-Fi
 * (`tools/phone-files-test.sh` runs both). It links with the browser showing the code it is
 * given, then, next to the link: accepts the browser's first offer, declines its second, and
 * sends a file back. It logs each step (tag BeamE2E) with hashes for the Mac to compare.
 * Skipped unless run with `-e browserCode BEAM1:…`. The screen must be on and unlocked.
 */
@RunWith(AndroidJUnit4::class)
class BrowserFilesOnDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private object Quiet : ProgressListener {
        override fun onProgress(bytesDone: ULong, bytesTotal: ULong) = Unit
    }

    @Test
    fun movesFilesWithTheWebAppOnAMac(): Unit = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val code = arguments.getString("browserCode")
        assumeTrue("run by tools/phone-files-test.sh", code != null)
        val signaling = arguments.getString("signaling") ?: "ws://127.0.0.1:8787"
        val root = File(context.cacheDir, "browser-files-test").apply {
            deleteRecursively()
            mkdirs()
        }
        val inbox = File(root, "inbox").apply { mkdirs() }
        val links = ClipLinks.get(context)
        Engine(DeviceIdentity.generate()).use { engine ->
            val trusted = TrustedDevices(File(root, "trusted-devices.bin"))
            val pending = BrowserLinking(
                engine,
                links,
                trusted,
                signaling
            ).start(checkNotNull(code))
            Log.i(TAG, "ANNOUNCED")
            val toCheck = withTimeout(STEP_MS) { pending.connect("Galaxy S21 FE") }
            Log.i(TAG, "CODE ${toCheck.verificationCode}")
            val browser = pending.trust(toCheck.name)
            val device = withTimeout(STEP_MS) { links.linked.first { it.isNotEmpty() } }.single()
            val link = checkNotNull(links.linkWith(device))
            Log.i(TAG, "LINKED ${browser.name}")

            val offer = withTimeout(STEP_MS) { link.nextOffer() }
            val saved = offer.use { it.accept(inbox.path, emptyList(), Quiet) }
            val file = File(saved.single())
            Log.i(TAG, "RECEIVED ${file.name} sha=${sha256(file)}")

            val second = withTimeout(STEP_MS) { link.nextOffer() }
            second.use { it.decline(DeclineReason.USER_DECLINED) }
            Log.i(TAG, "DECLINED")

            val outgoing = File(root, "from-the-phone.bin").apply {
                writeBytes(Random.nextBytes(SEND_LEN))
            }
            Log.i(TAG, "SENDING sha=${sha256(outgoing)}")
            val result = engine.prepareSend(listOf(outgoing.path)).use {
                link.sendFiles(it, Quiet)
            }
            assertEquals(SendResult.Delivered, result)
            Log.i(TAG, "SENT")

            withTimeout(STEP_MS) { links.linked.first { it.isEmpty() } }
            Log.i(TAG, "ENDED")
        }
        root.deleteRecursively()
    }

    private fun sha256(file: File): String = MessageDigest.getInstance("SHA-256")
        .digest(file.readBytes())
        .joinToString("") { "%02x".format(it) }

    private companion object {
        const val TAG = "BeamE2E"
        const val STEP_MS = 120_000L
        const val SEND_LEN = 3 * 1024 * 1024
    }
}
