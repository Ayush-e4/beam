package app.beam.core.clipboard

import android.content.Context
import android.content.Intent

/**
 * What another app shared with "Share → Beam": text (a link, a message, a code) or one image.
 *
 * The intent comes from any app, so only `content:` images from other apps' providers are
 * read: a `file:` URI or one of Beam's own providers could otherwise make Beam send its own
 * private files.
 */
internal object SharedClip {
    fun read(context: Context, intent: Intent): ClipboardRead {
        if (intent.action != Intent.ACTION_SEND) return ClipboardRead.Unsupported
        val type = intent.type ?: return ClipboardRead.Unsupported
        return when {
            type.startsWith("image/") -> {
                val uri = SharedUris.stream(intent) ?: return ClipboardRead.Empty
                if (!SharedUris.isOthersContent(context, uri)) return ClipboardRead.Unsupported
                ClipReading.image(context, uri, sensitive = false)
            }
            type.startsWith("text/") ->
                ClipReading.text(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(), false)
            else -> ClipboardRead.Unsupported
        }
    }
}
