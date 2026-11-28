package app.beam.core.app

import app.beam.core.BeamException
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import org.junit.Assert.assertEquals
import org.junit.Test

class StartupProblemTest {
    @Test
    fun keystoreRefusalsAreKeystoreProblems() {
        assertEquals(StartupProblem.KEYSTORE, StartupProblem.of(GeneralSecurityException("gone")))
        // What Keystore throws when the secure hardware gives up.
        assertEquals(StartupProblem.KEYSTORE, StartupProblem.of(ProviderException("failed")))
    }

    @Test
    fun fileFailuresAreStorageProblems() {
        assertEquals(StartupProblem.STORAGE, StartupProblem.of(IOException("no space")))
        assertEquals(StartupProblem.STORAGE, StartupProblem.of(BeamException.Storage("no space")))
    }

    @Test
    fun otherEngineFailuresAreEngineProblems() {
        assertEquals(StartupProblem.ENGINE, StartupProblem.of(BeamException.Internal("threads")))
    }

    @Test
    fun anythingElseIsUnexpected() {
        assertEquals(StartupProblem.UNEXPECTED, StartupProblem.of(IllegalStateException("bug")))
    }
}
