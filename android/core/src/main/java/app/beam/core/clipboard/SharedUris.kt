package app.beam.core.clipboard

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

/** How Beam sends what another app shared with it. */
internal enum class ShareKind {
    /** Text, or one image, sent like the clipboard. */
    CLIP,

    /** Files, sent to the linked browsers as a transfer. */
    FILES,

    /** Not a share. */
    NONE
}

/**
 * Text and images go like the clipboard, which pastes them on the other side; any other
 * file, or several of anything, goes as files.
 */
internal fun shareKind(action: String?, type: String?, hasText: Boolean, hasStream: Boolean) =
    when (action) {
        Intent.ACTION_SEND_MULTIPLE -> ShareKind.FILES
        Intent.ACTION_SEND -> when {
            type?.startsWith("image/") == true -> ShareKind.CLIP
            !hasText && hasStream -> ShareKind.FILES
            else -> ShareKind.CLIP
        }
        else -> ShareKind.NONE
    }

/** The `content:` URIs a share carries. */
internal object SharedUris {
    fun kind(intent: Intent): ShareKind = shareKind(
        intent.action,
        intent.type,
        hasText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT) != null,
        hasStream = stream(intent) != null
    )

    /**
     * The files [intent] shares that other apps serve: a `file:` URI or one of Beam's own
     * providers could otherwise make Beam send its own private files.
     */
    fun files(context: Context, intent: Intent): List<Uri> {
        val all = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            streams(intent)
        } else {
            listOfNotNull(stream(intent))
        }
        return all.filter { isOthersContent(context, it) }
    }

    fun stream(intent: Intent): Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        @Suppress("DEPRECATION") // the typed overload is Android 13+
        intent.getParcelableExtra(Intent.EXTRA_STREAM)
    }

    private fun streams(intent: Intent): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION") // the typed overload is Android 13+
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
        }.orEmpty()

    /** A `content:` URI served by another app, never by Beam itself. */
    fun isOthersContent(context: Context, uri: Uri): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return false
        val authority = uri.authority ?: return false
        val manager = context.packageManager
        val provider = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.resolveContentProvider(authority, PackageManager.ComponentInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION") // the typed flags are Android 13+
            manager.resolveContentProvider(authority, 0)
        }
        return provider != null && provider.packageName != context.packageName
    }
}
