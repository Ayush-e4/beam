package app.beam.core.clipboard

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test

/** What "Share → Beam" sends like the clipboard, and what as files. */
class ShareKindTest {
    private fun send(type: String?, hasText: Boolean = false, hasStream: Boolean = false) =
        shareKind(Intent.ACTION_SEND, type, hasText, hasStream)

    @Test
    fun textAndOneImageGoLikeTheClipboard() {
        assertEquals(ShareKind.CLIP, send("text/plain", hasText = true))
        assertEquals(ShareKind.CLIP, send("image/jpeg", hasStream = true))
    }

    @Test
    fun anyOtherFileGoesAsAFile() {
        assertEquals(ShareKind.FILES, send("application/pdf", hasStream = true))
        assertEquals(ShareKind.FILES, send("video/mp4", hasStream = true))
        // A text file from a file manager comes as a stream, with no text of its own.
        assertEquals(ShareKind.FILES, send("text/plain", hasStream = true))
    }

    @Test
    fun severalOfAnythingGoAsFiles() {
        assertEquals(
            ShareKind.FILES,
            shareKind(Intent.ACTION_SEND_MULTIPLE, "image/*", hasText = false, hasStream = false)
        )
    }

    @Test
    fun aShareWithNothingAttachedIsLeftToTheClipboardToSaySo() {
        assertEquals(ShareKind.CLIP, send("application/pdf"))
    }

    @Test
    fun otherActionsAreNoShare() {
        assertEquals(ShareKind.NONE, shareKind(Intent.ACTION_VIEW, "text/plain", true, false))
    }
}
