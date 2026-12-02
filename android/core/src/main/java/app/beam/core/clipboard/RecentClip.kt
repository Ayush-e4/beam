package app.beam.core.clipboard

import app.beam.core.ClipBody
import app.beam.core.ClipKind
import app.beam.core.ReceivedClip

/**
 * An item a linked device copied, as Beam lists it afterwards: text cut to a [preview], and
 * nothing of images or of sensitive items (passwords, one-time codes), which stay out of
 * previews and history.
 */
data class RecentClip(
    /** The name of the device that copied it. */
    val device: String,
    val kind: ClipKind,
    /** The start of the text; null for images and sensitive items. */
    val preview: String?,
    val sensitive: Boolean,
    /** When it arrived, in milliseconds since the epoch. */
    val atMillis: Long
) {
    companion object {
        /** The longest [preview] kept. */
        const val PREVIEW_CHARS = 280

        fun of(device: String, clip: ReceivedClip, atMillis: Long): RecentClip {
            val text = (clip.body as? ClipBody.Text)?.text
            val preview = text?.takeUnless { clip.sensitive }?.take(PREVIEW_CHARS)
            return RecentClip(device, clip.kind, preview, clip.sensitive, atMillis)
        }
    }
}
