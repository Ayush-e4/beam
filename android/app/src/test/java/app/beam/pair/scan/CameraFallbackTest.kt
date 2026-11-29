package app.beam.pair.scan

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraFallbackTest {
    private fun frame(width: Int = 64, height: Int = 48, pixel: (Int, Int) -> Int): ByteBuffer {
        val stride = width + 16 // rows padded, as camera planes often are
        val bytes = ByteArray(stride * height)
        for (y in 0 until height) {
            for (x in 0 until width) bytes[y * stride + x] = pixel(x, y).toByte()
        }
        return ByteBuffer.wrap(bytes)
    }

    private fun showsPicture(pixel: (Int, Int) -> Int) =
        showsPicture(frame(pixel = pixel), 64, 48, 80)

    @Test
    fun aDeadSensorsFlatBlackIsNoPicture() {
        assertFalse(showsPicture { _, _ -> 16 })
        assertFalse(showsPicture { x, _ -> 14 + x % 4 })
    }

    @Test
    fun lightOrDetailIsAPicture() {
        assertTrue("a plain lit wall", showsPicture { _, _ -> 140 })
        assertTrue("a dim room with something in it", showsPicture { x, _ -> dimRoom(x) })
        assertTrue("bright pixels read as unsigned", showsPicture { _, _ -> 250 })
    }

    @Test
    fun theNextCameraIsOneNotTriedYet() {
        assertEquals(1, nextCamera(blank = 0, count = 2, tried = setOf(0)))
        assertEquals(2, nextCamera(blank = 1, count = 3, tried = setOf(0, 1)))
        assertEquals(0, nextCamera(blank = 1, count = 2, tried = setOf(1)))
        assertNull(nextCamera(blank = 1, count = 2, tried = setOf(0, 1)))
        assertNull(
            "a phone with one back camera",
            nextCamera(blank = 0, count = 1, tried = setOf(0))
        )
    }

    @Test
    fun aBlankCameraGivesWayToTheNext() {
        val kept = mutableListOf<Int>()
        val choice = CameraChoice(start = 0, onSwitched = { kept += it })
        assertFalse(choice.switched)
        choice.update(CameraStatus.Blank(index = 0, count = 2))
        assertEquals(1, choice.index)
        assertEquals(CameraNote.TRYING_ANOTHER, choice.note)
        assertTrue("the next one waits for the broken one to let go", choice.switched)
        assertEquals("next time starts with the working camera", listOf(1), kept)

        choice.update(CameraStatus.Showing(index = 1))
        assertEquals(CameraNote.NONE, choice.note)
    }

    @Test
    fun whenEveryCameraIsBlankItSaysSoAndStays() {
        val choice = CameraChoice(start = 1)
        choice.update(CameraStatus.Blank(index = 1, count = 2))
        assertEquals(0, choice.index)
        choice.update(CameraStatus.Blank(index = 0, count = 2))
        assertEquals(0, choice.index)
        assertEquals(CameraNote.NO_PICTURE, choice.note)
    }

    @Test
    fun switchingByHandMovesOnAndTriesAgain() {
        val choice = CameraChoice(start = 0)
        choice.switch()
        assertEquals("nothing to switch to before a camera opened", 0, choice.index)

        choice.update(CameraStatus.Blank(index = 0, count = 2))
        choice.update(CameraStatus.Blank(index = 1, count = 2))
        assertEquals("all blank: it stays on the last one", 1, choice.index)
        choice.switch()
        assertEquals(0, choice.index)
        assertEquals(CameraNote.NONE, choice.note)
        choice.update(CameraStatus.Blank(index = 0, count = 2))
        assertEquals("blank cameras are skipped again after a switch", 1, choice.index)
    }

    private fun dimRoom(x: Int) = if (x < 32) 10 else 60
}
