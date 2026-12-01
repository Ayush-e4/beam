package app.beam.core.clipboard

import app.beam.core.BeamException
import app.beam.core.ClipLinkInterface
import app.beam.core.IncomingOffer
import app.beam.core.OutgoingTransfer
import app.beam.core.ProgressListener
import app.beam.core.ReceivedClip
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Work that runs alongside each link, such as taking a browser's file offers. */
class ClipLinksAlongsideTest {
    /** A link that lasts until [stop]. */
    private class Link : ClipLinkInterface {
        private val arrive = Channel<ReceivedClip>()

        override suspend fun nextClip(): ReceivedClip? = arrive.receiveCatching().getOrNull()

        override fun peerKey(): ByteArray = ByteArray(32) { 3 }

        override suspend fun nextOffer(): IncomingOffer = awaitCancellation()

        override suspend fun sendFiles(
            transfer: OutgoingTransfer,
            progress: ProgressListener
        ): app.beam.core.SendResult = throw BeamException.Protocol("no files here")

        override suspend fun sendText(text: String, sensitive: Boolean) = true

        override suspend fun sendImage(mime: String, bytes: ByteArray, sensitive: Boolean) = true

        override fun stop() {
            arrive.close()
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val links = ClipLinks(scope, {}, {}, { _, _ -> })

    @After
    fun stop() = scope.cancel()

    @Test
    fun `work runs alongside each link and stops when it ends`(): Unit = runBlocking {
        val started = Channel<ClipLinkInterface>(Channel.UNLIMITED)
        val ended = CompletableDeferred<Unit>()
        links.alongEachLink { _, link ->
            started.send(link)
            try {
                awaitCancellation()
            } finally {
                ended.complete(Unit)
            }
        }
        val link = Link()
        val device = links.add("Chrome on Mac", link)

        assertSame(link, withTimeout(5_000) { started.receive() })
        assertSame(link, links.linkWith(device))

        link.stop()

        withTimeout(5_000) { ended.await() }
        withTimeout(5_000) { links.linked.first { it.isEmpty() } }
        assertNull(links.linkWith(device))
    }

    @Test
    fun `each link gets its own work`(): Unit = runBlocking {
        val seen = Channel<String>(Channel.UNLIMITED)
        links.alongEachLink { device, _ -> seen.send(device.name) }
        links.add("A", Link())
        links.add("B", Link())
        val names = withTimeout(5_000) { setOf(seen.receive(), seen.receive()) }
        assertEquals(setOf("A", "B"), names)
    }
}
