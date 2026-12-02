package app.beam.share

import app.beam.core.app.StartupState
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class SheetStartupTest {
    @Test
    fun whileBeamStartsTheListIsNotKnownYet() {
        assertEquals(SheetStartup.STARTING, StartupState.Starting.sheetStartup(listed = false))
    }

    @Test
    fun readyButNotListedYetIsStillStartingNotEmpty() {
        assertEquals(SheetStartup.STARTING, StartupState.Ready(Unit).sheetStartup(listed = false))
        assertEquals(SheetStartup.READY, StartupState.Ready(Unit).sheetStartup(listed = true))
    }

    @Test
    fun aFailedStartIsSaidSo() {
        val failed = StartupState.Failed(IOException("no space"))
        assertEquals(SheetStartup.FAILED, failed.sheetStartup(listed = false))
    }
}
