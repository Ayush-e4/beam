package app.beam.core.clipboard

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager

/**
 * "Share → Beam". Text and single images go like the clipboard: the window closes at once,
 * then a toast says how it went. Other files, or several items, go as a transfer, as does an
 * image too big for the clipboard: the app's chooser ([ChooseDevice]) asks which device they
 * go to. Without one, they go to the linked browsers, and this window, which nobody sees and
 * which lets touches through, stays until Beam has opened them.
 */
class ShareToBeamActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val kind = SharedUris.kind(intent)
        val clip = if (kind == ShareKind.CLIP) SharedClip.read(this, intent) else null
        if (kind == ShareKind.FILES || clip == ClipboardRead.TooLarge) {
            val files = SharedUris.files(this, intent)
            if (ChooseDevice.open(this, files)) {
                finish()
                return
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
            FileSharing.sendAndTell(this, files) { finish() }
            return
        }
        finish()
        ClipSending.sendAndTell(this, clip ?: ClipboardRead.Unsupported)
    }
}
