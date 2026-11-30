package app.weatheroutfit.data.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Prevents duplicate concurrent requests: callers that ask for the same key while a request is in flight
 * simply await the SAME request. The request runs in an app-level scope, so a screen leaving does not
 * leave a half-written cache; cancellation of one caller does not cancel the shared request.
 */
class RefreshCoordinator(private val scope: CoroutineScope) {
    private val lock = Mutex()
    private val inFlight = HashMap<String, Deferred<Result<Any?>>>()

    @Suppress("UNCHECKED_CAST")
    suspend fun <T> run(key: String, block: suspend () -> T): Result<T> {
        val deferred = lock.withLock {
            inFlight[key] ?: scope.async { runCatching { block() } as Result<Any?> }.also { d ->
                inFlight[key] = d
                d.invokeOnCompletion {
                    scope.launch { lock.withLock { if (inFlight[key] === d) inFlight.remove(key) } }
                }
            }
        }
        return deferred.await() as Result<T>
    }

    suspend fun isInFlight(key: String): Boolean = lock.withLock { inFlight.containsKey(key) }
}
