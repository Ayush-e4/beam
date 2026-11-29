package app.beam.core.app

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartupTest {
    private var builds = 0
    private val failures = mutableListOf<Exception>()
    private var failWith: Exception? = null
    private var gate: CompletableDeferred<Unit>? = null

    /** Like Beam's own scope: a failed build mustn't take the scope down with it. */
    private fun TestScope.appScope() =
        CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))

    private fun startup(scope: CoroutineScope) = Startup(scope, onFailed = { failures += it }) {
        builds++
        gate?.await()
        failWith?.let { throw it }
        "parts #$builds"
    }

    private fun appTest(body: suspend TestScope.(Startup<String>) -> Unit) = runTest {
        val scope = appScope()
        try {
            body(startup(scope))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun nothingIsBuiltUntilAskedFor() = appTest { startup ->
        runCurrent()
        assertEquals(0, builds)
        assertEquals(StartupState.Starting, startup.state.value)
    }

    @Test
    fun everyCallerSharesOneBuild() = appTest { startup ->
        gate = CompletableDeferred()
        val first = async { startup.await() }
        val second = async { startup.await() }
        runCurrent()
        assertEquals(StartupState.Starting, startup.state.value)

        gate?.complete(Unit)
        assertEquals("parts #1", first.await())
        assertSame(first.await(), second.await())
        assertEquals(StartupState.Ready("parts #1"), startup.state.value)
        assertEquals(1, builds)
    }

    @Test
    fun aFailureIsKeptAndToldOnce() = appTest { startup ->
        val problem = IOException("storage full")
        failWith = problem

        assertThrowsLike(problem) { startup.await() }
        assertEquals(StartupState.Failed(problem), startup.state.value)
        assertEquals(listOf(problem), failures)

        // Asking again doesn't build again: every caller sees the same reason.
        assertThrowsLike(problem) { startup.await() }
        assertEquals(1, builds)
        assertEquals(1, failures.size)
    }

    /**
     * Checks [block] throws [expected]. Debug builds of kotlinx.coroutines rethrow a copy
     * with the caller's stack trace, so compare the type and message, not the instance.
     */
    private suspend fun assertThrowsLike(expected: Exception, block: suspend () -> Unit) {
        val thrown = runCatching { block() }.exceptionOrNull()
        assertEquals(expected::class, thrown?.let { it::class })
        assertEquals(expected.message, thrown?.message)
    }

    @Test
    fun retryBuildsAgainAfterAFailure() = appTest { startup ->
        failWith = IOException("storage full")
        startup.start()
        runCurrent()

        failWith = null
        startup.retry()
        assertEquals(StartupState.Starting, startup.state.value)
        runCurrent()
        assertEquals(StartupState.Ready("parts #2"), startup.state.value)
        assertEquals("parts #2", startup.await())
    }

    @Test
    fun retryDoesNothingOnceReady() = appTest { startup ->
        assertEquals("parts #1", startup.await())
        startup.retry()
        runCurrent()
        assertEquals(1, builds)
        assertEquals(StartupState.Ready("parts #1"), startup.state.value)
    }

    @Test
    fun retryDoesNothingWhileStarting() = appTest { startup ->
        gate = CompletableDeferred()
        startup.start()
        runCurrent()
        startup.retry()
        gate?.complete(Unit)
        runCurrent()
        assertEquals(1, builds)
        assertEquals(StartupState.Ready("parts #1"), startup.state.value)
    }
}
