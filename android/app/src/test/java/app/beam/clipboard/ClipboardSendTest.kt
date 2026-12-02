package app.beam.clipboard

import app.beam.core.clipboard.ClipboardRead
import app.beam.core.clipboard.OutgoingClip
import app.beam.core.clipboard.SendResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClipboardSendTest {
    private val copied = ClipboardRead.Found(OutgoingClip.Text("hello", sensitive = false))

    @Test
    fun sendingReadsTheClipboardAndSaysHowItWent() = runTest(UnconfinedTestDispatcher()) {
        val delivered = mutableListOf<ClipboardRead>()
        val send = ClipboardSend(this, read = { copied }, deliver = {
            delivered += it
            SendResult.SENT
        })
        assertEquals(SendState.Idle, send.state.value)
        send.send()
        assertEquals(listOf<ClipboardRead>(copied), delivered)
        assertEquals(SendState.Done(SendResult.SENT), send.state.value)
    }

    @Test
    fun aSecondTapWhileSendingSendsNothingMore() = runTest(UnconfinedTestDispatcher()) {
        val answer = CompletableDeferred<SendResult>()
        var reads = 0
        val send = ClipboardSend(this, read = {
            reads++
            copied
        }, deliver = { answer.await() })
        send.send()
        assertEquals(SendState.Sending, send.state.value)
        send.send()
        answer.complete(SendResult.NOBODY_LINKED)
        assertEquals(1, reads)
        assertEquals(SendState.Done(SendResult.NOBODY_LINKED), send.state.value)
    }

    @Test
    fun anEmptyClipboardIsSaidToo() = runTest(UnconfinedTestDispatcher()) {
        val send = ClipboardSend(this, read = { ClipboardRead.Empty }, deliver = {
            if (it == ClipboardRead.Empty) SendResult.NOTHING_COPIED else SendResult.SENT
        })
        send.send()
        assertEquals(SendState.Done(SendResult.NOTHING_COPIED), send.state.value)
        send.send()
        assertEquals(SendState.Done(SendResult.NOTHING_COPIED), send.state.value)
    }
}
