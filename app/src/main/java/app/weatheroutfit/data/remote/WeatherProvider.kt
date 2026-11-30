package app.weatheroutfit.data.remote

import app.weatheroutfit.domain.model.LocationInfo
import app.weatheroutfit.domain.model.WeatherError
import app.weatheroutfit.domain.model.WeatherSnapshot
import app.weatheroutfit.domain.model.WeatherSource
import java.io.IOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

/** What a provider returns: the unified snapshot plus data learned while fetching (tz, CWA township). */
data class ProviderResult(
    val snapshot: WeatherSnapshot,
    val resolvedZoneId: String,
    val cwaCountyKey: String? = null,
    val cwaTownship: String? = null
)

/** One adapter per source. A single refresh is always served by exactly ONE source (no field mixing). */
interface WeatherProvider {
    val source: WeatherSource
    suspend fun fetch(location: LocationInfo, nowMs: Long): ProviderResult
}

internal suspend fun <T> withRetry(attempts: Int = 2, block: suspend () -> T): T {
    var last: Throwable? = null
    repeat(attempts) { i ->
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            throw e // 4xx/5xx are not retried
        } catch (e: IOException) {
            last = e
            if (i < attempts - 1) delay(600L * (i + 1))
        }
    }
    throw last ?: IllegalStateException("retry exhausted")
}

/** Cancellation is never converted into an error: it is re-thrown so structured concurrency keeps working. */
internal fun Throwable.toWeatherError(): WeatherError = when (this) {
    is CancellationException -> throw this
    is WeatherError -> this
    is HttpException -> when (code()) {
        401, 403 -> WeatherError.InvalidApiKey
        429 -> WeatherError.RateLimited
        else -> WeatherError.Http(code())
    }
    is SocketTimeoutException -> WeatherError.Timeout
    is IOException -> WeatherError.NoNetwork
    is SerializationException, is IllegalArgumentException -> WeatherError.BadFormat
    else -> WeatherError.Unknown(message)
}
