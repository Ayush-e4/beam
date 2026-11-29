package app.beam.core.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where a [Startup] is. */
sealed interface StartupState<out T> {
    /** Not asked for yet, or being built. */
    data object Starting : StartupState<Nothing>

    data class Ready<T>(val value: T) : StartupState<T>

    /** The build threw [cause]; it stays failed until [Startup.retry]. */
    data class Failed(val cause: Exception) : StartupState<Nothing>
}

/**
 * Builds a [T] once, in [scope], the first time it is asked for, and shares it with every
 * caller. A failed build is kept, so every caller sees the same reason, until [retry].
 */
class Startup<T>(
    private val scope: CoroutineScope,
    /** Told about each failed build, for the log. */
    private val onFailed: (Exception) -> Unit,
    private val build: suspend () -> T
) {
    private val mutableState = MutableStateFlow<StartupState<T>>(StartupState.Starting)
    private var attempt: Deferred<T>? = null

    val state: StateFlow<StartupState<T>> = mutableState.asStateFlow()

    /** Starts building, unless it already started; returns the build to wait for. */
    @Synchronized
    fun start(): Deferred<T> = attempt ?: scope.async { settle() }.also { attempt = it }

    /** Waits for the build. Throws what the build threw if it failed. */
    suspend fun await(): T = start().await()

    /** Builds again after a failure. Does nothing while starting or once ready. */
    @Synchronized
    fun retry() {
        if (mutableState.value !is StartupState.Failed) return
        mutableState.value = StartupState.Starting
        attempt = null
        start()
    }

    private suspend fun settle(): T = try {
        build().also { mutableState.value = StartupState.Ready(it) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onFailed(e)
        mutableState.value = StartupState.Failed(e)
        throw e
    }
}
