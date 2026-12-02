package app.beam.clipboard

import app.beam.R
import app.beam.core.ClipKind
import app.beam.core.clipboard.RecentClip
import app.beam.core.clipboard.SendResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardRowsTest {
    private fun clip(kind: ClipKind, sensitive: Boolean) =
        RecentClip("Chrome", kind, preview = null, sensitive = sensitive, atMillis = 0L)

    @Test
    fun arrivalsWithoutAPreviewSayWhatTheyWere() {
        assertEquals(R.string.clipboard_image, placeholderFor(clip(ClipKind.IMAGE, false)))
        assertEquals(R.string.clipboard_hidden_code, placeholderFor(clip(ClipKind.CODE, true)))
        assertEquals(R.string.clipboard_hidden, placeholderFor(clip(ClipKind.TEXT, true)))
        assertEquals(R.string.clipboard_empty_text, placeholderFor(clip(ClipKind.TEXT, false)))
    }

    @Test
    fun onlyResultsThatDidNotSendAreProblems() {
        assertFalse(isProblem(SendResult.SENT))
        assertFalse(isProblem(SendResult.ALREADY_THERE))
        SendResult.entries.filter { it != SendResult.SENT && it != SendResult.ALREADY_THERE }
            .forEach { assertTrue("$it", isProblem(it)) }
    }
}
