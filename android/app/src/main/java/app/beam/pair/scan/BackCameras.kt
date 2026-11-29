package app.beam.pair.scan

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.edit
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Every back camera Beam can open, the phone's default first. Phones list their cameras in a
 * fixed order, so an index into this list names the same camera next time.
 */
fun backCameras(provider: ProcessCameraProvider): List<CameraSelector> = provider
    .availableCameraInfos
    .filter { it.lensFacing == CameraSelector.LENS_FACING_BACK }
    .map { it.cameraSelector }

/**
 * After camera [blank] showed no picture, the next of [count] back cameras to try that isn't
 * in [tried], or null once every one was tried.
 */
fun nextCamera(blank: Int, count: Int, tried: Collection<Int>): Int? =
    (1 until count).map { (blank + it) % count }.firstOrNull { it !in tried }

/**
 * Whether a frame's luminance plane ([luma], rows [rowStride] bytes apart) shows a picture.
 * A broken camera can open fine and send only flat black; anything with some light or some
 * detail counts. Samples a grid, so it costs next to nothing per frame.
 */
fun showsPicture(luma: ByteBuffer, width: Int, height: Int, rowStride: Int): Boolean {
    var darkest = MAX_LUMA
    var brightest = 0
    var total = 0
    for (row in 0 until GRID) {
        for (column in 0 until GRID) {
            val y = (row * 2 + 1) * height / (GRID * 2)
            val x = (column * 2 + 1) * width / (GRID * 2)
            val value = luma.get(y * rowStride + x).toInt() and MAX_LUMA
            darkest = minOf(darkest, value)
            brightest = maxOf(brightest, value)
            total += value
        }
    }
    return total / (GRID * GRID) >= MIN_MEAN || brightest - darkest >= MIN_RANGE
}

/** What the frames of one camera showed so far, written by the analysis thread. */
class FrameWatch {
    private val picture = AtomicBoolean(false)

    /** True once any frame showed a picture. */
    val sawPicture: Boolean get() = picture.get()

    fun saw(showsPicture: Boolean) {
        if (showsPicture) picture.set(true)
    }
}

/** The back camera that last showed a picture, so the next scan starts with it. */
object CameraMemory {
    private const val FILE = "scan"
    private const val KEY = "back_camera"

    fun last(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY, 0)

    fun keep(context: Context, camera: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putInt(KEY, camera) }
    }
}

/** How long a camera has to show a picture before the next one is tried. */
const val PICTURE_WAIT_MS = 8_000L

private const val GRID = 16
private const val MAX_LUMA = 0xFF

/** Black on most sensors is a luminance of about 16; a lit scene averages well above 24. */
private const val MIN_MEAN = 24

/** Even a dim scene varies this much across the frame; a dead sensor doesn't. */
private const val MIN_RANGE = 24
