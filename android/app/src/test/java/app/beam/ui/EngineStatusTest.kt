package app.beam.ui

import app.beam.core.app.BeamParts
import app.beam.core.app.StartupProblem
import app.beam.core.app.StartupState
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineStatusTest {
    @Test
    fun startingShowsStarting() {
        val state: StartupState<BeamParts> = StartupState.Starting
        assertEquals(EngineStatus.Starting, state.toEngineStatus())
    }

    @Test
    fun aFailureShowsItsProblem() {
        val state: StartupState<BeamParts> = StartupState.Failed(IOException("no space"))
        assertEquals(EngineStatus.Failed(StartupProblem.STORAGE), state.toEngineStatus())
    }
}
