package app.beam.core.clipboard

import app.beam.core.ClipBody
import app.beam.core.ClipKind
import app.beam.core.ReceivedClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecentClipTest {
    @Test
    fun `long text is cut to a preview`() {
        val long = "a".repeat(RecentClip.PREVIEW_CHARS + 50)
        val clip = ReceivedClip(ClipBody.Text(long), ClipKind.TEXT, false, null)
        val recent = RecentClip.of("Pixel", clip, 5L)
        assertEquals(RecentClip.PREVIEW_CHARS, recent.preview?.length)
        assertEquals(5L, recent.atMillis)
    }

    @Test
    fun `images and sensitive text keep no preview`() {
        val image =
            ReceivedClip(ClipBody.Image("image/png", ByteArray(4)), ClipKind.IMAGE, false, null)
        val secret = ReceivedClip(ClipBody.Text("hunter2"), ClipKind.TEXT, true, null)
        assertNull(RecentClip.of("Pixel", image, 0L).preview)
        assertNull(RecentClip.of("Pixel", secret, 0L).preview)
        assertEquals(ClipKind.IMAGE, RecentClip.of("Pixel", image, 0L).kind)
    }
}
