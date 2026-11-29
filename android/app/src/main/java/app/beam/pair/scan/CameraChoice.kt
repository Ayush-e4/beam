package app.beam.pair.scan

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue

/** What to tell the person about the camera, if anything. */
enum class CameraNote { NONE, TRYING_ANOTHER, NO_PICTURE, NO_CAMERA }

/**
 * Which back camera scans: the one that worked last time, then each other in turn while one
 * shows no picture (a broken main camera often opens fine and sends only black), or the next
 * one when the person asks.
 */
@Stable
class CameraChoice(
    start: Int,
    /** Called with each camera it moves to, to start there next time. */
    private val onSwitched: (Int) -> Unit = {},
    switched: Boolean = false
) {
    private var tried = emptySet<Int>()

    /** True once it moved from the first camera: the one before may take a while to let go. */
    var switched by mutableStateOf(switched)
        private set

    /** The back camera in use, by its place in [backCameras]. */
    var index by mutableIntStateOf(start)
        private set

    /** How many back cameras there are; 0 until one has opened. */
    var count by mutableIntStateOf(0)
        private set

    var hasTorch by mutableStateOf(false)
        private set

    var note by mutableStateOf(CameraNote.NONE)
        private set

    fun update(status: CameraStatus) {
        when (status) {
            is CameraStatus.Ready -> {
                count = status.count
                hasTorch = status.hasTorch
            }
            is CameraStatus.Showing -> note = CameraNote.NONE
            is CameraStatus.Blank -> {
                tried = tried + status.index
                count = status.count
                hasTorch = false
                val next = nextCamera(status.index, status.count, tried)
                if (next != null) {
                    moveTo(next)
                    note = CameraNote.TRYING_ANOTHER
                } else {
                    note = CameraNote.NO_PICTURE
                }
            }
            CameraStatus.Failed -> note = CameraNote.NO_CAMERA
        }
    }

    /** The person asked for the next camera; from there, blank ones are skipped again. */
    fun switch() {
        if (count < 2) return
        tried = emptySet()
        moveTo((index + 1) % count)
        note = CameraNote.NONE
    }

    private fun moveTo(camera: Int) {
        index = camera
        switched = true
        onSwitched(camera)
    }

    companion object {
        /** Keeps the camera across activity restarts (a rotation would go back to the first). */
        fun saver(onSwitched: (Int) -> Unit): Saver<CameraChoice, List<Int>> = Saver(
            save = { listOf(it.index, if (it.switched) 1 else 0) },
            restore = { CameraChoice(it[0], onSwitched, switched = it[1] == 1) }
        )
    }
}
