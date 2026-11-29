package app.beam.pair

import app.beam.core.clipboard.BrowserToCheck
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairFlowTest {
    private class FakeComputer : PendingBrowser {
        val arrives = CompletableDeferred<Unit>().apply { complete(Unit) }
        var phoneName: String? = null
        var trustedAs: String? = null
        var trustFails: Exception? = null
        var closed = false

        override suspend fun connect(phoneName: String): BrowserToCheck {
            this.phoneName = phoneName
            arrives.await()
            return BrowserToCheck("Chrome on macOS", "042 917")
        }

        override suspend fun trust(name: String) {
            trustFails?.let { throw it }
            trustedAs = name
        }

        override fun close() {
            closed = true
        }
    }

    private val computer = FakeComputer()
    private val codes = mutableListOf<String>()
    private val warnings = mutableListOf<String>()

    private fun TestScope.flow(
        available: Boolean = true,
        linker: suspend () -> BrowserLinker = {
            BrowserLinker {
                codes += it
                computer
            }
        }
    ) = PairFlow(
        scope = this,
        linker = linker,
        phoneName = "Galaxy S21 FE",
        available = available,
        connectTimeoutMs = 30_000,
        warn = { message, _ -> warnings += message }
    )

    @Test
    fun startsScanningOrSaysPairingIsUnavailable() = runTest {
        assertEquals(PairStep.Scanning, flow().step.value)
        assertEquals(
            PairStep.Failed(PairProblem.UNAVAILABLE),
            flow(available = false).step.value
        )
    }

    @Test
    fun aScannedCodeShowsTheCodeToCheckWithoutTrustingYet() = runTest {
        val flow = flow()
        flow.scanned("BEAM1:ABC")
        assertEquals(PairStep.Connecting, flow.step.value)
        advanceUntilIdle()
        assertEquals(PairStep.Checking("Chrome on macOS", "042 917"), flow.step.value)
        assertEquals(listOf("BEAM1:ABC"), codes)
        assertEquals("Galaxy S21 FE", computer.phoneName)
        assertNull(computer.trustedAs)
    }

    @Test
    fun oneCodeStartsOneAttempt() = runTest {
        val flow = flow()
        flow.scanned("BEAM1:ABC")
        flow.scanned("BEAM1:ABC")
        advanceUntilIdle()
        assertEquals(1, codes.size)
    }

    @Test
    fun trustingKeepsTheChosenNameOrTheComputersOwn() = runTest {
        val flow = flow()
        flow.scanned("BEAM1:ABC")
        advanceUntilIdle()
        flow.trust("  Work laptop ")
        assertEquals(true, (flow.step.value as PairStep.Checking).trusting)
        advanceUntilIdle()
        assertEquals(PairStep.Paired("Work laptop"), flow.step.value)
        assertEquals("Work laptop", computer.trustedAs)
        flow.close()
        assertFalse("a linked computer stays linked", computer.closed)

        val again = FakeComputer()
        val second = flow(linker = { BrowserLinker { again } })
        second.scanned("BEAM1:DEF")
        advanceUntilIdle()
        second.trust(" ")
        advanceUntilIdle()
        assertEquals("Chrome on macOS", again.trustedAs)
    }

    @Test
    fun codesThatDontMatchDropTheComputer() = runTest {
        val flow = flow()
        flow.scanned("BEAM1:ABC")
        advanceUntilIdle()
        flow.reject()
        assertEquals(PairStep.Failed(PairProblem.MISMATCH), flow.step.value)
        assertTrue(computer.closed)
        assertNull(computer.trustedAs)
    }

    @Test
    fun aComputerThatNeverConnectsIsUnreachable() = runTest {
        val silent = FakeComputer()
        val waiting = object : PendingBrowser by silent {
            override suspend fun connect(phoneName: String): BrowserToCheck =
                CompletableDeferred<BrowserToCheck>().await()
        }
        val flow = flow(linker = { BrowserLinker { waiting } })
        flow.scanned("BEAM1:ABC")
        advanceTimeBy(29_000)
        assertEquals(PairStep.Connecting, flow.step.value)
        advanceTimeBy(2_000)
        assertEquals(PairStep.Failed(PairProblem.UNREACHABLE), flow.step.value)
        assertTrue(silent.closed)
    }

    @Test
    fun eachFailureIsExplained() = runTest {
        val notStarted = flow(linker = { throw IOException("Keystore said no") })
        notStarted.scanned("BEAM1:ABC")
        advanceUntilIdle()
        assertEquals(PairStep.Failed(PairProblem.NOT_STARTED), notStarted.step.value)

        val noWifi = flow(linker = { BrowserLinker { throw PairFailure(PairProblem.NO_WIFI) } })
        noWifi.scanned("BEAM1:ABC")
        advanceUntilIdle()
        assertEquals(PairStep.Failed(PairProblem.NO_WIFI), noWifi.step.value)

        computer.trustFails = IllegalStateException("surprise")
        val unexpected = flow()
        unexpected.scanned("BEAM1:ABC")
        advanceUntilIdle()
        unexpected.trust("Mac")
        advanceUntilIdle()
        assertEquals(PairStep.Failed(PairProblem.UNEXPECTED), unexpected.step.value)
        assertTrue(computer.closed)
        assertEquals(3, warnings.size)
    }

    @Test
    fun restartingStopsTheAttemptAndScansAgain() = runTest {
        val waiting = object : PendingBrowser by computer {
            override suspend fun connect(phoneName: String): BrowserToCheck =
                CompletableDeferred<BrowserToCheck>().await()
        }
        val flow = flow(linker = { BrowserLinker { waiting } })
        flow.scanned("BEAM1:ABC")
        advanceTimeBy(1_000)
        flow.restart()
        assertEquals(PairStep.Scanning, flow.step.value)
        assertTrue(computer.closed)
        advanceUntilIdle()
        assertEquals("a stopped attempt changes nothing", PairStep.Scanning, flow.step.value)
    }
}
